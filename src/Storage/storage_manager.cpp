#include "storage_manager.h"
#include "Common/globals.h"


void StorageManager::store_wifi_credentials()
{
    std::string ssid = wifi_manager.get_ssid();
    std::string password = wifi_manager.get_password();

    preferences.begin("WIFI", false);
    preferences.putString("SSID", ssid.c_str());
    preferences.putString("PASSWORD", password.c_str());
    preferences.end();
}

std::array<std::string, 2> StorageManager::fetch_wifi_credentials()
{
    preferences.begin("WIFI", true);
    std::string ssid = preferences.getString("SSID", "").c_str();
    std::string password = preferences.getString("PASSWORD", "").c_str();
    preferences.end();

    return {ssid, password};
}

void StorageManager::store_gmt_offset(long gmt_offset)
{
    preferences.begin("RTC", false);
    preferences.putLong("GMT_OFFSET", gmt_offset);
    preferences.end();
}

long StorageManager::fetch_gmt_offset()
{
    preferences.begin("RTC", true);
    long gmt_offset = preferences.getLong("GMT_OFFSET", 19800); // default value is india gmt offset
    preferences.end();

    return gmt_offset;
}
