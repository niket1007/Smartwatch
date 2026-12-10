#ifndef EEZ_LVGL_UI_SCREENS_H
#define EEZ_LVGL_UI_SCREENS_H

#include <lvgl.h>

#ifdef __cplusplus
extern "C" {
#endif

// Screens

enum ScreensEnum {
    _SCREEN_ID_FIRST = 1,
    SCREEN_ID_HOME = 1,
    SCREEN_ID_MENU = 2,
    SCREEN_ID_CALL = 3,
    SCREEN_ID_BLE_STATUS = 4,
    SCREEN_ID_NOTIFICATION = 5,
    SCREEN_ID_MUSIC = 6,
    SCREEN_ID_WEATHER = 7,
    SCREEN_ID_NAVIGATION = 8,
    SCREEN_ID_ALARM = 9,
    SCREEN_ID_CALENDAR = 10,
    SCREEN_ID_SETTINGS = 11,
    SCREEN_ID_INFO = 12,
    SCREEN_ID_BRIGHTNESS = 13,
    SCREEN_ID_BLUETOOTH = 14,
    SCREEN_ID_WIFI = 15,
    SCREEN_ID_DEVELOPER = 16,
    SCREEN_ID_STOPWATCH = 17,
    SCREEN_ID_NOTIFICATION_SHOW = 18,
    _SCREEN_ID_LAST = 18
};

typedef struct _objects_t {
    lv_obj_t *home;
    lv_obj_t *menu;
    lv_obj_t *call;
    lv_obj_t *ble_status;
    lv_obj_t *notification;
    lv_obj_t *music;
    lv_obj_t *weather;
    lv_obj_t *navigation;
    lv_obj_t *alarm;
    lv_obj_t *calendar;
    lv_obj_t *settings;
    lv_obj_t *info;
    lv_obj_t *brightness;
    lv_obj_t *bluetooth;
    lv_obj_t *wifi;
    lv_obj_t *developer;
    lv_obj_t *stopwatch;
    lv_obj_t *notification_show;
    lv_obj_t *parent_container;
    lv_obj_t *status_container;
    lv_obj_t *notif_count_label;
    lv_obj_t *time_label;
    lv_obj_t *date_label;
    lv_obj_t *day_label;
    lv_obj_t *battery_container;
    lv_obj_t *battery_icon;
    lv_obj_t *battery_percentage_bar;
    lv_obj_t *battery_percentage_label;
    lv_obj_t *menu_new_pc;
    lv_obj_t *obj0;
    lv_obj_t *obj1;
    lv_obj_t *obj2;
    lv_obj_t *obj3;
    lv_obj_t *obj4;
    lv_obj_t *obj5;
    lv_obj_t *obj6;
    lv_obj_t *obj7;
    lv_obj_t *obj8;
    lv_obj_t *obj9;
    lv_obj_t *obj10;
    lv_obj_t *obj11;
    lv_obj_t *obj12;
    lv_obj_t *obj13;
    lv_obj_t *obj14;
    lv_obj_t *obj15;
    lv_obj_t *obj16;
    lv_obj_t *obj17;
    lv_obj_t *call_container;
    lv_obj_t *caller_name;
    lv_obj_t *phone_number;
    lv_obj_t *phone_status_icon;
    lv_obj_t *accept_call_icon;
    lv_obj_t *reject_call_icon_one;
    lv_obj_t *reject_call_icon_two;
    lv_obj_t *blestatus_pc;
    lv_obj_t *ble_con_status_label;
    lv_obj_t *notification_pc;
    lv_obj_t *obj18;
    lv_obj_t *obj19;
    lv_obj_t *calls_notif_count;
    lv_obj_t *obj20;
    lv_obj_t *obj21;
    lv_obj_t *messages_notif_count;
    lv_obj_t *obj22;
    lv_obj_t *obj23;
    lv_obj_t *office_notif_count;
    lv_obj_t *obj24;
    lv_obj_t *obj25;
    lv_obj_t *others_notif_count;
    lv_obj_t *obj26;
    lv_obj_t *music_pc;
    lv_obj_t *music_name_label;
    lv_obj_t *artist_name_label;
    lv_obj_t *volume_down_button;
    lv_obj_t *volume_up_button;
    lv_obj_t *music_prev_button;
    lv_obj_t *music_next_button;
    lv_obj_t *music_pause_button;
    lv_obj_t *music_play_button;
    lv_obj_t *weather_pc;
    lv_obj_t *temp_label;
    lv_obj_t *weather_type_label;
    lv_obj_t *wloc_label;
    lv_obj_t *high_temp_container;
    lv_obj_t *obj27;
    lv_obj_t *high_temp_label;
    lv_obj_t *low_temp_container;
    lv_obj_t *low_const_label;
    lv_obj_t *low_temp_label;
    lv_obj_t *humidity_container;
    lv_obj_t *humidity_const_label;
    lv_obj_t *humidity_label;
    lv_obj_t *wind_container;
    lv_obj_t *wind_const_label;
    lv_obj_t *wind_label;
    lv_obj_t *rain_chances_container;
    lv_obj_t *rain_chance_const_label;
    lv_obj_t *rain_chance_label;
    lv_obj_t *wrefresh_button;
    lv_obj_t *obj28;
    lv_obj_t *navigation_pc;
    lv_obj_t *direction_icon;
    lv_obj_t *direction_label;
    lv_obj_t *direction_instr_label;
    lv_obj_t *distance_label;
    lv_obj_t *obj29;
    lv_obj_t *obj30;
    lv_obj_t *eta_label;
    lv_obj_t *alarm_pc;
    lv_obj_t *calendar_pc;
    lv_obj_t *calendar_calendar;
    lv_obj_t *settings_pc;
    lv_obj_t *obj31;
    lv_obj_t *obj32;
    lv_obj_t *obj33;
    lv_obj_t *obj34;
    lv_obj_t *power_reset_button_1;
    lv_obj_t *obj35;
    lv_obj_t *info_pc;
    lv_obj_t *obj36;
    lv_obj_t *obj37;
    lv_obj_t *obj38;
    lv_obj_t *obj39;
    lv_obj_t *obj40;
    lv_obj_t *obj41;
    lv_obj_t *brightness_pc;
    lv_obj_t *brightness_slider;
    lv_obj_t *brightness_percent_label;
    lv_obj_t *bluetooth_pc;
    lv_obj_t *obj42;
    lv_obj_t *ble_status_label;
    lv_obj_t *connected_to_label;
    lv_obj_t *ble_device_name;
    lv_obj_t *ble_switch;
    lv_obj_t *wifi_pc;
    lv_obj_t *saved_ssid_label;
    lv_obj_t *wifi_ssid_text_area;
    lv_obj_t *wifi_password_text_area;
    lv_obj_t *wifi_keyboard;
    lv_obj_t *wifi_save_cred_button;
    lv_obj_t *developer_pc;
    lv_obj_t *obj43;
    lv_obj_t *obj44;
    lv_obj_t *wifi_dev_status_label;
    lv_obj_t *obj45;
    lv_obj_t *rtc_dev_status_label;
    lv_obj_t *obj46;
    lv_obj_t *ble_init_dev_status_label;
    lv_obj_t *obj47;
    lv_obj_t *battery_dev_status_label;
    lv_obj_t *obj48;
    lv_obj_t *ls_dev_status_label;
    lv_obj_t *obj49;
    lv_obj_t *ble_deinit_dev_status_label;
    lv_obj_t *stopwatch_pc;
    lv_obj_t *hh_label;
    lv_obj_t *timer_label_2;
    lv_obj_t *mm_label;
    lv_obj_t *timer_label_4;
    lv_obj_t *ss_label;
    lv_obj_t *play_pause_button;
    lv_obj_t *play_pause_label;
    lv_obj_t *reset_button;
    lv_obj_t *obj50;
    lv_obj_t *notification_show_pc;
    lv_obj_t *obj51;
    lv_obj_t *notif_counter_label;
    lv_obj_t *app_name_label;
    lv_obj_t *notif_title_label;
    lv_obj_t *obj52;
    lv_obj_t *obj53;
    lv_obj_t *obj54;
} objects_t;

extern objects_t objects;

void create_screen_home();
void tick_screen_home();

void create_screen_menu();
void tick_screen_menu();

void create_screen_call();
void tick_screen_call();

void create_screen_ble_status();
void tick_screen_ble_status();

void create_screen_notification();
void tick_screen_notification();

void create_screen_music();
void tick_screen_music();

void create_screen_weather();
void tick_screen_weather();

void create_screen_navigation();
void tick_screen_navigation();

void create_screen_alarm();
void tick_screen_alarm();

void create_screen_calendar();
void tick_screen_calendar();

void create_screen_settings();
void tick_screen_settings();

void create_screen_info();
void tick_screen_info();

void create_screen_brightness();
void tick_screen_brightness();

void create_screen_bluetooth();
void tick_screen_bluetooth();

void create_screen_wifi();
void tick_screen_wifi();

void create_screen_developer();
void tick_screen_developer();

void create_screen_stopwatch();
void tick_screen_stopwatch();

void create_screen_notification_show();
void tick_screen_notification_show();

void tick_screen_by_id(enum ScreensEnum screenId);
void tick_screen(int screen_index);

void create_screens();

#ifdef __cplusplus
}
#endif

#endif /*EEZ_LVGL_UI_SCREENS_H*/