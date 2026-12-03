#include "Screen/Menu/menu_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"

#include <iterator>

static constexpr const char *TAG = "MENU_SCREEN";

// Index = icon id passed as user_data on each menu button in EEZ (screens.c).
static constexpr int MENU_TARGETS[] = {
    SCREEN_ID_MENU,         // 0: unused
    SCREEN_ID_NOTIFICATION, // 1
    SCREEN_ID_WEATHER,      // 2
    SCREEN_ID_CALENDAR,     // 3
    SCREEN_ID_NAVIGATION,   // 4
    SCREEN_ID_ALARM,        // 5
    SCREEN_ID_STOPWATCH,    // 6
    SCREEN_ID_MUSIC,        // 7
    SCREEN_ID_SETTINGS,     // 8
    SCREEN_ID_INFO,         // 9
};

esp_err_t MenuScreen::on_enter()
{
    return ESP_OK;
}


esp_err_t MenuScreen::on_exit()
{
    return ESP_OK;
}

esp_err_t MenuScreen::handle_events(uint32_t events)
{
    // Swipes are handled by ScreenManager; clicks by action_menu_click_func.
    return ESP_OK;
}

void action_menu_click_func(lv_event_t *e)
{
    int icon_id = (int)(intptr_t)lv_event_get_user_data(e);

    if (icon_id > 0 && icon_id < (int)std::size(MENU_TARGETS))
    {
        screen_manager.change_screen(MENU_TARGETS[icon_id]);
    }
}
