/* (guest builds) The NDK's hardware buffers, as far as the camera and media headers name them: an opaque buffer type
 * (the page has no hardware buffers: AImage_getHardwareBuffer reports them unsupported). */
#ifndef A2W_HARDWARE_BUFFER_H
#define A2W_HARDWARE_BUFFER_H
#include <a2w_libc.h>
typedef struct AHardwareBuffer AHardwareBuffer;
#endif
