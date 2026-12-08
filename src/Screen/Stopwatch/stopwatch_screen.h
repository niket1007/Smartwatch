#pragma once

#include "Screen/screen.h"
#include <string>
#include "esp_timer.h"

class StopwatchScreen : public Screen
{   
public:
    ~StopwatchScreen() = default;
    esp_err_t on_enter() override;
    esp_err_t on_exit() override;
    esp_err_t handle_events(uint32_t events) override;
};