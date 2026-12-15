// The NDK's media library (libmediandk: AMediaFormat, AMediaCodec, AMediaExtractor, AMediaMuxer, AMediaDataSource,
// AMediaCrypto, AMediaDrm) for the apk2web emulator, over Java's media classes through a2w.NativeBridge (na*:
// naFormat, naCodec*, naExtractor*, naMuxer*, naCrypto, naDrm*). Included by android.c (it shares its JNI state).
//
// Formats are native key-value tables, as AMessage is, converted when they cross to Java. A codec's buffers are
// native copies: an input buffer's bytes go to Java's buffer when it is queued, an output buffer's come from Java's
// when the app first asks for it. Work that may wait on the page (finding and starting a codec, opening a source,
// writing a muxer's file) runs on a Java thread of its own while the caller polls it (code called from native code
// cannot wait); waits with a timeout (dequeueing buffers) poll Java without waiting. Sources the app hands over as
// fds or its own data sources are read here and go to Java as bytes. A muxer writes a file of the app's cache and
// copies it to the app's fd when it stops. DRM is what Java's MediaDrm supports (ClearKey).
#include <media/NdkMediaFormat.h>
#include <media/NdkMediaCodec.h>
#include <media/NdkMediaExtractor.h>
#include <media/NdkMediaMuxer.h>
#include <media/NdkMediaDataSource.h>
#include <media/NdkMediaCrypto.h>
#include <media/NdkMediaDrm.h>
#include "media_keys.inc"

static jmethodID m_laterState, m_laterResult, m_fmtNew, m_fmtOf, m_codecNew, m_codecConfigure, m_codecLater, m_codecOp, m_codecQueue, m_codecQueueSecure,
    m_codecDequeueOut, m_codecOutput, m_codecObj, m_exNew, m_exSource, m_exOp, m_exObj, m_muxNew, m_muxOp, m_muxAdd, m_muxWrite, m_muxStop, m_crypto,
    m_drmSupported, m_drmNew, m_drm;
static jclass c_integer;
static jmethodID m_intValue;
static void media_init(JNIEnv *e) {
#define M(v, n, s) v = (*e)->GetStaticMethodID(e, bridge, n, s); jcheck(e)
  M(m_laterState, "naLaterState", "(Ljava/lang/Object;)I");
  M(m_laterResult, "naLaterResult", "(Ljava/lang/Object;)Ljava/lang/Object;");
  M(m_fmtNew, "naFormat", "([Ljava/lang/String;[I[J[Ljava/lang/Object;)Ljava/lang/Object;");
  M(m_fmtOf, "naFormatOf", "(Ljava/lang/Object;)[Ljava/lang/Object;");
  M(m_codecNew, "naCodecNew", "(Ljava/lang/String;I)Ljava/lang/Object;");
  M(m_codecConfigure, "naCodecConfigure", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;I)Ljava/lang/Object;");
  M(m_codecLater, "naCodecLater", "(Ljava/lang/Object;I)Ljava/lang/Object;");
  M(m_codecOp, "naCodecOp", "(Ljava/lang/Object;IIJ)I");
  M(m_codecQueue, "naCodecQueue", "(Ljava/lang/Object;I[BIJI)I");
  M(m_codecQueueSecure, "naCodecQueueSecure", "(Ljava/lang/Object;I[BI[I[I[B[BIIIJI)I");
  M(m_codecDequeueOut, "naCodecDequeueOut", "(Ljava/lang/Object;)[J");
  M(m_codecOutput, "naCodecOutput", "(Ljava/lang/Object;I)[B");
  M(m_codecObj, "naCodecObj", "(Ljava/lang/Object;ILjava/lang/Object;)Ljava/lang/Object;");
  M(m_exNew, "naExtractorNew", "()Ljava/lang/Object;");
  M(m_exSource, "naExtractorSource", "(Ljava/lang/Object;Ljava/lang/String;[Ljava/lang/String;[B)Ljava/lang/Object;");
  M(m_exOp, "naExtractorOp", "(Ljava/lang/Object;IJ)J");
  M(m_exObj, "naExtractorObj", "(Ljava/lang/Object;II)Ljava/lang/Object;");
  M(m_muxNew, "naMuxerNew", "(I)Ljava/lang/Object;");
  M(m_muxOp, "naMuxerOp", "(Ljava/lang/Object;IIFF)I");
  M(m_muxAdd, "naMuxerAdd", "(Ljava/lang/Object;Ljava/lang/Object;)I");
  M(m_muxWrite, "naMuxerWrite", "(Ljava/lang/Object;I[BIJ)I");
  M(m_muxStop, "naMuxerStop", "(Ljava/lang/Object;)Ljava/lang/Object;");
  M(m_crypto, "naCrypto", "([B[BI)Ljava/lang/Object;");
  M(m_drmSupported, "naDrmSupported", "([BLjava/lang/String;)I");
  M(m_drmNew, "naDrmNew", "([BI)Ljava/lang/Object;");
  M(m_drm, "naDrm", "(Ljava/lang/Object;I[B[BLjava/lang/String;ILjava/lang/Object;)[Ljava/lang/Object;");
#undef M
  jclass c = (*e)->FindClass(e, "java/lang/Integer");
  if (c) { c_integer = (jclass)(*e)->NewGlobalRef(e, c); m_intValue = (*e)->GetMethodID(e, c, "intValue", "()I"); }
  jcheck(e);
}

// ---------------------------------------------------------------------------------------------------- helpers
static int64_t mono_us(void) { struct timespec t; clock_gettime(CLOCK_MONOTONIC, &t); return (int64_t)t.tv_sec * 1000000 + t.tv_nsec / 1000; }
/* a Later's result (a local reference; 0 for none) once it is done; its status in *st */
static jobject later_wait(jobject local, media_status_t *st) {
  if (!local) { if (st) *st = AMEDIA_ERROR_UNKNOWN; return 0; }
  /* (a global reference while it waits: the one JNIEnv's local references do not outlast other threads' JNI frames) */
  jobject l = jg(local);
  int s, us = 200;
  while (!(s = (*jenv)->CallStaticIntMethod(jenv, bridge, m_laterState, l)) && !jcheck(jenv)) { usleep(us); if (us < 4000) us *= 2; }
  jobject r = s == 1 ? (*jenv)->CallStaticObjectMethod(jenv, bridge, m_laterResult, l) : 0;
  jcheck(jenv);
  jfree(&l);
  if (st) *st = s == 1 ? AMEDIA_OK : s < 0 ? (media_status_t)s : AMEDIA_ERROR_UNKNOWN;
  return r;
}
/* an Integer's value (a Java helper's status), or dflt for anything else */
static int int_of(jobject o, int dflt) {
  if (!o || !c_integer || !(*jenv)->IsInstanceOf(jenv, o, c_integer)) return dflt;
  int v = (*jenv)->CallIntMethod(jenv, o, m_intValue);
  return jcheck(jenv) ? dflt : v;
}
static jbyteArray jbytes(const void *p, size_t n) {
  jbyteArray a = (*jenv)->NewByteArray(jenv, (jsize)n);
  if (a && n) (*jenv)->SetByteArrayRegion(jenv, a, 0, (jsize)n, (const jbyte *)p);
  return a;
}
/* a Java byte[]'s bytes, malloc'd (its length in *n); 0 for null */
static uint8_t *cbytes(jobject a, size_t *n) {
  if (n) *n = 0;
  if (!a) return 0;
  jsize len = (*jenv)->GetArrayLength(jenv, (jarray)a);
  uint8_t *p = malloc(len ? (size_t)len : 1);
  if (p) (*jenv)->GetByteArrayRegion(jenv, (jbyteArray)a, 0, len, (jbyte *)p);
  if (n && p) *n = (size_t)len;
  return p;
}
static char *cstring(jobject s) {   /* a Java string, malloc'd */
  if (!s) return 0;
  const char *c = (*jenv)->GetStringUTFChars(jenv, (jstring)s, 0);
  char *d = c ? malloc(strlen(c) + 1) : 0;
  if (d) strcpy(d, c);
  if (c) (*jenv)->ReleaseStringUTFChars(jenv, (jstring)s, c);
  return d;
}
static void del(jobject o) { if (o) (*jenv)->DeleteLocalRef(jenv, o); }

// ==================================================================================================== formats
enum { F_INT32 = 1, F_INT64, F_SIZE, F_FLOAT, F_DOUBLE, F_STRING, F_BUFFER, F_RECT };
typedef struct { char *name; int type; int64_t n; double d; char *s; void *buf; size_t len; int32_t r[4]; } FEntry;
struct AMediaFormat { FEntry *e; int n, cap; char *str; };
EXPORT AMediaFormat *AMediaFormat_new(void) { return calloc(1, sizeof(AMediaFormat)); }
static void fentry_clear(FEntry *x) { free(x->s); free(x->buf); x->s = 0; x->buf = 0; x->len = 0; }
EXPORT void AMediaFormat_clear(AMediaFormat *f) {
  if (!f) return;
  for (int i = 0; i < f->n; i++) { fentry_clear(&f->e[i]); free(f->e[i].name); }
  f->n = 0;
}
EXPORT media_status_t AMediaFormat_delete(AMediaFormat *f) {
  if (!f) return AMEDIA_ERROR_INVALID_PARAMETER;
  AMediaFormat_clear(f);
  free(f->e); free(f->str); free(f);
  return AMEDIA_OK;
}
static FEntry *ffind(const AMediaFormat *f, const char *name) {
  for (int i = 0; f && name && i < f->n; i++) if (!strcmp(f->e[i].name, name)) return &f->e[i];
  return 0;
}
static FEntry *fput(AMediaFormat *f, const char *name, int type) {   /* an entry of the type, emptied */
  if (!f || !name) return 0;
  FEntry *x = ffind(f, name);
  if (!x) {
    if (f->n == f->cap) {
      int cap = f->cap ? 2 * f->cap : 16;
      FEntry *e = realloc(f->e, cap * sizeof *e);
      if (!e) return 0;
      f->e = e; f->cap = cap;
    }
    x = &f->e[f->n++];
    memset(x, 0, sizeof *x);
    x->name = malloc(strlen(name) + 1);
    if (!x->name) { f->n--; return 0; }
    strcpy(x->name, name);
  } else fentry_clear(x);
  x->type = type;
  return x;
}
EXPORT void AMediaFormat_setInt32(AMediaFormat *f, const char *name, int32_t v) { FEntry *x = fput(f, name, F_INT32); if (x) x->n = v; }
EXPORT void AMediaFormat_setInt64(AMediaFormat *f, const char *name, int64_t v) { FEntry *x = fput(f, name, F_INT64); if (x) x->n = v; }
EXPORT void AMediaFormat_setSize(AMediaFormat *f, const char *name, size_t v) { FEntry *x = fput(f, name, F_SIZE); if (x) x->n = (int64_t)v; }
EXPORT void AMediaFormat_setFloat(AMediaFormat *f, const char *name, float v) { FEntry *x = fput(f, name, F_FLOAT); if (x) x->d = v; }
EXPORT void AMediaFormat_setDouble(AMediaFormat *f, const char *name, double v) { FEntry *x = fput(f, name, F_DOUBLE); if (x) x->d = v; }
EXPORT void AMediaFormat_setString(AMediaFormat *f, const char *name, const char *v) {
  FEntry *x = v ? fput(f, name, F_STRING) : 0;
  if (x && (x->s = malloc(strlen(v) + 1))) strcpy(x->s, v);
}
EXPORT void AMediaFormat_setBuffer(AMediaFormat *f, const char *name, const void *data, size_t size) {
  FEntry *x = fput(f, name, F_BUFFER);
  if (!x) return;
  x->buf = malloc(size ? size : 1);
  if (x->buf) { if (size && data) memcpy(x->buf, data, size); x->len = size; }
}
EXPORT void AMediaFormat_setRect(AMediaFormat *f, const char *name, int32_t l, int32_t t, int32_t r, int32_t b) {
  FEntry *x = fput(f, name, F_RECT);
  if (x) { x->r[0] = l; x->r[1] = t; x->r[2] = r; x->r[3] = b; }
}
#define FGET(fn, T, TYPE, field) \
  EXPORT bool fn(AMediaFormat *f, const char *name, T *out) { \
    FEntry *x = ffind(f, name); \
    if (!x || x->type != TYPE || !out) return false; \
    *out = (T)x->field; \
    return true; \
  }
