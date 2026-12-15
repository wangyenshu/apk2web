// The NDK's camera (camera2: libcamera2ndk) and image readers (AImageReader, AImage of libmediandk) for the apk2web
// emulator, over Java's camera2 and ImageReader through a2w.NativeBridge (naCamera*, naImage*). Included by android.c
// (it shares its JNI state).
//
// A camera opens asynchronously, as on a device: openCamera returns the device at once, and sessions and requests
// made before Java's camera is open wait in NativeBridge until it is. Java's events come back through
// a2w_camera_event, a2w_camera_capture and a2w_image_available, on a Java thread of their own (NativeBridge's
// "NdkCallbacks" handler), where the app's callbacks run, as on a device's camera threads. Metadata: Java's values by
// key name, as the NDK's tags and types (camera_tags.inc, generated from NdkCameraMetadataTags.h).
#include <camera/NdkCameraManager.h>
#include <camera/NdkCameraDevice.h>
#include <camera/NdkCameraCaptureSession.h>
#include <camera/NdkCaptureRequest.h>
#include <camera/NdkCameraMetadata.h>
#include <media/NdkImageReader.h>
#include <media/NdkImage.h>
#include "camera_tags.inc"

static jmethodID m_irNew, m_irObj, m_irOp, m_irTime, m_irPlane, m_camIds, m_camMeta, m_camTemplate, m_camOpen, m_camSession, m_camCapture, m_camOp;
static jclass c_object, c_string;
static void camera_init(JNIEnv *e) {
#define M(v, n, s) v = (*e)->GetStaticMethodID(e, bridge, n, s); jcheck(e)
  M(m_irNew, "naImageReader", "(IIIII)Ljava/lang/Object;");
  M(m_irObj, "naImageObj", "(Ljava/lang/Object;I)Ljava/lang/Object;");
  M(m_irOp, "naImageOp", "(Ljava/lang/Object;II)I");
  M(m_irTime, "naImageTime", "(Ljava/lang/Object;)J");
  M(m_irPlane, "naImagePlane", "(Ljava/lang/Object;I)[B");
  M(m_camIds, "naCameraIds", "()[Ljava/lang/String;");
  M(m_camMeta, "naCameraMeta", "(Ljava/lang/String;Ljava/lang/Object;)[Ljava/lang/Object;");
  M(m_camTemplate, "naCameraTemplate", "(Ljava/lang/String;I)[Ljava/lang/Object;");
  M(m_camOpen, "naCameraOpen", "(Ljava/lang/String;I)Ljava/lang/Object;");
  M(m_camSession, "naCameraSession", "(Ljava/lang/Object;[Ljava/lang/Object;I)Ljava/lang/Object;");
  M(m_camCapture, "naCameraCapture", "(Ljava/lang/Object;I[Ljava/lang/Object;[Ljava/lang/String;[Ljava/lang/Object;II)I");
  M(m_camOp, "naCameraOp", "(Ljava/lang/Object;I)I");
#undef M
  jclass c = (*e)->FindClass(e, "java/lang/Object");
  if (c) c_object = (jclass)(*e)->NewGlobalRef(e, c);
  c = (*e)->FindClass(e, "java/lang/String");
  if (c) c_string = (jclass)(*e)->NewGlobalRef(e, c);
  jcheck(e);
}

