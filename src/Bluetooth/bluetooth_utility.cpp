#include "bluetooth_utility.h"
#include "Common/globals.h"
#include "Common/Custom_Data/Call/call_data.h"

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


JsonDocument make_call_action(const char* action)
{
    JsonDocument json_doc;
    json_doc["t"] = "call";
    json_doc["n"] = action;

    return json_doc;
}