#include "stopwatch_screen.h"
#include "Screen/Generated/ui.h"
#include "Screen/Generated/actions.h"
#include "Common/globals.h"

static constexpr const char *TAG = "STOPWATCH_SCREEN";

static constexpr const char *PLAY = "\uF04B";
static constexpr const char *PAUSE = "\uF04C";
static int64_t start_timer_value = 0;
static int64_t accumulated_timer_value = 0;
static bool is_running = false; // false is paused; true is play
static lv_timer_t *stopwatch_timer = NULL;

static void update_timer(lv_timer_t *timer)
{
    int64_t elapsed_us = is_running ? esp_timer_get_time() - start_timer_value : accumulated_timer_value;

    int64_t s = elapsed_us / 1000000;
    int64_t hh = s / 3600;
    int64_t mm = (s / 60) % 60;
    int64_t ss = s % 60; 

    lv_label_set_text_fmt(objects.hh_label, "%02d", (int)hh);
    lv_label_set_text_fmt(objects.mm_label, "%02d", (int)mm);
    lv_label_set_text_fmt(objects.ss_label, "%02d", (int)ss);
}

esp_err_t StopwatchScreen::on_enter()
{
    update_timer(NULL);

    if (is_running && stopwatch_timer) lv_timer_resume(stopwatch_timer);

    return ESP_OK;
}

esp_err_t StopwatchScreen::on_exit()
{
    if (stopwatch_timer) lv_timer_pause(stopwatch_timer);

    return ESP_OK;
}

esp_err_t StopwatchScreen::handle_events(uint32_t events)
{
    if (events & (SWIPE_LEFT_EVENT | SWIPE_RIGHT_EVENT))
    {
        // Menu Screen 2
        return screen_manager.change_screen(SCREEN_ID_MENU_SCREEN_TWO);
    }
    return ESP_OK;
}

void action_stopwatch_play_paused_clicked(lv_event_t *e)
{
    if (is_running) // Current state is playing and user need to pause
    {
        accumulated_timer_value = esp_timer_get_time() - start_timer_value;
        lv_timer_pause(stopwatch_timer);
        lv_label_set_text(objects.play_pause_label, PLAY);
        is_running = false;

        update_timer(NULL);
    }
    else // Current state is pause and user need to play
    {
        start_timer_value = esp_timer_get_time() - accumulated_timer_value;

        if (stopwatch_timer == NULL)
        {
            stopwatch_timer = lv_timer_create(update_timer, 500, NULL);
        }
        else
        {
            lv_timer_resume(stopwatch_timer);
        }
        
        lv_label_set_text(objects.play_pause_label, PAUSE);
        is_running = true;
    }
}

void action_stopwatch_reset_clicked(lv_event_t *e)
{
    if (stopwatch_timer != NULL)
    {
        lv_timer_delete(stopwatch_timer);
    }

    lv_label_set_text(objects.play_pause_label, PLAY);

    stopwatch_timer = NULL;
    is_running = false;
    start_timer_value = 0;
    accumulated_timer_value = 0;

    update_timer(NULL);
}