FGET(AMediaFormat_getInt32, int32_t, F_INT32, n)
FGET(AMediaFormat_getInt64, int64_t, F_INT64, n)
FGET(AMediaFormat_getSize, size_t, F_SIZE, n)
FGET(AMediaFormat_getFloat, float, F_FLOAT, d)
FGET(AMediaFormat_getDouble, double, F_DOUBLE, d)
#undef FGET
EXPORT bool AMediaFormat_getString(AMediaFormat *f, const char *name, const char **out) {
  FEntry *x = ffind(f, name);
  if (!x || x->type != F_STRING || !out) return false;
  *out = x->s;   /* (the format's, until it changes) */
  return true;
}
EXPORT bool AMediaFormat_getBuffer(AMediaFormat *f, const char *name, void **data, size_t *size) {
  FEntry *x = ffind(f, name);
  if (!x || x->type != F_BUFFER || !data || !size) return false;
  *data = x->buf; *size = x->len;
  return true;
}
EXPORT bool AMediaFormat_getRect(AMediaFormat *f, const char *name, int32_t *l, int32_t *t, int32_t *r, int32_t *b) {
  FEntry *x = ffind(f, name);
  if (!x || x->type != F_RECT) return false;
  if (l) *l = x->r[0];
  if (t) *t = x->r[1];
  if (r) *r = x->r[2];
  if (b) *b = x->r[3];
  return true;
}
EXPORT media_status_t AMediaFormat_copy(AMediaFormat *to, AMediaFormat *from) {
  if (!to || !from) return AMEDIA_ERROR_INVALID_PARAMETER;
  if (to == from) return AMEDIA_OK;
  AMediaFormat_clear(to);
  for (int i = 0; i < from->n; i++) {
    FEntry *s = &from->e[i], *x = fput(to, s->name, s->type);
    if (!x) return AMEDIA_ERROR_UNKNOWN;
    x->n = s->n; x->d = s->d; memcpy(x->r, s->r, sizeof x->r);
    if (s->s && (x->s = malloc(strlen(s->s) + 1))) strcpy(x->s, s->s);
    if (s->buf && (x->buf = malloc(s->len ? s->len : 1))) { memcpy(x->buf, s->buf, s->len); x->len = s->len; }
  }
  return AMEDIA_OK;
}
EXPORT const char *AMediaFormat_toString(AMediaFormat *f) {
  if (!f) return 0;
  size_t cap = 64, len = 0;
  for (int i = 0; i < f->n; i++) cap += strlen(f->e[i].name) + (f->e[i].s ? strlen(f->e[i].s) : 0) + 64;
  char *s = malloc(cap);
  if (!s) return 0;
  s[0] = 0;
  for (int i = 0; i < f->n; i++) {
    FEntry *x = &f->e[i];
    len += snprintf(s + len, cap - len, "%s%s: ", i ? ", " : "", x->name);
    switch (x->type) {
      case F_INT32: len += snprintf(s + len, cap - len, "int32(%d)", (int)x->n); break;
      case F_INT64: len += snprintf(s + len, cap - len, "int64(%lld)", (long long)x->n); break;
      case F_SIZE: len += snprintf(s + len, cap - len, "size_t(%llu)", (unsigned long long)x->n); break;
      case F_FLOAT: len += snprintf(s + len, cap - len, "float(%f)", x->d); break;
      case F_DOUBLE: len += snprintf(s + len, cap - len, "double(%f)", x->d); break;
      case F_RECT: len += snprintf(s + len, cap - len, "Rect(%d, %d, %d, %d)", x->r[0], x->r[1], x->r[2], x->r[3]); break;
      case F_STRING: len += snprintf(s + len, cap - len, "string(%s)", x->s ? x->s : ""); break;
      default: len += snprintf(s + len, cap - len, "data"); break;
    }
  }
  snprintf(s + len, cap - len, "}");
  free(f->str);
  f->str = s;
  return s;
}
/* a format for Java (a local reference to an android.media.MediaFormat) */
static jobject format_to_java(const AMediaFormat *f) {
  JNIEnv *e = jenv;
  int n = f ? f->n : 0;
  jobjectArray names = (*e)->NewObjectArray(e, n, c_string, 0), objs = (*e)->NewObjectArray(e, n, c_object, 0);
  jintArray types = (*e)->NewIntArray(e, n);
  jlongArray nums = (*e)->NewLongArray(e, n);
  if (!names || !objs || !types || !nums) { del(names); del(objs); del(types); del(nums); return 0; }
  for (int i = 0; i < n; i++) {
    FEntry *x = &f->e[i];
    jstring js = (*e)->NewStringUTF(e, x->name);
    (*e)->SetObjectArrayElement(e, names, i, js);
    del(js);
    jint t = x->type;
    jlong v = x->n;
    if (x->type == F_FLOAT) { float fl = (float)x->d; int32_t b; memcpy(&b, &fl, 4); v = b; }
    if (x->type == F_DOUBLE) memcpy(&v, &x->d, 8);
    (*e)->SetIntArrayRegion(e, types, i, 1, &t);
    (*e)->SetLongArrayRegion(e, nums, i, 1, &v);
    jobject o = 0;
    if (x->type == F_STRING) o = (*e)->NewStringUTF(e, x->s ? x->s : "");
    else if (x->type == F_BUFFER) o = jbytes(x->buf, x->len);
    else if (x->type == F_RECT) { o = (*e)->NewIntArray(e, 4); if (o) (*e)->SetIntArrayRegion(e, (jintArray)o, 0, 4, (const jint *)x->r); }
    if (o) { (*e)->SetObjectArrayElement(e, objs, i, o); del(o); }
  }
  jobject r = (*e)->CallStaticObjectMethod(e, bridge, m_fmtNew, names, types, nums, objs);
  if (jcheck(e)) r = 0;
  del(names); del(objs); del(types); del(nums);
  return r;
}
/* a Java format's entries into a format (cleared first) */
static void format_from_java(AMediaFormat *f, jobject jf) {
  JNIEnv *e = jenv;
  AMediaFormat_clear(f);
  if (!jf) return;
  jobjectArray r = (jobjectArray)(*e)->CallStaticObjectMethod(e, bridge, m_fmtOf, jf);
  if (jcheck(e) || !r) return;
  jobjectArray names = (jobjectArray)(*e)->GetObjectArrayElement(e, r, 0), objs = (jobjectArray)(*e)->GetObjectArrayElement(e, r, 3);
  jintArray types = (jintArray)(*e)->GetObjectArrayElement(e, r, 1);
  jlongArray nums = (jlongArray)(*e)->GetObjectArrayElement(e, r, 2);
  int n = names ? (*e)->GetArrayLength(e, names) : 0;
  for (int i = 0; i < n; i++) {
    jint t = 0;
    jlong v = 0;
    (*e)->GetIntArrayRegion(e, types, i, 1, &t);
    (*e)->GetLongArrayRegion(e, nums, i, 1, &v);
    jobject js = (*e)->GetObjectArrayElement(e, names, i), o = (*e)->GetObjectArrayElement(e, objs, i);
    char *name = cstring(js);
    if (name) {
      switch (t) {
        case F_INT32: AMediaFormat_setInt32(f, name, (int32_t)v); break;
        case F_INT64: AMediaFormat_setInt64(f, name, v); break;
        case F_FLOAT: { int32_t b = (int32_t)v; float fl; memcpy(&fl, &b, 4); AMediaFormat_setFloat(f, name, fl); break; }
        case F_STRING: { char *s = cstring(o); if (s) AMediaFormat_setString(f, name, s); free(s); break; }
        case F_BUFFER: { size_t len; uint8_t *b = cbytes(o, &len); if (b) AMediaFormat_setBuffer(f, name, b, len); free(b); break; }
        case F_RECT: { jint q[4] = {0}; if (o) (*e)->GetIntArrayRegion(e, (jintArray)o, 0, 4, q); AMediaFormat_setRect(f, name, q[0], q[1], q[2], q[3]); break; }
        default: break;
      }
    }
    free(name);
    del(js); del(o);
  }
  del(names); del(objs); del(types); del(nums); del(r);
}
static AMediaFormat *format_of_java(jobject jf) {   /* a new format (0 for null) */
  if (!jf) return 0;
  AMediaFormat *f = AMediaFormat_new();
  if (f) format_from_java(f, jf);
  return f;
}

// ==================================================================================================== crypto info
struct AMediaCodecCryptoInfo { int n; uint8_t key[16], iv[16]; cryptoinfo_mode_t mode; cryptoinfo_pattern_t pattern; size_t *clear, *enc; };
EXPORT AMediaCodecCryptoInfo *AMediaCodecCryptoInfo_new(int n, uint8_t key[16], uint8_t iv[16], cryptoinfo_mode_t mode, size_t *clear, size_t *enc) {
  if (n < 0 || (n && (!clear || !enc))) return 0;
  AMediaCodecCryptoInfo *c = calloc(1, sizeof *c + 2 * (size_t)(n ? n : 1) * sizeof(size_t));
  if (!c) return 0;
  c->n = n; c->mode = mode;
  c->clear = (size_t *)(c + 1); c->enc = c->clear + (n ? n : 1);
  if (key) memcpy(c->key, key, 16);
  if (iv) memcpy(c->iv, iv, 16);
  if (n) { memcpy(c->clear, clear, n * sizeof(size_t)); memcpy(c->enc, enc, n * sizeof(size_t)); }
  return c;
}
EXPORT media_status_t AMediaCodecCryptoInfo_delete(AMediaCodecCryptoInfo *c) { if (!c) return AMEDIA_ERROR_INVALID_PARAMETER; free(c); return AMEDIA_OK; }
EXPORT void AMediaCodecCryptoInfo_setPattern(AMediaCodecCryptoInfo *c, cryptoinfo_pattern_t *p) { if (c && p) c->pattern = *p; }
EXPORT size_t AMediaCodecCryptoInfo_getNumSubSamples(AMediaCodecCryptoInfo *c) { return c ? (size_t)c->n : 0; }
EXPORT media_status_t AMediaCodecCryptoInfo_getKey(AMediaCodecCryptoInfo *c, uint8_t *dst) { if (!c || !dst) return AMEDIA_ERROR_INVALID_PARAMETER; memcpy(dst, c->key, 16); return AMEDIA_OK; }
EXPORT media_status_t AMediaCodecCryptoInfo_getIV(AMediaCodecCryptoInfo *c, uint8_t *dst) { if (!c || !dst) return AMEDIA_ERROR_INVALID_PARAMETER; memcpy(dst, c->iv, 16); return AMEDIA_OK; }
EXPORT cryptoinfo_mode_t AMediaCodecCryptoInfo_getMode(AMediaCodecCryptoInfo *c) { return c ? c->mode : (cryptoinfo_mode_t)AMEDIA_ERROR_INVALID_OBJECT; }
EXPORT media_status_t AMediaCodecCryptoInfo_getClearBytes(AMediaCodecCryptoInfo *c, size_t *dst) {
  if (!c || !dst) return AMEDIA_ERROR_INVALID_PARAMETER;
  memcpy(dst, c->clear, c->n * sizeof(size_t));
  return AMEDIA_OK;
}
EXPORT media_status_t AMediaCodecCryptoInfo_getEncryptedBytes(AMediaCodecCryptoInfo *c, size_t *dst) {
  if (!c || !dst) return AMEDIA_ERROR_INVALID_PARAMETER;
  memcpy(dst, c->enc, c->n * sizeof(size_t));
  return AMEDIA_OK;
}