// ==================================================================================================== metadata
typedef struct { uint32_t tag; uint8_t type; uint32_t count; void *data; } MEntry;
struct ACameraMetadata { MEntry *e; int n, cap; uint32_t *tags; };
static int msize(int type) { return type == ACAMERA_TYPE_BYTE ? 1 : type == ACAMERA_TYPE_INT32 || type == ACAMERA_TYPE_FLOAT ? 4 : 8; }
static int tag_info(uint32_t tag) {   /* its index in CAM_TAGS, or -1 */
  for (int i = 0; i < (int)(sizeof CAM_TAGS / sizeof CAM_TAGS[0]); i++) if (CAM_TAGS[i].tag == tag) return i;
  return -1;
}
static int tag_named(const char *name) {
  for (int i = 0; i < (int)(sizeof CAM_TAGS / sizeof CAM_TAGS[0]); i++) if (!strcmp(CAM_TAGS[i].name, name)) return i;
  return -1;
}
static ACameraMetadata *meta_new(void) { return calloc(1, sizeof(ACameraMetadata)); }
static MEntry *meta_find(const ACameraMetadata *m, uint32_t tag) {
  for (int i = 0; m && i < m->n; i++) if (m->e[i].tag == tag) return &m->e[i];
  return 0;
}
/* an entry (count 0: removed) */
static camera_status_t meta_set(ACameraMetadata *m, uint32_t tag, int type, uint32_t count, const void *data) {
  if (!m || (count && !data)) return ACAMERA_ERROR_INVALID_PARAMETER;
  MEntry *x = meta_find(m, tag);
  if (!count) {
    if (x) { free(x->data); *x = m->e[--m->n]; }
    return ACAMERA_OK;
  }
  if (!x) {
    if (m->n == m->cap) {
      int cap = m->cap ? 2 * m->cap : 16;
      MEntry *e = realloc(m->e, cap * sizeof *e);
      if (!e) return ACAMERA_ERROR_NOT_ENOUGH_MEMORY;
      m->e = e; m->cap = cap;
    }
    x = &m->e[m->n++];
    x->tag = tag; x->data = 0;
  }
  void *d = malloc((size_t)count * msize(type));
  if (!d) return ACAMERA_ERROR_NOT_ENOUGH_MEMORY;
  memcpy(d, data, (size_t)count * msize(type));
  free(x->data);
  x->data = d; x->type = (uint8_t)type; x->count = count;
  return ACAMERA_OK;
}
static void meta_free(ACameraMetadata *m) {
  if (!m) return;
  for (int i = 0; i < m->n; i++) free(m->e[i].data);
  free(m->e); free(m->tags); free(m);
}
static ACameraMetadata *meta_copy(const ACameraMetadata *src) {
  ACameraMetadata *m = meta_new();
  for (int i = 0; m && src && i < src->n; i++) meta_set(m, src->e[i].tag, src->e[i].type, src->e[i].count, src->e[i].data);
  return m;
}
static camera_status_t meta_get(const ACameraMetadata *m, uint32_t tag, ACameraMetadata_const_entry *entry) {
  if (!m || !entry) return ACAMERA_ERROR_INVALID_PARAMETER;
  MEntry *x = meta_find(m, tag);
  if (!x) return ACAMERA_ERROR_METADATA_NOT_FOUND;
  entry->tag = x->tag; entry->type = x->type; entry->count = x->count; entry->data.u8 = x->data;
  return ACAMERA_OK;
}
static camera_status_t meta_tags(const ACameraMetadata *cm, int32_t *n, const uint32_t **tags) {
  ACameraMetadata *m = (ACameraMetadata *)cm;
  if (!m || !n || !tags) return ACAMERA_ERROR_INVALID_PARAMETER;
  free(m->tags);
  m->tags = malloc((m->n ? m->n : 1) * sizeof(uint32_t));
  for (int i = 0; m->tags && i < m->n; i++) m->tags[i] = m->e[i].tag;
  *n = m->n; *tags = m->tags;
  return ACAMERA_OK;
}
/* values {type, count, words...} (NativeBridge.MetaCodec) as the tag's own type */
static void meta_set_words(ACameraMetadata *m, int ti, const int32_t *v, int len) {
  if (len < 2) return;
  int type = v[0], count = v[1], to = CAM_TAGS[ti].type;
  const int32_t *w = v + 2;
  int wide = type == ACAMERA_TYPE_INT64 || type == ACAMERA_TYPE_DOUBLE || type == ACAMERA_TYPE_RATIONAL;
  if (count < 0 || len - 2 < count * (wide ? 2 : 1)) return;
  if (to == ACAMERA_TYPE_RATIONAL && type != ACAMERA_TYPE_RATIONAL) return;
  int n = to == ACAMERA_TYPE_RATIONAL ? count : count, esz = msize(to);
  uint8_t *d = malloc((size_t)(n ? n : 1) * esz);
  if (!d) return;
  for (int i = 0; i < n; i++) {
    int64_t iv = 0; double fv = 0;
    switch (type) {
      case ACAMERA_TYPE_BYTE: case ACAMERA_TYPE_INT32: iv = w[i]; fv = (double)iv; break;
      case ACAMERA_TYPE_FLOAT: { float f; memcpy(&f, &w[i], 4); fv = f; iv = (int64_t)f; break; }
      case ACAMERA_TYPE_INT64: iv = (int64_t)((uint32_t)w[2 * i] | (uint64_t)(uint32_t)w[2 * i + 1] << 32); fv = (double)iv; break;
      case ACAMERA_TYPE_DOUBLE: { uint64_t b = (uint32_t)w[2 * i] | (uint64_t)(uint32_t)w[2 * i + 1] << 32; memcpy(&fv, &b, 8); iv = (int64_t)fv; break; }
      default: break;
    }
    uint8_t *p = d + (size_t)i * esz;
    switch (to) {
      case ACAMERA_TYPE_BYTE: *p = (uint8_t)iv; break;
      case ACAMERA_TYPE_INT32: { int32_t x = (int32_t)iv; memcpy(p, &x, 4); break; }
      case ACAMERA_TYPE_FLOAT: { float x = (float)fv; memcpy(p, &x, 4); break; }
      case ACAMERA_TYPE_INT64: memcpy(p, &iv, 8); break;
      case ACAMERA_TYPE_DOUBLE: memcpy(p, &fv, 8); break;
      default: { ACameraMetadata_rational r = {w[2 * i], w[2 * i + 1]}; memcpy(p, &r, 8); }
    }
  }
  meta_set(m, CAM_TAGS[ti].tag, to, (uint32_t)n, d);
  free(d);
}
/* NativeBridge.naCameraMeta's {names, values} -> metadata */
static ACameraMetadata *meta_from_java(jobjectArray r) {
  JNIEnv *e = jenv;
  ACameraMetadata *m = meta_new();
  if (!r || !m) return m;
  jobjectArray names = (jobjectArray)(*e)->GetObjectArrayElement(e, r, 0), vals = (jobjectArray)(*e)->GetObjectArrayElement(e, r, 1);
  int n = names ? (*e)->GetArrayLength(e, names) : 0;
  for (int i = 0; i < n; i++) {
    jstring js = (jstring)(*e)->GetObjectArrayElement(e, names, i);
    jintArray jv = (jintArray)(*e)->GetObjectArrayElement(e, vals, i);
    const char *s = js ? (*e)->GetStringUTFChars(e, js, 0) : 0;
    int ti = s ? tag_named(s) : -1, len = jv ? (*e)->GetArrayLength(e, jv) : 0;
    if (ti >= 0 && len >= 2) {
      int32_t *v = malloc((size_t)len * 4);
      if (v) { (*e)->GetIntArrayRegion(e, jv, 0, len, (jint *)v); meta_set_words(m, ti, v, len); free(v); }
    }
    if (s) (*e)->ReleaseStringUTFChars(e, js, s);
    if (js) (*e)->DeleteLocalRef(e, js);
    if (jv) (*e)->DeleteLocalRef(e, jv);
  }
  if (names) (*e)->DeleteLocalRef(e, names);
  if (vals) (*e)->DeleteLocalRef(e, vals);
  return m;
}
static ACameraMetadata *meta_of_java(const char *id, jobject result) {
  if (!bridge || !m_camMeta) return 0;
  jstring js = id ? (*jenv)->NewStringUTF(jenv, id) : 0;
  jobjectArray r = (jobjectArray)(*jenv)->CallStaticObjectMethod(jenv, bridge, m_camMeta, js, result);
  if (js) (*jenv)->DeleteLocalRef(jenv, js);
  if (jcheck(jenv) || !r) return 0;
  ACameraMetadata *m = meta_from_java(r);
  (*jenv)->DeleteLocalRef(jenv, r);
  return m;
}
EXPORT camera_status_t ACameraMetadata_getConstEntry(const ACameraMetadata *m, uint32_t tag, ACameraMetadata_const_entry *entry) { return meta_get(m, tag, entry); }
EXPORT camera_status_t ACameraMetadata_getAllTags(const ACameraMetadata *m, int32_t *n, const uint32_t **tags) { return meta_tags(m, n, tags); }
EXPORT ACameraMetadata *ACameraMetadata_copy(const ACameraMetadata *src) { return src ? meta_copy(src) : 0; }
EXPORT void ACameraMetadata_free(ACameraMetadata *m) { meta_free(m); }
EXPORT bool ACameraMetadata_isLogicalMultiCamera(const ACameraMetadata *m, size_t *n, const char *const **ids) {
  if (n) *n = 0;
  if (ids) *ids = 0;
  return false;
}
EXPORT camera_status_t ACameraMetadata_getTagFromName(const ACameraMetadata *m, const char *name, uint32_t *tag) {
  if (!name || !tag) return ACAMERA_ERROR_INVALID_PARAMETER;
  int i = tag_named(name);
  if (i < 0) return ACAMERA_ERROR_METADATA_NOT_FOUND;
  *tag = CAM_TAGS[i].tag;
  return ACAMERA_OK;
}
EXPORT ACameraMetadata *ACameraMetadata_fromCameraMetadata(JNIEnv *env, jobject cameraMetadata) { return cameraMetadata ? meta_of_java(0, cameraMetadata) : 0; }

