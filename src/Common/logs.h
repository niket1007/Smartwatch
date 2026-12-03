#pragma once

// Every .cpp that logs must define:  static const char *TAG = "MODULE_NAME";
// Output: "ERROR [BATTERY_MANAGER] Battery manager initialization failed"

#if DEBUG_BUILD

#define log_init(baud) usb_serial.begin(baud)

// One printf per line, so logs from different tasks don't interleave.
#define LOG_LINE(level, fmt, ...) \
    usb_serial.printf(level " [%s] " fmt "\n", TAG, ##__VA_ARGS__)

#define log_debug(fmt, ...)   LOG_LINE("DEBUG", fmt, ##__VA_ARGS__)
#define log_error(fmt, ...)   LOG_LINE("ERROR", fmt, ##__VA_ARGS__)
#define log_warning(fmt, ...) LOG_LINE("WARNING", fmt, ##__VA_ARGS__)

#define log_flush() usb_serial.flush()

#else

#define log_init(baud) do {} while (0)
#define log_debug(...) do {} while (0)
#define log_error(...) do {} while (0)
#define log_warning(...) do {} while (0)
#define log_flush() do {} while (0)

#endif
