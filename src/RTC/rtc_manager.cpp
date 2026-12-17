#include "rtc_manager.h"
#include "Common/globals.h"

static const char* TAG = "RTC_MANAGER";

esp_err_t RTCManager::init() 
{
  if (!rtc.begin(Wire, IIC_SDA, IIC_SCL)) 
  {
    errored = 1;
    return ESP_FAIL;
  } 

  errored = 0;
  return ESP_OK;
}

esp_err_t RTCManager::sync() 
{
    configTime(storage_manager.fetch_gmt_offset(), 0, NTP_SERVER, BACKUP_NTP_SERVER); // Daylight is included in gmt offset sec

    struct tm timeinfo;

    if (!getLocalTime(&timeinfo, 15000))
    {
        errored = 1;
        log_error("Failed to obtain time from NTP server");
        return ESP_FAIL;
    } 
    else 
    {
        log_error("NTP Time Fetched Successfully!");
        rtc.setDateTime(timeinfo.tm_year + 1900, 
                        timeinfo.tm_mon + 1, 
                        timeinfo.tm_mday, 
                        timeinfo.tm_hour, 
                        timeinfo.tm_min, 
                        timeinfo.tm_sec);
        // xSemaphoreGive(i2c_mutex);
        log_error("RTC updated with latest time");

    }

    errored = 0;
    return ESP_OK;
}

RTC_DateTime RTCManager::get_current_datetime() {
    return rtc.getDateTime();
}