#pragma once

#if DEBUG_BUILD

#define log_init(baud) usb_serial.begin(baud)

#define log_debug(...) do { \
    usb_serial.printf("DEBUG: "); \
    usb_serial.printf(__VA_ARGS__); \
    usb_serial.printf("\n"); \
} while (0)

#define log_error(...) do { \
    usb_serial.printf("ERROR: "); \
    usb_serial.printf(__VA_ARGS__); \
    usb_serial.printf("\n"); \
} while (0)

#define log_warning(...) do { \
    usb_serial.printf("WARNING: "); \
    usb_serial.printf(__VA_ARGS__); \
    usb_serial.printf("\n"); \
} while (0)

#define log_flush() usb_serial.flush()

#else

#define log_init(baud) do {} while (0)
#define log_debug(...) do {} while (0)
#define log_error(...) do {} while (0)
#define log_warning(...) do {} while (0)
#define log_flush() do {} while (0)

#endif