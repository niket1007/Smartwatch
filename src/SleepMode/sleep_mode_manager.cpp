#include "sleep_mode_manager.h"
#include "Common/globals.h"
#include "esp_sleep.h"

Modes SleepModeManager::identify_mode()
{
    log_init(115200);
    delay(1000);

    log_debug("Booting NSW...");

    Wire.begin(IIC_SDA, IIC_SCL);
    Wire.setClock(100000);

    esp_err_t ret = battery_manager.init();
    if (ret != ESP_OK)
    {
        log_error(
            "Battery manager initialization failed: %s",
            esp_err_to_name(ret));
        
        return Modes::DEEP_SLEEP;
    }

    delay(100);

    battery_manager.refresh();

    int batt = battery_manager.get_battery_percentage();

    return batt > DEEP_SLEEP_BAT_PERCENT ? Modes::LIGHT_SLEEP : Modes::DEEP_SLEEP;
}

void SleepModeManager::deep_sleep_init()
{
    i2c_mutex = xSemaphoreCreateMutex();

    if (!gfx->begin())
    {
        log_error("Screen init failed!");
    }

    rtc_manager.init();

    power_saver_manager.deep_sleep_init();

    screen_manager.create_deep_sleep_screen();

    delay(power_saver_manager.get_screen_timeout());

    pinMode(BOOT_BUTTON_PIN, INPUT_PULLUP);

    esp_err_t ret = esp_sleep_enable_ext0_wakeup(GPIO_NUM_0, 0);
    if (ret != ESP_OK)
    {
        log_error(
            "Failed to configure GPIO wake: %s", esp_err_to_name(ret));
    }

    if(!display_manager.is_sleeping())
    {
        display_manager.sleep();
    }

    log_flush();

    esp_deep_sleep_start();
}

static void IRAM_ATTR bootButtonISR()
{
    static unsigned long last_interrupt_time = 0;
    unsigned long interrupt_time = millis();

    // 200ms software debounce
    if (interrupt_time - last_interrupt_time > 200)
    {
        // power_button_pressed = true;

        BaseType_t taskWoken = pdFALSE;

        if (gui_task_handle != NULL)
        {
            xTaskNotifyFromISR(
                gui_task_handle, BOOT_BUTTON_CLICK_EVENT, eSetBits, &taskWoken);
        }

        if (taskWoken)
        {
            portYIELD_FROM_ISR(taskWoken);
        }
    }
    last_interrupt_time = interrupt_time;
}

void SleepModeManager::light_sleep_init(std::unique_ptr<Arduino_IIC>& FT3168)
{
    // Configure physical BOOT button (GPIO0) as input with pullup and interrupt
    pinMode(BOOT_BUTTON_PIN, INPUT_PULLUP);
    attachInterrupt(digitalPinToInterrupt(BOOT_BUTTON_PIN), bootButtonISR, FALLING);

    esp_pm_config_t pm_config = {
        .max_freq_mhz = 80,
        .min_freq_mhz = 40, 
        .light_sleep_enable = light_sleep_enable};
    
    esp_err_t pm_ret = esp_pm_configure(&pm_config);
    if (pm_ret != ESP_OK)
    {
        log_error("[PM] esp_pm_configure failed (%d)", pm_ret);
    }
    else
    {
        log_debug("[PM] Automatic light sleep enabled");
    }

    esp_pm_lock_create(ESP_PM_NO_LIGHT_SLEEP, 0, "sleep_lock", &sleep_lock);
    esp_pm_lock_acquire(sleep_lock);

    esp_sleep_enable_gpio_wakeup();
    gpio_wakeup_enable((gpio_num_t)BOOT_BUTTON_PIN, GPIO_INTR_LOW_LEVEL);

    i2c_mutex = xSemaphoreCreateMutex();
    log_debug("I2C Mutex initialised");

    if (!gfx->begin())
    {
        log_error("Screen init failed!");
    }
    gfx->fillScreen(RGB565_BLACK);
    gfx->setTextSize(2);
    gfx->setTextColor(0xFFFF);
    gfx->setCursor(100, 251);
    gfx->printf("Loading System.....");

    while (FT3168->begin() == false)
    {
        log_error("FT3168 initialization fail");
        delay(2000);
    }

    FT3168->IIC_Write_Device_State(
        FT3168->Arduino_IIC_Touch::Device::TOUCH_POWER_MODE,
        FT3168->Arduino_IIC_Touch::Device_Mode::TOUCH_POWER_MONITOR);

    rtc_manager.init();

    lvgl_manager_init();

    power_saver_manager.init();

    screen_manager.init();

}