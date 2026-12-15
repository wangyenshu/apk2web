// Loads ARM ELF shared objects (the app's lib*.so) into linear memory and links them: against the host's
// implementations of the platform libraries (libc, libm, libdl, liblog, libz, GLES, EGL, ...) and against each other
// (DT_NEEDED libraries the APK carries are loaded first, through the page).
#include "emu.h"
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

typedef struct { uint8_t ident[16]; uint16_t type, machine; uint32_t version, entry, phoff, shoff, flags;
  uint16_t ehsize, phentsize, phnum, shentsize, shnum, shstrndx; } Ehdr;
typedef struct { uint32_t type, offset, vaddr, paddr, filesz, memsz, flags, align; } Phdr;
typedef struct { int32_t tag; uint32_t val; } Dyn;
typedef struct { uint32_t name, value, size; uint8_t info, other; uint16_t shndx; } Sym;
typedef struct { uint32_t offset, info; } Rel;
// ELF64 (AArch64)
typedef struct { uint8_t ident[16]; uint16_t type, machine; uint32_t version; uint64_t entry, phoff, shoff; uint32_t flags;
  uint16_t ehsize, phentsize, phnum, shentsize, shnum, shstrndx; } Ehdr64;
typedef struct { uint32_t type, flags; uint64_t offset, vaddr, paddr, filesz, memsz, align; } Phdr64;
typedef struct { int64_t tag; uint64_t val; } Dyn64;
typedef struct { uint32_t name; uint8_t info, other; uint16_t shndx; uint64_t value, size; } Sym64;
typedef struct { uint64_t offset, info; int64_t addend; } Rela64;

Lib libs[MAX_LIBS];
int nlibs;
Lib game;   // the first library loaded (kept for messages)

// the page hands over a library the APK carries: returns a malloc'd copy and its length, or 0
extern uint32_t js_need_library(const char *name, uint32_t *len);

// libraries the platform provides: their functions are host imports, there is no file to load
static const char *SYSTEM_LIBS[] = {"libc.so", "libm.so", "libdl.so", "liblog.so", "libz.so", "libGLESv1_CM.so",
  "libGLESv2.so", "libGLESv3.so", "libEGL.so", "libandroid.so", "libjnigraphics.so", "libOpenSLES.so", "libstdc++.so",
  "libOpenMAXAL.so", "libmediandk.so", "libvulkan.so", "libaaudio.so", "libcamera2ndk.so", "libnativewindow.so",
  "libsync.so", "libneuralnetworks.so", "libamidi.so", "libbinder_ndk.so", NULL};
static int is_system(const char *n) {
  for (int i = 0; SYSTEM_LIBS[i]; i++) if (!strcmp(SYSTEM_LIBS[i], n)) return 1;
  return 0;
}

const char *elf_where(uint32_t addr) {
  static char buf[96];
  for (int i = 0; i < nlibs; i++)
    if (addr >= GA(libs[i].base) && addr < GA(libs[i].base) + libs[i].size) {
      snprintf(buf, sizeof buf, "%s+0x%x", libs[i].name, addr - GA(libs[i].base));
      return buf;
    }
  extern const char *host_where_mapped(uint32_t a);
  extern const char *hook_at(uint32_t addr);
  const char *h = hook_at(addr & ~1u);
  if (h) { snprintf(buf, sizeof buf, "%s (host)", h); return buf; }
  const char *m = host_where_mapped(addr);
  snprintf(buf, sizeof buf, "%s", m ? m : "");
  if (!m) snprintf(buf, sizeof buf, "0x%08x", addr);
  return buf;
}
Lib *elf_lib_at(uint32_t addr) {
  for (int i = 0; i < nlibs; i++)
    if (addr >= GA(libs[i].base) && addr < GA(libs[i].base) + libs[i].size) return &libs[i];
  return NULL;
}

// ---- symbols
static uint32_t gnu_nsyms(Lib *lib) {
  const uint32_t *h = (const uint32_t *)(lib->base + lib->gnu_hash);
  uint32_t nbuckets = h[0], symoffset = h[1], bloom = h[2];
  const uint32_t *buckets = h + 4 + bloom * (lib->is64 ? 2 : 1), *chain = buckets + nbuckets;   // (bloom words are ELF-class wide)
  uint32_t last = 0;
  for (uint32_t i = 0; i < nbuckets; i++) if (buckets[i] > last) last = buckets[i];
  if (last < symoffset) return symoffset;
  while (!(chain[last - symoffset] & 1)) last++;
  return last + 1;
}
// a defined global or weak symbol of an ELF64 library: its address offset (value), size; 0 when absent
// symbol lookup by name: a hash table of the library's defined global and weak symbols (the first of a name wins)
static uint32_t name_hash(const char *s) { uint32_t h = 2166136261u; while (*s) h = (h ^ (uint8_t)*s++) * 16777619u; return h; }
static const char *sym_name_at(Lib *lib, uint32_t i, int *defined) {
  if (lib->is64) { Sym64 *s = (Sym64 *)(lib->base + lib->dynsym) + i; *defined = s->shndx && (s->info >> 4) != 0; return (const char *)lib->base + lib->dynstr + s->name; }
  Sym *s = (Sym *)(lib->base + lib->dynsym) + i;
  *defined = s->shndx && (s->info >> 4) != 0;
  return (const char *)lib->base + lib->dynstr + s->name;
}
static uint32_t lib_lookup(Lib *lib, const char *name) {   // the symbol's index, 0 when the library does not define it
  if (!lib->symidx) {
    uint32_t cap = 16;
    while (cap < 2 * lib->nsyms + 2) cap <<= 1;
    uint32_t *t = calloc(cap, 4);
    for (uint32_t i = 1; i < lib->nsyms; i++) {
      int def;
      const char *n = sym_name_at(lib, i, &def);
      if (!def) continue;
      uint32_t h = name_hash(n) & (cap - 1), j;
      int dup = 0;
      while ((j = t[h])) { int d2; if (!strcmp(sym_name_at(lib, j, &d2), n)) { dup = 1; break; } h = (h + 1) & (cap - 1); }
      if (!dup) t[h] = i;
    }
    lib->symmask = cap - 1;
    lib->symidx = t;
  }
  for (uint32_t h = name_hash(name) & lib->symmask, j; (j = lib->symidx[h]); h = (h + 1) & lib->symmask) {
    int def;
    if (!strcmp(sym_name_at(lib, j, &def), name)) return j;
  }
  return 0;
}
static int lib_find64(Lib *lib, const char *name, uint64_t *value, uint64_t *size) {   // (not thread-local symbols)
  uint32_t i = lib_lookup(lib, name);
  if (!i) return 0;
  Sym64 *s = (Sym64 *)(lib->base + lib->dynsym) + i;
  if ((s->info & 15) == 6) return 0;
  *value = s->value; *size = s->size;
  return 1;
}
static Sym *lib_find(Lib *lib, const char *name) {
  uint32_t i = lib_lookup(lib, name);
  return i ? (Sym *)(lib->base + lib->dynsym) + i : NULL;
}
uint32_t elf_sym(Lib *lib, const char *name) {
  if (lib->is64) { uint64_t v, sz; return lib_find64(lib, name, &v, &sz) ? GA(lib->base) + (uint32_t)v : 0; }
  Sym *s = lib_find(lib, name);
  return s ? GA(lib->base) + s->value : 0;
}
/** a symbol in any loaded library, in load order */
uint32_t elf_sym_any(const char *name) {
  for (int i = 0; i < nlibs; i++) { uint32_t a = elf_sym(&libs[i], name); if (a) return a; }
  return 0;
}

