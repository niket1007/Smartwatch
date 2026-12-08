#include "power_saver_manager.h"
#include "Common/globals.h"

static const char *TAG = "POWER_SAVER";

esp_err_t PowerSaverManager::init()
{
    brightness_mutex_ = xSemaphoreCreateMutex();

    if (brightness_mutex_ == nullptr)
    {
        log_error("Failed to create brightness mutex");
        return ESP_ERR_NO_MEM;
    }

    int batt = battery_manager.get_battery_percentage();
    change_screen_timeout_value(batt);
    change_brightness_value(batt);

    return ESP_OK;
}

void PowerSaverManager::clear_user_defined_options()
{
    user_defined_option.is_manual_override = false;
    user_defined_option.battery = 0;
    user_defined_option.brightness_percentage = 0;
}

// Battery bands -> display settings. Edit thresholds/values here only.
BatteryProfile PowerSaverManager::get_battery_profile(int batt) const
{
    if (batt >= 70)                      return {70, 15000}; // 15 sec
    if (batt >= 40)                      return {50, 10000}; // 10 sec
    if (batt >= LOW_BATTERY_PERCENT) return {30, 10000}; // 10 sec
    return {20, 5000};                                       // low battery, 5 sec
}

esp_err_t PowerSaverManager::change_brightness_value(int batt)
{
    if (xSemaphoreTake(brightness_mutex_, portMAX_DELAY) != pdTRUE)
    {
        return ESP_FAIL;
    }

    // A manual brightness holds until the battery leaves the band it was set in.
    // In low battery it is always dropped.
    bool keep_manual =
        user_defined_option.is_manual_override &&
        batt >= LOW_BATTERY_PERCENT &&
        get_battery_profile(user_defined_option.battery).brightness ==
            get_battery_profile(batt).brightness;

    uint32_t brightness;
    if (keep_manual)
    {
        brightness = user_defined_option.brightness_percentage;
    }
    else
    {
        clear_user_defined_options();
        brightness = get_battery_profile(batt).brightness;
    }

    if (current_brightness_percentage_ != brightness)
    {
        current_brightness_percentage_ = brightness;
        display_manager.set_brightness(current_brightness_percentage_);
    }

    xSemaphoreGive(brightness_mutex_);

    return ESP_OK;
}

esp_err_t PowerSaverManager::change_screen_timeout_value(int batt)
{
    current_screen_timeout_ = get_battery_profile(batt).screen_timeout_ms;
    return ESP_OK;
}

uint32_t PowerSaverManager::get_brightness_percentage()
{
    return current_brightness_percentage_;
}

uint32_t PowerSaverManager::get_screen_timeout()
{
    return current_screen_timeout_;
}

esp_err_t PowerSaverManager::set_user_defined_options(int brightness_percent)
{

    if (brightness_percent < 10 ||
        brightness_percent > 100)
    {
        return ESP_ERR_INVALID_ARG;
    }

    if (xSemaphoreTake(brightness_mutex_, portMAX_DELAY) != pdTRUE)
    {
        return ESP_FAIL;
    }

    user_defined_option.battery = battery_manager.get_battery_percentage();
    user_defined_option.brightness_percentage = brightness_percent;
    user_defined_option.is_manual_override = true;

    current_brightness_percentage_ = user_defined_option.brightness_percentage;

    display_manager.set_brightness(current_brightness_percentage_);

    xSemaphoreGive(brightness_mutex_);

    return ESP_OK;
}

bool PowerSaverManager::is_touch_disabled()
{
    return is_touch_disabled_;
}

void PowerSaverManager::bluetooth_deinit()
{
    if (bluetooth_manager.is_init())
    {
        esp_err_t err = bluetooth_manager.deinit();
        if (err != ESP_OK)
        {
            log_error("Failed to deinit bluetooth");
        }
    }
}

void PowerSaverManager::bluetooth_init()
{
    if (!bluetooth_manager.is_init())
    {
        esp_err_t err = bluetooth_manager.init();
        if (err != ESP_OK)
        {
            log_error("Failed to init bluetooth");
        }
    }
}

esp_err_t PowerSaverManager::handle_bg_event(uint32_t events)
{
    if(events & BLE_OVERRIDE_OFF_EVENT)
    {
        is_manual_ble_off = true;
        bluetooth_deinit();
        if(gui_task_handle != nullptr)
        {
            xTaskNotify(gui_task_handle, BLUETOOTH_SETTINGS_UPDATE, eSetBits);
        }
    }
    else if(events & BLE_OVERRIDE_ON_EVENT)
    {
        is_manual_ble_off = false;
        bluetooth_init();
        if(gui_task_handle != nullptr)
        {
            xTaskNotify(gui_task_handle, BLUETOOTH_SETTINGS_UPDATE, eSetBits);
        }
    }

    if (events & BLUETOOTH_DEINIT_EVENT)
    {   
        is_manual_ble_off = false; // User choice overrided when low battery related ble deinit event comes
        bluetooth_deinit();
    }
    else if ((events & BLUETOOTH_INIT_EVENT) && !is_manual_ble_off)
    {
        bluetooth_init();
    }

    if (events & TOUCH_DISABLED_EVENT)
    {
        is_touch_disabled_ = true;
        if (gui_task_handle != nullptr)
            xTaskNotify(
                gui_task_handle, BACK_TO_HOME_EVENT, eSetBits);
    }

    if (events & TOUCH_ENABLED_EVENT)
    {
        is_touch_disabled_ = false;
    }

    return ESP_OK;
}

esp_err_t PowerSaverManager::handle_gui_events(uint32_t events)
{
    if ((events & BAT_PERCENT_CHG_EVENT) and !display_manager.is_sleeping())
    {
        int batt = battery_manager.get_battery_percentage();

        esp_err_t ret = change_brightness_value(batt);
        if (ret != ESP_OK)
        {
            log_error("Failed to update brightness");
        }

        ret = change_screen_timeout_value(batt);
        if (ret != ESP_OK)
        {
            log_error("Failed to update screen timeout");
        }
    }

    return ESP_OK;
}