// ==================================================================================================== crypto
struct AMediaCrypto { jobject crypto; };
EXPORT bool AMediaCrypto_isCryptoSchemeSupported(const AMediaUUID uuid) {
  jbyteArray u = jbytes(uuid, 16);
  jobject r = u ? (*jenv)->CallStaticObjectMethod(jenv, bridge, m_crypto, u, (jobject)0, 1) : 0;
  jcheck(jenv);
  /* (a Boolean: true when it is not an Integer status and not false) */
  int ok = 0;
  if (r && !(*jenv)->IsInstanceOf(jenv, r, c_integer)) {
    jclass b = (*jenv)->GetObjectClass(jenv, r);
    jmethodID bv = b ? (*jenv)->GetMethodID(jenv, b, "booleanValue", "()Z") : 0;
    ok = bv && (*jenv)->CallBooleanMethod(jenv, r, bv);
    jcheck(jenv);
    del(b);
  }
  del(u); del(r);
  return ok;
}
EXPORT bool AMediaCrypto_requiresSecureDecoderComponent(const char *mime) { return false; }   /* (ClearKey: none) */
EXPORT AMediaCrypto *AMediaCrypto_new(const AMediaUUID uuid, const void *init, size_t size) {
  jbyteArray u = jbytes(uuid, 16), d = jbytes(init, size);
  jobject r = u && d ? (*jenv)->CallStaticObjectMethod(jenv, bridge, m_crypto, u, d, 2) : 0;
  jcheck(jenv);
  del(u); del(d);
  if (!r || (*jenv)->IsInstanceOf(jenv, r, c_integer)) { del(r); return 0; }
  AMediaCrypto *c = calloc(1, sizeof *c);
  if (c) c->crypto = jg(r); else del(r);
  return c;
}
EXPORT void AMediaCrypto_delete(AMediaCrypto *c) {
  if (!c) return;
  jclass k = (*jenv)->GetObjectClass(jenv, c->crypto);
  jmethodID rel = k ? (*jenv)->GetMethodID(jenv, k, "release", "()V") : 0;
  if (rel) (*jenv)->CallVoidMethod(jenv, c->crypto, rel);
  jcheck(jenv);
  del(k);
  jfree(&c->crypto);
  free(c);
}