// ==================================================================================================== image readers
struct AImageReader {
  jobject reader, surface;
  ANativeWindow *window;
  int32_t w, h, fmt, max;
  uint64_t usage;
  AImageReader_ImageListener listener;
  AImageReader_BufferRemovedListener removed;
  int acquired;
};
struct AImage {
  AImageReader *reader;
  jobject image;
  int32_t w, h, fmt, nplanes;
  int64_t ts;
  AImageCropRect crop;
  uint8_t *planes[3];
  int len[3];
  int32_t rowstride[3], pixstride[3];
};
static int irop(jobject o, int op, int a) {
  int r = o && bridge ? (*jenv)->CallStaticIntMethod(jenv, bridge, m_irOp, o, op, a) : -1;
  return jcheck(jenv) ? -1 : r;
}
static media_status_t reader_new(int32_t w, int32_t h, int32_t fmt, uint64_t usage, int32_t max, AImageReader **out) {
  if (!out || w < 1 || h < 1 || max < 1) return AMEDIA_ERROR_INVALID_PARAMETER;
  *out = 0;
  switch (fmt) {
    case AIMAGE_FORMAT_RGBA_8888: case AIMAGE_FORMAT_RGBX_8888: case AIMAGE_FORMAT_RGB_888: case AIMAGE_FORMAT_RGB_565:
    case AIMAGE_FORMAT_RGBA_FP16: case AIMAGE_FORMAT_YUV_420_888: case AIMAGE_FORMAT_JPEG: case AIMAGE_FORMAT_PRIVATE:
    case AIMAGE_FORMAT_Y8: case AIMAGE_FORMAT_HEIC: case AIMAGE_FORMAT_DEPTH16: case AIMAGE_FORMAT_RAW16: break;
    default: return AMEDIA_ERROR_INVALID_PARAMETER;
  }
  AImageReader *r = calloc(1, sizeof *r);
  if (!r) return AMEDIA_ERROR_UNKNOWN;
  r->w = w; r->h = h; r->fmt = fmt; r->max = max; r->usage = usage;
  r->reader = bridge && m_irNew ? jg((*jenv)->CallStaticObjectMethod(jenv, bridge, m_irNew, w, h, fmt, max, P2J(r))) : 0;
  if (r->reader) r->surface = jg((*jenv)->CallStaticObjectMethod(jenv, bridge, m_irObj, r->reader, 1));
  if (!r->reader || !r->surface) { if (r->reader) jfree(&r->reader); free(r); return AMEDIA_ERROR_UNKNOWN; }
  *out = r;
  return AMEDIA_OK;
}
EXPORT media_status_t AImageReader_new(int32_t w, int32_t h, int32_t fmt, int32_t max, AImageReader **out) { return reader_new(w, h, fmt, 0, max, out); }
EXPORT media_status_t AImageReader_newWithUsage(int32_t w, int32_t h, int32_t fmt, uint64_t usage, int32_t max, AImageReader **out) { return reader_new(w, h, fmt, usage, max, out); }
EXPORT media_status_t AImageReader_newWithDataSpace(int32_t w, int32_t h, uint64_t usage, int32_t max, uint32_t hbf, int32_t dataSpace, AImageReader **out) {
  /* the hardware buffer formats the public image formats map to (RGBA 1, RGBX 2, RGB 3, 565 4, FP16 0x16, YCbCr 0x23, BLOB 0x21) */
  int32_t fmt = hbf == 1 ? AIMAGE_FORMAT_RGBA_8888 : hbf == 2 ? AIMAGE_FORMAT_RGBX_8888 : hbf == 3 ? AIMAGE_FORMAT_RGB_888 : hbf == 4 ? AIMAGE_FORMAT_RGB_565
      : hbf == 0x16 ? AIMAGE_FORMAT_RGBA_FP16 : hbf == 0x23 ? AIMAGE_FORMAT_YUV_420_888 : hbf == 0x21 ? AIMAGE_FORMAT_JPEG : (int32_t)hbf;
  return reader_new(w, h, fmt, usage, max, out);
}
EXPORT void AImageReader_delete(AImageReader *r) {
  if (!r) return;
  r->listener.onImageAvailable = 0;
  irop(r->reader, 41, 0);
  if (r->window) ANativeWindow_release(r->window);
  jfree(&r->surface); jfree(&r->reader);
  free(r);
}
EXPORT media_status_t AImageReader_getWindow(AImageReader *r, ANativeWindow **w) {
  if (!r || !w) return AMEDIA_ERROR_INVALID_PARAMETER;
  if (!r->window) r->window = ANativeWindow_fromSurface(jenv, r->surface);
  *w = r->window;
  return r->window ? AMEDIA_OK : AMEDIA_ERROR_UNKNOWN;
}
EXPORT media_status_t AImageReader_getWidth(const AImageReader *r, int32_t *v) { if (!r || !v) return AMEDIA_ERROR_INVALID_PARAMETER; *v = r->w; return AMEDIA_OK; }
EXPORT media_status_t AImageReader_getHeight(const AImageReader *r, int32_t *v) { if (!r || !v) return AMEDIA_ERROR_INVALID_PARAMETER; *v = r->h; return AMEDIA_OK; }
EXPORT media_status_t AImageReader_getFormat(const AImageReader *r, int32_t *v) { if (!r || !v) return AMEDIA_ERROR_INVALID_PARAMETER; *v = r->fmt; return AMEDIA_OK; }
EXPORT media_status_t AImageReader_getMaxImages(const AImageReader *r, int32_t *v) { if (!r || !v) return AMEDIA_ERROR_INVALID_PARAMETER; *v = r->max; return AMEDIA_OK; }
static media_status_t acquire(AImageReader *r, AImage **out, int latest) {
  if (!r || !out) return AMEDIA_ERROR_INVALID_PARAMETER;
  *out = 0;
  if (r->acquired >= r->max) return AMEDIA_IMGREADER_MAX_IMAGES_ACQUIRED;
  jobject im = (*jenv)->CallStaticObjectMethod(jenv, bridge, m_irObj, r->reader, latest ? 3 : 2);
  if (jcheck(jenv)) im = 0;
  if (!im) return irop(r->reader, 9, 0) == 1 ? AMEDIA_IMGREADER_MAX_IMAGES_ACQUIRED : AMEDIA_IMGREADER_NO_BUFFER_AVAILABLE;
  AImage *a = calloc(1, sizeof *a);
  if (!a) { (*jenv)->DeleteLocalRef(jenv, im); return AMEDIA_ERROR_UNKNOWN; }
  a->reader = r;
  a->image = jg(im);
  a->w = irop(a->image, 10, 0); a->h = irop(a->image, 11, 0); a->fmt = irop(a->image, 12, 0);
  a->nplanes = irop(a->image, 13, 0);
  if (a->nplanes < 0) a->nplanes = 0;
  if (a->nplanes > 3) a->nplanes = 3;
  a->crop.left = irop(a->image, 14, 0); a->crop.top = irop(a->image, 15, 0); a->crop.right = irop(a->image, 16, 0); a->crop.bottom = irop(a->image, 17, 0);
  a->ts = (*jenv)->CallStaticLongMethod(jenv, bridge, m_irTime, a->image);
  jcheck(jenv);
  for (int i = 0; i < a->nplanes; i++) { a->rowstride[i] = irop(a->image, 20 + i, 0); a->pixstride[i] = irop(a->image, 30 + i, 0); }
  r->acquired++;
  *out = a;
  return AMEDIA_OK;
}
EXPORT media_status_t AImageReader_acquireNextImage(AImageReader *r, AImage **out) { return acquire(r, out, 0); }
EXPORT media_status_t AImageReader_acquireLatestImage(AImageReader *r, AImage **out) { return acquire(r, out, 1); }
EXPORT media_status_t AImageReader_acquireNextImageAsync(AImageReader *r, AImage **out, int *fence) { if (fence) *fence = -1; return acquire(r, out, 0); }
EXPORT media_status_t AImageReader_acquireLatestImageAsync(AImageReader *r, AImage **out, int *fence) { if (fence) *fence = -1; return acquire(r, out, 1); }
EXPORT media_status_t AImageReader_setImageListener(AImageReader *r, AImageReader_ImageListener *l) {
  if (!r) return AMEDIA_ERROR_INVALID_PARAMETER;
  if (l) r->listener = *l; else memset(&r->listener, 0, sizeof r->listener);
  return AMEDIA_OK;
}
EXPORT media_status_t AImageReader_setBufferRemovedListener(AImageReader *r, AImageReader_BufferRemovedListener *l) {
  if (!r) return AMEDIA_ERROR_INVALID_PARAMETER;
  if (l) r->removed = *l; else memset(&r->removed, 0, sizeof r->removed);
  return AMEDIA_OK;
}
/* NativeBridge: a reader has a new image (on its event thread) */
EXPORT void a2w_image_available(JNIEnv *env, jclass cls, jint handle) {
  AImageReader *r = J2P(AImageReader *, handle);
  if (r && r->listener.onImageAvailable) r->listener.onImageAvailable(r->listener.context, r);
}
EXPORT void AImage_delete(AImage *a) {
  if (!a) return;
  irop(a->image, 40, 0);
  jfree(&a->image);
  if (a->reader && a->reader->acquired > 0) a->reader->acquired--;
  for (int i = 0; i < 3; i++) free(a->planes[i]);
  free(a);
}
EXPORT void AImage_deleteAsync(AImage *a, int fence) { if (fence >= 0) close(fence); AImage_delete(a); }
EXPORT media_status_t AImage_getWidth(const AImage *a, int32_t *v) { if (!a || !v) return AMEDIA_ERROR_INVALID_PARAMETER; *v = a->w; return AMEDIA_OK; }
EXPORT media_status_t AImage_getHeight(const AImage *a, int32_t *v) { if (!a || !v) return AMEDIA_ERROR_INVALID_PARAMETER; *v = a->h; return AMEDIA_OK; }
EXPORT media_status_t AImage_getFormat(const AImage *a, int32_t *v) { if (!a || !v) return AMEDIA_ERROR_INVALID_PARAMETER; *v = a->fmt; return AMEDIA_OK; }
EXPORT media_status_t AImage_getCropRect(const AImage *a, AImageCropRect *v) { if (!a || !v) return AMEDIA_ERROR_INVALID_PARAMETER; *v = a->crop; return AMEDIA_OK; }
EXPORT media_status_t AImage_getTimestamp(const AImage *a, int64_t *v) { if (!a || !v) return AMEDIA_ERROR_INVALID_PARAMETER; *v = a->ts; return AMEDIA_OK; }
EXPORT media_status_t AImage_getNumberOfPlanes(const AImage *a, int32_t *v) { if (!a || !v) return AMEDIA_ERROR_INVALID_PARAMETER; *v = a->nplanes; return AMEDIA_OK; }
EXPORT media_status_t AImage_getPlanePixelStride(const AImage *a, int i, int32_t *v) {
  if (!a || !v || i < 0 || i >= a->nplanes) return AMEDIA_ERROR_INVALID_PARAMETER;
  if (a->fmt == AIMAGE_FORMAT_JPEG || a->fmt == AIMAGE_FORMAT_PRIVATE) return AMEDIA_ERROR_UNSUPPORTED;
  *v = a->pixstride[i];
  return AMEDIA_OK;
}
EXPORT media_status_t AImage_getPlaneRowStride(const AImage *a, int i, int32_t *v) {
  if (!a || !v || i < 0 || i >= a->nplanes) return AMEDIA_ERROR_INVALID_PARAMETER;
  if (a->fmt == AIMAGE_FORMAT_JPEG || a->fmt == AIMAGE_FORMAT_PRIVATE) return AMEDIA_ERROR_UNSUPPORTED;
  *v = a->rowstride[i];
  return AMEDIA_OK;
}
/* a plane's bytes: copied from Java once, kept until the image is deleted */
EXPORT media_status_t AImage_getPlaneData(const AImage *ca, int i, uint8_t **data, int *len) {
  AImage *a = (AImage *)ca;
  if (!a || !data || !len || i < 0 || i >= a->nplanes) return AMEDIA_ERROR_INVALID_PARAMETER;
  if (a->fmt == AIMAGE_FORMAT_PRIVATE) return AMEDIA_ERROR_UNSUPPORTED;
  if (!a->planes[i]) {
    jbyteArray b = (jbyteArray)(*jenv)->CallStaticObjectMethod(jenv, bridge, m_irPlane, a->image, i);
    if (jcheck(jenv) || !b) return AMEDIA_ERROR_UNKNOWN;
    int n = (*jenv)->GetArrayLength(jenv, b);
    a->planes[i] = malloc(n ? n : 1);
    if (a->planes[i]) { (*jenv)->GetByteArrayRegion(jenv, b, 0, n, (jbyte *)a->planes[i]); a->len[i] = n; }
    (*jenv)->DeleteLocalRef(jenv, b);
    if (!a->planes[i]) return AMEDIA_ERROR_UNKNOWN;
  }
  *data = a->planes[i]; *len = a->len[i];
  return AMEDIA_OK;
}
EXPORT media_status_t AImage_getHardwareBuffer(const AImage *a, AHardwareBuffer **b) { if (b) *b = 0; return AMEDIA_ERROR_UNSUPPORTED; }
EXPORT media_status_t AImage_getDataSpace(const AImage *a, int32_t *v) {
  if (!a || !v) return AMEDIA_ERROR_INVALID_PARAMETER;
  *v = a->fmt == AIMAGE_FORMAT_JPEG ? 146931712 /* JFIF */ : a->fmt == AIMAGE_FORMAT_YUV_420_888 ? 260 /* JFIF YCbCr */ : 142671872 /* SRGB */;
  return AMEDIA_OK;
}

