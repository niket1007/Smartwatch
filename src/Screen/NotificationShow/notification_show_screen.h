#pragma once

#include "Screen/screen.h"
#include "Common/Custom_Data/Notification/notif_data.h"
#include <string>

class NotificationShowScreen : public Screen
{
private:
    NotifData *notif;
    size_t index = 0;
    int group_id = -1;

    void show();

public:
    NotificationShowScreen(int group);
    ~NotificationShowScreen() = default;
    esp_err_t on_enter() override;
    esp_err_t on_exit() override;
    esp_err_t handle_events(uint32_t events) override;
};