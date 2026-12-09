#pragma once

#include <string>
#include "freertos/FreeRTOS.h"
#include "freertos/semphr.h"

struct MusicInfo
{
    std::string status = "";
    std::string name = "Music";
    std::string artists = "";
};

class MusicData
{
private:
    MusicInfo info_;
    SemaphoreHandle_t music_mutex_ = xSemaphoreCreateMutex();

public:
    MusicInfo get() const
    {
        xSemaphoreTake(music_mutex_, portMAX_DELAY);
        MusicInfo copy = info_;
        xSemaphoreGive(music_mutex_);
        return copy;
    }

    void update(
        std::string status,
        std::string name,
        std::string artists)
    {
        xSemaphoreTake(music_mutex_, portMAX_DELAY);
        info_ = {status, name, artists};
        xSemaphoreGive(music_mutex_);
    }
};

extern MusicData music_data;
