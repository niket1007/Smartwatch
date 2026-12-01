#include "Arduino_DriveBus_Library.h"
#include "XPowersLib.h"
#include <lvgl.h>
#include "esp_private/esp_clk.h"
#include "esp_system.h"
#include "esp_pm.h" // Automatic light sleep + dynamic freq scaling BLE


#include "Common/globals.h"

static const char *TAG = "APP_MAIN";

Arduino_DataBus *bus = new Arduino_ESP32QSPI(
    LCD_CS /* CS */, LCD_SCLK /* SCK */, LCD_SDIO0 /* SDIO0 */, LCD_SDIO1 /* SDIO1 */,
    LCD_SDIO2 /* SDIO2 */, LCD_SDIO3 /* SDIO3 */, true /* is_shared_interface */);

Arduino_CO5300 *gfx = new Arduino_CO5300(bus, LCD_RESET /* RST */,
                                      0 /* rotation */, LCD_WIDTH, LCD_HEIGHT,
                                      22 /* col_offset1 */,
                                      0 /* row_offset1 */,
                                      0 /* col_offset2 */,
                                      0 /* row_offset2 */);

// ==========================================================
// FT3168 TOUCH CONTROLLER (via Arduino_DriveBus_Library)
// ==========================================================
std::shared_ptr<Arduino_IIC_DriveBus> IIC_Bus =
    std::make_shared<Arduino_HWIIC>(IIC_SDA, IIC_SCL, &Wire);

void Arduino_IIC_Touch_Interrupt(void);

std::unique_ptr<Arduino_IIC> FT3168(new Arduino_FT3x68(
    IIC_Bus,
    FT3168_DEVICE_ADDRESS,
    TP_RESET, TP_INT,
    Arduino_IIC_Touch_Interrupt));

void Arduino_IIC_Touch_Interrupt(void)
{
    FT3168->IIC_Interrupt_Flag = true;
}

// ==========================================================
// FT3168 TOUCH DRIVER (Thread-Safe)
// ==========================================================
bool lvgl_get_touch(int16_t &x, int16_t &y)
{
    bool is_touched = false;

    if (power_saver_manager.is_touch_disabled() or display_manager.is_sleeping())
    {
        return false;
    }

    if (xSemaphoreTake(i2c_mutex, pdMS_TO_TICKS(10)))
    {

        if (FT3168->IIC_Interrupt_Flag == true)
        {
            FT3168->IIC_Interrupt_Flag = false;

            x = FT3168->IIC_Read_Device_Value(
                FT3168->Arduino_IIC_Touch::Value_Information::TOUCH_COORDINATE_X);
            y = FT3168->IIC_Read_Device_Value(
                FT3168->Arduino_IIC_Touch::Value_Information::TOUCH_COORDINATE_Y);

            is_touched = true;

            display_manager.reset_screen_timeout_timer();
        }
        xSemaphoreGive(i2c_mutex);
    }
    return is_touched;
}

