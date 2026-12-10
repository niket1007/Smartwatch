#ifndef EEZ_LVGL_UI_EVENTS_H
#define EEZ_LVGL_UI_EVENTS_H

#include <lvgl.h>

#ifdef __cplusplus
extern "C" {
#endif

extern void action_gesture_func(lv_event_t * e);
extern void action_menu_click_func(lv_event_t * e);
extern void action_weather_refresh_clicked(lv_event_t * e);
extern void action_call_click_func(lv_event_t * e);
extern void action_notif_click_func(lv_event_t * e);
extern void action_ssid_text_area_click(lv_event_t * e);
extern void action_wifi_password_text_area_click(lv_event_t * e);
extern void action_settings_click_func(lv_event_t * e);
extern void action_save_wifi_creds(lv_event_t * e);
extern void action_brightness_change_event(lv_event_t * e);
extern void action_stopwatch_play_paused_clicked(lv_event_t * e);
extern void action_stopwatch_reset_clicked(lv_event_t * e);
extern void action_notif_gesture_func(lv_event_t * e);
extern void action_dismiss_all_notif(lv_event_t * e);
extern void action_clicked_notif_type(lv_event_t * e);
extern void action_toggle_ble(lv_event_t * e);
extern void action_music_button_clicked(lv_event_t * e);
extern void action_dismiss_all_all_notif(lv_event_t * e);

#ifdef __cplusplus
}
#endif

#endif /*EEZ_LVGL_UI_EVENTS_H*/