// ==================================================================================================== codecs
typedef struct { uint8_t *p; size_t cap, len; int have; } CBuf;
struct AMediaCodec {
  jobject codec;
  pthread_mutex_t lock;
  CBuf *in, *out;
  int nin, nout;
  AMediaCodecOnAsyncNotifyCallback cb;
  void *ud;
  AMediaCodecOnFrameRendered fr;
  void *frud;
  AMediaFormat *outfmt;
  int surface;   /* configured with an output surface */
};
static CBuf *cbuf(CBuf **a, int *n, int i) {   /* slot i (grown as needed), or 0 */
  if (i < 0 || i > 4096) return 0;
  if (i >= *n) {
    int m = i + 8;
    CBuf *b = realloc(*a, m * sizeof *b);
    if (!b) return 0;
    memset(b + *n, 0, (m - *n) * sizeof *b);
    *a = b; *n = m;
  }
  return &(*a)[i];
}
static AMediaCodec *codec_new(const char *name, int how) {
  if (!name || !bridge || !m_codecNew) return 0;
  jstring js = (*jenv)->NewStringUTF(jenv, name);
  jobject l = (*jenv)->CallStaticObjectMethod(jenv, bridge, m_codecNew, js, how);
  if (jcheck(jenv)) l = 0;
  del(js);
  media_status_t st;
  jobject c = later_wait(l, &st);
  if (!c) return 0;
  AMediaCodec *m = calloc(1, sizeof *m);
  if (!m) { del(c); return 0; }
  m->codec = jg(c);
  pthread_mutex_init(&m->lock, 0);
  return m;
}
EXPORT AMediaCodec *AMediaCodec_createCodecByName(const char *name) { return codec_new(name, 0); }
EXPORT AMediaCodec *AMediaCodec_createDecoderByType(const char *mime) { return codec_new(mime, 1); }
EXPORT AMediaCodec *AMediaCodec_createEncoderByType(const char *mime) { return codec_new(mime, 2); }
static media_status_t codec_later(AMediaCodec *c, int op) {
  if (!c) return AMEDIA_ERROR_INVALID_OBJECT;
  jobject l = (*jenv)->CallStaticObjectMethod(jenv, bridge, m_codecLater, c->codec, op);
  if (jcheck(jenv)) l = 0;
  media_status_t st;
  del(later_wait(l, &st));
  return st;
}
static void codec_drop_buffers(AMediaCodec *c) {   /* (buffers the codec takes back: flush, stop) */
  pthread_mutex_lock(&c->lock);
  for (int i = 0; i < c->nout; i++) c->out[i].have = 0;
  pthread_mutex_unlock(&c->lock);
}
EXPORT media_status_t AMediaCodec_delete(AMediaCodec *c) {
  if (!c) return AMEDIA_ERROR_INVALID_OBJECT;
  codec_later(c, 4);
  for (int i = 0; i < c->nin; i++) free(c->in[i].p);
  for (int i = 0; i < c->nout; i++) free(c->out[i].p);
  free(c->in); free(c->out);
  if (c->outfmt) AMediaFormat_delete(c->outfmt);
  jfree(&c->codec);
  pthread_mutex_destroy(&c->lock);
  free(c);
  return AMEDIA_OK;
}
EXPORT media_status_t AMediaCodec_configure(AMediaCodec *c, const AMediaFormat *format, ANativeWindow *surface, AMediaCrypto *crypto, uint32_t flags) {
  if (!c) return AMEDIA_ERROR_INVALID_OBJECT;
  jobject f = format_to_java(format);
  jobject l = (*jenv)->CallStaticObjectMethod(jenv, bridge, m_codecConfigure, c->codec, f, surface ? surface->surface : 0, crypto ? crypto->crypto : 0, (jint)flags);
  if (jcheck(jenv)) l = 0;
  del(f);
  media_status_t st;
  del(later_wait(l, &st));
  if (st == AMEDIA_OK) c->surface = surface != 0;
  return st;
}
EXPORT media_status_t AMediaCodec_start(AMediaCodec *c) { return codec_later(c, 1); }
EXPORT media_status_t AMediaCodec_stop(AMediaCodec *c) { media_status_t st = codec_later(c, 2); if (c) codec_drop_buffers(c); return st; }
EXPORT media_status_t AMediaCodec_flush(AMediaCodec *c) { media_status_t st = codec_later(c, 3); if (c) codec_drop_buffers(c); return st; }
EXPORT media_status_t AMediaCodec_signalEndOfInputStream(AMediaCodec *c) { return codec_later(c, 5); }
static int codec_op(AMediaCodec *c, int op, int a, int64_t b) {
  int r = (*jenv)->CallStaticIntMethod(jenv, bridge, m_codecOp, c->codec, op, a, (jlong)b);
  return jcheck(jenv) ? AMEDIA_ERROR_UNKNOWN : r;
}
EXPORT ssize_t AMediaCodec_dequeueInputBuffer(AMediaCodec *c, int64_t timeoutUs) {
  if (!c) return AMEDIA_ERROR_INVALID_OBJECT;
  int64_t end = timeoutUs < 0 ? INT64_MAX : mono_us() + timeoutUs;
  int us = 500;
  for (;;) {
    int r = codec_op(c, 10, 0, 0);
    if (r != AMEDIACODEC_INFO_TRY_AGAIN_LATER || timeoutUs == 0) return r;
    int64_t left = end - mono_us();
    if (left <= 0) return r;
    usleep((unsigned)(left < us ? left : us));
    if (us < 4000) us *= 2;
  }
}
EXPORT uint8_t *AMediaCodec_getInputBuffer(AMediaCodec *c, size_t idx, size_t *size) {
  if (!c) return 0;
  int cap = codec_op(c, 11, (int)idx, 0);
  if (cap < 0) return 0;
  pthread_mutex_lock(&c->lock);
  CBuf *b = cbuf(&c->in, &c->nin, (int)idx);
  if (b && b->cap < (size_t)cap) {
    uint8_t *p = realloc(b->p, cap ? (size_t)cap : 1);
    if (p) { b->p = p; b->cap = (size_t)cap; } else b = 0;
  }
  uint8_t *p = b ? b->p : 0;
  if (b && !p && (p = b->p = malloc(1))) b->cap = 0;   /* (a buffer of no bytes) */
  pthread_mutex_unlock(&c->lock);
  if (size) *size = (size_t)cap;
  return p;
}
EXPORT media_status_t AMediaCodec_queueInputBuffer(AMediaCodec *c, size_t idx, off_t offset, size_t size, uint64_t time, uint32_t flags) {
  if (!c) return AMEDIA_ERROR_INVALID_OBJECT;
  pthread_mutex_lock(&c->lock);
  CBuf *b = (int)idx < c->nin ? &c->in[idx] : 0;
  int ok = size == 0 || (b && b->p && offset >= 0 && (size_t)offset + size <= b->cap);
  jbyteArray d = ok ? jbytes(size ? b->p + offset : 0, size) : 0;
  pthread_mutex_unlock(&c->lock);
  if (!ok) return AMEDIA_ERROR_INVALID_PARAMETER;
  int r = d ? (*jenv)->CallStaticIntMethod(jenv, bridge, m_codecQueue, c->codec, (jint)idx, d, (jint)offset, (jlong)time, (jint)flags) : AMEDIA_ERROR_UNKNOWN;
  if (jcheck(jenv)) r = AMEDIA_ERROR_UNKNOWN;
  del(d);
  return r;
}
EXPORT media_status_t AMediaCodec_queueSecureInputBuffer(AMediaCodec *c, size_t idx, off_t offset, AMediaCodecCryptoInfo *ci, uint64_t time, uint32_t flags) {
  if (!c || !ci) return AMEDIA_ERROR_INVALID_PARAMETER;
  size_t size = 0;
  for (int i = 0; i < ci->n; i++) size += ci->clear[i] + ci->enc[i];
  pthread_mutex_lock(&c->lock);
  CBuf *b = (int)idx < c->nin ? &c->in[idx] : 0;
  int ok = b && b->p && offset >= 0 && (size_t)offset + size <= b->cap;
  jbyteArray d = ok ? jbytes(b->p + offset, size) : 0;
  pthread_mutex_unlock(&c->lock);
  if (!ok) return AMEDIA_ERROR_INVALID_PARAMETER;
  jintArray cl = (*jenv)->NewIntArray(jenv, ci->n), en = (*jenv)->NewIntArray(jenv, ci->n);
  for (int i = 0; cl && en && i < ci->n; i++) {
    jint a = (jint)ci->clear[i], e2 = (jint)ci->enc[i];
    (*jenv)->SetIntArrayRegion(jenv, cl, i, 1, &a);
    (*jenv)->SetIntArrayRegion(jenv, en, i, 1, &e2);
  }
  jbyteArray key = jbytes(ci->key, 16), iv = jbytes(ci->iv, 16);
  int r = d && cl && en && key && iv ? (*jenv)->CallStaticIntMethod(jenv, bridge, m_codecQueueSecure, c->codec, (jint)idx, d, (jint)offset, cl, en, key, iv,
      (jint)ci->mode, (jint)ci->pattern.encryptBlocks, (jint)ci->pattern.skipBlocks, (jlong)time, (jint)flags) : AMEDIA_ERROR_UNKNOWN;
  if (jcheck(jenv)) r = AMEDIA_ERROR_UNKNOWN;
  del(d); del(cl); del(en); del(key); del(iv);
  return r;
}
EXPORT ssize_t AMediaCodec_dequeueOutputBuffer(AMediaCodec *c, AMediaCodecBufferInfo *info, int64_t timeoutUs) {
  if (!c || !info) return AMEDIA_ERROR_INVALID_PARAMETER;
  int64_t end = timeoutUs < 0 ? INT64_MAX : mono_us() + timeoutUs;
  int us = 500;
  for (;;) {
    jlongArray a = (jlongArray)(*jenv)->CallStaticObjectMethod(jenv, bridge, m_codecDequeueOut, c->codec);
    if (jcheck(jenv) || !a) { del(a); return AMEDIA_ERROR_UNKNOWN; }
    jlong v[5] = {0};
    (*jenv)->GetLongArrayRegion(jenv, a, 0, 5, v);
    del(a);
    int r = (int)v[0];
    if (r >= 0) {
      info->offset = (int32_t)v[1]; info->size = (int32_t)v[2]; info->flags = (uint32_t)v[3]; info->presentationTimeUs = v[4];
      pthread_mutex_lock(&c->lock);
      CBuf *b = cbuf(&c->out, &c->nout, r);
      if (b) b->have = 0;   /* (its bytes come when asked for) */
      pthread_mutex_unlock(&c->lock);
      return r;
    }
    if (r == AMEDIACODEC_INFO_OUTPUT_FORMAT_CHANGED || r == AMEDIACODEC_INFO_OUTPUT_BUFFERS_CHANGED) return r;
    if (r != AMEDIACODEC_INFO_TRY_AGAIN_LATER) return r;   /* (an error) */
    if (timeoutUs == 0) return r;
    int64_t left = end - mono_us();
    if (left <= 0) return r;
    usleep((unsigned)(left < us ? left : us));
    if (us < 4000) us *= 2;
  }
}
EXPORT uint8_t *AMediaCodec_getOutputBuffer(AMediaCodec *c, size_t idx, size_t *size) {
  if (!c) return 0;
  pthread_mutex_lock(&c->lock);
  CBuf *b = cbuf(&c->out, &c->nout, (int)idx);
  int have = b && b->have;
  pthread_mutex_unlock(&c->lock);
  if (!b) return 0;
  if (!have) {
    jbyteArray d = (jbyteArray)(*jenv)->CallStaticObjectMethod(jenv, bridge, m_codecOutput, c->codec, (jint)idx);
    if (jcheck(jenv) || !d) { del(d); return 0; }   /* (none: an output surface's) */
    jsize n = (*jenv)->GetArrayLength(jenv, d);
    pthread_mutex_lock(&c->lock);
    b = cbuf(&c->out, &c->nout, (int)idx);
    if (b && b->cap < (size_t)n + 1) {
      uint8_t *p = realloc(b->p, (size_t)n + 1);
      if (p) { b->p = p; b->cap = (size_t)n + 1; } else b = 0;
    }
    if (b) { (*jenv)->GetByteArrayRegion(jenv, d, 0, n, (jbyte *)b->p); b->len = (size_t)n; b->have = 1; }
    pthread_mutex_unlock(&c->lock);
    del(d);
    if (!b) return 0;
  }
  if (size) *size = b->len;
  return b->p;
}
static media_status_t release_out(AMediaCodec *c, size_t idx, int op, int64_t arg) {
  if (!c) return AMEDIA_ERROR_INVALID_OBJECT;
  pthread_mutex_lock(&c->lock);
  if ((int)idx < c->nout) c->out[idx].have = 0;
  pthread_mutex_unlock(&c->lock);
  return codec_op(c, op, (int)idx, arg);
}
EXPORT media_status_t AMediaCodec_releaseOutputBuffer(AMediaCodec *c, size_t idx, bool render) { return release_out(c, idx, 12, render); }
EXPORT media_status_t AMediaCodec_releaseOutputBufferAtTime(AMediaCodec *c, size_t idx, int64_t ns) { return release_out(c, idx, 13, ns); }
static jobject codec_obj(AMediaCodec *c, int op, jobject a) {
  jobject r = (*jenv)->CallStaticObjectMethod(jenv, bridge, m_codecObj, c ? c->codec : 0, op, a);
  return jcheck(jenv) ? 0 : r;
}
static AMediaFormat *codec_format(AMediaCodec *c, int op, jobject a) {
  if (!c) return 0;
  jobject f = codec_obj(c, op, a);
  if (!f || (*jenv)->IsInstanceOf(jenv, f, c_integer)) { del(f); return 0; }
  AMediaFormat *m = format_of_java(f);
  del(f);
  return m;
}
EXPORT AMediaFormat *AMediaCodec_getOutputFormat(AMediaCodec *c) { return codec_format(c, 1, 0); }
EXPORT AMediaFormat *AMediaCodec_getInputFormat(AMediaCodec *c) { return codec_format(c, 2, 0); }
EXPORT AMediaFormat *AMediaCodec_getBufferFormat(AMediaCodec *c, size_t idx) {
  if (!c || !c_integer) return 0;
  jmethodID valueOf = (*jenv)->GetStaticMethodID(jenv, c_integer, "valueOf", "(I)Ljava/lang/Integer;");
  jobject i = valueOf ? (*jenv)->CallStaticObjectMethod(jenv, c_integer, valueOf, (jint)idx) : 0;
  jcheck(jenv);
  AMediaFormat *f = i ? codec_format(c, 3, i) : 0;
  del(i);
  return f;
}
EXPORT media_status_t AMediaCodec_getName(AMediaCodec *c, char **out) {
  if (!c || !out) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject s = codec_obj(c, 4, 0);
  *out = (*jenv)->IsInstanceOf(jenv, s, c_string) ? cstring(s) : 0;
  del(s);
  return *out ? AMEDIA_OK : AMEDIA_ERROR_UNKNOWN;
}
EXPORT void AMediaCodec_releaseName(AMediaCodec *c, char *name) { free(name); }
static media_status_t status_obj(jobject o) { media_status_t st = (media_status_t)int_of(o, AMEDIA_ERROR_UNKNOWN); del(o); return st; }
EXPORT media_status_t AMediaCodec_setOutputSurface(AMediaCodec *c, ANativeWindow *w) {
  if (!c || !w) return AMEDIA_ERROR_INVALID_PARAMETER;
  return status_obj(codec_obj(c, 6, w->surface));
}
EXPORT media_status_t AMediaCodec_createInputSurface(AMediaCodec *c, ANativeWindow **out) {
  if (!c || !out) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject s = codec_obj(c, 5, 0);
  if (!s || (*jenv)->IsInstanceOf(jenv, s, c_integer)) { media_status_t st = status_obj(s); *out = 0; return st ? st : AMEDIA_ERROR_UNKNOWN; }
  *out = ANativeWindow_fromSurface(jenv, s);
  del(s);
  return *out ? AMEDIA_OK : AMEDIA_ERROR_UNKNOWN;
}
EXPORT media_status_t AMediaCodec_createPersistentInputSurface(ANativeWindow **out) {
  if (!out) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject s = codec_obj(0, 9, 0);
  if (!s || (*jenv)->IsInstanceOf(jenv, s, c_integer)) { del(s); *out = 0; return AMEDIA_ERROR_UNKNOWN; }
  *out = ANativeWindow_fromSurface(jenv, s);
  del(s);
  return *out ? AMEDIA_OK : AMEDIA_ERROR_UNKNOWN;
}
EXPORT media_status_t AMediaCodec_setInputSurface(AMediaCodec *c, ANativeWindow *w) {
  if (!c || !w) return AMEDIA_ERROR_INVALID_PARAMETER;
  return status_obj(codec_obj(c, 7, w->surface));
}
EXPORT media_status_t AMediaCodec_setParameters(AMediaCodec *c, const AMediaFormat *params) {
  if (!c || !params) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject f = format_to_java(params);
  media_status_t st = f ? status_obj(codec_obj(c, 8, f)) : AMEDIA_ERROR_UNKNOWN;
  del(f);
  return st;
}
EXPORT media_status_t AMediaCodec_releaseCrypto(AMediaCodec *c) { return c ? AMEDIA_OK : AMEDIA_ERROR_INVALID_OBJECT; }
EXPORT media_status_t AMediaCodec_setAsyncNotifyCallback(AMediaCodec *c, AMediaCodecOnAsyncNotifyCallback cb, void *ud) {
  if (!c) return AMEDIA_ERROR_INVALID_OBJECT;
  c->cb = cb; c->ud = ud;
  int any = cb.onAsyncInputAvailable || cb.onAsyncOutputAvailable || cb.onAsyncFormatChanged || cb.onAsyncError;
  return (media_status_t)codec_op(c, any ? 20 : 21, 0, P2J(c));
}
EXPORT media_status_t AMediaCodec_setOnFrameRenderedCallback(AMediaCodec *c, AMediaCodecOnFrameRendered cb, void *ud) {
  if (!c) return AMEDIA_ERROR_INVALID_OBJECT;
  c->fr = cb; c->frud = ud;
  return (media_status_t)codec_op(c, 22, 0, P2J(c));
}
EXPORT bool AMediaCodecActionCode_isRecoverable(int32_t code) { return code == 2; }
EXPORT bool AMediaCodecActionCode_isTransient(int32_t code) { return code == 1; }
/* NativeBridge: a codec's callback (on NdkCallbacks): 1 input available (a), 2 output available (a: the index, b
 * offset, c size, d flags, lo/hi the time), 3 the format changed (o), 4 an error (a the action code, b the error, o the
 * detail), 5 a frame rendered (lo/hi its media time, d/o.. the system time's low/high words) */
EXPORT void a2w_codec_event(JNIEnv *env, jclass cls, jint handle, jint what, jint a, jint b, jint c, jint d, jint lo, jint hi, jobject o) {
  AMediaCodec *m = J2P(AMediaCodec *, handle);
  if (!m) return;
  switch (what) {
    case 1: if (m->cb.onAsyncInputAvailable) m->cb.onAsyncInputAvailable(m, m->ud, a); break;
    case 2: {
      AMediaCodecBufferInfo i = {b, c, (int64_t)((uint32_t)lo | (uint64_t)(uint32_t)hi << 32), (uint32_t)d};
      pthread_mutex_lock(&m->lock);
      CBuf *x = cbuf(&m->out, &m->nout, a);
      if (x) x->have = 0;
      pthread_mutex_unlock(&m->lock);
      if (m->cb.onAsyncOutputAvailable) m->cb.onAsyncOutputAvailable(m, m->ud, a, &i);
      break;
    }
    case 3: {
      AMediaFormat *f = format_of_java(o);
      if (f && m->cb.onAsyncFormatChanged) m->cb.onAsyncFormatChanged(m, m->ud, f);
      if (f) AMediaFormat_delete(f);   /* (the callback's, for the call: as AOSP's, which the app copies if it keeps it) */
      break;
    }
    case 4: {
      char *detail = o ? cstring(o) : 0;
      if (m->cb.onAsyncError) m->cb.onAsyncError(m, m->ud, AMEDIA_ERROR_UNKNOWN, a, detail ? detail : "");
      free(detail);
      break;
    }
    case 5: if (m->fr) m->fr(m, m->frud, (int64_t)((uint32_t)lo | (uint64_t)(uint32_t)hi << 32), (int64_t)((uint32_t)d | (uint64_t)(uint32_t)(intptr_t)o << 32)); break;
  }
}

