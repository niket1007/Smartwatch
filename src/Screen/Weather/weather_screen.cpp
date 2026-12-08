#include "weather_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"
#include "Common/Custom_Data/Weather/weather_data.h"

#include <format>

static constexpr const char *TAG = "WEATHER_SCREEN";

esp_err_t WeatherScreen::on_enter()
{
    return update_screen();
}

esp_err_t WeatherScreen::update_screen()
{
    WeatherInfo weather = weather_data.get();

    std::string temp = std::format("{:.2f}", weather.temp) + "°C";
    lv_label_set_text(objects.temp_label, temp.c_str());

    std::string high = std::format("{:.2f}", weather.high) + "°C";
    lv_label_set_text(objects.high_temp_label, high.c_str());

    std::string low = std::format("{:.2f}", weather.low) + "°C";
    lv_label_set_text(objects.low_temp_label, low.c_str());

    std::string humidity = std::format("{:.2f}", weather.humidity) + "%";
    lv_label_set_text(objects.humidity_label, humidity.c_str());

    std::string wind = std::format("{:.2f}", weather.wind) + "\nkm/h";
    lv_label_set_text(objects.wind_label, wind.c_str());

    std::string rain = std::format("{:.1f}", weather.rain) + "%";
    lv_label_set_text(objects.rain_chance_label, rain.c_str());

    lv_label_set_text(objects.weather_type_label, weather.condition_text.c_str());
    lv_label_set_text(objects.wloc_label, (" " + weather.loc).c_str());

    if (bluetooth_manager.get_ble_status() == BLE_STATUS::PAIRED)
        lv_obj_remove_state(objects.wrefresh_button, LV_STATE_DISABLED);
    else
        lv_obj_add_state(objects.wrefresh_button, LV_STATE_DISABLED);

    return ESP_OK;
}

esp_err_t WeatherScreen::on_exit()
{
    return ESP_OK;
}

esp_err_t WeatherScreen::handle_events(uint32_t events)
{
    if (events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // Menu Screen
        return screen_manager.change_screen(SCREEN_ID_MENU);
    }

    if (events & WEATHER_UI_UPDATE_EVENT)
    {
        return update_screen();
    }

    return ESP_OK;
}

void action_weather_refresh_clicked(lv_event_t *e)
{
    if(background_task_handle != nullptr)
    {
        lv_obj_add_state(objects.wrefresh_button, LV_STATE_DISABLED);

        xTaskNotify(background_task_handle, INIT_WEATHER_FETCH_EVENT, eSetBits);
    }
}