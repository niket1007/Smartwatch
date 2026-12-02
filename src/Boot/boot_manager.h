#pragma once

#include "Arduino_DriveBus_Library.h"

class BootManager
{
    public:
        void init(std::unique_ptr<Arduino_IIC>& FT3168);
};