// ==================================================================================================== data sources
struct AMediaDataSource {
  void *ud;
  AMediaDataSourceReadAt readAt;
  AMediaDataSourceGetSize getSize;
  AMediaDataSourceClose close;
  AMediaDataSourceGetAvailableSize avail;
  char *uri;
  char **headers;
  int nheaders;
};
EXPORT AMediaDataSource *AMediaDataSource_new(void) { return calloc(1, sizeof(AMediaDataSource)); }
EXPORT AMediaDataSource *AMediaDataSource_newUri(const char *uri, int n, const char *const *kv) {
  if (!uri || n < 0) return 0;
  AMediaDataSource *s = calloc(1, sizeof *s);
  if (!s) return 0;
  s->uri = malloc(strlen(uri) + 1);
  if (s->uri) strcpy(s->uri, uri);
  s->headers = calloc(2 * (size_t)n + 1, sizeof(char *));
  for (int i = 0; s->headers && kv && i < 2 * n; i++) if (kv[i] && (s->headers[i] = malloc(strlen(kv[i]) + 1))) strcpy(s->headers[i], kv[i]);
  s->nheaders = n;
  return s;
}
EXPORT void AMediaDataSource_delete(AMediaDataSource *s) {
  if (!s) return;
  for (int i = 0; s->headers && i < 2 * s->nheaders; i++) free(s->headers[i]);
  free(s->headers); free(s->uri); free(s);
}
EXPORT void AMediaDataSource_setUserdata(AMediaDataSource *s, void *ud) { if (s) s->ud = ud; }
EXPORT void AMediaDataSource_setReadAt(AMediaDataSource *s, AMediaDataSourceReadAt f) { if (s) s->readAt = f; }
EXPORT void AMediaDataSource_setGetSize(AMediaDataSource *s, AMediaDataSourceGetSize f) { if (s) s->getSize = f; }
EXPORT void AMediaDataSource_setClose(AMediaDataSource *s, AMediaDataSourceClose f) { if (s) s->close = f; }
EXPORT void AMediaDataSource_setGetAvailableSize(AMediaDataSource *s, AMediaDataSourceGetAvailableSize f) { if (s) s->avail = f; }
EXPORT void AMediaDataSource_close(AMediaDataSource *s) { if (s && s->close) s->close(s->ud); }

// ==================================================================================================== extractors
struct AMediaExtractor { jobject ex; PsshInfo *pssh; };
EXPORT AMediaExtractor *AMediaExtractor_new(void) {
  jobject x = bridge && m_exNew ? (*jenv)->CallStaticObjectMethod(jenv, bridge, m_exNew) : 0;
  if (jcheck(jenv) || !x) return 0;
  AMediaExtractor *e = calloc(1, sizeof *e);
  if (e) e->ex = jg(x); else del(x);
  return e;
}
static int64_t ex_op(AMediaExtractor *e, int op, int64_t a) {
  if (!e) return AMEDIA_ERROR_INVALID_OBJECT;
  jlong r = (*jenv)->CallStaticLongMethod(jenv, bridge, m_exOp, e->ex, op, (jlong)a);
  return jcheck(jenv) ? AMEDIA_ERROR_UNKNOWN : r;
}
EXPORT media_status_t AMediaExtractor_delete(AMediaExtractor *e) {
  if (!e) return AMEDIA_ERROR_INVALID_OBJECT;
  ex_op(e, 11, 0);
  jfree(&e->ex);
  free(e->pssh);
  free(e);
  return AMEDIA_OK;
}
static media_status_t ex_source(AMediaExtractor *e, const char *uri, char **headers, int nheaders, const uint8_t *data, size_t len) {
  if (!e) return AMEDIA_ERROR_INVALID_OBJECT;
  JNIEnv *v = jenv;
  jstring ju = uri ? (*v)->NewStringUTF(v, uri) : 0;
  jobjectArray jh = 0;
  if (headers && nheaders > 0 && (jh = (*v)->NewObjectArray(v, 2 * nheaders, c_string, 0)))
    for (int i = 0; i < 2 * nheaders; i++) { jstring s = (*v)->NewStringUTF(v, headers[i] ? headers[i] : ""); (*v)->SetObjectArrayElement(v, jh, i, s); del(s); }
  jbyteArray jd = data ? jbytes(data, len) : 0;
  jobject l = (*v)->CallStaticObjectMethod(v, bridge, m_exSource, e->ex, ju, jh, jd);
  if (jcheck(v)) l = 0;
  del(ju); del(jh); del(jd);
  media_status_t st;
  del(later_wait(l, &st));
  return st == AMEDIA_ERROR_INVALID_PARAMETER ? AMEDIA_ERROR_UNSUPPORTED : st;
}
EXPORT media_status_t AMediaExtractor_setDataSource(AMediaExtractor *e, const char *location) {
  if (!location) return AMEDIA_ERROR_INVALID_PARAMETER;
  return ex_source(e, location, 0, 0, 0, 0);
}
/* an fd's bytes from offset (length of them, or to its end) */
EXPORT media_status_t AMediaExtractor_setDataSourceFd(AMediaExtractor *e, int fd, off64_t offset, off64_t length) {
  if (!e || fd < 0 || offset < 0) return AMEDIA_ERROR_INVALID_PARAMETER;
  off_t at = lseek(fd, 0, SEEK_CUR), end = lseek(fd, 0, SEEK_END);
  if (at >= 0) lseek(fd, at, SEEK_SET);   /* (the fd's offset as it was: reads below are pread's) */
  if (end < 0) return AMEDIA_ERROR_IO;
  if (offset > end) return AMEDIA_ERROR_INVALID_PARAMETER;
  size_t n = (size_t)(length < 0 || (off_t)(offset + length) > end || offset + length < offset ? end - offset : length);
  uint8_t *d = malloc(n ? n : 1);
  if (!d) return AMEDIA_ERROR_UNKNOWN;
  size_t got = 0;
  while (got < n) {
    ssize_t r = pread(fd, d + got, n - got, (off_t)(offset + got));
    if (r <= 0) break;
    got += (size_t)r;
  }
  media_status_t st = ex_source(e, 0, 0, 0, d, got);
  free(d);
  return st;
}
/* the app's data source: read here to its end (a URI source: opened by Java) */
EXPORT media_status_t AMediaExtractor_setDataSourceCustom(AMediaExtractor *e, AMediaDataSource *s) {
  if (!e || !s) return AMEDIA_ERROR_INVALID_PARAMETER;
  if (s->uri) return ex_source(e, s->uri, s->headers, s->nheaders, 0, 0);
  if (!s->readAt) return AMEDIA_ERROR_INVALID_PARAMETER;
  ssize_t size = s->getSize ? s->getSize(s->ud) : -1;
  size_t cap = size > 0 ? (size_t)size : 1 << 20, n = 0;
  uint8_t *d = malloc(cap);
  if (!d) return AMEDIA_ERROR_UNKNOWN;
  for (;;) {
    if (size >= 0 && n >= (size_t)size) break;
    if (n == cap) {
      uint8_t *p = realloc(d, cap * 2);
      if (!p) { free(d); return AMEDIA_ERROR_UNKNOWN; }
      d = p; cap *= 2;
    }
    ssize_t r = s->readAt(s->ud, (off64_t)n, d + n, cap - n);
    if (r <= 0) break;
    n += (size_t)r;
  }
  media_status_t st = ex_source(e, 0, 0, 0, d, n);
  free(d);
  return st;
}
EXPORT size_t AMediaExtractor_getTrackCount(AMediaExtractor *e) { int64_t n = ex_op(e, 1, 0); return n > 0 ? (size_t)n : 0; }
static jobject ex_obj(AMediaExtractor *e, int op, int a) {
  jobject r = e ? (*jenv)->CallStaticObjectMethod(jenv, bridge, m_exObj, e->ex, op, a) : 0;
  return jcheck(jenv) ? 0 : r;
}
EXPORT AMediaFormat *AMediaExtractor_getTrackFormat(AMediaExtractor *e, size_t idx) {
  jobject f = ex_obj(e, 1, (int)idx);
  AMediaFormat *m = format_of_java(f);
  del(f);
  return m;
}
EXPORT media_status_t AMediaExtractor_selectTrack(AMediaExtractor *e, size_t idx) { return (media_status_t)ex_op(e, 2, (int64_t)idx); }
EXPORT media_status_t AMediaExtractor_unselectTrack(AMediaExtractor *e, size_t idx) { return (media_status_t)ex_op(e, 3, (int64_t)idx); }
EXPORT bool AMediaExtractor_advance(AMediaExtractor *e) { return ex_op(e, 4, 0) == 1; }
EXPORT media_status_t AMediaExtractor_seekTo(AMediaExtractor *e, int64_t us, SeekMode mode) {
  if ((unsigned)mode > 2) return AMEDIA_ERROR_INVALID_PARAMETER;
  return (media_status_t)ex_op(e, 50 + (int)mode, us);
}
EXPORT uint32_t AMediaExtractor_getSampleFlags(AMediaExtractor *e) { int64_t f = ex_op(e, 6, 0); return f < 0 ? 0 : (uint32_t)f; }
EXPORT int AMediaExtractor_getSampleTrackIndex(AMediaExtractor *e) { return (int)ex_op(e, 7, 0); }
EXPORT int64_t AMediaExtractor_getSampleTime(AMediaExtractor *e) { return ex_op(e, 8, 0); }
EXPORT ssize_t AMediaExtractor_getSampleSize(AMediaExtractor *e) { return (ssize_t)ex_op(e, 9, 0); }
EXPORT int64_t AMediaExtractor_getCachedDuration(AMediaExtractor *e) { return ex_op(e, 10, 0); }
EXPORT ssize_t AMediaExtractor_readSampleData(AMediaExtractor *e, uint8_t *buffer, size_t capacity) {
  jobject d = ex_obj(e, 2, 0);
  if (!d) return -1;
  jsize n = (*jenv)->GetArrayLength(jenv, (jarray)d);
  if ((size_t)n > capacity || !buffer) { del(d); return -1; }
  (*jenv)->GetByteArrayRegion(jenv, (jbyteArray)d, 0, n, (jbyte *)buffer);
  del(d);
  return n;
}
EXPORT PsshInfo *AMediaExtractor_getPsshInfo(AMediaExtractor *e) {
  if (!e) return 0;
  jobjectArray r = (jobjectArray)ex_obj(e, 3, 0);
  if (!r) return 0;
  jobjectArray ids = (jobjectArray)(*jenv)->GetObjectArrayElement(jenv, r, 0), data = (jobjectArray)(*jenv)->GetObjectArrayElement(jenv, r, 1);
  int n = ids ? (*jenv)->GetArrayLength(jenv, ids) : 0;
  size_t total = sizeof(PsshInfo) + (size_t)n * sizeof(PsshEntry);
  for (int i = 0; i < n; i++) { jobject d = (*jenv)->GetObjectArrayElement(jenv, data, i); total += d ? (size_t)(*jenv)->GetArrayLength(jenv, (jarray)d) : 0; del(d); }
  PsshInfo *p = calloc(1, total);
  if (p) {
    /* one block: the header, the entries, then their data (as AOSP lays it out) */
    uint8_t *tail = (uint8_t *)&p->entries[n];
    p->numentries = (size_t)n;
    for (int i = 0; i < n; i++) {
      jobject u = (*jenv)->GetObjectArrayElement(jenv, ids, i), d = (*jenv)->GetObjectArrayElement(jenv, data, i);
      if (u) (*jenv)->GetByteArrayRegion(jenv, (jbyteArray)u, 0, 16, (jbyte *)p->entries[i].uuid);
      size_t len = d ? (size_t)(*jenv)->GetArrayLength(jenv, (jarray)d) : 0;
      if (d) (*jenv)->GetByteArrayRegion(jenv, (jbyteArray)d, 0, (jsize)len, (jbyte *)tail);
      p->entries[i].datalen = len;
      p->entries[i].data = tail;
      tail += len;
      del(u); del(d);
    }
  }
  del(ids); del(data); del(r);
  free(e->pssh);
  e->pssh = p;   /* (the extractor's, as on a device) */
  return p;
}
EXPORT AMediaCodecCryptoInfo *AMediaExtractor_getSampleCryptoInfo(AMediaExtractor *e) {
  jobjectArray r = (jobjectArray)ex_obj(e, 4, 0);
  if (!r) return 0;
  jintArray head = (jintArray)(*jenv)->GetObjectArrayElement(jenv, r, 0), cl = (jintArray)(*jenv)->GetObjectArrayElement(jenv, r, 1),
      en = (jintArray)(*jenv)->GetObjectArrayElement(jenv, r, 2);
  jbyteArray key = (jbyteArray)(*jenv)->GetObjectArrayElement(jenv, r, 3), iv = (jbyteArray)(*jenv)->GetObjectArrayElement(jenv, r, 4);
  jint h[4] = {0};
  if (head) (*jenv)->GetIntArrayRegion(jenv, head, 0, 4, h);
  int n = h[0] > 0 ? h[0] : 0;
  size_t *c = calloc(2 * (size_t)(n ? n : 1), sizeof(size_t));
  uint8_t k[16] = {0}, v[16] = {0};
  for (int i = 0; c && i < n; i++) {
    jint a = 0, b = 0;
    if (cl && i < (*jenv)->GetArrayLength(jenv, cl)) (*jenv)->GetIntArrayRegion(jenv, cl, i, 1, &a);
    if (en && i < (*jenv)->GetArrayLength(jenv, en)) (*jenv)->GetIntArrayRegion(jenv, en, i, 1, &b);
    c[i] = (size_t)a; c[(n ? n : 1) + i] = (size_t)b;
  }
  if (key) (*jenv)->GetByteArrayRegion(jenv, key, 0, (*jenv)->GetArrayLength(jenv, key) < 16 ? (*jenv)->GetArrayLength(jenv, key) : 16, (jbyte *)k);
  if (iv) (*jenv)->GetByteArrayRegion(jenv, iv, 0, (*jenv)->GetArrayLength(jenv, iv) < 16 ? (*jenv)->GetArrayLength(jenv, iv) : 16, (jbyte *)v);
  AMediaCodecCryptoInfo *ci = c ? AMediaCodecCryptoInfo_new(n, k, v, (cryptoinfo_mode_t)h[1], c, c + (n ? n : 1)) : 0;
  if (ci) { cryptoinfo_pattern_t p = {h[2], h[3]}; ci->pattern = p; }
  free(c);
  del(head); del(cl); del(en); del(key); del(iv); del(r);
  return ci;
}
EXPORT AMediaFormat *AMediaExtractor_getFileFormat(AMediaExtractor *e) {
  AMediaFormat *f = AMediaFormat_new();
  jobject s = ex_obj(e, 5, 0);
  char *mime = s ? cstring(s) : 0;
  if (f && mime) AMediaFormat_setString(f, "mime", mime);
  free(mime);
  del(s);
  return f;
}
EXPORT media_status_t AMediaExtractor_getSampleFormat(AMediaExtractor *e, AMediaFormat *f) {
  if (!e || !f) return AMEDIA_ERROR_INVALID_PARAMETER;
  int track = AMediaExtractor_getSampleTrackIndex(e);
  if (track < 0) return AMEDIA_ERROR_END_OF_STREAM;
  AMediaFormat_clear(f);
  AMediaFormat_setInt32(f, "track-index", track);
  AMediaFormat *tf = AMediaExtractor_getTrackFormat(e, (size_t)track);
  const char *mime = 0;
  if (tf && AMediaFormat_getString(tf, "mime", &mime)) AMediaFormat_setString(f, "mime", mime);
  if (tf) AMediaFormat_delete(tf);
  return AMEDIA_OK;
}

