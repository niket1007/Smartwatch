#include "bluetooth_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"

static constexpr const char *TAG = "BLUETOOTH_SCREEN";

esp_err_t BluetoothScreen::on_enter()
{
    std::string status = get_ble_status_text();

    lv_label_set_text(objects.ble_status_label, status.c_str());
    
    if(bluetooth_manager.is_connected())
    {
        lv_obj_remove_flag(objects.connected_to_label, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.ble_device_name, LV_OBJ_FLAG_HIDDEN);
        lv_label_set_text(objects.ble_device_name, bluetooth_manager.get_connected_device_name().c_str());
    }
    else
    {
        lv_obj_add_flag(objects.connected_to_label, LV_OBJ_FLAG_HIDDEN);
        lv_obj_add_flag(objects.ble_device_name, LV_OBJ_FLAG_HIDDEN);
    }

    if(bluetooth_manager.is_init())
    {
        lv_obj_add_state(objects.ble_switch, LV_STATE_CHECKED);
    }
    else 
    {
        lv_obj_remove_state(objects.ble_switch, LV_STATE_CHECKED);
    }

    
    lv_obj_remove_state(objects.ble_switch, LV_STATE_DISABLED);

    return ESP_OK;
}

esp_err_t BluetoothScreen::on_exit()
{
    return ESP_OK;
}

esp_err_t BluetoothScreen::handle_events(uint32_t events)
{
    if(events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // SETTINGS
        return screen_manager.change_screen(SCREEN_ID_SETTINGS);
    }

    if(events & (BLUETOOTH_SETTINGS_UPDATE | BLE_STATUS_EVENT))
    {
        return on_enter();
    }
    return ESP_OK;
}

void action_toggle_ble(lv_event_t * e)
{
    lv_obj_add_state(objects.ble_switch, LV_STATE_DISABLED);

    bool on = lv_obj_has_state(objects.ble_switch, LV_STATE_CHECKED);
    
    if(background_task_handle != nullptr)
    {
        xTaskNotify(background_task_handle, on ? BLE_OVERRIDE_ON_EVENT : BLE_OVERRIDE_OFF_EVENT, eSetBits);
    }
}