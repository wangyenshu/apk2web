// Reference runner for t8.c under qemu-aarch64: a static freestanding Linux executable that prints the result words.
#include <stdint.h>
#include <stddef.h>
int run_all(uint32_t *out);
static long sys3(long nr, long a, long b, long c) {
  register long x8 __asm__("x8") = nr, x0 __asm__("x0") = a, x1 __asm__("x1") = b, x2 __asm__("x2") = c;
  __asm__ volatile("svc 0" : "+r"(x0) : "r"(x8), "r"(x1), "r"(x2) : "memory");
  return x0;
}
void *memcpy(void *d, const void *s, size_t n) { uint8_t *a = d; const uint8_t *b = s; while (n--) *a++ = *b++; return d; }
void *memmove(void *d, const void *s, size_t n) {
  uint8_t *a = d; const uint8_t *b = s;
  if (a < b) while (n--) *a++ = *b++; else { a += n; b += n; while (n--) *--a = *--b; }
  return d;
}
void *memset(void *d, int c, size_t n) { uint8_t *a = d; while (n--) *a++ = (uint8_t)c; return d; }
static uint32_t out[1 << 20];
static char line[16];
void _start_c(void) {
  int n = run_all(out);
  for (int i = 0; i < n; i++) {
    for (int k = 0; k < 8; k++) line[k] = "0123456789abcdef"[(out[i] >> (28 - 4 * k)) & 15];
    line[8] = '\n';
    sys3(64, 1, (long)line, 9);
  }
  sys3(93, 0, 0, 0);
}
__attribute__((naked)) void _start(void) { __asm__("mov x0, sp\n and x0, x0, #~15\n mov sp, x0\n bl _start_c\n"); }