// ==================================================================================================== cameras
struct ACameraManager { ACameraManager_AvailabilityCallbacks cbs[8]; int ncbs; };
struct ACameraDevice { jobject cam; char id[32]; ACameraDevice_StateCallbacks cb; int closed; ACameraCaptureSession *session; };
struct ACaptureSessionOutput { ANativeWindow *win; };
struct ACaptureSessionOutputContainer { const ACaptureSessionOutput *o[32]; int n; };
struct ACameraOutputTarget { ANativeWindow *win; };
struct ACaptureRequest { ACameraMetadata *settings; const ACameraOutputTarget *t[32]; int n; void *ctx; int tmpl; };
/* the callbacks of a submission (any of the four kinds) */
typedef struct {
  void *ctx;
  ACameraCaptureSession_captureCallback_start started;
  ACameraCaptureSession_captureCallback_startV2 started2;
  ACameraCaptureSession_captureCallback_result progressed, completed;
  ACameraCaptureSession_logicalCamera_captureCallback_result lcompleted;
  ACameraCaptureSession_captureCallback_failed failed;
  ACameraCaptureSession_logicalCamera_captureCallback_failed lfailed;
  ACameraCaptureSession_captureCallback_sequenceEnd seqdone;
  ACameraCaptureSession_captureCallback_sequenceAbort seqabort;
} Cbs;
/* a submission: copies of its requests (the app may free its own once submitted, as on a device), one Java sequence
 * per request (a repeating one: one), freed when the last of them has ended */
typedef struct Sub { ACameraCaptureSession *s; Cbs cb; ACaptureRequest **req; int nreq, next, seq, repeating, live; int64_t last; } Sub;
struct ACameraCaptureSession {
  ACameraDevice *dev;
  ACameraCaptureSession_stateCallbacks cb;
  jobject js;
  int closed, closed_told;
  const ANativeWindow *outs[32];   /* (compared only) */
  int nouts;
  void *prep_ctx; ACameraCaptureSession_prepareCallback prep;
};
static int next_seq = 1;

EXPORT ACameraManager *ACameraManager_create(void) { return calloc(1, sizeof(ACameraManager)); }
EXPORT void ACameraManager_delete(ACameraManager *m) { free(m); }
EXPORT camera_status_t ACameraManager_getCameraIdList(ACameraManager *m, ACameraIdList **out) {
  if (!m || !out) return ACAMERA_ERROR_INVALID_PARAMETER;
  *out = 0;
  jobjectArray ids = bridge && m_camIds ? (jobjectArray)(*jenv)->CallStaticObjectMethod(jenv, bridge, m_camIds) : 0;
  if (jcheck(jenv)) ids = 0;
  int n = ids ? (*jenv)->GetArrayLength(jenv, ids) : 0;
  ACameraIdList *l = calloc(1, sizeof *l + (size_t)(n ? n : 1) * sizeof(char *));
  if (!l) return ACAMERA_ERROR_NOT_ENOUGH_MEMORY;
  l->cameraIds = (const char **)(l + 1);
  for (int i = 0; i < n; i++) {
    jstring s = (jstring)(*jenv)->GetObjectArrayElement(jenv, ids, i);
    const char *c = s ? (*jenv)->GetStringUTFChars(jenv, s, 0) : 0;
    char *d = c ? malloc(strlen(c) + 1) : 0;
    if (d) { strcpy(d, c); l->cameraIds[l->numCameras++] = d; }
    if (c) (*jenv)->ReleaseStringUTFChars(jenv, s, c);
    if (s) (*jenv)->DeleteLocalRef(jenv, s);
  }
  if (ids) (*jenv)->DeleteLocalRef(jenv, ids);
  *out = l;
  return ACAMERA_OK;
}
EXPORT void ACameraManager_deleteCameraIdList(ACameraIdList *l) {
  if (!l) return;
  for (int i = 0; i < l->numCameras; i++) free((void *)l->cameraIds[i]);
  free(l);
}
/* availability: the cameras there are, told once on the manager's own thread (a new thread, as Android's callback
 * thread) after registering */
