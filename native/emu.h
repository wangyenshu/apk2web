// ARMv7-A interpreter (ARM, Thumb-2, VFPv3, Advanced SIMD) and AArch64 interpreter (A64, FP, Advanced SIMD) that run
// an Android app's native libraries inside WebAssembly; armeabi (ARMv5TE) code is a subset of the first. One process
// runs one ABI: armeabi(-v7a) or arm64-v8a (emu_a64).
// Guest addresses are WebAssembly linear-memory addresses: the library is loaded into
// the module's own heap, so host code can use guest pointers directly.
#pragma once
#include <stdint.h>
#include <stddef.h>

typedef struct Cpu {
  uint32_t r[16];
  uint32_t n, z, c, v;   // flags, 0 or 1
  uint32_t t;            // 1 = Thumb state
  uint32_t q;            // sticky overflow (DSP)
  uint32_t ge;           // GE[3:0] (SIMD compare results, SEL)
  uint32_t it;           // ITSTATE: base condition in [7:4], mask in [3:0] (0 = not in an IT block)
  uint32_t fpscr;        // VFP status/control
  uint32_t tls;          // TPIDRURO (mrc p15, 0, rN, c13, c0, 3)
  uint32_t excl;         // exclusive monitor: address of the last LDREX (1 = none)
  uint64_t d[32];        // VFP/NEON registers D0-D31 (S0-S31 are the halves of D0-D15, Qn = D2n:D2n+1)
  int stop;              // set by hooks: leave the run loop
  int blocked;           // set by hooks: thread must wait, retry the call later
  uint64_t icount;       // instructions executed
  struct Thread *thread;
  // AArch64 state (a64): X0-X30 and SP (x[31]), PC, V0-V31 (vr), FPCR, FPSR, TPIDR_EL0; NZCV in n z c v; the exclusive
  // monitor in excl (the address's low 32 bits)
  int a64;
  uint64_t x[32], pc;
  uint64_t vr[32][2];
  uint32_t fpcr, fpsr;
  uint64_t tpidr;
} Cpu;
extern int emu_a64;   // the app's libraries are arm64-v8a
// an A64 hook stub: UDF #(0x8000 | id), a permanently undefined instruction (zero words are not hooks)
#define A64_HOOK_BASE 0x00008000u

// a host function the guest can call: reads arguments from the cpu, writes results back
typedef void (*HookFn)(Cpu *cpu);

enum { HOOK_RETURN_TO_HOST = 0 };

int hook_register(const char *name, HookFn fn);  // returns id
uint32_t hook_stub_address(int id);              // ARM-mode address that calls the hook
void hook_patch(uint32_t addr, int id);          // overwrite a guest function entry with the hook
const char *hook_name(int id);
extern int current_hook;

void cpu_run(Cpu *cpu, uint64_t budget);         // run until cpu->stop or cpu->blocked, or about budget instructions
uint32_t guest_call(Cpu *cpu, uint32_t fn, int nargs, const uint32_t *args);  // returns r0 (r1 in cpu->r[1]; a64: X0)
// a64: a call with typed arguments (kinds: 'i' integer or pointer, 'f' float, 'd' double; values as raw bits): the
// result is X0 (V0 in cpu->v[0])
uint64_t guest_call64(Cpu *cpu, uint64_t fn, int nargs, const uint64_t *args, const char *kinds);
void a64_run(Cpu *cpu, uint64_t budget);
void hook_dispatch(Cpu *c, int id, uint32_t at);
void hook_return(Cpu *cpu);                      // pc = lr (with interworking)