// ==================================================================================================== muxers
struct AMediaMuxer { jobject m; int fd, started, stopped; AMediaFormat *tracks[16]; int ntracks; };
EXPORT AMediaMuxer *AMediaMuxer_new(int fd, OutputFormat format) {
  if (fd < 0 || (unsigned)format > 4 || !bridge || !m_muxNew) return 0;
  jobject l = (*jenv)->CallStaticObjectMethod(jenv, bridge, m_muxNew, (jint)format);
  if (jcheck(jenv)) l = 0;
  media_status_t st;
  jobject m = later_wait(l, &st);
  if (!m) return 0;
  AMediaMuxer *x = calloc(1, sizeof *x);
  if (!x) { del(m); return 0; }
  x->m = jg(m);
  x->fd = fd;
  return x;
}
EXPORT AMediaMuxer *AMediaMuxer_append(int fd, AppendMode mode) { return 0; }   /* (appending to a file: unsupported) */
static media_status_t mux_op(AMediaMuxer *x, int op, int a, float lat, float lon) {
  if (!x) return AMEDIA_ERROR_INVALID_OBJECT;
  int r = (*jenv)->CallStaticIntMethod(jenv, bridge, m_muxOp, x->m, op, a, lat, lon);
  return jcheck(jenv) ? AMEDIA_ERROR_UNKNOWN : (media_status_t)r;
}
EXPORT media_status_t AMediaMuxer_delete(AMediaMuxer *x) {
  if (!x) return AMEDIA_ERROR_INVALID_OBJECT;
  if (!x->stopped) mux_op(x, 4, 0, 0, 0);
  for (int i = 0; i < x->ntracks; i++) AMediaFormat_delete(x->tracks[i]);
  jfree(&x->m);
  free(x);
  return AMEDIA_OK;
}
EXPORT media_status_t AMediaMuxer_setLocation(AMediaMuxer *x, float lat, float lon) { return mux_op(x, 3, 0, lat, lon); }
EXPORT media_status_t AMediaMuxer_setOrientationHint(AMediaMuxer *x, int deg) { return mux_op(x, 2, deg, 0, 0); }
EXPORT ssize_t AMediaMuxer_addTrack(AMediaMuxer *x, const AMediaFormat *format) {
  if (!x || !format) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject f = format_to_java(format);
  int r = f ? (*jenv)->CallStaticIntMethod(jenv, bridge, m_muxAdd, x->m, f) : AMEDIA_ERROR_UNKNOWN;
  if (jcheck(jenv)) r = AMEDIA_ERROR_UNKNOWN;
  del(f);
  if (r >= 0 && x->ntracks < 16) {
    AMediaFormat *c = AMediaFormat_new();
    if (c) { AMediaFormat_copy(c, (AMediaFormat *)format); x->tracks[x->ntracks++] = c; }
  }
  return r;
}
EXPORT media_status_t AMediaMuxer_start(AMediaMuxer *x) { media_status_t st = mux_op(x, 1, 0, 0, 0); if (!st) x->started = 1; return st; }
EXPORT media_status_t AMediaMuxer_writeSampleData(AMediaMuxer *x, size_t track, const uint8_t *data, const AMediaCodecBufferInfo *info) {
  if (!x || !data || !info || info->offset < 0 || info->size < 0) return AMEDIA_ERROR_INVALID_PARAMETER;
  jbyteArray d = jbytes(data + info->offset, (size_t)info->size);
  int r = d ? (*jenv)->CallStaticIntMethod(jenv, bridge, m_muxWrite, x->m, (jint)track, d, (jint)info->flags, (jlong)info->presentationTimeUs) : AMEDIA_ERROR_UNKNOWN;
  if (jcheck(jenv)) r = AMEDIA_ERROR_UNKNOWN;
  del(d);
  return (media_status_t)r;
}
/* stop: the file Java wrote, to the app's fd */
EXPORT media_status_t AMediaMuxer_stop(AMediaMuxer *x) {
  if (!x) return AMEDIA_ERROR_INVALID_OBJECT;
  if (!x->started || x->stopped) return AMEDIA_ERROR_INVALID_OPERATION;
  jobject l = (*jenv)->CallStaticObjectMethod(jenv, bridge, m_muxStop, x->m);
  if (jcheck(jenv)) l = 0;
  media_status_t st;
  jobject b = later_wait(l, &st);
  x->stopped = 1;
  if (!b) return st ? st : AMEDIA_ERROR_UNKNOWN;
  size_t n;
  uint8_t *d = cbytes(b, &n);
  del(b);
  if (!d) return AMEDIA_ERROR_UNKNOWN;
  size_t done = 0;
  while (done < n) {
    ssize_t w = write(x->fd, d + done, n - done);
    if (w <= 0) break;
    done += (size_t)w;
  }
  free(d);
  return done == n ? AMEDIA_OK : AMEDIA_ERROR_IO;
}
EXPORT ssize_t AMediaMuxer_getTrackCount(AMediaMuxer *x) { return x ? x->ntracks : AMEDIA_ERROR_INVALID_OBJECT; }
EXPORT AMediaFormat *AMediaMuxer_getTrackFormat(AMediaMuxer *x, size_t idx) {
  if (!x || idx >= (size_t)x->ntracks) return 0;
  AMediaFormat *c = AMediaFormat_new();
  if (c) AMediaFormat_copy(c, x->tracks[idx]);
  return c;
}

// ==================================================================================================== DRM
enum { DRM_OPEN = 1, DRM_CLOSE, DRM_KEY_REQUEST, DRM_KEY_RESPONSE, DRM_RESTORE, DRM_REMOVE, DRM_QUERY, DRM_PROVISION_REQUEST, DRM_PROVISION_RESPONSE,
       DRM_STOPS, DRM_RELEASE_STOPS, DRM_PROP_STRING, DRM_PROP_BYTES, DRM_SET_STRING, DRM_SET_BYTES, DRM_ENCRYPT, DRM_DECRYPT, DRM_SIGN, DRM_VERIFY,
       DRM_CLOSE_ALL = 21 };
