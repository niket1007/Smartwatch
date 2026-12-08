#pragma once

#include <string>
#include "freertos/FreeRTOS.h"
#include "freertos/semphr.h"

struct NavInfo
{
    std::string direction = "Navigation";
    std::string eta = "--:-- --";
    std::string instructions = "";
    int distance = 0;
};

class NavData
{
private:
    NavInfo info_;
    SemaphoreHandle_t nav_mutex_ = xSemaphoreCreateMutex();

public:
    NavInfo get() const
    {
        xSemaphoreTake(nav_mutex_, portMAX_DELAY);
        NavInfo copy = info_;
        xSemaphoreGive(nav_mutex_);
        return copy;
    }

    void update(const NavInfo &info)
    {
        xSemaphoreTake(nav_mutex_, portMAX_DELAY);
        info_ = info;
        xSemaphoreGive(nav_mutex_);
    }
};

extern NavData nav_data;
