#pragma once

#include "Arduino_DriveBus_Library.h"

void boot_init(std::unique_ptr<Arduino_IIC>& FT3168);
