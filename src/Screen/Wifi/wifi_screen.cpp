#include "wifi_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"

static constexpr const char *TAG = "WIFI_SCREEN";


esp_err_t WifiScreen::on_enter()
{
    
    // update_saved_ssid_label();

    // // If WIFI_CRED_STORED_EVENT is missed
    // lv_obj_clear_state(objects.wifi_save_cred_button, LV_STATE_DISABLED);

    return ESP_OK;
}

void WifiScreen::update_saved_ssid_label()
{
    // std::string ssid = wifi_manager.get_ssid();
    
    // if(ssid.empty())
    // {
    //     ssid = "-----------";
    // }
    
    // ssid = "SAVED\n" + ssid;

    // lv_label_set_text(objects.saved_ssid_label, ssid.c_str());
}


esp_err_t WifiScreen::on_exit()
{
    return ESP_OK;
}


esp_err_t WifiScreen::handle_events(uint32_t events)
{
    if(events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // SETTINGS
        return screen_manager.change_screen(SCREEN_ID_SETTINGS);
    }

    return ESP_OK;
}

