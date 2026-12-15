/* (guest builds) assert and C11's static_assert */
#ifndef A2W_ASSERT_H
#define A2W_ASSERT_H
#include <a2w_libc.h>
#ifndef __cplusplus
#define static_assert _Static_assert
#endif
#define assert(e) ((void)((e) || (abort(), 0)))
#endif
