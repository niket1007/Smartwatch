#include "battery_manager.h"
#include "Common/globals.h"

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
        power.enableVbusVoltageMeasure();
        power.enableGauge();

        power.setALDO2Voltage(3300);
        power.enableALDO2();

        delay(50);

        errored = false;

        return ESP_OK;
    }

    errored = true;
    return ESP_FAIL;
}

void BatteryManager::reset()
{
    power.resetGauge();
    delay(10);
    power.reset();
}

esp_err_t BatteryManager::refresh()
{
    if (power.isBatteryConnect())
    {
        int battery_percentage_ = power.getBatteryPercent();
        if (battery_percentage_ < 0)
            battery_percentage_ = 0;

        if (battery_percentage_ > 100)
            battery_percentage_ = 100;

        if (battery_percentage_ != current_batt_percentage_)
        {
            current_batt_percentage_ = battery_percentage_;

            if (gui_task_handle != nullptr)
            {
                uint32_t events = 0;

                if (!display_manager.is_sleeping())
                {
                    events |= BAT_PERCENT_CHG_EVENT;
                }

                if (events != 0)
                {
                    xTaskNotify(gui_task_handle, events, eSetBits);
                }
            }

            if(background_task_handle != nullptr)
            {
                uint32_t event = 0;
                
                if (current_batt_percentage_ <= DEEP_SLEEP_BAT_PERCENT)
                {
                    event = DEEP_SLEEP_INIT;
                }
                else if (current_batt_percentage_ > BLE_INIT_BAT_PERCENT) 
                {
                    event = BLUETOOTH_INIT_EVENT;
                }

                if (event != 0)
                {
                    xTaskNotify(background_task_handle, event, eSetBits);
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