// ---- relocation

// ---- Android packed relocations (APS2): SLEB128 groups (bionic's packed_reloc_iterator)
static int64_t sleb(const uint8_t **p) {
  int64_t v = 0; int shift = 0; uint8_t b;
  do { b = *(*p)++; v |= (int64_t)(b & 0x7F) << shift; shift += 7; } while (b & 0x80);
  if (shift < 64 && (b & 0x40)) v |= -((int64_t)1 << shift);
  return v;
}
typedef void (*RelocFn)(Lib *lib, uint64_t offset, uint64_t info, int64_t addend, int has_addend);
static void unpack_aps2(Lib *lib, const uint8_t *p, int rela, RelocFn fn) {
  if (memcmp(p, "APS2", 4)) fatal("%s: packed relocations without the APS2 magic", lib->name);
  p += 4;
  int64_t count = sleb(&p);
  uint64_t offset = (uint64_t)sleb(&p), info = 0;
  int64_t addend = 0;
  for (int64_t done = 0; done < count;) {
    int64_t size = sleb(&p), flags = sleb(&p), delta = 0;
    if (flags & 2) delta = sleb(&p);                  // grouped by offset delta
    if (flags & 1) info = (uint64_t)sleb(&p);         // grouped by info
    if (rela) {
      if ((flags & 8) && (flags & 4)) addend += sleb(&p);   // has addend, grouped by addend
      else if (!(flags & 8)) addend = 0;
    }
    for (int64_t i = 0; i < size; i++, done++) {
      offset += (flags & 2) ? (uint64_t)delta : (uint64_t)sleb(&p);
      if (!(flags & 1)) info = (uint64_t)sleb(&p);
      if (rela && (flags & 8) && !(flags & 4)) addend += sleb(&p);
      fn(lib, offset, info, addend, rela);
    }
  }
}

// one REL relocation of an ARM library
static uint32_t tls_reloc32(Lib *lib, uint32_t type, uint32_t *where, uint32_t S, Lib *def);
static void reloc32(Lib *lib, uint64_t offset64, uint64_t info64, int64_t addend, int has_addend) {
  Sym *syms = (Sym *)(lib->base + lib->dynsym);
  const char *strs = (const char *)(lib->base + lib->dynstr);
  uint32_t offset = (uint32_t)offset64, info = (uint32_t)info64;
  (void)addend; (void)has_addend;
  uint32_t type = info & 0xFF, si = info >> 8;
  uint32_t *where = (uint32_t *)(lib->base + offset);
  uint32_t S = 0, size = 0;
  Lib *in = lib;   // (the library defining the symbol: TLS relocations need its module)
  if (si) {
    // as Android's linker looks: the platform's libraries (the host), the library itself, then the others in load
    // order (its dependencies are loaded before it); a TLS symbol resolves in the library that has it
    Sym *s = &syms[si];
    const char *name = strs + s->name;
    int is_data = 0, tls = (s->info & 15) == 6;
    uint32_t host = tls ? 0 : host_import(name, &is_data);
    Sym *def = NULL;
    if (!host && !s->shndx)
      for (int k = 0; k < nlibs && !def; k++) { if (&libs[k] == lib) continue; def = lib_find(&libs[k], name); in = &libs[k]; }
    if (host) { S = host; in = NULL; }   // the host's definition wins: it replaces platform functions a library carries
    else if (s->shndx) { S = tls ? s->value : GA(lib->base) + s->value; size = s->size; in = lib; }
    else if (def) { S = (def->info & 15) == 6 ? def->value : GA(in->base) + def->value; size = def->size; }
    else if ((s->info >> 4) == 2) { S = 0; in = NULL; }   // weak undefined
    else {   // calling it reports its name and fails (ENOSYS) instead of jumping to 0
      logf_("%s: unresolved symbol %s", lib->name, name);
      host_declare(name);
      S = host_import(name, &is_data);
      in = NULL;
    }
  }
  switch (type) {
    case 0: break;
    case 2: *where += S; break;                    // R_ARM_ABS32
    case 3: *where += S - GA(where); break;        // R_ARM_REL32
    case 20: if (S && size) memcpy(where, G(S), size); break;   // R_ARM_COPY
    case 21: case 22: *where = S; break;           // GLOB_DAT, JUMP_SLOT
    case 23: *where += GA(lib->base); break;       // RELATIVE
    case 17: case 18: case 19: tls_reloc32(lib, type, where, S, in); break;   // TLS_DTPMOD32, DTPOFF32, TPOFF32
    default: fatal("%s: relocation type %u not supported", lib->name, type);
  }
}
static void relocate(Lib *lib, uint32_t rel, uint32_t relsz) {
  for (uint32_t i = 0; i < relsz / 8; i++) {
    Rel *r = (Rel *)(lib->base + rel) + i;
    reloc32(lib, r->offset, r->info, 0, 0);
  }
}
// DT_RELR: packed relative relocations
static void relocate_relr(Lib *lib, uint32_t relr, uint32_t sz) {
  uint32_t *where = NULL;
  for (uint32_t i = 0; i < sz / 4; i++) {
    uint32_t e = ((uint32_t *)(lib->base + relr))[i];
    if (!(e & 1)) { where = (uint32_t *)(lib->base + e); *where++ += GA(lib->base); }
    else {
      if (!where) fatal("%s: a RELR bitmap without an address", lib->name);
      for (uint32_t k = 0, bits = e >> 1; bits; k++, bits >>= 1) if (bits & 1) where[k] += GA(lib->base);
      where += 31;
    }
  }
}