// argument access (AAPCS; AAPCS64 for a64: integer and pointer arguments in X0-X7, then 8-byte stack slots; a
// 64-bit value's low 32 bits, which is all of a pointer)
static inline uint32_t arg(Cpu *c, int i) {
  if (c->a64) return i < 8 ? (uint32_t)c->x[i] : *(uint32_t *)(uintptr_t)(uint32_t)(c->x[31] + 8 * (uint64_t)(i - 8));
  return i < 4 ? c->r[i] : *(uint32_t *)(uintptr_t)(c->r[13] + 4 * (i - 4));
}
// a 64-bit integer argument of a64 code (the i-th integer or pointer argument)
static inline uint64_t argx(Cpu *c, int i) {
  return i < 8 ? c->x[i] : *(uint64_t *)(uintptr_t)(uint32_t)(c->x[31] + 8 * (uint64_t)(i - 8));
}
// the k-th floating-point argument of a64 code (V0-V7, raw bits)
static inline uint64_t argv(Cpu *c, int k) { return c->vr[k][0]; }
static inline uint64_t arg64(Cpu *c, int i) {  // i must be even when in registers
  if (i < 4) return (uint64_t)c->r[i] | ((uint64_t)c->r[i + 1] << 32);
  uint32_t *p = (uint32_t *)(uintptr_t)(c->r[13] + 4 * (i - 4));
  return (uint64_t)p[0] | ((uint64_t)p[1] << 32);
}
static inline double argd(Cpu *c, int i) { uint64_t u = arg64(c, i); double d; __builtin_memcpy(&d, &u, 8); return d; }
static inline float argf(Cpu *c, int i) { uint32_t u = arg(c, i); float f; __builtin_memcpy(&f, &u, 4); return f; }
// results: a 32-bit result is sign-extended into X0 for a64 code (so int, long and pointer results all read right;
// unsigned long results above 2^31 use retu)
static inline void ret32(Cpu *c, uint32_t v) { if (c->a64) c->x[0] = (uint64_t)(int64_t)(int32_t)v; else c->r[0] = v; }
static inline void retu(Cpu *c, uint32_t v) { if (c->a64) c->x[0] = v; else c->r[0] = v; }
static inline void ret64(Cpu *c, uint64_t v) { if (c->a64) { c->x[0] = v; return; } c->r[0] = (uint32_t)v; c->r[1] = (uint32_t)(v >> 32); }
static inline void retd(Cpu *c, double d) {
  uint64_t u; __builtin_memcpy(&u, &d, 8);
  if (c->a64) { c->vr[0][0] = u; c->vr[0][1] = 0; return; }
  c->r[0] = (uint32_t)u; c->r[1] = (uint32_t)(u >> 32);
}
static inline void retf(Cpu *c, float f) {
  uint32_t u; __builtin_memcpy(&u, &f, 4);
  if (c->a64) { c->vr[0][0] = u; c->vr[0][1] = 0; return; }
  c->r[0] = u;
}
// results of the C type long (ssize_t, off_t, time_t...) and of pointer-sized unsigned values: 64 bits for a64 code
static inline void retl(Cpu *c, int64_t v) { if (c->a64) c->x[0] = (uint64_t)v; else c->r[0] = (uint32_t)v; }
static inline void retp(Cpu *c, uint64_t v) { if (c->a64) c->x[0] = v; else c->r[0] = (uint32_t)v; }
// the i-th integer argument as the C type long (a 32-bit word for ARM code, sign-extended)
static inline int64_t arg_l(Cpu *c, int i) { return c->a64 ? (int64_t)argx(c, i) : (int64_t)(int32_t)arg(c, i); }

