#pragma once

#include "Arduino_DriveBus_Library.h"

enum Modes
{
    DEEP_SLEEP = 0,
    LIGHT_SLEEP = 1
};

class SleepModeManager
{
    public:
        Modes identify_mode();

        void deep_sleep_init();
        void light_sleep_init(std::unique_ptr<Arduino_IIC>& FT3168);
};