static void needed_first(const uint8_t *file, size_t len);

static int elf64_load(const char *name, const uint8_t *file, size_t len);
/** load and link one library (and the libraries it needs that the APK has); returns its index */
int elf_load_named(const char *name, const uint8_t *file, size_t len) {
  for (int i = 0; i < nlibs; i++) if (!strcmp(libs[i].name, name)) return i;
  const Ehdr *eh = (const Ehdr *)file;
  if (len < sizeof(Ehdr) || memcmp(eh->ident, "\177ELF", 4)) fatal("%s: not an ELF file", name);
  if (emu_a64) {
    if (eh->ident[4] != 2 || eh->machine != 183) fatal("%s: not an AArch64 library (class %u, machine %u): this page runs arm64-v8a code", name, eh->ident[4], eh->machine);
    return elf64_load(name, file, len);
  }
  if (eh->ident[4] != 1 || eh->machine != 40) fatal("%s: not a 32-bit ARM library (machine %u): this page runs armeabi(-v7a) code", name, eh->machine);
  needed_first(file, len);
  if (nlibs == MAX_LIBS) fatal("too many native libraries");
  Lib *lib = &libs[nlibs];
  memset(lib, 0, sizeof *lib);
  snprintf(lib->name, sizeof lib->name, "%s", name);
  const Phdr *ph = (const Phdr *)(file + eh->phoff);
  uint32_t end = 0, dyn = 0;
  for (int i = 0; i < eh->phnum; i++) {
    if (ph[i].type == 1 && ph[i].vaddr + ph[i].memsz > end) end = ph[i].vaddr + ph[i].memsz;
    if (ph[i].type == 2) dyn = ph[i].vaddr;
    if (ph[i].type == 0x70000001) { lib->exidx = ph[i].vaddr; lib->exidx_sz = ph[i].memsz; }
    if (ph[i].type == 7) { lib->tls_image = ph[i].vaddr; lib->tls_filesz = ph[i].filesz; lib->tls_memsz = ph[i].memsz; lib->tls_align = ph[i].align; }
  }
  lib->size = (end + 0xFFF) & ~0xFFFu;
  lib->base = aligned_alloc(4096, lib->size);
  memset(lib->base, 0, lib->size);
  for (int i = 0; i < eh->phnum; i++)
    if (ph[i].type == 1) memcpy(lib->base + ph[i].vaddr, file + ph[i].offset, ph[i].filesz);

  uint32_t rel = 0, relsz = 0, jmprel = 0, pltrelsz = 0, relr = 0, relrsz = 0, aps = 0;
  for (Dyn *d = (Dyn *)(lib->base + dyn); d->tag; d++) {
    switch ((uint32_t)d->tag) {
      case 4: lib->hash = d->val; break;
      case 0x6ffffef5: lib->gnu_hash = d->val; break;
      case 5: lib->dynstr = d->val; break;
      case 6: lib->dynsym = d->val; break;
      case 17: rel = d->val; break;
      case 18: relsz = d->val; break;
      case 23: jmprel = d->val; break;
      case 2: pltrelsz = d->val; break;
      case 12: lib->init = d->val; break;
      case 25: lib->init_array = d->val; break;
      case 27: lib->init_array_sz = d->val; break;
      case 36: case 0x6fffe000: relr = d->val; break;   // DT_RELR (and the Android pre-standard tag)
      case 35: case 0x6fffe001: relrsz = d->val; break;
      case 0x6000000f: aps = d->val; break;   // DT_ANDROID_REL: packed (APS2)
      case 0x60000011: fatal("%s: packed RELA relocations in an ARM library", name);
      case 7: fatal("%s: RELA relocations are not supported on ARM", name);
    }
  }
  if (lib->hash) lib->nsyms = ((uint32_t *)(lib->base + lib->hash))[1];
  else if (lib->gnu_hash) lib->nsyms = gnu_nsyms(lib);
  if (lib->tls_memsz) { extern int elf64_tls_register(Lib *lib); lib->tls_module = elf64_tls_register(lib); }
  nlibs++;
  if (nlibs == 1) game = *lib;
  relocate(lib, rel, relsz);
  if (aps) unpack_aps2(lib, lib->base + aps, 0, reloc32);
  relocate(lib, jmprel, pltrelsz);
  if (relr) relocate_relr(lib, relr, relrsz);
  { extern void elf64_tls_init_threads(Lib *lib); elf64_tls_init_threads(lib); }
  if (!emu_a64) softfloat_hooks(lib);   // (ARM code's libgcc helpers; AArch64 has hardware floating point)
  logf_("loaded %s: %u bytes at %p, %u symbols", name, lib->size, lib->base, lib->nsyms);
  return nlibs - 1;
}

