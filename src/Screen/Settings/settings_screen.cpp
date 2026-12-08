#include "settings_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"

#include <iterator>

static constexpr const char *TAG = "SETTINGS_SCREEN";

static constexpr int POWER_RESET_ICON_ID = 5;

// Index = icon id passed as user_data on each settings button in EEZ (screens.c).
static constexpr int SETTINGS_TARGETS[] = {
    SCREEN_ID_SETTINGS,   // 0: unused
    SCREEN_ID_BRIGHTNESS, // 1
    SCREEN_ID_BLUETOOTH,  // 2
    SCREEN_ID_WIFI,       // 3
    SCREEN_ID_DEVELOPER,  // 4
};

esp_err_t SettingsScreen::on_enter()
{
    return ESP_OK;
}

esp_err_t SettingsScreen::on_exit()
{
    return ESP_OK;
}

esp_err_t SettingsScreen::handle_events(uint32_t events)
{
    if (events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        return screen_manager.change_screen(SCREEN_ID_MENU);
    }

    return ESP_OK;
}

void action_settings_click_func(lv_event_t *e)
{
    int icon_id = (int)(intptr_t)lv_event_get_user_data(e);

    if (icon_id == POWER_RESET_ICON_ID)
    {
        if (background_task_handle != nullptr)
        {
            xTaskNotify(background_task_handle, POWER_RESET_EVENT, eSetBits);
        }
        return;
    }

    if (icon_id > 0 && icon_id < (int)std::size(SETTINGS_TARGETS))
    {
        screen_manager.change_screen(SETTINGS_TARGETS[icon_id]);
    }
}
