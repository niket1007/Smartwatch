#include "notification_show_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"
#include "Common/Custom_Data/Notification/notif_data.h"

static constexpr const char *TAG = "NOTIFICATION_SHOW_SCREEN";

// Group 1 = Calls, 2 = Messages, 3 = Office, 4 = Others
NotificationShowScreen::NotificationShowScreen(int group)
{
    switch (group)
    {
    case 1:
        notif = &notif_calls;
        break;
    case 2:
        notif = &notif_messages;
        break;
    case 3:
        notif = &notif_office;
        break;
    case 4:
        notif = &notif_others;
        break;
    default:
        notif = nullptr;
        break;
    }

    group_id = group;
}

void NotificationShowScreen::show()
{
    NotifInfo info;
    if (notif == nullptr || !notif->get(index, info))
        return;

    bool has_body = (group_id == 2 || group_id == 3);

    std::string app_name = info.app_name;
    std::string title = info.title;
    std::string body = info.body;
    keepAsciiOnly(app_name);
    keepAsciiOnly(title);
    keepAsciiOnly(body);

    lv_label_set_text(objects.app_name_label, app_name.c_str());

    lv_label_set_text(objects.notif_title_label, title.c_str());

    lv_label_set_text(objects.notif_body_label,
                      has_body ? body.c_str() : title.c_str());

    lv_obj_set_flag(
        objects.notif_title_label, LV_OBJ_FLAG_HIDDEN, !has_body);

    lv_label_set_text_fmt(objects.notif_counter_label, "%u/%u",
                          (unsigned)index + 1, (unsigned)notif->get_size());
}

esp_err_t NotificationShowScreen::on_enter()
{
    show();
    return ESP_OK;
}

esp_err_t NotificationShowScreen::on_exit()
{
    return ESP_OK;
}

esp_err_t NotificationShowScreen::handle_events(uint32_t events)
{
    if (events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // Notification Screen
        return screen_manager.change_screen(SCREEN_ID_NOTIFICATION);
    }

    if (events & NOTIFICATION_UPDATE_COUNT_EVENT)
    {
        index = 0;
        show();
    }

    if (notif == nullptr)
        return ESP_OK;

    size_t n = notif->get_size();
    if (n > 0 && (events & NOTIFICATION_NEXT_EVENT))
    {
        index = (index + 1) % n;
        show();
    }

    if (events & NOTIFICATION_DISMISS_EVENT)
    {
        notif->clear_all();
        return screen_manager.change_screen(SCREEN_ID_NOTIFICATION);
    }

    return ESP_OK;
}

void action_dismiss_all_notif(lv_event_t *e)
{
    if (gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, NOTIFICATION_DISMISS_EVENT, eSetBits);
    }
}

void action_show_next_notif(lv_event_t *e)
{
    if (gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, NOTIFICATION_NEXT_EVENT, eSetBits);
    }
}