/** DT_NEEDED entries the APK has (not platform libraries): load them before the library that needs them */
static void needed_first(const uint8_t *file, size_t len) {
  const Ehdr *eh = (const Ehdr *)file;
  const Phdr *ph = (const Phdr *)(file + eh->phoff);
  const Dyn *dyn = NULL;
  uint32_t strtab_vaddr = 0;
  for (int i = 0; i < eh->phnum; i++) if (ph[i].type == 2) dyn = (const Dyn *)(file + ph[i].offset);
  if (!dyn) return;
  for (const Dyn *d = dyn; d->tag; d++) if (d->tag == 5) strtab_vaddr = d->val;
  // the string table's file offset: find the PT_LOAD that maps it
  uint32_t strtab = 0;
  for (int i = 0; i < eh->phnum; i++)
    if (ph[i].type == 1 && strtab_vaddr >= ph[i].vaddr && strtab_vaddr < ph[i].vaddr + ph[i].filesz)
      strtab = strtab_vaddr - ph[i].vaddr + ph[i].offset;
  if (!strtab) return;
  for (const Dyn *d = dyn; d->tag; d++) {
    if (d->tag != 1) continue;
    const char *n = (const char *)(file + strtab + d->val);
    if (is_system(n)) continue;
    int known = 0;
    for (int i = 0; i < nlibs; i++) if (!strcmp(libs[i].name, n)) known = 1;
    if (known) continue;
    uint32_t l = 0, p = js_need_library(n, &l);
    if (!p) { logf_("needed library %s is not in the APK (its symbols stay unresolved)", n); continue; }
    elf_load_named(n, G(p), l);
  }
}

static void call_init(Lib *lib, Cpu *cpu) {
  if (lib->init) guest_call(cpu, GA(lib->base) + lib->init, 0, NULL);
  if (lib->is64) {
    uint64_t *arr = (uint64_t *)(lib->base + lib->init_array);
    for (uint32_t i = 0; i < lib->init_array_sz / 8; i++) {
      if (arr[i] == 0 || arr[i] == ~0ull) continue;
      guest_call(cpu, (uint32_t)arr[i], 0, NULL);
    }
    return;
  }
  uint32_t *arr = (uint32_t *)(lib->base + lib->init_array);
  for (uint32_t i = 0; i < lib->init_array_sz / 4; i++) {
    if (arr[i] == 0 || arr[i] == 0xFFFFFFFFu) continue;
    guest_call(cpu, arr[i], 0, NULL);
  }
}
/** run the constructors of every library loaded since the last call, dependencies first */
void elf_init_pending(Cpu *cpu) {
  for (int i = 0; i < nlibs; i++) {
    if (libs[i].inited) continue;
    libs[i].inited = 1;
    call_init(&libs[i], cpu);
  }
}
void elf_init(Lib *lib, Cpu *cpu) { call_init(lib, cpu); }

