#include "notification_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"

static constexpr const char *TAG = "NOTIFICATION_SCREEN";


esp_err_t NotificationScreen::on_enter()
{
    return ESP_OK;
}


esp_err_t NotificationScreen::on_exit()
{
    return ESP_OK;
}


esp_err_t NotificationScreen::handle_events(uint32_t events)
{
    if(events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // Menu Screen
        return screen_manager.change_screen(SCREEN_ID_MENU);
    }
    return ESP_OK;
}

void action_clicked_notif_type(lv_event_t * e)
{
    int icon_id = (int)(intptr_t)lv_event_get_user_data(e);
    log_debug("Notif Type button clicked %d", icon_id);

    screen_manager.change_screen(SCREEN_ID_NOTIFICATION_SHOW);
}