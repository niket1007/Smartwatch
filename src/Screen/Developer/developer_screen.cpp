#include "developer_screen.h"
#include "Screen/Generated/ui.h"
#include "Common/globals.h"

static constexpr const char *TAG = "DEVELOPER_SCREEN";

static const char *status_text(int s) { return s < 0 ? "Not run" : s ? "Error" : "Success"; }


esp_err_t DeveloperScreen::on_enter()
{
    lv_label_set_text(
        objects.wifi_dev_status_label, 
        status_text(wifi_manager.errored)
    );

    lv_label_set_text(
        objects.rtc_dev_status_label, 
        status_text(rtc_manager.errored)
    );

    lv_label_set_text(
        objects.ble_init_dev_status_label, 
        status_text(bluetooth_manager.init_errored)
    );

    lv_label_set_text(
        objects.ble_deinit_dev_status_label, 
        status_text(bluetooth_manager.deinit_errored)
    );

    lv_label_set_text(
        objects.battery_dev_status_label, 
        status_text(battery_manager.errored)
    );

    lv_label_set_text(
        objects.ls_dev_status_label, 
        LIGHT_SLEEP_ENABLE ? "True" : "False"
    );

    return ESP_OK;
}


esp_err_t DeveloperScreen::on_exit()
{
    return ESP_OK;
}


esp_err_t DeveloperScreen::handle_events(uint32_t events)
{
    if(events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // SETTINGS
        return screen_manager.change_screen(SCREEN_ID_SETTINGS);
    }
    return ESP_OK;
}