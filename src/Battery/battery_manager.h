#pragma once

#include "XPowersLib.h"
#include "esp_err.h"

class BatteryManager
{
private:
    int current_batt_percentage_ = -1;
    bool curent_charging_status_ = false;
    uint32_t current_touch_event_status = 0;
    uint32_t current_ble_event_status = 0;

    XPowersAXP2101 power;

public:
    bool errored;

    esp_err_t init();
    esp_err_t refresh();

    int get_battery_percentage();
    bool is_charging();

    void disable_display_power();
    void enable_display_power();

    void reset();
};