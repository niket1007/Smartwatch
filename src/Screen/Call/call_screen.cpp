#include "call_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/images.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"
#include "Common/Custom_Data/Call/call_data.h"

static constexpr const char *TAG = "CALL_SCREEN";

esp_err_t CallScreen::on_enter()
{
    return update_screen();
}

esp_err_t CallScreen::update_icons(std::string status)
{
    if (status == "INCOMING")
    {
        lv_image_set_src(objects.phone_status_icon, &img_phone_incoming);

        lv_obj_remove_flag(objects.accept_call_button, LV_OBJ_FLAG_HIDDEN);
        lv_obj_add_flag(objects.accept_call_button, LV_OBJ_FLAG_CLICKABLE);

        lv_obj_remove_flag(objects.reject_call_button_one, LV_OBJ_FLAG_HIDDEN);
        lv_obj_add_flag(objects.reject_call_button_one, LV_OBJ_FLAG_CLICKABLE);
        
        lv_obj_add_flag(objects.reject_call_button_two, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.reject_call_button_two, LV_OBJ_FLAG_CLICKABLE);
    }
    else if (status == "OUTGOING" or status == "ACCEPT")
    {
        lv_image_set_src(
            objects.phone_status_icon,
            status == "OUTGOING" ? &img_phone_outgoing : &img_phone_in_progress);
        
        lv_obj_add_flag(objects.accept_call_button, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.accept_call_button, LV_OBJ_FLAG_CLICKABLE);

        lv_obj_add_flag(objects.reject_call_button_one, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.reject_call_button_one, LV_OBJ_FLAG_CLICKABLE);

        lv_obj_remove_flag(objects.reject_call_button_two, LV_OBJ_FLAG_HIDDEN);
        lv_obj_add_flag(objects.reject_call_button_two, LV_OBJ_FLAG_CLICKABLE);
    }
    else if (status == "END")
    {
        lv_image_set_src(objects.phone_status_icon, &img_phone_reject);
        
        lv_obj_add_flag(objects.accept_call_button, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.accept_call_button, LV_OBJ_FLAG_CLICKABLE);

        lv_obj_add_flag(objects.reject_call_button_one, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.reject_call_button_one, LV_OBJ_FLAG_CLICKABLE);

        lv_obj_add_flag(objects.reject_call_button_two, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.reject_call_button_two, LV_OBJ_FLAG_CLICKABLE);
    }
    else
    {
        lv_image_set_src(objects.phone_status_icon, &img_phone_default);

        lv_obj_add_flag(objects.accept_call_button, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.accept_call_button, LV_OBJ_FLAG_CLICKABLE);

        lv_obj_add_flag(objects.reject_call_button_one, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.reject_call_button_one, LV_OBJ_FLAG_CLICKABLE);

        lv_obj_add_flag(objects.reject_call_button_two, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.reject_call_button_two, LV_OBJ_FLAG_CLICKABLE);
    }
    return ESP_OK;
}

esp_err_t CallScreen::update_screen()
{
    CallInfo call = call_data.get();

    keepAsciiOnly(call.name);
    lv_label_set_text(objects.caller_name, call.name.c_str());
    lv_label_set_text(objects.phone_number, call.number.c_str());

    esp_err_t ret = update_icons(call.status);
    if(ret != ESP_OK)
        log_error("Failed to update call screen icons");

    return ESP_OK;
}

esp_err_t CallScreen::on_exit()
{
    return ESP_OK;
}

esp_err_t CallScreen::handle_events(uint32_t events)
{
    if (events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // Home Screen
        return screen_manager.change_screen(SCREEN_ID_HOME);
    }

    if (events & CALL_SCREEN_EVENT)
    {
        return update_screen();
    }

    return ESP_OK;
}

void action_call_click_func(lv_event_t *e)
{
    
    int event = (int)(intptr_t)lv_event_get_user_data(e);
    uint32_t notify_event = 0;

    if(event == 1)
    {
        notify_event = ACCEPT_CALL_EVENT;
    }
    else if(event == 2)
    {
        notify_event = REJECT_CALL_EVENT;
    }
    else 
    {
        return;
    }

    if(background_task_handle != nullptr)
    {
        xTaskNotify(background_task_handle, notify_event, eSetBits);
    }
}