// ---- ELF64 (AArch64) libraries
extern uint64_t elf64_tls_reloc(Lib *lib, uint32_t type, uint64_t *where, uint64_t S, Lib *def_lib, int64_t addend);
// a symbol's address for a relocation: the host's, another library's, the library's own; weak undefined is 0
static uint64_t resolve64(Lib *lib, uint32_t si, uint64_t *size, Lib **in_lib) {
  Sym64 *s = &((Sym64 *)(lib->base + lib->dynsym))[si];
  const char *name = (const char *)lib->base + lib->dynstr + s->name;
  int is_data = 0;
  *in_lib = lib;
  if ((s->info & 15) != 6) {   // (TLS symbols resolve in their library)
    uint32_t host = host_import(name, &is_data);
    if (host) { *in_lib = NULL; return host; }
  }
  if (s->shndx) { *size = s->size; return (s->info & 15) == 6 ? s->value : GA(lib->base) + s->value; }
  for (int k = 0; k < nlibs; k++) {
    if (&libs[k] == lib) continue;
    uint32_t i = lib_lookup(&libs[k], name);
    if (!i) continue;
    Sym64 *d = (Sym64 *)(libs[k].base + libs[k].dynsym) + i;
    *size = d->size; *in_lib = &libs[k];
    return (d->info & 15) == 6 ? d->value : GA(libs[k].base) + d->value;
  }
  if ((s->info >> 4) == 2) return 0;   // weak undefined
  logf_("%s: unresolved symbol %s", lib->name, name);   // calling it reports its name and fails (ENOSYS)
  host_declare(name);
  *in_lib = NULL;
  return host_import(name, &is_data);
}
static void reloc64(Lib *lib, uint64_t offset, uint64_t info, int64_t addend, int has_addend) {
  uint32_t type = (uint32_t)info, si = (uint32_t)(info >> 32);
  uint64_t *where = (uint64_t *)(lib->base + offset);
  uint64_t S = 0, size = 0, base = GA(lib->base);
  Lib *def = lib;
  (void)has_addend;
  if (type == 1027) { *where = base + (uint64_t)addend; return; }   // R_AARCH64_RELATIVE (the common case first)
  if (si) S = resolve64(lib, si, &size, &def);
  switch (type) {
    case 0: return;
    case 257: case 1025: case 1026: *where = S + (uint64_t)addend; return;   // ABS64, GLOB_DAT, JUMP_SLOT
    case 260: *(uint32_t *)where = (uint32_t)(S + (uint64_t)addend); return; // ABS32
    case 1024: if (S && size) memcpy(where, G((uint32_t)S), size); return;   // COPY
    case 1032: {   // IRELATIVE: the resolver's answer
      extern Thread *main_thread;
      uint64_t a[1] = {0};
      *where = guest_call64(&main_thread->cpu, base + (uint64_t)addend, 1, a, "i");
      return;
    }
    case 1028: case 1029: case 1030: case 1031:   // TLS_DTPMOD64, TLS_DTPREL64, TLS_TPREL64, TLSDESC
      elf64_tls_reloc(lib, type, where, S, def, addend);
      return;
    default: fatal("%s: relocation type %u not supported", lib->name, type);
  }
}
static void relocate64(Lib *lib, uint32_t rela, uint32_t sz) {
  for (uint32_t i = 0; i < sz / sizeof(Rela64); i++) {
    Rela64 *r = (Rela64 *)(lib->base + rela) + i;
    reloc64(lib, r->offset, r->info, r->addend, 1);
  }
}
static void relocate_relr64(Lib *lib, uint32_t relr, uint32_t sz) {
  uint64_t *where = NULL, base = GA(lib->base);
  for (uint32_t i = 0; i < sz / 8; i++) {
    uint64_t e = ((uint64_t *)(lib->base + relr))[i];
    if (!(e & 1)) { where = (uint64_t *)(lib->base + e); *where++ += base; }
    else {
      if (!where) fatal("%s: a RELR bitmap without an address", lib->name);
      for (uint64_t k = 0, bits = e >> 1; bits; k++, bits >>= 1) if (bits & 1) where[k] += base;
      where += 63;
    }
  }
}
static void needed_first64(const uint8_t *file, size_t len) {
  const Ehdr64 *eh = (const Ehdr64 *)file;
  const Phdr64 *ph = (const Phdr64 *)(file + eh->phoff);
  const Dyn64 *dyn = NULL;
  uint64_t strtab_vaddr = 0, strtab = 0;
  for (int i = 0; i < eh->phnum; i++) if (ph[i].type == 2) dyn = (const Dyn64 *)(file + ph[i].offset);
  if (!dyn) return;
  for (const Dyn64 *d = dyn; d->tag; d++) if (d->tag == 5) strtab_vaddr = d->val;
  for (int i = 0; i < eh->phnum; i++)
    if (ph[i].type == 1 && strtab_vaddr >= ph[i].vaddr && strtab_vaddr < ph[i].vaddr + ph[i].filesz)
      strtab = strtab_vaddr - ph[i].vaddr + ph[i].offset;
  if (!strtab || strtab >= len) return;
  for (const Dyn64 *d = dyn; d->tag; d++) {
    if (d->tag != 1) continue;
    const char *n = (const char *)(file + strtab + d->val);
    if (is_system(n)) continue;
    int known = 0;
    for (int i = 0; i < nlibs; i++) if (!strcmp(libs[i].name, n)) known = 1;
    if (known) continue;
    uint32_t l = 0, p = js_need_library(n, &l);
    if (!p) { logf_("needed library %s is not in the APK (its symbols stay unresolved)", n); continue; }
    elf_load_named(n, G(p), l);
  }
}
static int elf64_load(const char *name, const uint8_t *file, size_t len) {
  const Ehdr64 *eh = (const Ehdr64 *)file;
  if (len < sizeof(Ehdr64)) fatal("%s: not an ELF file", name);
  needed_first64(file, len);
  if (nlibs == MAX_LIBS) fatal("too many native libraries");
  Lib *lib = &libs[nlibs];
  memset(lib, 0, sizeof *lib);
  snprintf(lib->name, sizeof lib->name, "%s", name);
  lib->is64 = 1;
  const Phdr64 *ph = (const Phdr64 *)(file + eh->phoff);
  uint64_t end = 0, dyn = 0, align = 4096;
  for (int i = 0; i < eh->phnum; i++) {
    if (ph[i].type == 1) { if (ph[i].vaddr + ph[i].memsz > end) end = ph[i].vaddr + ph[i].memsz; if (ph[i].align > align) align = ph[i].align; }
    if (ph[i].type == 2) dyn = ph[i].vaddr;
    if (ph[i].type == 7) { lib->tls_image = (uint32_t)ph[i].vaddr; lib->tls_filesz = (uint32_t)ph[i].filesz; lib->tls_memsz = (uint32_t)ph[i].memsz; lib->tls_align = (uint32_t)ph[i].align; }
  }
  if (align > 65536) align = 65536;
  lib->size = (uint32_t)((end + 0xFFF) & ~0xFFFull);
  lib->base = aligned_alloc(align, lib->size);
  if (!lib->base) fatal("%s: out of memory (%u bytes)", name, lib->size);
  memset(lib->base, 0, lib->size);
  for (int i = 0; i < eh->phnum; i++)
    if (ph[i].type == 1) memcpy(lib->base + ph[i].vaddr, file + ph[i].offset, ph[i].filesz);
  // the program headers, as dl_iterate_phdr shows them: in the first segment when it maps them, else a copy
  lib->phnum = eh->phnum;
  lib->phoff = (uint32_t)eh->phoff;
  if (eh->phoff + (uint64_t)eh->phnum * sizeof(Phdr64) > lib->size) {
    void *copy = malloc((size_t)eh->phnum * sizeof(Phdr64));
    memcpy(copy, ph, (size_t)eh->phnum * sizeof(Phdr64));
    lib->phoff = GA(copy) - GA(lib->base);
  }
  uint64_t rela = 0, relasz = 0, jmprel = 0, pltrelsz = 0, relr = 0, relrsz = 0, aps = 0;
  for (Dyn64 *d = (Dyn64 *)(lib->base + dyn); d->tag; d++) {
    switch ((uint64_t)d->tag) {
      case 4: lib->hash = (uint32_t)d->val; break;
      case 0x6ffffef5: lib->gnu_hash = (uint32_t)d->val; break;
      case 5: lib->dynstr = (uint32_t)d->val; break;
      case 6: lib->dynsym = (uint32_t)d->val; break;
      case 7: rela = d->val; break;
      case 8: relasz = d->val; break;
      case 23: jmprel = d->val; break;
      case 2: pltrelsz = d->val; break;
      case 12: lib->init = (uint32_t)d->val; break;
      case 25: lib->init_array = (uint32_t)d->val; break;
      case 27: lib->init_array_sz = (uint32_t)d->val; break;
      case 36: case 0x6fffe000: relr = d->val; break;
      case 35: case 0x6fffe001: relrsz = d->val; break;
      case 0x60000011: aps = d->val; break;   // DT_ANDROID_RELA
      case 0x6000000f: fatal("%s: packed REL relocations in an AArch64 library", name);
    }
  }
  if (lib->hash) lib->nsyms = ((uint32_t *)(lib->base + lib->hash))[1];
  else if (lib->gnu_hash) lib->nsyms = gnu_nsyms(lib);
  if (lib->tls_memsz) { extern int elf64_tls_register(Lib *lib); lib->tls_module = elf64_tls_register(lib); }
  nlibs++;
  if (nlibs == 1) game = *lib;
  if (relr) relocate_relr64(lib, (uint32_t)relr, (uint32_t)relrsz);
  if (aps) unpack_aps2(lib, lib->base + aps, 1, reloc64);
  relocate64(lib, (uint32_t)rela, (uint32_t)relasz);
  relocate64(lib, (uint32_t)jmprel, (uint32_t)pltrelsz);
  { extern void elf64_tls_init_threads(Lib *lib); elf64_tls_init_threads(lib); }
  logf_("loaded %s: %u bytes at %p, %u symbols", name, lib->size, lib->base, lib->nsyms);
  return nlibs - 1;
}

