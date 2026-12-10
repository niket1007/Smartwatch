#include "music_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"
#include "Common/Custom_Data/Music/music_data.h"

static constexpr const char *TAG = "MUSIC_SCREEN";

esp_err_t MusicScreen::on_enter()
{
    MusicInfo music_info = music_data.get();

    if (music_info.status == "PLAYING")
    {
        lv_obj_remove_flag(objects.music_pause_button, LV_OBJ_FLAG_HIDDEN);
        lv_obj_add_flag(objects.music_pause_button, LV_OBJ_FLAG_CLICKABLE);

        lv_obj_add_flag(objects.music_play_button, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.music_play_button, LV_OBJ_FLAG_CLICKABLE);
    }
    else if (music_info.status == "PAUSED")
    {
        lv_obj_remove_flag(objects.music_play_button, LV_OBJ_FLAG_HIDDEN);
        lv_obj_add_flag(objects.music_play_button, LV_OBJ_FLAG_CLICKABLE);

        lv_obj_add_flag(objects.music_pause_button, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.music_pause_button, LV_OBJ_FLAG_CLICKABLE);
    }
    else
    {
        lv_obj_add_flag(objects.music_play_button, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.music_play_button, LV_OBJ_FLAG_CLICKABLE);

        lv_obj_add_flag(objects.music_pause_button, LV_OBJ_FLAG_HIDDEN);
        lv_obj_remove_flag(objects.music_pause_button, LV_OBJ_FLAG_CLICKABLE);
    }

    lv_label_set_text(objects.music_name_label, music_info.name.c_str());
    lv_label_set_text(objects.artist_name_label, music_info.artists.c_str());

    for (lv_obj_t *o : {objects.volume_down_button, objects.volume_up_button, objects.music_next_button,
                        objects.music_prev_button, objects.music_play_button, objects.music_pause_button})
        lv_obj_remove_state(o, LV_STATE_DISABLED);

    return ESP_OK;
}

esp_err_t MusicScreen::on_exit()
{
    return ESP_OK;
}

esp_err_t MusicScreen::handle_events(uint32_t events)
{
    if (events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // Menu Screen
        return screen_manager.change_screen(SCREEN_ID_MENU);
    }

    if (events & MUSIC_SCREEN_UDPATE_EVENT)
    {
        return on_enter();
    }

    return ESP_OK;
}

void action_music_button_clicked(lv_event_t *e)
{
    int icon_id = (int)(intptr_t)lv_event_get_user_data(e);

    uint32_t event = 0;

    switch (icon_id)
    {
    
    case 1:
        event = MUSIC_VOL_DOWN_EVENT;
        lv_obj_add_state(objects.volume_down_button, LV_STATE_DISABLED);
        break;
    
    case 2:
        event = MUSIC_VOL_UP_EVENT;
        lv_obj_add_state(objects.volume_up_button, LV_STATE_DISABLED);
        break;

    case 3:
        event = MUSIC_PREV_EVENT;
        lv_obj_add_state(objects.music_prev_button, LV_STATE_DISABLED);
        break;

    case 4:
        event = MUSIC_NEXT_EVENT;
        lv_obj_add_state(objects.music_next_button, LV_STATE_DISABLED);
        break;

    case 5:
        event = MUSIC_PAUSE_EVENT;
        lv_obj_add_state(objects.music_pause_button, LV_STATE_DISABLED);
        break;

    case 6:
        event = MUSIC_PLAY_EVENT;
        lv_obj_add_state(objects.music_play_button, LV_STATE_DISABLED);
        break;

    default:
        return;
    }

    if (background_task_handle != nullptr)
    {
        xTaskNotify(background_task_handle, event, eSetBits);
    }

    return;
}
