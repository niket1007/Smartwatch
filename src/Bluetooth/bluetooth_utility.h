#pragma once

#include <ArduinoJson.h>
#include <Arduino.h>

void handle_notifications(String payload);
void handle_call_notification(JsonDocument* json);
void handle_weather_notification(JsonDocument* json);
void handle_music_notification(JsonDocument* json);
void handle_navigation_notification(JsonDocument* json);
void handle_wifi_notification(JsonDocument *json);
void handle_apps_notification(JsonDocument *json);

JsonDocument make_call_action(const char* action);
JsonDocument make_weather_payload();
JsonDocument make_battery_data(int batt, bool charge_flag);
JsonDocument make_music_data(const char* action);