// ---- thread-local storage (bionic's layout): the thread pointer (TPIDR_EL0, or ARM code's TPIDRURO) points at the
// thread's 8 TLS slots (slot 0 the pointer itself for ARM code, slot 1 the thread id, slot 5 the stack guard for
// AArch64 code), followed by the libraries' static TLS blocks at offsets fixed when each library loads
// (TPREL64, TLSDESC and TPOFF32 give a variable's offset from the thread pointer; DTPMOD/DTPREL for __tls_get_addr).
// Every thread's area has room for TLS_STATIC bytes; a library loaded later is initialized in every thread.
#define TLS_STATIC (128u << 10)
#define TLS_TCB 64u
static uint32_t tls_end = TLS_TCB;   // the static TLS offsets used so far (from the thread pointer)
static uint32_t tls_tpoff[MAX_LIBS + 1];
static Lib *tls_lib[MAX_LIBS + 1];
static int tls_nmods, tlsdesc_hook;
static void tls_init_module(uint32_t tp, int m) {
  Lib *l = tls_lib[m];
  uint8_t *p = G(tp + tls_tpoff[m]);
  memcpy(p, l->base + l->tls_image, l->tls_filesz);
  memset(p + l->tls_filesz, 0, l->tls_memsz - l->tls_filesz);
}
uint32_t elf_tls_area(Thread *t) {
  uint8_t *a = aligned_alloc(64, 64 + TLS_TCB + TLS_STATIC);
  if (!a) fatal("out of memory for a thread's TLS");
  memset(a, 0, 64 + TLS_TCB + TLS_STATIC);
  uint32_t tp = GA(a) + 64;   // (slots -2 and -1 below it)
  if (emu_a64) {
    uint64_t *slot = G(tp);
    slot[1] = t ? (uint64_t)t->id : 0;
    slot[5] = 0x5A17C0DEF00DCAFEull;   // TLS_SLOT_STACK_GUARD
  } else {
    uint32_t *slot = G(tp);
    slot[0] = tp;   // TLS_SLOT_SELF
    slot[1] = t ? (uint32_t)t->id : 0;
  }
  for (int m = 1; m <= tls_nmods; m++) tls_init_module(tp, m);
  return tp;
}
static void tls_init_in_thread(Thread *t, void *arg) { if (t->tp) tls_init_module(t->tp, (int)(intptr_t)arg); }
/** a library's TLS block in the threads that exist: after its relocations, which may change the template (a
 *  thread-local pointer to a global) */
void elf64_tls_init_threads(Lib *lib) { if (lib->tls_module) host_each_thread(tls_init_in_thread, (void *)(intptr_t)lib->tls_module); }
/** a module number and a static TLS offset for a library with PT_TLS (before its relocations, which use them) */
int elf64_tls_register(Lib *lib) {
  uint32_t al = lib->tls_align ? lib->tls_align : 1;
  if (al > 64) fatal("%s: TLS alignment %u is not supported", lib->name, al);
  uint32_t off = (tls_end + al - 1) & ~(al - 1);
  if (off + lib->tls_memsz > TLS_TCB + TLS_STATIC) fatal("%s: too much thread-local storage (%u bytes)", lib->name, lib->tls_memsz);
  tls_end = off + lib->tls_memsz;
  int m = ++tls_nmods;
  tls_tpoff[m] = off; tls_lib[m] = lib;
  return m;
}
/* ARM code's TLS relocations (REL: the addend is in place): a module number, an offset in its block, or an offset
 * from the thread pointer; a DTPMOD32 without a symbol is the library's own */
static uint32_t tls_reloc32(Lib *lib, uint32_t type, uint32_t *where, uint32_t S, Lib *def) {
  Lib *d = def ? def : lib;
  if (!d->tls_module) fatal("%s: a TLS relocation against %s, which has no TLS segment", lib->name, d->name);
  if (type == 17) *where = (uint32_t)d->tls_module;
  else if (type == 18) *where += S;
  else *where += tls_tpoff[d->tls_module] + S;
  return 0;
}
uint64_t elf64_tls_reloc(Lib *lib, uint32_t type, uint64_t *where, uint64_t S, Lib *def, int64_t addend) {
  Lib *d = def ? def : lib;
  if (!d->tls_module) fatal("%s: a TLS relocation against %s, which has no TLS segment", lib->name, d->name);
  uint64_t tpoff = tls_tpoff[d->tls_module] + S + (uint64_t)addend;
  switch (type) {
    case 1028: *where = (uint64_t)d->tls_module; break;             // TLS_DTPMOD64
    case 1029: *where = S + (uint64_t)addend; break;                 // TLS_DTPREL64
    case 1030: *where = tpoff; break;                                // TLS_TPREL64
    default: where[0] = hook_stub_address(tlsdesc_hook); where[1] = tpoff; break;   // TLSDESC: a resolver that returns the offset
  }
  return 0;
}
// the TLSDESC resolver: X0 = the descriptor; returns its offset (and changes no other register)
static void h_tlsdesc(Cpu *c) { c->x[0] = *(uint64_t *)G((uint32_t)c->x[0] + 8); }
static void h_tls_get_addr(Cpu *c) {   // __tls_get_addr(tls_index {module, offset}: words of the pointer size)
  uint32_t ti = arg(c, 0);
  uint64_t m = rdp(ti), off = rdp(ti + PSZ);
  uint32_t tp = c->a64 ? (c->thread ? c->thread->tp : (uint32_t)c->tpidr) : c->tls;
  if (!m || m > (uint64_t)tls_nmods) fatal("__tls_get_addr: module %llu", (unsigned long long)m);
  retp(c, tp + tls_tpoff[m] + off);
}
// ARM's __aeabi_read_tp: the thread pointer in r0, no other register changed
static void h_aeabi_read_tp(Cpu *c) { c->r[0] = c->tls; }

