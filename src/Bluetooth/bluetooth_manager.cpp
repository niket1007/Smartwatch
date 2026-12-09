#include "bluetooth_manager.h"
#include "Common/globals.h"
#include "bluetooth_utility.h"

static const char *TAG = "BLUETOOTH_MANAGER";

String BluetoothManager::rxBuffer = "";
std::string BluetoothManager::connected_device_name = "";
BLE_STATUS BluetoothManager::ble_status = BLE_STATUS::NOTHING;
volatile bool BluetoothManager::stopping = false;

// =====================================================================
// BLE SERVER CALLBACKS
// =====================================================================

class ServerCallbacks : public NimBLEServerCallbacks
{
public:
    void onConnect(
        NimBLEServer *pServer,
        NimBLEConnInfo &connInfo) override
    {
        log_debug(
            "BLE CONNECTED addr=%s handle=%d bonded=%d encrypted=%d",
            connInfo.getAddress().toString().c_str(),
            connInfo.getConnHandle(),
            connInfo.isBonded(),
            connInfo.isEncrypted());

        BluetoothManager::connected_device_name = connInfo.getAddress().toString();

        pServer->updateConnParams(
            connInfo.getConnHandle(),
            320, // 320 * 1.25 = 400 ms (min)
            400, // 320 * 1.25 = 500 ms (max)
            4,   // Latency = 4 for stability during security handshakes
            1000 // 1000 * 10 = 10000 ms timeout
        );

        BluetoothManager::ble_status = BLE_STATUS::PAIRING;
        if (gui_task_handle != nullptr)
        {
            xTaskNotify(gui_task_handle, BLE_STATUS_EVENT, eSetBits);
        }
    }

    void onDisconnect(
        NimBLEServer *pServer,
        NimBLEConnInfo &connInfo,
        int reason) override
    {
        log_debug(
            "BLE DISCONNECTED addr=%s reason=%d (%s)",
            connInfo.getAddress().toString().c_str(),
            reason,
            NimBLEUtils::returnCodeToString(reason));

        BluetoothManager::connected_device_name.clear();
        BluetoothManager::rxBuffer.clear();

        if (!BluetoothManager::stopping)
        {
            NimBLEDevice::whiteListAdd(connInfo.getAddress());
            NimBLEDevice::startAdvertising();
        }

        BluetoothManager::ble_status = BLE_STATUS::DISCONNECTED;
        if (gui_task_handle != nullptr)
        {
            xTaskNotify(gui_task_handle, BLE_STATUS_EVENT, eSetBits);
        }
    }

    void onAuthenticationComplete(
        NimBLEConnInfo &connInfo) override
    {
        if (!connInfo.isEncrypted())
        {
            log_error("BLE authentication failed");

            NimBLEDevice::getServer()->disconnect(connInfo.getConnHandle());

            BluetoothManager::ble_status = BLE_STATUS::PAIRTING_FAILED;
        }
        else
        {
            BluetoothManager::ble_status = BLE_STATUS::PAIRED;
            log_debug("BLE authentication successful");
        }

        if (gui_task_handle != nullptr)
        {
            xTaskNotify(gui_task_handle, BLE_STATUS_EVENT, eSetBits);
        }

        return;
    }
};

class CharacteristicCallbacks : public NimBLECharacteristicCallbacks
{
public:
    void onWrite(
        NimBLECharacteristic *pCharacteristic,
        NimBLEConnInfo &connInfo) override
    {
        std::string value = pCharacteristic->getValue();
        if (value.empty())
            return;

        BluetoothManager::rxBuffer += value.c_str();

        int newlineIndex;
        while ((newlineIndex = BluetoothManager::rxBuffer.indexOf('\n')) != -1)
        {
            String line = BluetoothManager::rxBuffer.substring(0, newlineIndex);
            BluetoothManager::rxBuffer = BluetoothManager::rxBuffer.substring(newlineIndex + 1);
            line.trim();
            if (line.length() == 0)
                continue;

            handle_notifications(line);

            // if (line.startsWith("GB(") && line.endsWith(")")) {
            //     line = line.substring(4, line.length() - 1);
            //     handle_notifications(line);
            // }
        }
    }

