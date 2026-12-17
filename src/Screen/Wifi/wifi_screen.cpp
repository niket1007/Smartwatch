#include "wifi_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"

static constexpr const char *TAG = "WIFI_SCREEN";

// -1 not run -> grey, 0 ok -> green, 1 error -> red
static lv_color_t status_color(int s) { return lv_color_hex(s < 0 ? 0x808080 : s ? 0xff0000 : 0x00ff00); }

esp_err_t WifiScreen::on_enter()
{

    update_saved_ssid_label();

    // // If WIFI_CRED_STORED_EVENT is missed
    // lv_obj_clear_state(objects.wifi_save_cred_button, LV_STATE_DISABLED);

    return ESP_OK;
}

void WifiScreen::update_saved_ssid_label()
{
    std::string ssid = wifi_manager.get_ssid();
    lv_label_set_text(objects.wifi_ssid_label, ssid.empty() ? "-----------" : ssid.c_str());

    lv_led_set_color(objects.wifi_connect_status_led, status_color(wifi_manager.errored));

    std::string password = wifi_manager.get_password();
    lv_label_set_text(objects.wifi_pass_label,
        password.empty()              ? "Empty"
        : wifi_manager.errored < 0    ? "Unknown"
        : wifi_manager.errored        ? "In-valid"
                                      : "Valid");

    lv_led_set_color(objects.rtc_sync_status_led, status_color(rtc_manager.errored));
}

esp_err_t WifiScreen::on_exit()
{
    return ESP_OK;
}

esp_err_t WifiScreen::handle_events(uint32_t events)
{
    if (events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // SETTINGS
        return screen_manager.change_screen(SCREEN_ID_SETTINGS);
    }

    return ESP_OK;
}
