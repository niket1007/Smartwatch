#include "notification_show_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"

static constexpr const char *TAG = "NOTIFICATION_SHOW_SCREEN";


esp_err_t NotificationShowScreen::on_enter()
{
    return ESP_OK;
}


esp_err_t NotificationShowScreen::on_exit()
{
    return ESP_OK;
}


esp_err_t NotificationShowScreen::handle_events(uint32_t events)
{
    if(events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // Notification Screen
        return screen_manager.change_screen(SCREEN_ID_NOTIFICATION);
    }
    return ESP_OK;
}

void action_dismiss_all_notif(lv_event_t * e)
{

}

void action_notif_gesture_func(lv_event_t * e)
{

}