typedef struct { ACameraManager_AvailabilityCallbacks cb; } AvailTell;
static void *avail_thread(void *arg) {
  AvailTell *t = arg;
  ACameraManager m;
  ACameraIdList *l = 0;
  if (ACameraManager_getCameraIdList(&m, &l) == ACAMERA_OK) {
    for (int i = 0; i < l->numCameras; i++) if (t->cb.onCameraAvailable) t->cb.onCameraAvailable(t->cb.context, l->cameraIds[i]);
    ACameraManager_deleteCameraIdList(l);
  }
  free(t);
  return 0;
}
EXPORT camera_status_t ACameraManager_registerAvailabilityCallback(ACameraManager *m, const ACameraManager_AvailabilityCallbacks *cb) {
  if (!m || !cb) return ACAMERA_ERROR_INVALID_PARAMETER;
  AvailTell *t = malloc(sizeof *t);
  if (!t) return ACAMERA_ERROR_NOT_ENOUGH_MEMORY;
  t->cb = *cb;
  pthread_t th;
  if (pthread_create(&th, 0, avail_thread, t)) free(t);
  return ACAMERA_OK;
}
EXPORT camera_status_t ACameraManager_unregisterAvailabilityCallback(ACameraManager *m, const ACameraManager_AvailabilityCallbacks *cb) { return m && cb ? ACAMERA_OK : ACAMERA_ERROR_INVALID_PARAMETER; }
EXPORT camera_status_t ACameraManager_registerExtendedAvailabilityCallback(ACameraManager *m, const ACameraManager_ExtendedAvailabilityCallbacks *cb) {
  return cb ? ACameraManager_registerAvailabilityCallback(m, &cb->availabilityCallbacks) : ACAMERA_ERROR_INVALID_PARAMETER;
}
EXPORT camera_status_t ACameraManager_unregisterExtendedAvailabilityCallback(ACameraManager *m, const ACameraManager_ExtendedAvailabilityCallbacks *cb) { return m && cb ? ACAMERA_OK : ACAMERA_ERROR_INVALID_PARAMETER; }
EXPORT camera_status_t ACameraManager_getCameraCharacteristics(ACameraManager *m, const char *id, ACameraMetadata **out) {
  if (!m || !id || !out) return ACAMERA_ERROR_INVALID_PARAMETER;
  *out = meta_of_java(id, 0);
  if (!*out) return ACAMERA_ERROR_INVALID_PARAMETER;   /* (no such camera) */
  if (!(*out)->n) { meta_free(*out); *out = 0; return ACAMERA_ERROR_INVALID_PARAMETER; }
  return ACAMERA_OK;
}
EXPORT camera_status_t ACameraManager_getTagFromName(ACameraManager *m, const char *id, const char *name, uint32_t *tag) {
  if (!m || !name || !tag) return ACAMERA_ERROR_INVALID_PARAMETER;
  int i = tag_named(name);
  if (i < 0) return ACAMERA_ERROR_METADATA_NOT_FOUND;
  *tag = CAM_TAGS[i].tag;
  return ACAMERA_OK;
}
EXPORT camera_status_t ACameraManager_openCamera(ACameraManager *m, const char *id, ACameraDevice_StateCallbacks *cb, ACameraDevice **out) {
  if (!m || !id || !cb || !out) return ACAMERA_ERROR_INVALID_PARAMETER;
  *out = 0;
  ACameraDevice *d = calloc(1, sizeof *d);
  if (!d) return ACAMERA_ERROR_NOT_ENOUGH_MEMORY;
  snprintf(d->id, sizeof d->id, "%s", id);
  d->cb = *cb;
  jstring js = (*jenv)->NewStringUTF(jenv, id);
  d->cam = bridge && m_camOpen ? jg((*jenv)->CallStaticObjectMethod(jenv, bridge, m_camOpen, js, P2J(d))) : 0;
  (*jenv)->DeleteLocalRef(jenv, js);
  if (!d->cam) { free(d); return ACAMERA_ERROR_INVALID_PARAMETER; }
  *out = d;
  return ACAMERA_OK;
}

// ---- device
static void session_closed(ACameraCaptureSession *s);
EXPORT camera_status_t ACameraDevice_close(ACameraDevice *d) {
  if (!d) return ACAMERA_ERROR_INVALID_PARAMETER;
  d->closed = 1;
  if (d->session) {   /* its session closes with it */
    ACameraCaptureSession *s = d->session;
    d->session = 0; s->closed = 1; s->dev = 0;
    if (s->js) { (*jenv)->CallStaticIntMethod(jenv, bridge, m_camOp, s->js, 3); jcheck(jenv); }
  }
  (*jenv)->CallStaticIntMethod(jenv, bridge, m_camOp, d->cam, 4);
  jcheck(jenv);
  jfree(&d->cam);
  free(d);
  return ACAMERA_OK;
}
EXPORT const char *ACameraDevice_getId(const ACameraDevice *d) { return d ? d->id : 0; }
/* a template's settings: the camera's own (Java's, so they match what Java apps get); a template the camera does not
 * support (zero shutter lag and manual on these LIMITED cameras) is an invalid parameter, as on a device */
static camera_status_t default_request(const char *id, int tmpl, ACaptureRequest **out) {
  if (!out) return ACAMERA_ERROR_INVALID_PARAMETER;
  *out = 0;
  jstring js = (*jenv)->NewStringUTF(jenv, id);
  jobjectArray t = bridge && m_camTemplate ? (jobjectArray)(*jenv)->CallStaticObjectMethod(jenv, bridge, m_camTemplate, js, tmpl) : 0;
  if (jcheck(jenv)) t = 0;
  (*jenv)->DeleteLocalRef(jenv, js);
  if (!t) return ACAMERA_ERROR_INVALID_PARAMETER;
  ACaptureRequest *r = calloc(1, sizeof *r);
  if (r) r->settings = meta_from_java(t);
  (*jenv)->DeleteLocalRef(jenv, t);
  if (!r || !r->settings) { if (r) free(r); return ACAMERA_ERROR_NOT_ENOUGH_MEMORY; }
  r->tmpl = tmpl;
  *out = r;
  return ACAMERA_OK;
}
EXPORT camera_status_t ACameraDevice_createCaptureRequest(const ACameraDevice *d, ACameraDevice_request_template t, ACaptureRequest **out) {
  if (!d) return ACAMERA_ERROR_INVALID_PARAMETER;
  if (d->closed) return ACAMERA_ERROR_CAMERA_DISCONNECTED;
  return default_request(d->id, (int)t, out);
}
EXPORT camera_status_t ACameraDevice_createCaptureRequest_withPhysicalIds(const ACameraDevice *d, ACameraDevice_request_template t, const ACameraIdList *ids, ACaptureRequest **out) {
  return ACameraDevice_createCaptureRequest(d, t, out);
}
EXPORT camera_status_t ACaptureSessionOutputContainer_create(ACaptureSessionOutputContainer **out) {
  if (!out) return ACAMERA_ERROR_INVALID_PARAMETER;
  *out = calloc(1, sizeof **out);
  return *out ? ACAMERA_OK : ACAMERA_ERROR_NOT_ENOUGH_MEMORY;
}
EXPORT void ACaptureSessionOutputContainer_free(ACaptureSessionOutputContainer *c) { free(c); }
EXPORT camera_status_t ACaptureSessionOutput_create(ANativeWindow *w, ACaptureSessionOutput **out) {
  if (!w || !out) return ACAMERA_ERROR_INVALID_PARAMETER;
  *out = calloc(1, sizeof **out);
  if (!*out) return ACAMERA_ERROR_NOT_ENOUGH_MEMORY;
  (*out)->win = w;
  ANativeWindow_acquire(w);
  return ACAMERA_OK;
}
EXPORT camera_status_t ACaptureSessionSharedOutput_create(ANativeWindow *w, ACaptureSessionOutput **out) { return ACaptureSessionOutput_create(w, out); }
EXPORT camera_status_t ACaptureSessionPhysicalOutput_create(ANativeWindow *w, const char *id, ACaptureSessionOutput **out) { return ACaptureSessionOutput_create(w, out); }
EXPORT camera_status_t ACaptureSessionSharedOutput_add(ACaptureSessionOutput *o, ANativeWindow *w) { return ACAMERA_ERROR_UNSUPPORTED_OPERATION; }
EXPORT camera_status_t ACaptureSessionSharedOutput_remove(ACaptureSessionOutput *o, ANativeWindow *w) { return ACAMERA_ERROR_UNSUPPORTED_OPERATION; }
EXPORT void ACaptureSessionOutput_free(ACaptureSessionOutput *o) { if (o) { ANativeWindow_release(o->win); free(o); } }
EXPORT camera_status_t ACaptureSessionOutputContainer_add(ACaptureSessionOutputContainer *c, const ACaptureSessionOutput *o) {
  if (!c || !o) return ACAMERA_ERROR_INVALID_PARAMETER;
  for (int i = 0; i < c->n; i++) if (c->o[i] == o) return ACAMERA_OK;
  if (c->n == 32) return ACAMERA_ERROR_INVALID_PARAMETER;
  c->o[c->n++] = o;
  return ACAMERA_OK;
}
EXPORT camera_status_t ACaptureSessionOutputContainer_remove(ACaptureSessionOutputContainer *c, const ACaptureSessionOutput *o) {
  if (!c || !o) return ACAMERA_ERROR_INVALID_PARAMETER;
  for (int i = 0; i < c->n; i++) if (c->o[i] == o) { c->o[i] = c->o[--c->n]; break; }
  return ACAMERA_OK;
}
static jobjectArray surfaces_of(const ANativeWindow *const *w, int n) {
  jobjectArray a = (*jenv)->NewObjectArray(jenv, n, c_object, 0);
  for (int i = 0; a && i < n; i++) (*jenv)->SetObjectArrayElement(jenv, a, i, w[i]->surface);
  return a;
}
EXPORT camera_status_t ACameraDevice_createCaptureSession(ACameraDevice *d, const ACaptureSessionOutputContainer *outs, const ACameraCaptureSession_stateCallbacks *cb, ACameraCaptureSession **out) {
  if (!d || !outs || !cb || !out) return ACAMERA_ERROR_INVALID_PARAMETER;
  *out = 0;
  if (d->closed) return ACAMERA_ERROR_CAMERA_DISCONNECTED;
  if (!outs->n) return ACAMERA_ERROR_INVALID_PARAMETER;
  if (d->session) {   /* a new session closes the one before (its onClosed follows) */
    ACameraCaptureSession *old = d->session;
    d->session = 0; old->closed = 1; old->dev = 0;
    if (old->js) { (*jenv)->CallStaticIntMethod(jenv, bridge, m_camOp, old->js, 3); jcheck(jenv); }
  }
  ACameraCaptureSession *s = calloc(1, sizeof *s);
  if (!s) return ACAMERA_ERROR_NOT_ENOUGH_MEMORY;
  s->dev = d; s->cb = *cb;
  for (int i = 0; i < outs->n; i++) s->outs[i] = outs->o[i]->win;
  s->nouts = outs->n;
  jobjectArray a = surfaces_of(s->outs, outs->n);
  s->js = a ? jg((*jenv)->CallStaticObjectMethod(jenv, bridge, m_camSession, d->cam, a, P2J(s))) : 0;
  if (a) (*jenv)->DeleteLocalRef(jenv, a);
  if (!s->js) { free(s); return ACAMERA_ERROR_STREAM_CONFIGURE_FAIL; }
  d->session = s;
  *out = s;
  return ACAMERA_OK;
}
EXPORT camera_status_t ACameraDevice_createCaptureSessionWithSessionParameters(ACameraDevice *d, const ACaptureSessionOutputContainer *outs, const ACaptureRequest *params,
                                                                                const ACameraCaptureSession_stateCallbacks *cb, ACameraCaptureSession **out) {
  return ACameraDevice_createCaptureSession(d, outs, cb, out);
}
EXPORT camera_status_t ACameraDevice_isSessionConfigurationSupported(const ACameraDevice *d, const ACaptureSessionOutputContainer *c) {
  if (!d || !c) return ACAMERA_ERROR_INVALID_PARAMETER;
  return d->closed ? ACAMERA_ERROR_CAMERA_DISCONNECTED : c->n && c->n <= 3 ? ACAMERA_OK : ACAMERA_ERROR_STREAM_CONFIGURE_FAIL;
}

