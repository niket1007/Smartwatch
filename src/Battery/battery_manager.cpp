#include "battery_manager.h"
#include "Common/globals.h"
#include <cmath>

static const char *TAG = "BATTERY_MANAGER";

esp_err_t BatteryManager::init()
{
    if (power.begin(Wire, AXP2101_SLAVE_ADDRESS, IIC_SDA, IIC_SCL))
    {

        power.disableIRQ(XPOWERS_AXP2101_ALL_IRQ);
        power.setChargeTargetVoltage(3); // 4.2V

        // 400 mAh cell
        power.setPrechargeCurr(XPOWERS_AXP2101_PRECHARGE_50MA);
        power.setChargerConstantCurr(XPOWERS_AXP2101_CHG_CUR_200MA);
        power.setChargerTerminationCurr(XPOWERS_AXP2101_CHG_ITERM_25MA);
        
        // Clear all interrupt flags
        power.clearIrqStatus();

        power.disableTSPinMeasure();
        power.enableBattDetection();
        power.enableBattVoltageMeasure();
        // power.enableVbusVoltageMeasure();
        power.enableGauge();

        // Rails with no load on this board (community schematic trace, issue #6).
        // DCDC1 (ESP32), ALDO1 (codecs, keeps I2C alive), ALDO2 (panel) stay on.
        power.disableDC2();
        power.disableDC3();
        power.disableDC4();
        power.disableDC5();
        power.disableALDO3(); // vibration motor, not fitted
        power.disableALDO4();
        power.disableBLDO1();
        power.disableBLDO2();
        power.disableCPUSLDO();
        power.disableDLDO1();
        power.disableDLDO2();
        power.disableButtonBatteryCharge(); // no backup cell fitted
        power.disableTemperatureMeasure();
        power.disableSystemVoltageMeasure();
        power.disableVbusVoltageMeasure();

        delay(50);

        errored = false;

        return ESP_OK;
    }

    errored = true;
    return ESP_FAIL;
}

void BatteryManager::reset()
{
    power.reset();
}

esp_err_t BatteryManager::refresh()
{
    log_debug(
        "isbatteryconnect() : %d", power.isBatteryConnect());

    if (power.isBatteryConnect())
    {
        int battery_percentage_ = power.getBatteryPercent();
        if (battery_percentage_ < 0)
            battery_percentage_ = 0;

        if (battery_percentage_ > 100)
            battery_percentage_ = 100;

        log_debug(
            "battery percentage : %d", battery_percentage_);

        if (battery_percentage_ != current_batt_percentage_)
        {
            current_batt_percentage_ = battery_percentage_;

            if (gui_task_handle != nullptr and !display_manager.is_sleeping())
            {
                xTaskNotify(gui_task_handle, BAT_PERCENT_CHG_EVENT, eSetBits);
            }

            if (background_task_handle != nullptr)
            {
                uint32_t events = 0;

                log_debug(
                    "Bat low check: %d and %d and %d",
                    current_batt_percentage_ <= LOW_BATTERY_PERCENT,
                    current_batt_percentage_, LOW_BATTERY_PERCENT);

                if (current_batt_percentage_ <= LOW_BATTERY_PERCENT)
                {
                    events = BLUETOOTH_DEINIT_EVENT | TOUCH_DISABLED_EVENT;
                }
                else if (current_batt_percentage_ > LOW_BATTERY_PERCENT)
                {
                    events = BLUETOOTH_INIT_EVENT | TOUCH_ENABLED_EVENT;
                }

                if (events != 0)
                {
                    xTaskNotify(background_task_handle, events, eSetBits);
                }
            }
        }
    }

    bool is_charging_ = power.isVbusIn() || power.isCharging();
    if (is_charging_ != curent_charging_status_)
    {
        curent_charging_status_ = is_charging_;

        if (gui_task_handle != nullptr and !display_manager.is_sleeping())
        {
            xTaskNotify(
                gui_task_handle, BAT_CHARGE_CHG_EVENT, eSetBits);
        }
    }

    if (bluetooth_manager.is_connected() &&
        (std::abs(current_batt_percentage_ - last_sent_batt_percentage_) >= BLE_BATTERY_SEND_GAP ||
            curent_charging_status_ != last_sent_charging_))
    {
        if (bluetooth_manager.handle_events(SEND_BATTERY_DATA_EVENT) == ESP_OK)
        {
            last_sent_batt_percentage_ = current_batt_percentage_;
            last_sent_charging_ = curent_charging_status_;
        }
    }

    return ESP_OK;
}

int BatteryManager::get_battery_percentage()
{
    return current_batt_percentage_;
}

bool BatteryManager::is_charging()
{
    return curent_charging_status_;
}

void BatteryManager::disable_display_power()
{
    power.disableALDO2();
}

void BatteryManager::enable_display_power()
{
    power.enableALDO2();
}