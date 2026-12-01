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

esp_err_t PowerSaverManager::deep_sleep_init()
{
    current_screen_timeout_ = 5000; // set screen timeout to 5 sec
    display_manager.set_brightness(40);
    is_touch_disabled_ = true;

    return ESP_OK;
}

void PowerSaverManager::clear_user_defined_options()
{
    user_defined_option.is_manual_override = false;
    user_defined_option.battery = 0;
    user_defined_option.brightness_percentage = 0;
}

esp_err_t PowerSaverManager::change_brightness_value(int batt)
{
    if (xSemaphoreTake(brightness_mutex_, portMAX_DELAY) != pdTRUE)
    {
        return ESP_FAIL;
    }

    uint32_t brightness = current_brightness_percentage_;

    if (batt >= 70)
    {
        if (user_defined_option.is_manual_override &&
            user_defined_option.battery >= 70)
        {
            brightness =
                user_defined_option.brightness_percentage;
        }
        else
        {
            clear_user_defined_options();
            brightness = 70;
        }
    }
    else if (batt >= 40 && batt <= 69)
    {
        if (user_defined_option.is_manual_override &&
            user_defined_option.battery >= 40 &&
            user_defined_option.battery <= 69)
        {
            brightness =
                user_defined_option.brightness_percentage;
        }
        else
        {
            clear_user_defined_options();
            brightness = 50;
        }
    }
    else if (batt >= 20 && batt <= 39)
    {
        if (user_defined_option.is_manual_override &&
            user_defined_option.battery >= 20 &&
            user_defined_option.battery <= 39)
        {
            brightness =
                user_defined_option.brightness_percentage;
        }
        else
        {
            clear_user_defined_options();
            brightness = 30;
        }
    }
    else
    {
        clear_user_defined_options();
        brightness = 20;
    }

    if (current_brightness_percentage_ == brightness)
    {
        xSemaphoreGive(brightness_mutex_);
        return ESP_OK;
    }

    current_brightness_percentage_ = brightness;
    display_manager.set_brightness(current_brightness_percentage_);

    xSemaphoreGive(brightness_mutex_);

    return ESP_OK;
}

esp_err_t PowerSaverManager::change_screen_timeout_value(int batt)
{
    uint32_t screen_timeout = current_screen_timeout_;
    if (batt >= 70)
    {
        screen_timeout = 15000; // 15 sec
    }
    else if (batt > 20 && batt <= 69)
    {
        screen_timeout = 10000; // 10 sec
    }
    else
    {
        screen_timeout = 5000; // 5 sec
    }

    if (current_screen_timeout_ != screen_timeout)
    {
        current_screen_timeout_ = screen_timeout;
    }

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

esp_err_t PowerSaverManager::handle_ble_event(uint32_t events)
{
    if (events & BLUETOOTH_DEINIT_EVENT)
    {
        if(bluetooth_manager.is_init())
        {
            esp_err_t err = bluetooth_manager.deinit();
            if(err != ESP_OK)
            {
                log_error("Failed to deinit bluetooth");
            }
        }
    }
    else if (events & BLUETOOTH_INIT_EVENT)
    {
        if(!bluetooth_manager.is_init())
        {
            esp_err_t err = bluetooth_manager.init();
            if(err != ESP_OK)
            {
                log_error("Failed to init bluetooth");
            }
        }
    }

    return ESP_OK;
}

esp_err_t PowerSaverManager::handle_events(uint32_t events)
{
    if ((events & BAT_PERCENT_CHG_EVENT) and !display_manager.is_sleeping())
    {
        int batt = battery_manager.get_battery_percentage();

        esp_err_t ret = change_brightness_value(batt);
        if(ret != ESP_OK)
        {
            log_error("Failed to update brightness");
        }

        ret = change_screen_timeout_value(batt);
        if(ret != ESP_OK)
        {
            log_error("Failed to update screen timeout");
        }
    }

    // if(events & TOUCH_DISABLED_EVENT)
    // {
    //     is_touch_disabled_ = true;
    // }

    // if(events & TOUCH_ENABLED_EVENT)
    // {
    //     is_touch_disabled_ = false;
    // }

    return ESP_OK;
}