// ---- requests
EXPORT camera_status_t ACameraOutputTarget_create(ANativeWindow *w, ACameraOutputTarget **out) {
  if (!w || !out) return ACAMERA_ERROR_INVALID_PARAMETER;
  *out = calloc(1, sizeof **out);
  if (!*out) return ACAMERA_ERROR_NOT_ENOUGH_MEMORY;
  (*out)->win = w;
  ANativeWindow_acquire(w);
  return ACAMERA_OK;
}
EXPORT void ACameraOutputTarget_free(ACameraOutputTarget *t) { if (t) { ANativeWindow_release(t->win); free(t); } }
EXPORT camera_status_t ACaptureRequest_addTarget(ACaptureRequest *r, const ACameraOutputTarget *t) {
  if (!r || !t) return ACAMERA_ERROR_INVALID_PARAMETER;
  for (int i = 0; i < r->n; i++) if (r->t[i] == t) return ACAMERA_OK;
  if (r->n == 32) return ACAMERA_ERROR_INVALID_PARAMETER;
  r->t[r->n++] = t;
  return ACAMERA_OK;
}
EXPORT camera_status_t ACaptureRequest_removeTarget(ACaptureRequest *r, const ACameraOutputTarget *t) {
  if (!r || !t) return ACAMERA_ERROR_INVALID_PARAMETER;
  for (int i = 0; i < r->n; i++) if (r->t[i] == t) { r->t[i] = r->t[--r->n]; break; }
  return ACAMERA_OK;
}
EXPORT camera_status_t ACaptureRequest_getConstEntry(const ACaptureRequest *r, uint32_t tag, ACameraMetadata_const_entry *e) { return r ? meta_get(r->settings, tag, e) : ACAMERA_ERROR_INVALID_PARAMETER; }
EXPORT camera_status_t ACaptureRequest_getConstEntry_physicalCamera(const ACaptureRequest *r, const char *id, uint32_t tag, ACameraMetadata_const_entry *e) { return ACaptureRequest_getConstEntry(r, tag, e); }
EXPORT camera_status_t ACaptureRequest_getAllTags(const ACaptureRequest *r, int32_t *n, const uint32_t **tags) { return r ? meta_tags(r->settings, n, tags) : ACAMERA_ERROR_INVALID_PARAMETER; }
static camera_status_t req_set(ACaptureRequest *r, uint32_t tag, int type, uint32_t count, const void *data) {
  if (!r || (count && !data)) return ACAMERA_ERROR_INVALID_PARAMETER;
  int ti = tag_info(tag);
  if (ti < 0) return ACAMERA_ERROR_INVALID_PARAMETER;
  if (CAM_TAGS[ti].type != type) return ACAMERA_ERROR_INVALID_PARAMETER;
  return meta_set(r->settings, tag, type, count, data);
}
#define REQSET(suffix, T, type) \
  EXPORT camera_status_t ACaptureRequest_setEntry_##suffix(ACaptureRequest *r, uint32_t tag, uint32_t n, const T *d) { return req_set(r, tag, type, n, d); } \
  EXPORT camera_status_t ACaptureRequest_setEntry_physicalCamera_##suffix(ACaptureRequest *r, const char *id, uint32_t tag, uint32_t n, const T *d) { return req_set(r, tag, type, n, d); }
