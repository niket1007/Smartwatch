#pragma once

#include <string>
#include "freertos/FreeRTOS.h"
#include "freertos/semphr.h"

struct WeatherInfo
{
    float temp = 0;
    float high = 0;
    float low = 0;
    float humidity = 0;
    float rain = 0;
    float wind = 0;
    std::string condition_text = "Weather";
    std::string loc = "Location";
};

class WeatherData
{
private:
    WeatherInfo info_;
    SemaphoreHandle_t weather_mutex_ = xSemaphoreCreateMutex();

public:
    WeatherInfo get() const
    {
        xSemaphoreTake(weather_mutex_, portMAX_DELAY);
        WeatherInfo copy = info_;
        xSemaphoreGive(weather_mutex_);
        return copy;
    }

    void update(const WeatherInfo &info)
    {
        xSemaphoreTake(weather_mutex_, portMAX_DELAY);
        info_ = info;
        xSemaphoreGive(weather_mutex_);
    }
};

extern WeatherData weather_data;