// arguments in order, for functions with floating-point or 64-bit arguments, whose places differ between the ABIs
// (AAPCS with soft-float: doubles and 64-bit integers in even/odd register pairs or 8-byte-aligned stack words;
// AAPCS64: integers in X0-X7, floating point in V0-V7, the rest in 8-byte stack slots in argument order)
typedef struct { Cpu *c; int i, f, s; } Args;
static inline Args args_of(Cpu *c) { Args a = {c, 0, 0, 0}; return a; }
static inline uint64_t a_slot(Args *a) {
  uint64_t v = *(uint64_t *)(uintptr_t)((uint32_t)a->c->x[31] + 8u * (uint32_t)a->s);
  a->s++;
  return v;
}
static inline uint64_t a_x(Args *a) { return a->i < 8 ? a->c->x[a->i++] : a_slot(a); }
static inline uint32_t a_int(Args *a) { return a->c->a64 ? (uint32_t)a_x(a) : arg(a->c, a->i++); }            // int, pointer
static inline int64_t a_long(Args *a) { return a->c->a64 ? (int64_t)a_x(a) : (int64_t)(int32_t)arg(a->c, a->i++); }   // long
static inline uint64_t a_i64(Args *a) {   // int64_t, off64_t
  if (a->c->a64) return a_x(a);
  a->i = (a->i + 1) & ~1;
  uint64_t v = arg64(a->c, a->i);
  a->i += 2;
  return v;
}
static inline double a_dbl(Args *a) {
  uint64_t u = !a->c->a64 ? a_i64(a) : a->f < 8 ? a->c->vr[a->f++][0] : a_slot(a);
  double d; __builtin_memcpy(&d, &u, 8); return d;
}
static inline float a_flt(Args *a) {
  uint32_t u = !a->c->a64 ? arg(a->c, a->i++) : a->f < 8 ? (uint32_t)a->c->vr[a->f++][0] : (uint32_t)a_slot(a);
  float f; __builtin_memcpy(&f, &u, 4); return f;
}
// guest memory words of the C types long and pointer (4 bytes for ARM code, 8 for a64)
#define PSZ (emu_a64 ? 8u : 4u)
static inline uint64_t rdp(uint32_t a) { return emu_a64 ? *(uint64_t *)(uintptr_t)a : *(uint32_t *)(uintptr_t)a; }
static inline int64_t rdl(uint32_t a) { return emu_a64 ? *(int64_t *)(uintptr_t)a : *(int32_t *)(uintptr_t)a; }
static inline void wrp(uint32_t a, uint64_t v) { if (emu_a64) *(uint64_t *)(uintptr_t)a = v; else *(uint32_t *)(uintptr_t)a = (uint32_t)v; }

// the caller's return address and the stack pointer (for messages, frames)
static inline uint32_t cpu_lr(Cpu *c) { return c->a64 ? (uint32_t)c->x[30] : c->r[14]; }
static inline uint32_t cpu_sp(Cpu *c) { return c->a64 ? (uint32_t)c->x[31] : c->r[13]; }
static inline uint32_t cpu_pc(Cpu *c) { return c->a64 ? (uint32_t)c->pc : c->r[15]; }
void jni_memory_freed(uint32_t p, uint32_t size);
#define G(p) ((void *)(uintptr_t)(p))
#define GA(p) ((uint32_t)(uintptr_t)(p))

// the interpreters' loads and stores: an access below 1 KB (a null pointer's page: nothing lives there) or past the
// end of memory notes the instruction's first bad address (mem_faulted, mem_fault_addr) and goes to the low page as
// before, or (past the end, where WebAssembly would trap) to a scratch area; the run loop then raises the fault
// (host_fault)
extern int mem_faulted;
extern uint64_t mem_fault_addr;
extern struct Cpu *mem_cpu;   // the CPU running: a bad access sets its stop flag's bit 2, which the run loop checks
extern uint8_t mem_scratch[64];
static inline uint64_t mem_top(void) {
#ifdef __wasm__
  return (uint64_t)__builtin_wasm_memory_size(0) << 16;
#else
  return 1ull << 32;
#endif
}
uintptr_t mem_bad(uint64_t a, unsigned n);   // (cpu.c: the slow path)
static inline uintptr_t mem_chk(uint64_t a, unsigned n) {
  if (__builtin_expect(a - 1024 <= mem_top() - 1024 - n, 1)) return (uintptr_t)a;   // (below 1 KB wraps around)
  return mem_bad(a, n);
}
#define GM(a, n) ((void *)mem_chk((a), (n)))
// a fault of the instruction at pc: a load or store (FAULT_DATA, SIGSEGV), a jump out of memory (FAULT_FETCH,
// SIGSEGV), an instruction the emulator doesn't know (FAULT_ILL, SIGILL). Delivered to the app's handler, with the
// pc of the instruction in the context, when it has one (a load or store: only from code outside its libraries, as
// a JIT's null checks); returns 1 then, else 0
enum { FAULT_DATA, FAULT_FETCH, FAULT_ILL };
int host_fault(Cpu *c, uint64_t pc, int kind, uint64_t addr);

