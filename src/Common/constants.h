#pragma once

#include <cstdint>

/*
*   GUI Events
*   Events received by GUI Task.
*/

// BATTERY 
constexpr uint32_t BAT_PERCENT_CHG_EVENT = 1U << 0;
constexpr uint32_t BAT_CHARGE_CHG_EVENT = 1U << 1;

// TIME EVENT
constexpr uint32_t UPDATE_TIME_EVENT = 1U << 2;

// SWIPE Gesture event attached to each screen and its parent container
constexpr uint32_t SWIPE_LEFT_EVENT = 1U << 3;
constexpr uint32_t SWIPE_RIGHT_EVENT = 1U << 4;
constexpr uint32_t SINGLE_TAP_EVENT = 1U << 5;

// BLE
constexpr uint32_t BLE_STATUS_EVENT = 1U << 6;
constexpr uint32_t CALL_SCREEN_EVENT = 1U << 7;

// WEATHER SCREEN
constexpr uint32_t WEATHER_UI_UPDATE_EVENT = 1U << 8;

// HOME SCREEN
constexpr uint32_t BACK_TO_HOME_EVENT = 1U << 9;

// NAVIGATION SCREEN
constexpr uint32_t NAV_SCREEN_UDPATE_EVENT = 1U << 10;

// DISPLAY
constexpr uint32_t SCREEN_ON_EVENT = 1U << 11;
constexpr uint32_t SCREEN_OFF_EVENT = 1U << 12;
constexpr uint32_t BOOT_BUTTON_CLICK_EVENT = 1U << 13;

// WIFI
constexpr uint32_t WIFI_CRED_STORED_EVENT = 1U << 14;

// Update Timer
constexpr uint32_t UPDATE_COUNTDOWN = 1U << 15;

// User Override Ble Update
constexpr uint32_t BLUETOOTH_SETTINGS_UPDATE = 1U << 16;

// MUSIC
constexpr uint32_t MUSIC_SCREEN_UDPATE_EVENT = 1U << 17;

// NOTIFICATION
constexpr uint32_t NOTIFICATION_UPDATE_COUNT_EVENT = 1U << 18;

// NOTIFICATION SHOW / NOTIFICATION CO SHOW
constexpr uint32_t NOTIFICATION_NEXT_EVENT = 1U << 19;
constexpr uint32_t NOTIFICATION_DISMISS_EVENT = 1U << 20;

/*
*   Other Events
*   Events received by other tasks [RTC Time Sync Task, Background Task]
*/

// BG WAKE
constexpr uint32_t BG_WAKE_UP = 1U << 0;

// WIFI
constexpr uint32_t WIFI_CONNECTED_EVENT = 1U << 1;
constexpr uint32_t WIFI_FAILED_EVENT = 1U << 2;

// BLUETOOTH
constexpr uint32_t BLUETOOTH_INIT_EVENT = 1U << 3;
constexpr uint32_t BLUETOOTH_DEINIT_EVENT = 1U << 4;
constexpr uint32_t ACCEPT_CALL_EVENT = 1U << 5;
constexpr uint32_t REJECT_CALL_EVENT = 1U << 6;
constexpr uint32_t SEND_BATTERY_DATA_EVENT = 1U << 7;
constexpr uint32_t INIT_WEATHER_FETCH_EVENT = 1U << 8;

// WIFI
constexpr uint32_t WIFI_SAVE_CRED_EVENT = 1U << 9;

// POWER
constexpr uint32_t POWER_RESET_EVENT = 1U << 10;

// User Override Ble
constexpr uint32_t BLE_OVERRIDE_ON_EVENT = 1U << 11;
constexpr uint32_t BLE_OVERRIDE_OFF_EVENT = 1U << 12;

// MUSIC BLE
constexpr uint32_t MUSIC_VOL_UP_EVENT = 1U << 13;
constexpr uint32_t MUSIC_VOL_DOWN_EVENT = 1U << 14;
constexpr uint32_t MUSIC_NEXT_EVENT = 1U << 15;
constexpr uint32_t MUSIC_PREV_EVENT = 1U << 16;
constexpr uint32_t MUSIC_PLAY_EVENT = 1U << 17;
constexpr uint32_t MUSIC_PAUSE_EVENT = 1U << 18;

constexpr uint32_t TOUCH_DISABLED_EVENT = 1U << 19;
constexpr uint32_t TOUCH_ENABLED_EVENT = 1U << 20;


// ---------------------- Timeout -----------------
constexpr uint32_t UPDATE_TIME_TIMER = 3000; //3 sec

// ----------------------- Battery Threshold -----------
constexpr int LOW_BATTERY_PERCENT = 20;

// ----------------------- Power Management -----------
constexpr bool LIGHT_SLEEP_ENABLE = true;

// ----------------------- BLE BATTERY VARIABLE -----------
constexpr int BLE_BATTERY_SEND_GAP = 5;