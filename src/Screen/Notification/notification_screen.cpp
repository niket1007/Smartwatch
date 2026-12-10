#include "notification_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"
#include "Common/Custom_Data/Notification/notif_data.h"

static constexpr const char *TAG = "NOTIFICATION_SCREEN";

esp_err_t NotificationScreen::on_enter()
{
    lv_label_set_text_fmt(
        objects.calls_notif_count, 
        "%d", notif_calls.get_cur_size());

    lv_label_set_text_fmt(
        objects.messages_notif_count, 
        "%d", notif_messages.get_cur_size());

    lv_label_set_text_fmt(
        objects.office_notif_count, 
        "%d", notif_office.get_cur_size());

    lv_label_set_text_fmt(
        objects.others_notif_count, 
        "%d", notif_others.get_cur_size());

    return ESP_OK;
}

esp_err_t NotificationScreen::on_exit()
{
    return ESP_OK;
}

esp_err_t NotificationScreen::handle_events(uint32_t events)
{
    if (events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // Menu Screen
        return screen_manager.change_screen(SCREEN_ID_MENU);
    }

    if (events & NOTIFICATION_UPDATE_COUNT_EVENT)
    {
        return on_enter();
    }

    return ESP_OK;
}

void action_clicked_notif_type(lv_event_t *e)
{
    int icon_id = (int)(intptr_t)lv_event_get_user_data(e);
    log_debug("Notif Type button clicked %d", icon_id);

    screen_manager.change_screen(SCREEN_ID_NOTIFICATION_SHOW);
}

void action_dismiss_all_all_notif(lv_event_t *e)
{
    notif_calls.clear_all();
    notif_messages.clear_all();
    notif_office.clear_all();
    notif_others.clear_all();

    if (gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, NOTIFICATION_UPDATE_COUNT_EVENT, eSetBits);
    }
}