// threads (cooperative)
typedef struct Thread {
  Cpu cpu;
  uint32_t stack, stack_size;
  int id, finished;
  int running;                   // its code is executing (somewhere up the host's call stack): not to be scheduled
  uint32_t wait_obj, wait_gen;   // a condition variable this thread waits on, and its count then
  uint32_t wait_mutex, wait_count;   // the mutex cond_wait released (and its recursion count), to take back
  int sleeping; double wake;         // sleeping until wake (emscripten_get_now ms)
  uint32_t sigpending, sigmask;      // signals sent to it / blocked (bit n-1 = signal n, as in bionic's sigset_t)
  uint32_t sigframe;                 // the innermost signal frame on its stack (the context sigreturn restores)
  uint32_t sig_count, sig_wait_count, sig_saved_mask; int sig_waiting;   // handlers run; sigsuspend's state
  int jni_resume; uint32_t jni_r0, jni_r1; double jni_wait; uint64_t jni_v0;
  int guest_errno;   // the thread's errno, in Linux numbering   // a JNI call whose caller waits before it returns
  uint32_t tp;       // its thread pointer (TPIDR_EL0, TPIDRURO): bionic's TLS slots, then the libraries' static TLS
  uint64_t retval;   // what its start routine returned (or pthread_exit's argument), for pthread_join
  struct Thread *next;
} Thread;
extern Thread *main_thread, *current_thread;
void host_each_thread(void (*fn)(Thread *t, void *arg), void *arg);
uint32_t elf_tls_area(Thread *t);   // a new thread's TLS area: returns its thread pointer
void sched_run_others(uint64_t budget);

// loader (elf.c): several libraries, linked against the host and each other
#define MAX_LIBS 32
typedef struct Lib {
  char name[64];
  uint8_t *base;
  uint32_t size;
  uint32_t dynsym, dynstr, nsyms, hash, gnu_hash;
  uint32_t init, init_array, init_array_sz, exidx, exidx_sz;
  int inited;
  int is64;                       // an ELF64 (AArch64) library
  uint32_t phoff, phnum;          // its program headers (in the loaded image)
  uint32_t tls_image, tls_filesz, tls_memsz, tls_align;   // PT_TLS
  int tls_module;                 // its TLS module number (1..), 0 without PT_TLS
  uint32_t *symidx, symmask;      // its defined global and weak symbols by name (a hash table of indexes, built on use)
} Lib;
extern Lib libs[MAX_LIBS];
extern int nlibs;
extern Lib game;   // the first library loaded
int elf_load_named(const char *name, const uint8_t *file, size_t len);
uint32_t elf_sym(Lib *lib, const char *name);
uint32_t elf_sym_any(const char *name);
void elf_init(Lib *lib, Cpu *cpu);
void elf_init_pending(Cpu *cpu);
void elf_host_init(void);
Lib *elf_lib_at(uint32_t addr);
const char *elf_where(uint32_t addr);   // "libfoo.so+0x1234" for messages

// varargs reader (AAPCS: registers + stack, or a va_list pointer; AAPCS64: X and V registers + stack, or a va_list
// structure {__stack, __gr_top, __vr_top, __gr_offs, __vr_offs})
typedef struct {
  Cpu *c; int reg; int mem_mode; uint32_t mem;   // the next core register, then the stack at mem
  int a64, list, fr;                             // a64: from a va_list (list) or the registers (reg X, fr V)
  uint32_t gr_top, vr_top; int gr_offs, vr_offs;
} Va;
void va_from_args(Va *v, Cpu *c, int first);   // the variadic arguments after `first` named integer arguments
void va_from_list(Va *v, uint32_t ap);         // ap: the va_list argument (a64: the address of the structure)
uint32_t va32(Va *v);    // int, pointer
uint64_t va64(Va *v);    // long long (a64: also long and pointers)
uint64_t valong(Va *v);  // long, size_t, pointers at full width
uint64_t vad(Va *v);     // a double's bits
void vaq(Va *v, uint64_t q[2]);   // a64 long double (128 bits)
uint32_t host_add_fn(const char *name, HookFn fn);
void gl_init(void);

void host_init(void);
uint32_t host_import(const char *name, int *is_data);  // address for an imported symbol
uint32_t host_import_at(int i, const char **name, int *is_data);
void host_declare(const char *name);   // a name libraries import: unimplemented ones report the call and fail
void host_unimplemented(Cpu *cpu);
void softfloat_hooks(Lib *lib);
void softfloat_imports(void);
void jni_init(void);
extern uint32_t jni_env, jni_vm;

void logf_(const char *fmt, ...);
void fatal(const char *fmt, ...) __attribute__((noreturn));
