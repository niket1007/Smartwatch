#pragma once

#include "XPowersLib.h"
#include "esp_err.h"

class BatteryManager
{
private:
    int current_batt_percentage_ = -1;
    bool curent_charging_status_ = false;
    
    int last_sent_batt_percentage_ = -100;  // forces a send on the first reading
    bool last_sent_charging_ = false;

    XPowersAXP2101 power;

public:
    int errored = -1;

    esp_err_t init();
    esp_err_t refresh();

    int get_battery_percentage();
    bool is_charging();

    void disable_display_power();
    void enable_display_power();

    void reset();
};