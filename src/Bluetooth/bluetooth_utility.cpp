#include "bluetooth_utility.h"
#include "Common/globals.h"
#include "Common/Custom_Data/Call/call_data.h"
#include "Common/Custom_Data/Weather/weather_data.h"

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
        String type = json_doc["t"] | "";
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
    }
}


void handle_call_notification(JsonDocument* json)
{
    JsonDocument& d = *json;
    call_data.update(
        d["name"] | "", 
        d["number"] | "", 
        d["cmd"] | ""
    );

    if(gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, SCREEN_ON_EVENT | CALL_SCREEN_EVENT, eSetBits);
    }
}

void handle_weather_notification(JsonDocument* json)
{
    JsonDocument& d = *json;

    WeatherInfo w;
    w.temp = (d["temp"] | 273.15f) - 273.15f;
    w.high = (d["hi"]   | 273.15f) - 273.15f;
    w.low = (d["lo"]   | 273.15f) - 273.15f;
    w.humidity = d["hum"]  | 0.0f;
    w.rain = d["rain"] | 0.0f;
    w.wind = d["wind"] | 0.0f;
    w.condition_text = d["txt"] | "Weather";
    w.loc = d["loc"] | "Location";
    
    weather_data.update(w);

    if(gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, WEATHER_UI_UPDATE_EVENT, eSetBits);
    }
}

JsonDocument make_call_action(const char* action)
{
    JsonDocument json_doc;
    json_doc["t"] = "call";
    json_doc["n"] = action;

    return json_doc;
}

JsonDocument make_weather_payload()
{
    JsonDocument json_doc;
    json_doc["t"] = "weather";
    json_doc["v"] = 1;

    return json_doc;
}