// ---- libdl for the guest
// Handles are bionic soinfo structures (the Android 2.3-4.x layout): some libraries read them, e.g. linkers of their
// own (Unity 3) that look symbols up in the hash tables of the library a handle names. The platform libraries share
// one symbol table made from the host's imports.
#define SOINFO_SIZE 0x200
enum { SI_NAME = 0, SI_PHDR = 0x80, SI_PHNUM = 0x84, SI_BASE = 0x8c, SI_SIZE = 0x90, SI_DYNAMIC = 0x98, SI_NEXT = 0xa4,
  SI_FLAGS = 0xa8, SI_STRTAB = 0xac, SI_SYMTAB = 0xb0, SI_NBUCKET = 0xb4, SI_NCHAIN = 0xb8, SI_BUCKET = 0xbc, SI_CHAIN = 0xc0,
  SI_REFCOUNT = 0x174 };
static uint32_t lib_soinfo[MAX_LIBS];
typedef struct { char name[32]; uint32_t si; } SysHandle;
static SysHandle sys_handles[32];
static int nsys;
static uint32_t sys_strtab, sys_symtab, sys_nsyms, sys_bucket, sys_chain, sys_nbucket;

static uint32_t elf_hash(const char *name) {
  uint32_t h = 0, g;
  for (const unsigned char *p = (const unsigned char *)name; *p; p++) {
    h = (h << 4) + *p;
    g = h & 0xf0000000u;
    h ^= g >> 24;
    h &= ~g;
  }
  return h;
}
// SysV hash table for nsyms symbols
static void sysv_hash(const Sym *syms, uint32_t nsyms, const char *strtab, uint32_t *nbucket, uint32_t *bucket, uint32_t *chain) {
  uint32_t nb = nsyms / 2 + 1;
  uint32_t *b = calloc(nb, 4), *ch = calloc(nsyms, 4);
  for (uint32_t i = 1; i < nsyms; i++) {
    uint32_t h = elf_hash(strtab + syms[i].name) % nb;
    ch[i] = b[h];
    b[h] = i;
  }
  *nbucket = nb; *bucket = GA(b); *chain = GA(ch);
}
static void sys_table(void) {
  if (sys_symtab) return;
  uint32_t n = 1, strsz = 1;
  const char *name; int is_data;
  for (int i = 0; host_import_at(i, &name, &is_data); i++) { n++; strsz += strlen(name) + 1; }
  Sym *syms = calloc(n, sizeof(Sym));
  char *str = calloc(strsz, 1);
  uint32_t k = 1, at = 1;
  for (int i = 0; ; i++) {
    uint32_t a = host_import_at(i, &name, &is_data);
    if (!a) break;
    syms[k].name = at; syms[k].value = a; syms[k].info = is_data ? 0x11 : 0x12; syms[k].shndx = 1;
    strcpy(str + at, name); at += strlen(name) + 1; k++;
  }
  sys_nsyms = k;
  sys_strtab = GA(str); sys_symtab = GA(syms);
  sysv_hash(syms, k, str, &sys_nbucket, &sys_bucket, &sys_chain);
}
static uint32_t new_soinfo(const char *name) {
  uint8_t *si = calloc(1, SOINFO_SIZE);
  snprintf((char *)si, 128, "%s", name);
  *(uint32_t *)(si + SI_FLAGS) = 1;   // FLAG_LINKED
  *(uint32_t *)(si + SI_REFCOUNT) = 1;
  return GA(si);
}
static uint32_t system_handle(const char *n) {
  for (int i = 0; i < nsys; i++) if (!strcmp(sys_handles[i].name, n)) return sys_handles[i].si;
  uint32_t si = new_soinfo(n);
  uint8_t *p = G(si);
  if (emu_a64) {   // (64-bit Android's handles are opaque: only the name)
    if (nsys < 32) { snprintf(sys_handles[nsys].name, sizeof sys_handles[nsys].name, "%s", n); sys_handles[nsys++].si = si; }
    return si;
  }
  sys_table();
  *(uint32_t *)(p + SI_STRTAB) = sys_strtab; *(uint32_t *)(p + SI_SYMTAB) = sys_symtab;
  *(uint32_t *)(p + SI_NBUCKET) = sys_nbucket; *(uint32_t *)(p + SI_NCHAIN) = sys_nsyms;
  *(uint32_t *)(p + SI_BUCKET) = sys_bucket; *(uint32_t *)(p + SI_CHAIN) = sys_chain;
  if (nsys < 32) { snprintf(sys_handles[nsys].name, sizeof sys_handles[nsys].name, "%s", n); sys_handles[nsys++].si = si; }
  return si;
}
static uint32_t lib_handle(int i) {
  if (lib_soinfo[i]) return lib_soinfo[i];
  Lib *lib = &libs[i];
  uint32_t si = new_soinfo(lib->name), base = GA(lib->base);
  uint8_t *p = G(si);
  if (lib->is64) return lib_soinfo[i] = si;   // (64-bit Android's handles are opaque: only the name)
  const Ehdr *eh = (const Ehdr *)lib->base;
  *(uint32_t *)(p + SI_PHDR) = base + eh->phoff; *(uint32_t *)(p + SI_PHNUM) = eh->phnum;
  *(uint32_t *)(p + SI_BASE) = base; *(uint32_t *)(p + SI_SIZE) = lib->size;
  *(uint32_t *)(p + SI_STRTAB) = base + lib->dynstr; *(uint32_t *)(p + SI_SYMTAB) = base + lib->dynsym;
  uint32_t nb, b, ch;
  if (lib->hash) {
    const uint32_t *h = (const uint32_t *)(lib->base + lib->hash);
    nb = h[0]; b = base + lib->hash + 8; ch = b + 4 * nb;
    *(uint32_t *)(p + SI_NCHAIN) = h[1];
  } else {
    sysv_hash((const Sym *)(lib->base + lib->dynsym), lib->nsyms, (const char *)lib->base + lib->dynstr, &nb, &b, &ch);
    *(uint32_t *)(p + SI_NCHAIN) = lib->nsyms;
  }
  *(uint32_t *)(p + SI_NBUCKET) = nb; *(uint32_t *)(p + SI_BUCKET) = b; *(uint32_t *)(p + SI_CHAIN) = ch;
  return lib_soinfo[i] = si;
}
static int handle_lib(uint32_t h) {
  for (int i = 0; i < nlibs; i++) if (lib_soinfo[i] && lib_soinfo[i] == h) return i;
  return -1;
}

