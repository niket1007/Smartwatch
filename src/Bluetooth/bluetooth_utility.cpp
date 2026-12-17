#include "bluetooth_utility.h"
#include "Common/globals.h"
#include "Common/Custom_Data/Call/call_data.h"
#include "Common/Custom_Data/Weather/weather_data.h"
#include "Common/Custom_Data/Navigation/nav_data.h"
#include "Common/Custom_Data/Music/music_data.h"
#include "Common/Custom_Data/Notification/notif_data.h"

static const char *TAG = "BLUETOOTH_UTILITY";

void handle_notifications(String payload)
{
    JsonDocument json_doc;
    DeserializationError error = deserializeJson(json_doc, payload);
    if (error)
    {
        log_debug("deserializeJson() failed: %s", error.c_str());
        return;
    }

    if (!json_doc.isNull())
    {
        String type = json_doc["type"] | "";
        if (type == "call")
        {
            handle_call_notification(&json_doc);
            return;
        }

        if (type == "weather")
        {
            handle_weather_notification(&json_doc);
            return;
        }

        if (type == "nav")
        {
            handle_navigation_notification(&json_doc);
            return;
        }

        if (type == "wifi")
        {
            handle_wifi_notification(&json_doc);
            return;
        }

        if (type == "music")
        {
            handle_music_notification(&json_doc);
            return;
        }

        if(type == "notify")
        {
            handle_apps_notification(&json_doc);
            return;
        }
    }
}

void handle_apps_notification(JsonDocument *json)
{
    JsonDocument &d = *json;

    if (d["group_name"] == "Office")
    {
        notif_office.update(
            d["id"] | 0,
            d["src"] | "",
            d["title"] | "",
            d["body"] | ""
        );
    }
    else if (d["group_name"] == "Messages")
    {
        notif_messages.update(
            d["id"] | 0,
            d["src"] | "",
            d["title"] | "",
            d["body"] | ""
        );
    }
    else if (d["group_name"] == "Calls")
    {
        notif_calls.update(
            d["id"] | 0,
            d["src"] | "",
            d["title"] | ""
        );
    }
    else if (d["group_name"] == "Others")
    {
        notif_others.update(
            d["id"] | 0,
            d["src"] | "",
            d["title"] | ""
        );
    }
    
    if (gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, NOTIFICATION_UPDATE_COUNT_EVENT, eSetBits);
    }
}

void handle_call_notification(JsonDocument *json)
{
    JsonDocument &d = *json;
    call_data.update(
        d["name"] | "",
        d["number"] | "",
        d["status"] | "");

    if (gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, SCREEN_ON_EVENT | CALL_SCREEN_EVENT, eSetBits);
    }
}

void handle_weather_notification(JsonDocument *json)
{
    JsonDocument &d = *json;

    WeatherInfo w;
    w.temp = d["temp"] | 0.0f;
    w.high = d["hi"] | 0.0f;
    w.low = d["lo"] | 0.0f;
    w.humidity = d["hum"] | 0.0f;
    w.rain = d["rain"] | 0.0f;
    w.wind = d["wind"] | 0.0f;
    w.condition_text = d["txt"] | "Weather";
    w.loc = d["loc"] | "Location";

    weather_data.update(w);

    if (gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, WEATHER_UI_UPDATE_EVENT, eSetBits);
    }
}

void handle_navigation_notification(JsonDocument *json)
{
    NavInfo nav_info;
    JsonDocument &d = *json;

    if (d["instr"].is<const char *>())
    {
        nav_info.direction = d["action"] | nav_info.direction;
        nav_info.distance = d["distance"].as<int>();
        nav_info.instructions = d["instr"] | nav_info.instructions;
        nav_info.eta = d["eta"] | nav_info.eta;
    }

    nav_data.update(nav_info);

    if (gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, NAV_SCREEN_UDPATE_EVENT, eSetBits);
    }
}

void handle_wifi_notification(JsonDocument *json)
{
    //{"type":"wifi","ssid":"Home","pass":"secret123","gmt_offset_sec":19800}

    JsonDocument &d = *json;
    
    wifi_manager.update_local_credentials(d["ssid"], d["pass"]);
    storage_manager.store_gmt_offset(d["gmt_offset_sec"] | 19800L);
    storage_manager.store_wifi_credentials();

    esp_restart();
}

void handle_music_notification(JsonDocument *json)
{
    JsonDocument &d = *json;
    std::string name = d["track"] | "";
    if (name.empty())
        name = "Music";

    music_data.update(
        d["state"] | "",
        name,
        d["artist"] | "");

    if (gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, MUSIC_SCREEN_UDPATE_EVENT, eSetBits);
    }
}

JsonDocument make_call_action(const char *action)
{
    JsonDocument json_doc;
    json_doc["type"] = "call";
    json_doc["act"] = action;

    return json_doc;
}

JsonDocument make_weather_payload()
{
    JsonDocument json_doc;
    json_doc["type"] = "weather";

    return json_doc;
}

JsonDocument make_battery_data(int batt, bool charge_flag)
{
    JsonDocument json_doc;
    json_doc["type"] = "status";
    json_doc["bat"] = batt;
    json_doc["chg"] = charge_flag ? 1 : 0;

    return json_doc;
}

JsonDocument make_music_data(const char *action)
{
    JsonDocument json_doc;
    json_doc["type"] = "music";
    json_doc["act"] = action;

    return json_doc;
}
