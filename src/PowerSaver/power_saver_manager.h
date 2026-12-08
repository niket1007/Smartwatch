#pragma once

#include "freertos/FreeRTOS.h"
#include "freertos/semphr.h"
#include "esp_check.h"
#include "esp_err.h"

struct UserDefined
{
    int brightness_percentage;
    int battery;
    bool is_manual_override;
};

// Display settings for one battery band.
struct BatteryProfile
{
    uint32_t brightness;        // percent
    uint32_t screen_timeout_ms;
};

class PowerSaverManager
{
private:
    bool is_touch_disabled_ = false;
    uint32_t current_brightness_percentage_ = 0;
    uint32_t current_screen_timeout_ = 0; // 0 sec
    bool is_manual_ble_off = false;

    UserDefined user_defined_option = {0, 0, false};
    SemaphoreHandle_t brightness_mutex_ = nullptr;

    BatteryProfile get_battery_profile(int batt) const;
    esp_err_t change_brightness_value(int batt);
    esp_err_t change_screen_timeout_value(int batt);
    void clear_user_defined_options();

    void bluetooth_deinit();
    void bluetooth_init();

public:
    esp_err_t init();
    
    uint32_t get_screen_timeout();
    uint32_t get_brightness_percentage();
    esp_err_t set_user_defined_options(int brightness_percent);
    bool is_touch_disabled();
    esp_err_t handle_bg_event(uint32_t events);
    esp_err_t handle_gui_events(uint32_t events);
};