static uint32_t dl_error;
static void h_dlopen(Cpu *c) {
  const char *path = G(arg(c, 0));
  if (!path) { ret32(c, system_handle("libc.so")); return; }   // the "global" handle
  const char *n = strrchr(path, '/') ? strrchr(path, '/') + 1 : path;
  for (int i = 0; i < nlibs; i++) if (!strcmp(libs[i].name, n)) { ret32(c, lib_handle(i)); return; }
  if (is_system(n) || !strncmp(n, "libc.so", 7) || !strncmp(n, "libm.so", 7)) { ret32(c, system_handle(n)); return; }
  if (strchr(path, '/')) {   // a file the app wrote or extracted (e.g. from its assets)
    FILE *f = fopen(path, "rb");
    if (f) {
      fseek(f, 0, SEEK_END);
      long len = ftell(f);
      fseek(f, 0, SEEK_SET);
      uint8_t *buf = len > 0 ? malloc(len) : NULL;
      size_t got = buf ? fread(buf, 1, len, f) : 0;
      fclose(f);
      if (buf && got == (size_t)len && len > 52 && !memcmp(buf, "\177ELF", 4)
          && (emu_a64 ? buf[4] != 2 || *(uint16_t *)(buf + 18) != 183 : buf[4] != 1 || *(uint16_t *)(buf + 18) != 40)) {
        static char msg[160];   // (an app trying its libraries for each ABI in turn)
        snprintf(msg, sizeof msg, "dlopen failed: \"%s\" is %s, not %s", path, buf[4] == 2 ? "64-bit" : "32-bit", emu_a64 ? "AArch64" : "32-bit ARM");
        dl_error = GA(msg);
        free(buf);
        ret32(c, 0);
        return;
      }
      if (buf && got == (size_t)len && len > 52 && !memcmp(buf, "\177ELF", 4)) {
        int i = elf_load_named(n, buf, len);
        free(buf);
        elf_init_pending(c);
        ret32(c, lib_handle(i));
        return;
      }
      free(buf);
    }
  }
  uint32_t l = 0, p = js_need_library(n, &l);
  if (!p) { static char msg[128]; snprintf(msg, sizeof msg, "dlopen failed: library \"%s\" not found", n); dl_error = GA(msg); ret32(c, 0); return; }
  int i = elf_load_named(n, G(p), l);
  elf_init_pending(c);
  ret32(c, lib_handle(i));
}
static void h_dlsym(Cpu *c) {
  uint32_t h = arg(c, 0);
  const char *name = G(arg(c, 1));
  int is_data = 0;
  int li = handle_lib(h);
  uint32_t a = li >= 0 ? elf_sym(&libs[li], name) : 0;   // the library's own definition first
  if (!a) a = host_import(name, &is_data);
  if (!a) a = elf_sym_any(name);
  if (!a) { static char msg[160]; snprintf(msg, sizeof msg, "undefined symbol: %s", name); dl_error = GA(msg); }
  ret32(c, a);
}
static void h_dlclose(Cpu *c) { ret32(c, 0); }
static void h_dlerror(Cpu *c) { ret32(c, dl_error); dl_error = 0; }
static void h_dladdr(Cpu *c) {
  uint32_t addr = arg(c, 0), info = arg(c, 1);
  Lib *lib = elf_lib_at(addr);
  if (!lib || !info) { ret32(c, 0); return; }
  // Dl_info {dli_fname, dli_fbase, dli_sname, dli_saddr}: pointers
  wrp(info, GA(lib->name)); wrp(info + PSZ, GA(lib->base)); wrp(info + 2 * PSZ, 0); wrp(info + 3 * PSZ, 0);
  ret32(c, 1);
}
// dl_iterate_phdr(callback, data): callback(struct dl_phdr_info *, size, data) for each library, until one returns
// nonzero. dl_phdr_info: {addr, name, phdr, u16 phnum, then u64 adds, subs, size_t tls_modid, void *tls_data} with
// pointer-sized addr/name/phdr (unwinders find .eh_frame_hdr and .ARM.exidx through it)
static void h_dl_iterate_phdr(Cpu *c) {
  uint32_t cb = arg(c, 0), data = arg(c, 1);
  uint32_t size = emu_a64 ? 64 : 40;
  uint8_t *info = calloc(1, 64);
  uint32_t r = 0;
  for (int i = 0; i < nlibs && !r; i++) {
    Lib *lib = &libs[i];
    uint32_t phdr, phnum;
    if (lib->is64) { phdr = GA(lib->base) + lib->phoff; phnum = lib->phnum; }
    else {
      const Ehdr *eh = (const Ehdr *)lib->base;
      if (memcmp(eh, "\177ELF", 4)) continue;
      phdr = GA(lib->base) + eh->phoff; phnum = eh->phnum;
    }
    memset(info, 0, 64);
    uint32_t g = GA(info);
    wrp(g, GA(lib->base)); wrp(g + PSZ, GA(lib->name)); wrp(g + 2 * PSZ, phdr);
    *(uint16_t *)(info + 3 * PSZ) = (uint16_t)phnum;
    uint32_t after = emu_a64 ? 32 : 16;   // adds, subs, tls_modid, tls_data
    *(uint64_t *)(info + after) = (uint64_t)nlibs; *(uint64_t *)(info + after + 8) = 0;
    wrp(g + after + 16, (uint64_t)lib->tls_module);
    if (c->a64) { uint64_t a[3] = {g, size, data}; r = (uint32_t)guest_call64(c, cb, 3, a, "iii"); }
    else { uint32_t a[3] = {g, size, data}; r = guest_call(c, cb, 3, a); }
  }
  free(info);
  ret32(c, r);
}
void elf_host_init(void) {
  if (emu_a64) tlsdesc_hook = hook_register("TLSDESC resolver", h_tlsdesc);
  else host_add_fn("__aeabi_read_tp", h_aeabi_read_tp);
  host_add_fn("__tls_get_addr", h_tls_get_addr);
  host_add_fn("dlopen", h_dlopen);
  host_add_fn("dlsym", h_dlsym);
  host_add_fn("dlclose", h_dlclose);
  host_add_fn("dlerror", h_dlerror);
  host_add_fn("dladdr", h_dladdr);
  host_add_fn("dl_iterate_phdr", h_dl_iterate_phdr);
}
