#include "globals.h"

HWCDC usb_serial;
SemaphoreHandle_t i2c_mutex;

esp_pm_lock_handle_t sleep_lock = nullptr;

TaskHandle_t gui_task_handle = nullptr;
TaskHandle_t background_task_handle = nullptr;


BatteryManager battery_manager;
WifiManager wifi_manager;
RTCManager rtc_manager;
BluetoothManager bluetooth_manager;
ScreenManager screen_manager;
DisplayManager display_manager;
PowerSaverManager power_saver_manager;
StorageManager storage_manager;


std::string get_ble_status_text()
{
    BLE_STATUS ble_status = bluetooth_manager.get_ble_status();

    switch(ble_status)
    {
        case BLE_STATUS::DISCONNECTED:
        {
            return "DISCONNECTED";
        }
        case BLE_STATUS::PAIRED:
        {
            return "CONNECTED";
        }
        case BLE_STATUS::PAIRING:
        {
            std::string passkey = "PAIRING\n" + std::to_string(bluetooth_manager.get_passkey());
            return passkey;
        }
        case BLE_STATUS::PAIRTING_FAILED:
        {    
            return "PAIRING FAILED";
        }
        case BLE_STATUS::STOPPED:
        {
            return "BLE OFF";
        }
        default:
        {
            return "UNKNOWN";
        }
    }
}