REQSET(u8, uint8_t, ACAMERA_TYPE_BYTE)
REQSET(i32, int32_t, ACAMERA_TYPE_INT32)
REQSET(float, float, ACAMERA_TYPE_FLOAT)
REQSET(i64, int64_t, ACAMERA_TYPE_INT64)
REQSET(double, double, ACAMERA_TYPE_DOUBLE)
REQSET(rational, ACameraMetadata_rational, ACAMERA_TYPE_RATIONAL)
#undef REQSET
EXPORT void ACaptureRequest_free(ACaptureRequest *r) { if (r) { meta_free(r->settings); free(r); } }
EXPORT camera_status_t ACaptureRequest_setUserContext(ACaptureRequest *r, void *ctx) { if (!r) return ACAMERA_ERROR_INVALID_PARAMETER; r->ctx = ctx; return ACAMERA_OK; }
EXPORT camera_status_t ACaptureRequest_getUserContext(const ACaptureRequest *r, void **ctx) { if (!r || !ctx) return ACAMERA_ERROR_INVALID_PARAMETER; *ctx = r->ctx; return ACAMERA_OK; }
EXPORT ACaptureRequest *ACaptureRequest_copy(const ACaptureRequest *src) {
  if (!src) return 0;
  ACaptureRequest *r = malloc(sizeof *r);
  if (!r) return 0;
  *r = *src;
  r->settings = meta_copy(src->settings);
  return r;
}
/* a request's settings for Java: names, and per name {type, count, words} */
static void settings_to_java(const ACaptureRequest *r, jobjectArray *names, jobjectArray *vals) {
  JNIEnv *e = jenv;
  int n = r->settings ? r->settings->n : 0;
  *names = (*e)->NewObjectArray(e, n, c_string, 0);
  *vals = (*e)->NewObjectArray(e, n, c_object, 0);   /* (of int[]: native code's arrays are of objects or strings) */
  for (int i = 0, k = 0; i < n && *names && *vals; i++) {
    MEntry *x = &r->settings->e[i];
    int ti = tag_info(x->tag);
    if (ti < 0) continue;
    int wide = x->type == ACAMERA_TYPE_INT64 || x->type == ACAMERA_TYPE_DOUBLE || x->type == ACAMERA_TYPE_RATIONAL;
    int len = 2 + (int)x->count * (wide ? 2 : 1);
    int32_t *w = malloc((size_t)len * 4);
    if (!w) continue;
    w[0] = x->type; w[1] = (int32_t)x->count;
    for (uint32_t j = 0; j < x->count; j++) {
      if (x->type == ACAMERA_TYPE_BYTE) w[2 + j] = ((uint8_t *)x->data)[j];
      else if (!wide) memcpy(&w[2 + j], (uint8_t *)x->data + 4 * j, 4);
      else memcpy(&w[2 + 2 * j], (uint8_t *)x->data + 8 * j, 8);
    }
    jintArray ja = (*e)->NewIntArray(e, len);
    jstring js = (*e)->NewStringUTF(e, CAM_TAGS[ti].name);
    if (ja && js) {
      (*e)->SetIntArrayRegion(e, ja, 0, len, (const jint *)w);
      (*e)->SetObjectArrayElement(e, *names, k, js);
      (*e)->SetObjectArrayElement(e, *vals, k, ja);
      k++;
    }
    if (ja) (*e)->DeleteLocalRef(e, ja);
    if (js) (*e)->DeleteLocalRef(e, js);
    free(w);
  }
}

// ---- sessions
EXPORT camera_status_t ACameraCaptureSession_getDevice(ACameraCaptureSession *s, ACameraDevice **d) {
  if (!s || !d) return ACAMERA_ERROR_INVALID_PARAMETER;
  if (s->closed || !s->dev) { *d = 0; return ACAMERA_ERROR_SESSION_CLOSED; }
  *d = s->dev;
  return ACAMERA_OK;
}
EXPORT void ACameraCaptureSession_close(ACameraCaptureSession *s) {
  if (!s || s->closed) return;
  s->closed = 1;
  if (s->dev && s->dev->session == s) s->dev->session = 0;
  if (s->js) { (*jenv)->CallStaticIntMethod(jenv, bridge, m_camOp, s->js, 3); jcheck(jenv); }   /* onClosed follows (a2w_camera_event 13) */
}
static void sub_free(Sub *u) {
  for (int i = 0; i < u->nreq; i++) ACaptureRequest_free(u->req[i]);
  free(u->req);
  free(u);
}
static camera_status_t submit(ACameraCaptureSession *s, const Cbs *cb, int n, ACaptureRequest **reqs, int *seq, int repeating) {
  if (!s || n < 1 || !reqs) return ACAMERA_ERROR_INVALID_PARAMETER;
  if (s->closed || !s->dev) return ACAMERA_ERROR_SESSION_CLOSED;
  /* every request has targets, all of them outputs of the session */
  for (int i = 0; i < n; i++) {
    if (!reqs[i] || !reqs[i]->n) return ACAMERA_ERROR_INVALID_PARAMETER;
    for (int k = 0; k < reqs[i]->n; k++) {
      int in = 0;
      for (int j = 0; j < s->nouts; j++) in |= s->outs[j] == reqs[i]->t[k]->win;
      if (!in) return ACAMERA_ERROR_INVALID_PARAMETER;
    }
  }
  Sub *sub = calloc(1, sizeof *sub);
  if (!sub) return ACAMERA_ERROR_NOT_ENOUGH_MEMORY;
  sub->s = s; sub->cb = cb ? *cb : (Cbs){0};
  sub->req = calloc((size_t)n, sizeof *sub->req);
  if (!sub->req) { free(sub); return ACAMERA_ERROR_NOT_ENOUGH_MEMORY; }
  for (int i = 0; i < n; i++) sub->req[i] = ACaptureRequest_copy(reqs[i]);
  sub->nreq = n; sub->seq = next_seq++; sub->repeating = repeating; sub->last = -1;
  /* Java has one request per submission: a burst goes as its requests in turn (a repeating one: the first, which is
   * what the emulated camera repeats) */
  int k = repeating ? 1 : n;
  sub->live = k;
  if (seq) *seq = sub->seq;
  for (int i = 0; i < k; i++) {
    ACaptureRequest *r = reqs[i];
    const ANativeWindow *w[32];
    for (int j = 0; j < r->n; j++) w[j] = r->t[j]->win;
    jobjectArray targets = surfaces_of(w, r->n), names = 0, vals = 0;
    settings_to_java(r, &names, &vals);
    if (targets && names && vals) (*jenv)->CallStaticIntMethod(jenv, bridge, m_camCapture, s->js, r->tmpl, targets, names, vals, repeating, P2J(sub));
    jcheck(jenv);
    if (targets) (*jenv)->DeleteLocalRef(jenv, targets);
    if (names) (*jenv)->DeleteLocalRef(jenv, names);
    if (vals) (*jenv)->DeleteLocalRef(jenv, vals);
  }
  return ACAMERA_OK;
}
static Cbs cbs_of(const ACameraCaptureSession_captureCallbacks *c) {
  Cbs b = {0};
  if (c) { b.ctx = c->context; b.started = c->onCaptureStarted; b.progressed = c->onCaptureProgressed; b.completed = c->onCaptureCompleted; b.failed = c->onCaptureFailed;
           b.seqdone = c->onCaptureSequenceCompleted; b.seqabort = c->onCaptureSequenceAborted; }
  return b;
}
static Cbs cbs_of2(const ACameraCaptureSession_captureCallbacksV2 *c) {
  Cbs b = {0};
  if (c) { b.ctx = c->context; b.started2 = c->onCaptureStarted; b.progressed = c->onCaptureProgressed; b.completed = c->onCaptureCompleted; b.failed = c->onCaptureFailed;
           b.seqdone = c->onCaptureSequenceCompleted; b.seqabort = c->onCaptureSequenceAborted; }
  return b;
}
static Cbs cbs_ofl(const ACameraCaptureSession_logicalCamera_captureCallbacks *c) {
  Cbs b = {0};
  if (c) { b.ctx = c->context; b.started = c->onCaptureStarted; b.progressed = c->onCaptureProgressed; b.lcompleted = c->onLogicalCameraCaptureCompleted;
           b.lfailed = c->onLogicalCameraCaptureFailed; b.seqdone = c->onCaptureSequenceCompleted; b.seqabort = c->onCaptureSequenceAborted; }
  return b;
}
static Cbs cbs_ofl2(const ACameraCaptureSession_logicalCamera_captureCallbacksV2 *c) {
  Cbs b = {0};
  if (c) { b.ctx = c->context; b.started2 = c->onCaptureStarted; b.progressed = c->onCaptureProgressed; b.lcompleted = c->onLogicalCameraCaptureCompleted;
           b.lfailed = c->onLogicalCameraCaptureFailed; b.seqdone = c->onCaptureSequenceCompleted; b.seqabort = c->onCaptureSequenceAborted; }
  return b;
}
EXPORT camera_status_t ACameraCaptureSession_capture(ACameraCaptureSession *s, ACameraCaptureSession_captureCallbacks *cb, int n, ACaptureRequest **r, int *seq) { Cbs b = cbs_of(cb); return submit(s, &b, n, r, seq, 0); }
EXPORT camera_status_t ACameraCaptureSession_setRepeatingRequest(ACameraCaptureSession *s, ACameraCaptureSession_captureCallbacks *cb, int n, ACaptureRequest **r, int *seq) {
  Cbs b = cbs_of(cb);
  return submit(s, &b, n, r, seq, 1);
}
EXPORT camera_status_t ACameraCaptureSession_captureV2(ACameraCaptureSession *s, ACameraCaptureSession_captureCallbacksV2 *cb, int n, ACaptureRequest **r, int *seq) { Cbs b = cbs_of2(cb); return submit(s, &b, n, r, seq, 0); }
EXPORT camera_status_t ACameraCaptureSession_setRepeatingRequestV2(ACameraCaptureSession *s, ACameraCaptureSession_captureCallbacksV2 *cb, int n, ACaptureRequest **r, int *seq) {
  Cbs b = cbs_of2(cb);
  return submit(s, &b, n, r, seq, 1);
}
EXPORT camera_status_t ACameraCaptureSession_logicalCamera_capture(ACameraCaptureSession *s, ACameraCaptureSession_logicalCamera_captureCallbacks *cb, int n, ACaptureRequest **r, int *seq) { Cbs b = cbs_ofl(cb); return submit(s, &b, n, r, seq, 0); }
EXPORT camera_status_t ACameraCaptureSession_logicalCamera_setRepeatingRequest(ACameraCaptureSession *s, ACameraCaptureSession_logicalCamera_captureCallbacks *cb, int n, ACaptureRequest **r, int *seq) {
  Cbs b = cbs_ofl(cb);
  return submit(s, &b, n, r, seq, 1);
}
EXPORT camera_status_t ACameraCaptureSession_logicalCamera_captureV2(ACameraCaptureSession *s, ACameraCaptureSession_logicalCamera_captureCallbacksV2 *cb, int n, ACaptureRequest **r, int *seq) { Cbs b = cbs_ofl2(cb); return submit(s, &b, n, r, seq, 0); }
EXPORT camera_status_t ACameraCaptureSession_logicalCamera_setRepeatingRequestV2(ACameraCaptureSession *s, ACameraCaptureSession_logicalCamera_captureCallbacksV2 *cb, int n, ACaptureRequest **r, int *seq) {
  Cbs b = cbs_ofl2(cb);
  return submit(s, &b, n, r, seq, 1);
}
EXPORT camera_status_t ACameraCaptureSession_stopRepeating(ACameraCaptureSession *s) {
  if (!s) return ACAMERA_ERROR_INVALID_PARAMETER;
  if (s->closed) return ACAMERA_ERROR_SESSION_CLOSED;
  (*jenv)->CallStaticIntMethod(jenv, bridge, m_camOp, s->js, 1);
  jcheck(jenv);
  return ACAMERA_OK;
}
EXPORT camera_status_t ACameraCaptureSession_abortCaptures(ACameraCaptureSession *s) {
  if (!s) return ACAMERA_ERROR_INVALID_PARAMETER;
  if (s->closed) return ACAMERA_ERROR_SESSION_CLOSED;
  (*jenv)->CallStaticIntMethod(jenv, bridge, m_camOp, s->js, 2);
  jcheck(jenv);
  return ACAMERA_OK;
}
EXPORT camera_status_t ACameraCaptureSession_updateSharedOutput(ACameraCaptureSession *s, ACaptureSessionOutput *o) { return ACAMERA_ERROR_UNSUPPORTED_OPERATION; }
EXPORT camera_status_t ACameraCaptureSession_setWindowPreparedCallback(ACameraCaptureSession *s, void *ctx, ACameraCaptureSession_prepareCallback cb) {
  if (!s) return ACAMERA_ERROR_INVALID_PARAMETER;
  s->prep_ctx = ctx; s->prep = cb;
  return ACAMERA_OK;
}
EXPORT camera_status_t ACameraCaptureSession_prepareWindow(ACameraCaptureSession *s, ANativeWindow *w) {
  if (!s || !w) return ACAMERA_ERROR_INVALID_PARAMETER;
  if (s->closed) return ACAMERA_ERROR_SESSION_CLOSED;
  if (s->prep) s->prep(s->prep_ctx, w, s);   /* (buffers are made as frames come) */
  return ACAMERA_OK;
}
static void session_closed(ACameraCaptureSession *s) {
  if (s->closed_told) return;
  s->closed_told = 1; s->closed = 1;
  if (s->cb.onClosed) s->cb.onClosed(s->cb.context, s);
}