typedef struct DSession { uint8_t *id; size_t len; struct DSession *next; } DSession;
struct AMediaDrm {
  jobject drm;
  AMediaDrmEventListener ev;
  AMediaDrmExpirationUpdateListener exp;
  AMediaDrmKeysChangeListener keys;
  DSession *sessions;
  /* what calls hand back, kept until the next such call (as AOSP keeps them) */
  uint8_t *keyRequest, *provRequest, *keySetId, *propBytes;
  char *defaultUrl, *serverUrl, *propString, **query;
  int nquery;
  uint8_t **stops;
  int nstops;
};
EXPORT bool AMediaDrm_isCryptoSchemeSupported(const uint8_t *uuid, const char *mime) {
  if (!uuid) return false;
  jbyteArray u = jbytes(uuid, 16);
  jstring m = mime ? (*jenv)->NewStringUTF(jenv, mime) : 0;
  int r = u ? (*jenv)->CallStaticIntMethod(jenv, bridge, m_drmSupported, u, m) : 0;
  if (jcheck(jenv)) r = 0;
  del(u); del(m);
  return r == 1;
}
EXPORT AMediaDrm *AMediaDrm_createByUUID(const uint8_t *uuid) {
  if (!uuid || !bridge || !m_drmNew) return 0;
  AMediaDrm *d = calloc(1, sizeof *d);
  if (!d) return 0;
  jbyteArray u = jbytes(uuid, 16);
  jobject o = u ? (*jenv)->CallStaticObjectMethod(jenv, bridge, m_drmNew, u, P2J(d)) : 0;
  if (jcheck(jenv)) o = 0;
  del(u);
  if (!o) { free(d); return 0; }
  d->drm = jg(o);
  return d;
}
/* a DRM call: its status, and its result (a local reference) in *out */
static media_status_t drm_call(AMediaDrm *d, int op, const void *a, size_t alen, const void *b, size_t blen, const char *s, int i, jobject x, jobject *out) {
  if (out) *out = 0;
  if (!d) return AMEDIA_ERROR_INVALID_OBJECT;
  jbyteArray ja = a ? jbytes(a, alen) : 0, jb = b ? jbytes(b, blen) : 0;
  jstring js = s ? (*jenv)->NewStringUTF(jenv, s) : 0;
  jobjectArray r = (jobjectArray)(*jenv)->CallStaticObjectMethod(jenv, bridge, m_drm, d->drm, op, ja, jb, js, i, x);
  if (jcheck(jenv)) r = 0;
  del(ja); del(jb); del(js);
  if (!r) return AMEDIA_ERROR_UNKNOWN;
  jobject st = (*jenv)->GetObjectArrayElement(jenv, r, 0);
  media_status_t status = (media_status_t)int_of(st, AMEDIA_ERROR_UNKNOWN);
  del(st);
  if (out) *out = (*jenv)->GetObjectArrayElement(jenv, r, 1);
  del(r);
  return status;
}
static void drm_free_kept(AMediaDrm *d) {
  free(d->keyRequest); free(d->provRequest); free(d->keySetId); free(d->propBytes);
  free(d->defaultUrl); free(d->serverUrl); free(d->propString);
  for (int i = 0; i < d->nquery; i++) free(d->query[i]);
  free(d->query);
  for (int i = 0; i < d->nstops; i++) free(d->stops[i]);
  free(d->stops);
}
EXPORT void AMediaDrm_release(AMediaDrm *d) {
  if (!d) return;
  d->ev = 0; d->exp = 0; d->keys = 0;
  drm_call(d, DRM_CLOSE_ALL, 0, 0, 0, 0, 0, 0, 0, 0);
  while (d->sessions) { DSession *s = d->sessions; d->sessions = s->next; free(s->id); free(s); }
  drm_free_kept(d);
  jfree(&d->drm);
  free(d);
}
EXPORT media_status_t AMediaDrm_setOnEventListener(AMediaDrm *d, AMediaDrmEventListener l) { if (!d) return AMEDIA_ERROR_INVALID_OBJECT; d->ev = l; return AMEDIA_OK; }
EXPORT media_status_t AMediaDrm_setOnExpirationUpdateListener(AMediaDrm *d, AMediaDrmExpirationUpdateListener l) { if (!d) return AMEDIA_ERROR_INVALID_OBJECT; d->exp = l; return AMEDIA_OK; }
EXPORT media_status_t AMediaDrm_setOnKeysChangeListener(AMediaDrm *d, AMediaDrmKeysChangeListener l) { if (!d) return AMEDIA_ERROR_INVALID_OBJECT; d->keys = l; return AMEDIA_OK; }
EXPORT media_status_t AMediaDrm_openSession(AMediaDrm *d, AMediaDrmSessionId *id) {
  if (!d || !id) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject r;
  media_status_t st = drm_call(d, DRM_OPEN, 0, 0, 0, 0, 0, 0, 0, &r);
  if (st) { del(r); return st; }
  DSession *s = calloc(1, sizeof *s);
  if (!s || !(s->id = cbytes(r, &s->len))) { free(s); del(r); return AMEDIA_ERROR_UNKNOWN; }
  del(r);
  s->next = d->sessions; d->sessions = s;
  id->ptr = s->id; id->length = s->len;   /* (valid until the session closes) */
  return AMEDIA_OK;
}
EXPORT media_status_t AMediaDrm_closeSession(AMediaDrm *d, const AMediaDrmSessionId *id) {
  if (!d || !id || !id->ptr) return AMEDIA_ERROR_INVALID_PARAMETER;
  media_status_t st = drm_call(d, DRM_CLOSE, id->ptr, id->length, 0, 0, 0, 0, 0, 0);
  for (DSession **p = &d->sessions; *p; p = &(*p)->next)
    if ((*p)->len == id->length && !memcmp((*p)->id, id->ptr, id->length)) { DSession *s = *p; *p = s->next; free(s->id); free(s); break; }
  return st;
}
static jobjectArray strings_of(const AMediaDrmKeyValue *kv, size_t n) {
  jobjectArray a = (*jenv)->NewObjectArray(jenv, 2 * (jsize)n, c_object, 0);
  for (size_t i = 0; a && kv && i < n; i++) {
    jstring k = (*jenv)->NewStringUTF(jenv, kv[i].mKey ? kv[i].mKey : ""), v = (*jenv)->NewStringUTF(jenv, kv[i].mValue ? kv[i].mValue : "");
    (*jenv)->SetObjectArrayElement(jenv, a, 2 * (jsize)i, k);
    (*jenv)->SetObjectArrayElement(jenv, a, 2 * (jsize)i + 1, v);
    del(k); del(v);
  }
  return a;
}
static media_status_t key_request(AMediaDrm *d, const AMediaDrmScope *scope, const uint8_t *init, size_t initSize, const char *mime, AMediaDrmKeyType type,
                                  const AMediaDrmKeyValue *opt, size_t nopt, const uint8_t **req, size_t *reqSize, const char **url, AMediaDrmKeyRequestType *rtype) {
  if (!d || !scope || !scope->ptr || !req || !reqSize) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobjectArray kv = strings_of(opt, nopt);
  jobject r;
  media_status_t st = drm_call(d, DRM_KEY_REQUEST, scope->ptr, scope->length, init, initSize, mime, (int)type, kv, &r);
  del(kv);
  if (st || !r) { del(r); return st ? st : AMEDIA_ERROR_UNKNOWN; }
  jobject data = (*jenv)->GetObjectArrayElement(jenv, (jobjectArray)r, 0), u = (*jenv)->GetObjectArrayElement(jenv, (jobjectArray)r, 1),
      t = (*jenv)->GetObjectArrayElement(jenv, (jobjectArray)r, 2);
  free(d->keyRequest); free(d->defaultUrl);
  size_t n;
  d->keyRequest = cbytes(data, &n);
  d->defaultUrl = u ? cstring(u) : 0;
  if (!d->defaultUrl && (d->defaultUrl = malloc(1))) d->defaultUrl[0] = 0;
  *req = d->keyRequest; *reqSize = d->keyRequest ? n : 0;
  if (url) *url = d->defaultUrl;
  if (rtype) *rtype = (AMediaDrmKeyRequestType)int_of(t, 0);
  del(data); del(u); del(t); del(r);
  return d->keyRequest ? AMEDIA_OK : AMEDIA_ERROR_UNKNOWN;
}
EXPORT media_status_t AMediaDrm_getKeyRequest(AMediaDrm *d, const AMediaDrmScope *scope, const uint8_t *init, size_t initSize, const char *mime, AMediaDrmKeyType type,
                                              const AMediaDrmKeyValue *opt, size_t nopt, const uint8_t **req, size_t *reqSize) {
  return key_request(d, scope, init, initSize, mime, type, opt, nopt, req, reqSize, 0, 0);
}
EXPORT media_status_t AMediaDrm_getKeyRequestWithDefaultUrlAndType(AMediaDrm *d, const AMediaDrmScope *scope, const uint8_t *init, size_t initSize, const char *mime,
                                                                   AMediaDrmKeyType type, const AMediaDrmKeyValue *opt, size_t nopt, const uint8_t **req,
                                                                   size_t *reqSize, const char **url, AMediaDrmKeyRequestType *rtype) {
  return key_request(d, scope, init, initSize, mime, type, opt, nopt, req, reqSize, url, rtype);
}
EXPORT media_status_t AMediaDrm_provideKeyResponse(AMediaDrm *d, const AMediaDrmScope *scope, const uint8_t *resp, size_t size, AMediaDrmKeySetId *keySetId) {
  if (!d || !scope || !scope->ptr || !resp || !keySetId) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject r;
  media_status_t st = drm_call(d, DRM_KEY_RESPONSE, scope->ptr, scope->length, resp, size, 0, 0, 0, &r);
  free(d->keySetId);
  size_t n = 0;
  d->keySetId = st ? 0 : cbytes(r, &n);
  del(r);
  keySetId->ptr = d->keySetId; keySetId->length = d->keySetId ? n : 0;
  return st;
}
EXPORT media_status_t AMediaDrm_restoreKeys(AMediaDrm *d, const AMediaDrmSessionId *id, const AMediaDrmKeySetId *ks) {
  if (!d || !id || !ks || !id->ptr || !ks->ptr) return AMEDIA_ERROR_INVALID_PARAMETER;
  return drm_call(d, DRM_RESTORE, id->ptr, id->length, ks->ptr, ks->length, 0, 0, 0, 0);
}
EXPORT media_status_t AMediaDrm_removeKeys(AMediaDrm *d, const AMediaDrmSessionId *ks) {
  if (!d || !ks || !ks->ptr) return AMEDIA_ERROR_INVALID_PARAMETER;
  return drm_call(d, DRM_REMOVE, ks->ptr, ks->length, 0, 0, 0, 0, 0, 0);
}
EXPORT media_status_t AMediaDrm_queryKeyStatus(AMediaDrm *d, const AMediaDrmSessionId *id, AMediaDrmKeyValue *kv, size_t *n) {
  if (!d || !id || !id->ptr || !n) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject r;
  media_status_t st = drm_call(d, DRM_QUERY, id->ptr, id->length, 0, 0, 0, 0, 0, &r);
  if (st || !r) { del(r); return st ? st : AMEDIA_ERROR_UNKNOWN; }
  int m = (*jenv)->GetArrayLength(jenv, (jarray)r) / 2;
  if ((size_t)m > *n || !kv) { *n = (size_t)m; del(r); return AMEDIA_DRM_SHORT_BUFFER; }
  for (int i = 0; i < d->nquery; i++) free(d->query[i]);
  free(d->query);
  d->query = calloc(2 * (size_t)(m ? m : 1), sizeof(char *));
  d->nquery = d->query ? 2 * m : 0;
  for (int i = 0; i < d->nquery; i++) { jobject s = (*jenv)->GetObjectArrayElement(jenv, (jobjectArray)r, i); d->query[i] = cstring(s); del(s); }
  for (int i = 0; i < m && d->query; i++) { kv[i].mKey = d->query[2 * i]; kv[i].mValue = d->query[2 * i + 1]; }
  *n = (size_t)m;
  del(r);
  return AMEDIA_OK;
}
EXPORT media_status_t AMediaDrm_getProvisionRequest(AMediaDrm *d, const uint8_t **req, size_t *size, const char **url) {
  if (!d || !req || !size || !url) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject r;
  media_status_t st = drm_call(d, DRM_PROVISION_REQUEST, 0, 0, 0, 0, 0, 0, 0, &r);
  if (st || !r) { del(r); return st ? st : AMEDIA_ERROR_UNKNOWN; }
  jobject data = (*jenv)->GetObjectArrayElement(jenv, (jobjectArray)r, 0), u = (*jenv)->GetObjectArrayElement(jenv, (jobjectArray)r, 1);
  free(d->provRequest); free(d->serverUrl);
  size_t n = 0;
  d->provRequest = cbytes(data, &n);
  d->serverUrl = u ? cstring(u) : 0;
  if (!d->serverUrl && (d->serverUrl = malloc(1))) d->serverUrl[0] = 0;
  *req = d->provRequest; *size = n; *url = d->serverUrl;
  del(data); del(u); del(r);
  return AMEDIA_OK;
}
EXPORT media_status_t AMediaDrm_provideProvisionResponse(AMediaDrm *d, const uint8_t *resp, size_t size) {
  if (!d || !resp) return AMEDIA_ERROR_INVALID_PARAMETER;
  return drm_call(d, DRM_PROVISION_RESPONSE, resp, size, 0, 0, 0, 0, 0, 0);
}
EXPORT media_status_t AMediaDrm_getSecureStops(AMediaDrm *d, AMediaDrmSecureStop *stops, size_t *n) {
  if (!d || !n) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject r;
  media_status_t st = drm_call(d, DRM_STOPS, 0, 0, 0, 0, 0, 0, 0, &r);
  if (st || !r) { del(r); return st ? st : AMEDIA_ERROR_UNKNOWN; }
  int m = (*jenv)->GetArrayLength(jenv, (jarray)r);
  if ((size_t)m > *n || !stops) { *n = (size_t)m; del(r); return AMEDIA_DRM_SHORT_BUFFER; }
  for (int i = 0; i < d->nstops; i++) free(d->stops[i]);
  free(d->stops);
  d->stops = calloc(m ? (size_t)m : 1, sizeof(uint8_t *));
  d->nstops = d->stops ? m : 0;
  for (int i = 0; i < d->nstops; i++) {
    jobject b = (*jenv)->GetObjectArrayElement(jenv, (jobjectArray)r, i);
    size_t len = 0;
    d->stops[i] = cbytes(b, &len);
    stops[i].ptr = d->stops[i]; stops[i].length = len;
    del(b);
  }
  *n = (size_t)m;
  del(r);
  return AMEDIA_OK;
}
EXPORT media_status_t AMediaDrm_releaseSecureStops(AMediaDrm *d, const AMediaDrmSecureStop *ss) {
  if (!d || !ss || !ss->ptr) return AMEDIA_ERROR_INVALID_PARAMETER;
  return drm_call(d, DRM_RELEASE_STOPS, ss->ptr, ss->length, 0, 0, 0, 0, 0, 0);
}
EXPORT media_status_t AMediaDrm_getPropertyString(AMediaDrm *d, const char *name, const char **value) {
  if (!d || !name || !value) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject r;
  media_status_t st = drm_call(d, DRM_PROP_STRING, 0, 0, 0, 0, name, 0, 0, &r);
  if (st || !r) { del(r); return st ? st : AMEDIA_ERROR_UNKNOWN; }
  free(d->propString);
  d->propString = cstring(r);
  del(r);
  *value = d->propString;
  return d->propString ? AMEDIA_OK : AMEDIA_ERROR_UNKNOWN;
}
EXPORT media_status_t AMediaDrm_getPropertyByteArray(AMediaDrm *d, const char *name, AMediaDrmByteArray *value) {
  if (!d || !name || !value) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject r;
  media_status_t st = drm_call(d, DRM_PROP_BYTES, 0, 0, 0, 0, name, 0, 0, &r);
  if (st || !r) { del(r); return st ? st : AMEDIA_ERROR_UNKNOWN; }
  free(d->propBytes);
  size_t n = 0;
  d->propBytes = cbytes(r, &n);
  del(r);
  value->ptr = d->propBytes; value->length = n;
  return d->propBytes ? AMEDIA_OK : AMEDIA_ERROR_UNKNOWN;
}
EXPORT media_status_t AMediaDrm_setPropertyString(AMediaDrm *d, const char *name, const char *value) {
  if (!d || !name || !value) return AMEDIA_ERROR_INVALID_PARAMETER;
  jstring v = (*jenv)->NewStringUTF(jenv, value);
  media_status_t st = drm_call(d, DRM_SET_STRING, 0, 0, 0, 0, name, 0, v, 0);
  del(v);
  return st;
}
EXPORT media_status_t AMediaDrm_setPropertyByteArray(AMediaDrm *d, const char *name, const uint8_t *value, size_t size) {
  if (!d || !name || !value) return AMEDIA_ERROR_INVALID_PARAMETER;
  return drm_call(d, DRM_SET_BYTES, value, size, 0, 0, name, 0, 0, 0);
}
/* a crypto session's call: x = {key id, iv or message, input or signature} */
static media_status_t drm_crypto(AMediaDrm *d, int op, const AMediaDrmSessionId *id, const char *alg, const uint8_t *keyId, const uint8_t *v1, size_t n1,
                                 const uint8_t *v2, size_t n2, jobject *out) {
  if (!d || !id || !id->ptr || !alg || !keyId) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobjectArray x = (*jenv)->NewObjectArray(jenv, 3, c_object, 0);
  jbyteArray k = jbytes(keyId, 16), a = v1 ? jbytes(v1, n1) : 0, b = v2 ? jbytes(v2, n2) : 0;
  if (x) { (*jenv)->SetObjectArrayElement(jenv, x, 0, k); (*jenv)->SetObjectArrayElement(jenv, x, 1, a); (*jenv)->SetObjectArrayElement(jenv, x, 2, b); }
  del(k); del(a); del(b);
  media_status_t st = drm_call(d, op, id->ptr, id->length, 0, 0, alg, 0, x, out);
  del(x);
  return st;
}
static media_status_t drm_cipher(AMediaDrm *d, int op, const AMediaDrmSessionId *id, const char *alg, uint8_t *keyId, uint8_t *iv, const uint8_t *in, uint8_t *out, size_t n) {
  if (!iv || !in || !out) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject r;
  media_status_t st = drm_crypto(d, op, id, alg, keyId, iv, 16, in, n, &r);
  if (st || !r) { del(r); return st ? st : AMEDIA_ERROR_UNKNOWN; }
  jsize len = (*jenv)->GetArrayLength(jenv, (jarray)r);
  (*jenv)->GetByteArrayRegion(jenv, (jbyteArray)r, 0, (jsize)n < len ? (jsize)n : len, (jbyte *)out);
  del(r);
  return AMEDIA_OK;
}
EXPORT media_status_t AMediaDrm_encrypt(AMediaDrm *d, const AMediaDrmSessionId *id, const char *alg, uint8_t *keyId, uint8_t *iv, const uint8_t *in, uint8_t *out, size_t n) {
  return drm_cipher(d, DRM_ENCRYPT, id, alg, keyId, iv, in, out, n);
}
EXPORT media_status_t AMediaDrm_decrypt(AMediaDrm *d, const AMediaDrmSessionId *id, const char *alg, uint8_t *keyId, uint8_t *iv, const uint8_t *in, uint8_t *out, size_t n) {
  return drm_cipher(d, DRM_DECRYPT, id, alg, keyId, iv, in, out, n);
}
EXPORT media_status_t AMediaDrm_sign(AMediaDrm *d, const AMediaDrmSessionId *id, const char *alg, uint8_t *keyId, uint8_t *msg, size_t n, uint8_t *sig, size_t *sigSize) {
  if (!msg || !sig || !sigSize) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject r;
  media_status_t st = drm_crypto(d, DRM_SIGN, id, alg, keyId, msg, n, 0, 0, &r);
  if (st || !r) { del(r); return st ? st : AMEDIA_ERROR_UNKNOWN; }
  size_t len = (size_t)(*jenv)->GetArrayLength(jenv, (jarray)r);
  if (len > *sigSize) { *sigSize = len; del(r); return AMEDIA_DRM_SHORT_BUFFER; }
  (*jenv)->GetByteArrayRegion(jenv, (jbyteArray)r, 0, (jsize)len, (jbyte *)sig);
  *sigSize = len;
  del(r);
  return AMEDIA_OK;
}
EXPORT media_status_t AMediaDrm_verify(AMediaDrm *d, const AMediaDrmSessionId *id, const char *alg, uint8_t *keyId, const uint8_t *msg, size_t n, const uint8_t *sig, size_t sigSize) {
  if (!msg || !sig) return AMEDIA_ERROR_INVALID_PARAMETER;
  jobject r;
  media_status_t st = drm_crypto(d, DRM_VERIFY, id, alg, keyId, msg, n, sig, sigSize, &r);
  int ok = int_of(r, 0);
  del(r);
  return st ? st : ok ? AMEDIA_OK : AMEDIA_DRM_VERIFY_FAILED;
}
/* NativeBridge: a DRM's event (on NdkCallbacks): 1 an event (event, extra, data), 2 an expiration update (lo/hi),
 * 3 keys changed (keys {ids, statuses}, hasNew) */
