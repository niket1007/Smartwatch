#pragma once

#include <string>
#include "freertos/FreeRTOS.h"
#include "freertos/semphr.h"
#include <deque>

struct NotifInfo
{
    int id;
    std::string app_name;
    std::string title;
    std::string body;
};

struct NotifData
{
private:
    std::deque<NotifInfo> notif_infos;
    const size_t max_notification;
    SemaphoreHandle_t notif_mutex_ = nullptr;

public:
    NotifData(size_t max_notification) : max_notification(max_notification)
    {
        notif_mutex_ = xSemaphoreCreateMutex();
    }

    size_t get_size()
    {
        xSemaphoreTake(notif_mutex_, portMAX_DELAY);

        size_t size = notif_infos.size();

        xSemaphoreGive(notif_mutex_);

        return size;
    }

    size_t get_max_size()
    {
        return max_notification;
    }

    bool get(size_t index, NotifInfo &out)
    {
        xSemaphoreTake(notif_mutex_, portMAX_DELAY);
        bool ok = index < notif_infos.size();
        if (ok)
            out = notif_infos[index];
        xSemaphoreGive(notif_mutex_);
        return ok;
    }

    void clear_all()
    {
        xSemaphoreTake(notif_mutex_, portMAX_DELAY);

        notif_infos.clear();

        xSemaphoreGive(notif_mutex_);
    }

    void update(
        int id, std::string app_name, 
        std::string title, std::string body = "")
    {
        xSemaphoreTake(notif_mutex_, portMAX_DELAY);

        std::erase_if(notif_infos, [id](const NotifInfo &x)
                      { return x.id == id; });

        if (notif_infos.size() >= max_notification)
            notif_infos.pop_back();

        
        notif_infos.push_front(
            {id, app_name, title, body.substr(0, 256)});
        

        xSemaphoreGive(notif_mutex_);
    }
};

extern NotifData notif_calls;
extern NotifData notif_messages;
extern NotifData notif_office;
extern NotifData notif_others;