// ---- Java's events
EXPORT void a2w_camera_event(JNIEnv *env, jclass cls, jint handle, jint what, jint a) {
  if (what < 10) {   /* the device's */
    ACameraDevice *d = J2P(ACameraDevice *, handle);
    if (!d) return;
    if (what == 2 && d->cb.onDisconnected) d->cb.onDisconnected(d->cb.context, d);
    if (what == 3 && d->cb.onError) d->cb.onError(d->cb.context, d, a == 1 ? ERROR_CAMERA_IN_USE : a == 2 ? ERROR_MAX_CAMERAS_IN_USE : a == 3 ? ERROR_CAMERA_DISABLED : a == 5 ? ERROR_CAMERA_SERVICE : ERROR_CAMERA_DEVICE);
    return;
  }
  ACameraCaptureSession *s = J2P(ACameraCaptureSession *, handle);
  if (!s) return;
  if (what == 11 && !s->closed && s->cb.onReady) s->cb.onReady(s->cb.context, s);
  else if (what == 12 && !s->closed && s->cb.onActive) s->cb.onActive(s->cb.context, s);
  else if (what == 13) session_closed(s);
}
EXPORT void a2w_camera_capture(JNIEnv *env, jclass cls, jint handle, jint what, jint flo, jint fhi, jint tlo, jint thi, jobject result) {
  Sub *u = J2P(Sub *, handle);
  if (!u || !u->s) return;
  ACameraCaptureSession *s = u->s;
  int64_t frame = (int64_t)((uint32_t)flo | (uint64_t)(uint32_t)fhi << 32), ts = (int64_t)((uint32_t)tlo | (uint64_t)(uint32_t)thi << 32);
  ACaptureRequest *r = u->req[u->repeating ? 0 : u->next < u->nreq ? u->next : u->nreq - 1];
  Cbs *c = &u->cb;
  switch (what) {
    case 20:
      if (c->started2) c->started2(c->ctx, s, r, ts, frame);
      else if (c->started) c->started(c->ctx, s, r, ts);
      break;
    case 21: {
      ACameraMetadata *m = result ? meta_of_java(s->dev ? s->dev->id : "0", result) : meta_new();
      if (m && !meta_find(m, 0xe0010)) meta_set(m, 0xe0010, ACAMERA_TYPE_INT64, 1, &ts);   /* ACAMERA_SENSOR_TIMESTAMP */
      if (c->completed) c->completed(c->ctx, s, r, m);
      else if (c->lcompleted) c->lcompleted(c->ctx, s, r, m, 0, 0, 0);
      meta_free(m);
      u->next++;
      break;
    }
    case 22: {
      ALogicalCameraCaptureFailure f = {{frame, tlo == 1 ? CAPTURE_FAILURE_REASON_FLUSHED : CAPTURE_FAILURE_REASON_ERROR, u->seq, thi != 0}, 0};
      if (c->failed) c->failed(c->ctx, s, r, &f.captureFailure);
      else if (c->lfailed) c->lfailed(c->ctx, s, r, &f);
      u->next++;
      break;
    }
    case 23: case 24:   /* one of its Java sequences ended: the app hears of the submission's end once */
      if (what == 23 && frame > u->last) u->last = frame;
      if (what == 24) u->repeating |= 4;   /* (aborted) */
      if (--u->live > 0) break;
      if (u->last >= 0 && !(u->repeating & 4)) { if (c->seqdone) c->seqdone(c->ctx, s, u->seq, u->last); }
      else if (c->seqabort) c->seqabort(c->ctx, s, u->seq);
      sub_free(u);
      break;
  }
}
