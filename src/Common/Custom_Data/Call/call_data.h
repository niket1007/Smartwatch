#pragma once

#include <string>
#include "freertos/FreeRTOS.h"
#include "freertos/semphr.h"

struct CallInfo
{
    std::string name = "Phone";
    std::string number = "+911234567890";
    std::string status = "incoming"; // accept/incoming/outgoing/reject/start/end
};

class CallData
{
private:
    CallInfo info_;
    SemaphoreHandle_t call_mutex_ = xSemaphoreCreateMutex();

public:
    CallInfo get() const
    {
        xSemaphoreTake(call_mutex_, portMAX_DELAY);
        CallInfo copy = info_;
        xSemaphoreGive(call_mutex_);
        return copy;
    }

    void update(
        std::string contact_name,
        std::string contact_number,
        std::string cmd)
    {
        xSemaphoreTake(call_mutex_, portMAX_DELAY);
        info_ = {contact_name, contact_number, cmd};
        xSemaphoreGive(call_mutex_);
    }
};

extern CallData call_data;