void background_func(void *pvParameters)
{
    unsigned long now;
    unsigned long update_time_event_timer = 0;

    battery_manager.refresh();

    esp_err_t ret = wifi_manager.init();
    if (ret != ESP_OK)
    {
        log_error("Failed to init wifi");
    }
    else
    {
        ret = rtc_manager.sync();
        if (ret != ESP_OK)
        {
            log_error("Failed to sync rtc");
        }
    }
    ret = wifi_manager.deinit();
    if (ret != ESP_OK)
    {
        log_error("Failed to deinit wifi");
    }

    ret = bluetooth_manager.check_and_init();
    if (ret != ESP_OK)
    {
        log_error("Failed to init ble");
    }

    while (1)
    {
        uint32_t events = 0;
        bool notified = xTaskNotifyWait(
            0, UINT32_MAX, &events,
            display_manager.is_sleeping() ? pdMS_TO_TICKS(120000) : pdMS_TO_TICKS(2000));

        if (notified)
        {

            if (events & DEEP_SLEEP_INIT)
            {
                // Restart; identify_mode() sees low battery and enters deep sleep from a clean boot.
                log_debug("Low battery, restarting into deep sleep");
                log_flush();
                esp_restart();
            }

            if (events & POWER_RESET_EVENT)
            {
                log_debug("Power reset hit");
                battery_manager.reset();
            }

            if (events & BG_WAKE_UP)
            {
                display_manager.reset_screen_timeout_timer();
            }

            if(events & WIFI_SAVE_CRED_EVENT)
            {
                storage_manager.store_wifi_credentials();
                if(gui_task_handle != nullptr)
                {
                    xTaskNotify(gui_task_handle, WIFI_CRED_STORED_EVENT, eSetBits);
                }
            }

            power_saver_manager.handle_ble_event(events);
        }
        // else 
        // {
        //     esp_pm_dump_locks(stdout);
        // }

        battery_manager.refresh();

        now = millis();

        if (now - update_time_event_timer >= UPDATE_TIME_TIMER)
        {
            update_time_event_timer = now;

            if (gui_task_handle != nullptr and !display_manager.is_sleeping())
            {
                xTaskNotify(
                    gui_task_handle, UPDATE_TIME_EVENT, eSetBits);
            }
        }

        if (!display_manager.is_sleeping() and
            (now - display_manager.get_screen_timeout_timer()) >=
                power_saver_manager.get_screen_timeout())
        {
            display_manager.reset_screen_timeout_timer(now);
            if (gui_task_handle != nullptr)
            {
                xTaskNotify(gui_task_handle, SCREEN_OFF_EVENT, eSetBits);
            }
        }
    }
}

void gui_func(void *pvParameters)
{
    esp_err_t ret = screen_manager.load_default_screen();
    if (ret != ESP_OK)
    {
        log_error("APP_MAIN :: Failed to load home screen");
    }

    display_manager.reset_screen_timeout_timer();

    while (true)
    {
        uint32_t events = 0;

        bool notified = xTaskNotifyWait(
            0, UINT32_MAX, &events,
            display_manager.is_sleeping() ? portMAX_DELAY : pdMS_TO_TICKS(10));

        uint32_t display_events =
            events & (BOOT_BUTTON_CLICK_EVENT |
                      SCREEN_OFF_EVENT);

        uint32_t app_events =
            events & ~(
                         BOOT_BUTTON_CLICK_EVENT |
                         SCREEN_OFF_EVENT);

        if (display_events & BOOT_BUTTON_CLICK_EVENT)
        {
            if (display_manager.is_sleeping())
            {
                display_manager.wake();
            }
            else
            {
                display_manager.sleep();
            }
        }
        else if (display_events & SCREEN_OFF_EVENT)
        {
            display_manager.sleep();
        }

        if (app_events)
        {
            screen_manager.handle_events(app_events);
            power_saver_manager.handle_events(app_events);
        }

        if (!display_manager.is_sleeping())
        {
            uint32_t wait = lv_timer_handler();

            if (wait < 5)
                wait = 5;
            if (wait > 100)
                wait = 100;

            vTaskDelay(pdMS_TO_TICKS(wait));
        }
    }
}

// ==========================================================
// MAIN SETUP
// ==========================================================
void setup()
{
    Modes mode = sleep_mode_manager.identify_mode();

    // if(mode == Modes::DEEP_SLEEP)
    // {
    //     sleep_mode_manager.deep_sleep_init();
    // }
    // else 
    // {
        sleep_mode_manager.light_sleep_init(FT3168);

        // Create Background Sensor Monitoring Task, pinned to Core 0
        xTaskCreatePinnedToCore(
            background_func,
            "BACKGROUND",
            12288,
            NULL,
            1,
            &background_task_handle,
            0);

        // Create GUI Task, pinned to Core 1
        xTaskCreatePinnedToCore(
            gui_func,
            "GUI",
            16384,
            NULL,
            2,
            &gui_task_handle,
            1);
    // }

    vTaskDelete(NULL);
}

void loop() 
{
    vTaskDelay(pdMS_TO_TICKS(10));
}