    void onSubscribe(
        NimBLECharacteristic *pCharacteristic,
        NimBLEConnInfo &connInfo,
        uint16_t subValue) override
    {
        log_debug(
            "Subscription changed: device=%s value=%u",
            connInfo.getAddress().toString().c_str(),
            subValue);
    }
};

static ServerCallbacks server_callbacks;
static CharacteristicCallbacks characteristic_callbacks;

bool BluetoothManager::is_init() const
{
    return is_initialised;
}

bool BluetoothManager::is_connected() const
{
    if (pServer == nullptr)
    {
        return false;
    }
    return pServer->getConnectedCount() > 0;
}

std::string BluetoothManager::get_connected_device_name() const
{
    return connected_device_name;
}

int BluetoothManager::get_passkey()
{
    return passkey;
}

BLE_STATUS BluetoothManager::get_ble_status()
{
    return ble_status;
}

esp_err_t BluetoothManager::send_to_phone(const JsonDocument &json)
{
    if (!is_connected())
    {
        log_error("Cannot send BLE data: no client connected");
        return ESP_ERR_INVALID_STATE;
    }

    if (pTxCharacteristic == nullptr)
    {
        log_error("TX characteristic is null");
        return ESP_FAIL;
    }

    String payload;
    serializeJson(json, payload);
    payload += "\n";

    log_debug("Sending BLE data: %s", payload.c_str());

    pTxCharacteristic->setValue(payload.c_str());
    pTxCharacteristic->notify();

    return ESP_OK;
}

esp_err_t BluetoothManager::init()
{
    if (is_initialised)
    {
        return ESP_OK;
    }

    log_debug("Initializing Bluetooth");

    NimBLEDevice::init(BLE_DEVICE_NAME);

    NimBLEDevice::setSecurityAuth(
        true, // bonding
        true, // MITM
        false // secure connections
    );

    passkey = 100000 + (esp_random() % 900000);
    log_debug("PassKey: %d", passkey);

    NimBLEDevice::setSecurityPasskey(passkey);
    NimBLEDevice::setSecurityIOCap(BLE_HS_IO_DISPLAY_ONLY);

    pServer = NimBLEDevice::createServer();
    if (pServer == nullptr)
    {
        init_errored = true;
        log_error("Failed to create BLE server");
        return ESP_FAIL;
    }

    pServer->setCallbacks(&server_callbacks, false); // static object: NimBLE must not delete it

    NimBLEService *pService = pServer->createService(BLE_SERVICE_UUID);
    if (pService == nullptr)
    {
        init_errored = true;
        log_error("Failed to create BLE service");
        return ESP_FAIL;
    }

    pTxCharacteristic = pService->createCharacteristic(
        BLE_CHAR_TX_UUID, NIMBLE_PROPERTY::NOTIFY);

    if (pTxCharacteristic == nullptr)
    {
        init_errored = true;
        log_error("Failed to create TX characteristic");
        return ESP_FAIL;
    }
    pTxCharacteristic->setCallbacks(&characteristic_callbacks);

    NimBLECharacteristic *pRxCharacteristic =
        pService->createCharacteristic(
            BLE_CHAR_RX_UUID,
            NIMBLE_PROPERTY::WRITE |
                NIMBLE_PROPERTY::WRITE_NR);

    if (pRxCharacteristic == nullptr)
    {
        init_errored = true;
        log_error("Failed to create RX characteristic");
        return ESP_FAIL;
    }
    pRxCharacteristic->setCallbacks(&characteristic_callbacks);

    pService->start();

    esp_err_t result = init_advertising();
    if (result != ESP_OK)
    {
        init_errored = true;
        log_error("Failed to start BLE advertising");
        return result;
    }

    is_initialised = true;
    ble_status = BLE_STATUS::DISCONNECTED;
    log_debug("Bluetooth initialized successfully");

    init_errored = false;
    return ESP_OK;
}