EXPORT void a2w_drm_event(JNIEnv *env, jclass cls, jint handle, jint what, jobject session, jint event, jint extra, jobject data, jint lo, jint hi, jobject keys,
                          jint hasNew) {
  AMediaDrm *d = J2P(AMediaDrm *, handle);
  if (!d) return;
  size_t slen = 0, dlen = 0;
  uint8_t *sid = cbytes(session, &slen), *dat = cbytes(data, &dlen);
  AMediaDrmSessionId s = {sid, slen};
  if (what == 1 && d->ev) d->ev(d, &s, (AMediaDrmEventType)event, extra, dat, dlen);
  if (what == 2 && d->exp) d->exp(d, &s, (int64_t)((uint32_t)lo | (uint64_t)(uint32_t)hi << 32));
  if (what == 3 && d->keys && keys) {
    jobjectArray ids = (jobjectArray)(*jenv)->GetObjectArrayElement(jenv, (jobjectArray)keys, 0);
    jintArray st = (jintArray)(*jenv)->GetObjectArrayElement(jenv, (jobjectArray)keys, 1);
    int n = ids ? (*jenv)->GetArrayLength(jenv, ids) : 0;
    AMediaDrmKeyStatus *ks = calloc(n ? (size_t)n : 1, sizeof *ks);
    uint8_t **bufs = calloc(n ? (size_t)n : 1, sizeof *bufs);
    for (int i = 0; ks && bufs && i < n; i++) {
      jobject b = (*jenv)->GetObjectArrayElement(jenv, ids, i);
      size_t len = 0;
      bufs[i] = cbytes(b, &len);
      del(b);
      jint code = 0;
      (*jenv)->GetIntArrayRegion(jenv, st, i, 1, &code);
      ks[i].keyId.ptr = bufs[i]; ks[i].keyId.length = len;
      /* (Java's codes: usable 0, expired 1, output not allowed 2, pending 3, internal error 4: the NDK's order) */
      ks[i].keyType = (AMediaDrmKeyStatusType)code;
    }
    if (ks && bufs) d->keys(d, &s, ks, (size_t)n, hasNew != 0);
    for (int i = 0; bufs && i < n; i++) free(bufs[i]);
    free(bufs); free(ks);
    del(ids); del(st);
  }
  free(sid); free(dat);
}