esp_err_t BluetoothManager::init_advertising()
{
    NimBLEAdvertising *pAdvertising = NimBLEDevice::getAdvertising();

    if (pAdvertising == nullptr)
    {
        init_errored = true;
        log_error("BLE advertising object is null");
        return ESP_FAIL;
    }

    pAdvertising->setName(BLE_DEVICE_NAME);
    pAdvertising->addServiceUUID(BLE_SERVICE_UUID);
    pAdvertising->enableScanResponse(true);

    pAdvertising->setScanFilter(false, false);

    pAdvertising->setMinInterval(3200);
    pAdvertising->setMaxInterval(4000); // ~2.0s - 2.5s

    if (!pAdvertising->start())
    {
        init_errored = true;
        log_error("Failed to start BLE advertising");
        return ESP_FAIL;
    }

    log_debug("BLE advertising started as %s", BLE_DEVICE_NAME);
    init_errored = false;
    return ESP_OK;
}

esp_err_t BluetoothManager::deinit()
{
    if (!is_initialised)
    {
        return ESP_OK;
    }

    stopping = true;
    NimBLEDevice::stopAdvertising();
    bool ok = NimBLEDevice::deinit(true);
    stopping = false;

    // deinit(true) deletes the server even when the stack fails to stop,
    // so drop our pointers either way.
    pServer = nullptr;
    pTxCharacteristic = nullptr;

    deinit_errored = !ok;
    if (!ok)
    {
        // is_initialised stays true so the next DEINIT event retries.
        log_error("NimBLE deinit failed");
        return ESP_FAIL;
    }

    connected_device_name.clear();
    rxBuffer.clear();
    is_initialised = false;

    ble_status = BLE_STATUS::STOPPED;
    if (gui_task_handle)
        xTaskNotify(gui_task_handle, BLE_STATUS_EVENT, eSetBits);

    log_debug("Bluetooth deinitialized");
    return ESP_OK;
}

esp_err_t BluetoothManager::handle_events(uint32_t events)
{
    esp_err_t ret = ESP_OK;

    if (!is_initialised)
    {
        return ESP_ERR_INVALID_STATE;
    }

    if (events & ACCEPT_CALL_EVENT)
    {
        ret = send_to_phone(make_call_action("ACCEPT"));
    }

    if (events & REJECT_CALL_EVENT)
    {
        ret = send_to_phone(make_call_action("END"));
    }

    if (events & INIT_WEATHER_FETCH_EVENT)
    {
        ret = send_to_phone(make_weather_payload());
    }

    if (events & SEND_BATTERY_DATA_EVENT)
    {
        int batt = battery_manager.get_battery_percentage();
        bool charge_flag = battery_manager.is_charging();

        ret = send_to_phone(make_battery_data(batt, charge_flag));
    }

    static const struct
    {
        uint32_t bit;
        const char *act;
    } music_cmds[] = {
        {MUSIC_NEXT_EVENT, "NEXT"},
        {MUSIC_PREV_EVENT, "PREV"},
        {MUSIC_VOL_UP_EVENT, "VOLUP"},
        {MUSIC_VOL_DOWN_EVENT, "VOLDOWN"},
        {MUSIC_PLAY_EVENT, "PLAY"},
        {MUSIC_PAUSE_EVENT, "PAUSE"},
    };

    bool music_refresh = false;
    for (const auto &c : music_cmds)
    {
        if (!(events & c.bit))
            continue;

        esp_err_t r = send_to_phone(make_music_data(c.act));
        if (r != ESP_OK)
            ret = r;

        music_refresh |= (r != ESP_OK) || (c.bit & (MUSIC_VOL_UP_EVENT | MUSIC_VOL_DOWN_EVENT));
    }

    if (music_refresh && gui_task_handle != nullptr)
    {
        xTaskNotify(gui_task_handle, MUSIC_SCREEN_UDPATE_EVENT, eSetBits);
    }

    return ret;
}
