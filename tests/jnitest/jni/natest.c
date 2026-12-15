// Native half of the native activity check (ARMv5TE, built with clang against native/libandroid's headers): a
// NativeActivity made with the NDK's native_app_glue, as apps make them. It notes what it sees; the Java half
// (NativeActivityChecks) reads the notes through nativeLog.
#include <jni.h>
#include <android/log.h>
#include <android/sensor.h>
#include <android/choreographer.h>
#include <android/asset_manager.h>
#include <android/native_window.h>
#include <android/asset_manager_jni.h>
#include <dlfcn.h>
#include <math.h>
#include <SLES/OpenSLES.h>
#include <SLES/OpenSLES_Android.h>
#include <aaudio/AAudio.h>
#include <camera/NdkCameraManager.h>
#include <camera/NdkCameraDevice.h>
#include <camera/NdkCameraCaptureSession.h>
#include <camera/NdkCaptureRequest.h>
#include <camera/NdkCameraMetadata.h>
#include <media/NdkImageReader.h>
#include <media/NdkMediaCodec.h>
#include <media/NdkMediaExtractor.h>
#include <media/NdkMediaMuxer.h>
#include <media/NdkMediaDrm.h>
#include <media/NdkMediaCrypto.h>
#include <fcntl.h>
#include "android_native_app_glue.h"

// EGL and GLES 2 (the host's)
typedef void *EGLDisplay, *EGLConfig, *EGLSurface, *EGLContext;
EGLDisplay eglGetDisplay(void *);
unsigned eglInitialize(EGLDisplay, int *, int *);
unsigned eglChooseConfig(EGLDisplay, const int *, EGLConfig *, int, int *);
EGLSurface eglCreateWindowSurface(EGLDisplay, EGLConfig, ANativeWindow *, const int *);
EGLContext eglCreateContext(EGLDisplay, EGLConfig, EGLContext, const int *);
unsigned eglMakeCurrent(EGLDisplay, EGLSurface, EGLSurface, EGLContext);
unsigned eglSwapBuffers(EGLDisplay, EGLSurface);
unsigned eglDestroySurface(EGLDisplay, EGLSurface);
unsigned eglDestroyContext(EGLDisplay, EGLContext);
unsigned eglQueryContext(EGLDisplay, EGLContext, int, int *);
int eglGetError(void);
void *eglGetProcAddress(const char *);
void glClearColor(float, float, float, float);
void glClear(unsigned);
int __system_property_get(const char *, char *);

// GLES 3.0 (the host's)
typedef unsigned GLenum, GLuint, GLbitfield;
typedef int GLint, GLsizei;
typedef intptr_t GLintptr, GLsizeiptr;
typedef void *GLsync;
const unsigned char *glGetString(GLenum);
const unsigned char *glGetStringi(GLenum, GLuint);
void glGetIntegerv(GLenum, GLint *);
void glGetInteger64v(GLenum, int64_t *);
GLenum glGetError(void);
void glGenFramebuffers(GLsizei, GLuint *);
void glBindFramebuffer(GLenum, GLuint);
void glGenRenderbuffers(GLsizei, GLuint *);
void glBindRenderbuffer(GLenum, GLuint);
void glRenderbufferStorage(GLenum, GLenum, GLsizei, GLsizei);
void glFramebufferRenderbuffer(GLenum, GLenum, GLenum, GLuint);
GLenum glCheckFramebufferStatus(GLenum);
void glViewport(GLint, GLint, GLsizei, GLsizei);
GLuint glCreateShader(GLenum);
void glShaderSource(GLuint, GLsizei, const char *const *, const GLint *);
void glCompileShader(GLuint);
GLuint glCreateProgram(void);
void glAttachShader(GLuint, GLuint);
void glLinkProgram(GLuint);
void glGetProgramiv(GLuint, GLenum, GLint *);
void glGetProgramInfoLog(GLuint, GLsizei, GLsizei *, char *);
void glUseProgram(GLuint);
GLint glGetUniformLocation(GLuint, const char *);
void glUniform1i(GLint, GLint);
void glUniform4f(GLint, float, float, float, float);
void glGenVertexArrays(GLsizei, GLuint *);
void glBindVertexArray(GLuint);
void glGenBuffers(GLsizei, GLuint *);
void glBindBuffer(GLenum, GLuint);
void glBufferData(GLenum, GLsizeiptr, const void *, GLenum);
void *glMapBufferRange(GLenum, GLintptr, GLsizeiptr, GLbitfield);
unsigned char glUnmapBuffer(GLenum);
void glFlushMappedBufferRange(GLenum, GLintptr, GLsizeiptr);
void glGetBufferPointerv(GLenum, GLenum, void **);
void glGetBufferParameteriv(GLenum, GLenum, GLint *);
void glVertexAttribPointer(GLuint, GLint, GLenum, unsigned char, GLsizei, const void *);
void glVertexAttribIPointer(GLuint, GLint, GLenum, GLsizei, const void *);
void glEnableVertexAttribArray(GLuint);
void glDrawElementsInstanced(GLenum, GLsizei, GLenum, const void *, GLsizei);
void glDrawArrays(GLenum, GLint, GLsizei);
void glReadPixels(GLint, GLint, GLsizei, GLsizei, GLenum, GLenum, void *);
GLsync glFenceSync(GLenum, GLbitfield);
GLenum glClientWaitSync(GLsync, GLbitfield, uint64_t);
void glDeleteSync(GLsync);
void glTransformFeedbackVaryings(GLuint, GLsizei, const char *const *, GLenum);
void glGetTransformFeedbackVarying(GLuint, GLuint, GLsizei, GLsizei *, GLsizei *, GLenum *, char *);
void glGetUniformIndices(GLuint, GLsizei, const char *const *, GLuint *);
void glGenTextures(GLsizei, GLuint *);
void glBindTexture(GLenum, GLuint);
void glTexStorage2D(GLenum, GLsizei, GLenum, GLsizei, GLsizei);
void glCompressedTexSubImage2D(GLenum, GLint, GLint, GLint, GLsizei, GLsizei, GLenum, GLsizei, const void *);

static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static char out[16384];
static int pos;
static void note(const char *fmt, ...) {
  char line[256];
  va_list ap;
  va_start(ap, fmt);
  vsnprintf(line, sizeof line, fmt, ap);
  va_end(ap);
  pthread_mutex_lock(&lock);
  if (pos < (int)sizeof out - 1) pos += snprintf(out + pos, sizeof out - pos, "%s\n", line);
  pthread_mutex_unlock(&lock);
  __android_log_print(ANDROID_LOG_INFO, "natest", "%s", line);
}
JNIEXPORT jstring JNICALL Java_com_a2w_jnitest_NativeActivityChecks_nativeLog(JNIEnv *env, jclass c) {
  pthread_mutex_lock(&lock);
  jstring s = (*env)->NewStringUTF(env, out);
  pthread_mutex_unlock(&lock);
  return s;
}

static int64_t now_ms(void) {
  struct timespec t;
  clock_gettime(CLOCK_MONOTONIC, &t);
  return (int64_t)t.tv_sec * 1000 + t.tv_nsec / 1000000;
}

// ---- OpenGL ES 3.0 from native code: versions, a VAO drawn instanced (integer attribute, mapped vertex buffer, the
// element buffer the VAO keeps), pixels read through a pixel pack buffer, mapped ranges kept and flushed, a fence,
// pointer arrays (transform feedback varyings, uniform indices), an ETC2+EAC texture, Vulkan without a driver
static GLuint shader(GLenum type, const char *src) {
  GLuint s = glCreateShader(type);
  glShaderSource(s, 1, &src, 0);
  glCompileShader(s);
  return s;
}
static GLuint program(const char *vs, const char *fs, int nvar, const char *const *vars) {
  GLuint p = glCreateProgram();
  glAttachShader(p, shader(0x8B31, vs));
  glAttachShader(p, shader(0x8B30, fs));
  if (nvar) glTransformFeedbackVaryings(p, nvar, vars, 0x8C8C /* INTERLEAVED_ATTRIBS */);
  glLinkProgram(p);
  GLint ok = 0;
  glGetProgramiv(p, 0x8B82, &ok);
  if (!ok) { char log[200] = {0}; glGetProgramInfoLog(p, sizeof log, 0, log); note("gl3 link: %s", log); }
  return p;
}
// an ETC2 planar block (the three colors' 6/7/6-bit components), with the mode bits the format leaves free set so
// that R and G don't overflow and B does
static void planar(uint8_t *b, int ro, int go, int bo, int rh, int gh, int bh, int rv, int gv, int bv) {
  uint32_t hi = (uint32_t)ro << 25 | (uint32_t)(go >> 6) << 24 | (uint32_t)(go & 63) << 17 | (uint32_t)(bo >> 5) << 16
      | (uint32_t)((bo >> 3) & 3) << 11 | (uint32_t)(bo & 7) << 7 | (uint32_t)(rh >> 1) << 2 | 2u | (uint32_t)(rh & 1);
  uint32_t lo = (uint32_t)gh << 25 | (uint32_t)bh << 19 | (uint32_t)rv << 13 | (uint32_t)gv << 6 | (uint32_t)bv;
  int sd;
  for (int top = 0; top < 2; top++) {   // R: bits 63..59 + bits 58..56
    uint32_t h = (hi & 0x7FFFFFFF) | (uint32_t)top << 31;
    sd = (h >> 24) & 7; if (sd & 4) sd -= 8;
    int r = (int)((h >> 27) & 31) + sd;
    if (r >= 0 && r <= 31) { hi = h; break; }
  }
  for (int top = 0; top < 2; top++) {   // G: bits 55..51 + bits 50..48
    uint32_t h = (hi & ~(1u << 23)) | (uint32_t)top << 23;
    sd = (h >> 16) & 7; if (sd & 4) sd -= 8;
    int g = (int)((h >> 19) & 31) + sd;
    if (g >= 0 && g <= 31) { hi = h; break; }
  }
  for (int alt = 0; alt < 2; alt++) {   // B: bits 47..43 + bits 42..40 must overflow
    uint32_t h = (hi & ~(7u << 13) & ~(1u << 10)) | (alt ? 7u << 13 : 1u << 10);
    sd = (h >> 8) & 7; if (sd & 4) sd -= 8;
    int bb = (int)((h >> 11) & 31) + sd;
    if (bb < 0 || bb > 31) { hi = h; break; }
  }
  for (int i = 0; i < 4; i++) { b[i] = hi >> (24 - 8 * i); b[4 + i] = lo >> (24 - 8 * i); }
}
static int clamp255(int v) { return v < 0 ? 0 : v > 255 ? 255 : v; }
static void gles3(EGLDisplay dpy, EGLConfig cfg, EGLSurface surf) {
  // contexts: GLES 3.1 is refused (WebGL 2 is GLES 3.0), 3.0 is made
  const int ctx31[] = {0x3098, 3, 0x30FB, 1, 0x3038}, ctx30[] = {0x3098, 3, 0x3038};
  EGLContext bad = eglCreateContext(dpy, cfg, 0, ctx31);
  int badErr = eglGetError();
  EGLContext ctx = eglCreateContext(dpy, cfg, 0, ctx30);
  int ver = 0;
  if (!ctx || !eglMakeCurrent(dpy, surf, surf, ctx)) { note("gl3 context 0"); return; }
  eglQueryContext(dpy, ctx, 0x3098, &ver);
  note("gl3 context %d", bad == 0 && badErr == 0x3009 && ver == 3);
  const char *v = (const char *)glGetString(0x1F02), *sl = (const char *)glGetString(0x8B8C);
  GLint major = 0, next = 0, formats = -1;
  glGetIntegerv(0x821B, &major);
  glGetIntegerv(0x821D, &next);
  glGetIntegerv(0x87FE, &formats);
  const char *e0 = (const char *)glGetStringi(0x1F03, 0);
  int64_t maxIndex = 0;
  glGetInteger64v(0x8D6B, &maxIndex);
  char prop[92] = {0};
  __system_property_get("ro.opengles.version", prop);
  note("gl3 version %d %d %d %d %d %d %d", v && !strncmp(v, "OpenGL ES 3.0", 13), sl && !strncmp(sl, "OpenGL ES GLSL ES 3.00", 22), major == 3,
       next > 0 && e0 && e0[0] == 'G', formats == 0, maxIndex > 0, !strcmp(prop, "196608"));
  if (glGetError()) note("gl3 error after queries");
  // an 8 x 8 RGBA8 framebuffer
  GLuint fb, rb;
  glGenFramebuffers(1, &fb); glBindFramebuffer(0x8D40, fb);
  glGenRenderbuffers(1, &rb); glBindRenderbuffer(0x8D41, rb);
  glRenderbufferStorage(0x8D41, 0x8058 /* RGBA8 */, 8, 8);
  glFramebufferRenderbuffer(0x8D40, 0x8CE0, 0x8D41, rb);
  int complete = glCheckFramebufferStatus(0x8D40) == 0x8CD5;
  glViewport(0, 0, 8, 8);
  glClearColor(0, 0, 0, 0);
  glClear(0x4000);
  // instanced quads: instance 0 the left half, red (an integer attribute), instance 1 the right half, blue added
  static const char *const vars[] = {"vA", "vB"};
  GLuint prog = program("#version 300 es\nlayout(location = 0) in vec2 pos;\nlayout(location = 1) in uvec4 col;\nuniform vec4 tint;\n"
      "out vec4 c; out float vA; out float vB;\nvoid main() { c = vec4(col) / 255.0 * tint + vec4(0.0, 0.0, float(gl_InstanceID) * 0.5, 0.0);\n"
      "  vA = 1.0; vB = 2.0; gl_Position = vec4(pos.x + float(gl_InstanceID), pos.y, 0.0, 1.0); }\n",
      "#version 300 es\nprecision mediump float;\nin vec4 c;\nout vec4 o;\nvoid main() { o = c; }\n", 2, vars);
  glUseProgram(prog);
  glUniform4f(glGetUniformLocation(prog, "tint"), 1, 1, 1, 1);
  char name[16] = {0};
  GLsizei nlen = 0, vsize = 0;
  GLenum vtype = 0;
  glGetTransformFeedbackVarying(prog, 1, sizeof name, &nlen, &vsize, &vtype, name);
  static const char *const unames[] = {"tint", "nope"};
  GLuint uidx[2] = {7, 7};
  glGetUniformIndices(prog, 2, unames, uidx);
  note("gl3 program %d %d %d", !strcmp(name, "vB") && nlen == 2 && vsize == 1 && vtype == 0x1406, uidx[0] != 0xFFFFFFFFu && uidx[1] == 0xFFFFFFFFu,
       complete);
  struct { float x, y; uint8_t c[4]; } verts[4] = {{-1, -1, {255, 0, 0, 255}}, {0, -1, {255, 0, 0, 255}}, {-1, 1, {255, 0, 0, 255}}, {0, 1, {255, 0, 0, 255}}};
  static const uint16_t idx[6] = {0, 1, 2, 2, 1, 3};
  GLuint vao, vbo, ibo;
  glGenVertexArrays(1, &vao); glBindVertexArray(vao);
  glGenBuffers(1, &vbo); glBindBuffer(0x8892, vbo);
  glBufferData(0x8892, sizeof verts, 0, 0x88E8 /* DYNAMIC_DRAW */);
  void *m = glMapBufferRange(0x8892, 0, sizeof verts, 0x2 | 0x8 /* WRITE | INVALIDATE_BUFFER */);
  void *mp = 0;
  GLint mapped = 0;
  glGetBufferPointerv(0x8892, 0x88BD, &mp);
  glGetBufferParameteriv(0x8892, 0x88BC, &mapped);
  if (m) memcpy(m, verts, sizeof verts);
  int unmapped = glUnmapBuffer(0x8892);
  glVertexAttribPointer(0, 2, 0x1406, 0, sizeof verts[0], (void *)0);
  glVertexAttribIPointer(1, 4, 0x1401, sizeof verts[0], (void *)8);
  glEnableVertexAttribArray(0); glEnableVertexAttribArray(1);
  glGenBuffers(1, &ibo); glBindBuffer(0x8893, ibo);
  glBufferData(0x8893, sizeof idx, idx, 0x88E4);
  glBindVertexArray(0);
  void (*bindVaoOES)(GLuint) = (void (*)(GLuint))eglGetProcAddress("glBindVertexArrayOES");
  if (bindVaoOES) bindVaoOES(vao);
  glDrawElementsInstanced(4, 6, 0x1403, (void *)0, 2);   // the indices: an offset into the VAO's element buffer
  glBindVertexArray(0);
  // the pixels through a pixel pack buffer (at offset 16), mapped for reading; and straight into memory
  GLuint pbo;
  glGenBuffers(1, &pbo); glBindBuffer(0x88EB, pbo);
  glBufferData(0x88EB, 16 + 8 * 8 * 4, 0, 0x88E9 /* STREAM_READ */);
  glReadPixels(0, 0, 8, 8, 0x1908, 0x1401, (void *)16);
  uint8_t px[8 * 8 * 4] = {0}, direct[8 * 8 * 4] = {0};
  const uint8_t *r = glMapBufferRange(0x88EB, 16, sizeof px, 0x1 /* READ */);
  if (r) memcpy(px, r, sizeof px);
  glUnmapBuffer(0x88EB);
  glBindBuffer(0x88EB, 0);
  glReadPixels(0, 0, 8, 8, 0x1908, 0x1401, direct);
  const uint8_t *L = px + 4 * (4 * 8 + 1), *R = px + 4 * (4 * 8 + 6);
  note("gl3 draw %d %d %d %d %d %d %d", m != 0 && mp == m && mapped == 1 && unmapped == 1, r != 0, L[0] == 255 && L[1] == 0 && L[2] == 0 && L[3] == 255,
       R[0] == 255 && R[1] == 0 && (R[2] == 127 || R[2] == 128) && R[3] == 255, !memcmp(px, direct, sizeof px), bindVaoOES != 0, (int)glGetError());
  // mapped ranges: a write-only map keeps what isn't written; an explicit flush writes only the flushed bytes
  uint8_t init[16], back[16] = {0};
  for (int i = 0; i < 16; i++) init[i] = (uint8_t)i;
  GLuint buf;
  glGenBuffers(1, &buf); glBindBuffer(0x8892, buf);
  glBufferData(0x8892, 16, init, 0x88E8);
  uint8_t *w = glMapBufferRange(0x8892, 4, 4, 0x2);
  if (w) w[0] = 0xAA;
  glUnmapBuffer(0x8892);
  w = glMapBufferRange(0x8892, 0, 16, 0x2 | 0x10 /* WRITE | FLUSH_EXPLICIT */);
  if (w) { memset(w, 0x55, 16); glFlushMappedBufferRange(0x8892, 8, 2); }
  glUnmapBuffer(0x8892);
  r = glMapBufferRange(0x8892, 0, 16, 0x1);
  if (r) memcpy(back, r, 16);
  glUnmapBuffer(0x8892);
  GLsync sync = glFenceSync(0x9117, 0);
  GLenum waited = glClientWaitSync(sync, 1 /* FLUSH_COMMANDS */, 1000000000ull);
  glDeleteSync(sync);
  note("gl3 buffers %d %d %d", back[3] == 3 && back[4] == 0xAA && back[5] == 5, back[0] == 0 && back[8] == 0x55 && back[9] == 0x55 && back[10] == 10,
       waited == 0x911A || waited == 0x911C);
  // an RGBA8_ETC2_EAC texture (texture storage, a compressed sub-image): a planar color block and an EAC alpha
  // block, drawn texel for texel
  uint8_t block[16];
  block[0] = 200; block[1] = 1 << 4 | 13;   // base 200, multiplier 1, table 13: -1 -2 -3 -10 0 1 2 9
  uint64_t bits = 0;
  for (int i = 0; i < 16; i++) bits = bits << 3 | (uint64_t)(i & 7);
  for (int i = 0; i < 6; i++) block[2 + i] = (uint8_t)(bits >> (40 - 8 * i));
  planar(block + 8, 0, 0, 32, 63, 0, 32, 0, 127, 32);
  GLuint tex;
  glGenTextures(1, &tex); glBindTexture(0x0DE1, tex);
  glTexStorage2D(0x0DE1, 1, 0x9278, 4, 4);
  glCompressedTexSubImage2D(0x0DE1, 0, 0, 0, 4, 4, 0x9278, 16, block);
  GLuint tp = program("#version 300 es\nvoid main() { gl_Position = vec4(gl_VertexID == 1 ? 3.0 : -1.0, gl_VertexID == 2 ? 3.0 : -1.0, 0.0, 1.0); }\n",
      "#version 300 es\nprecision highp float;\nuniform highp sampler2D t;\nout vec4 o;\nvoid main() { o = texelFetch(t, ivec2(gl_FragCoord.xy), 0); }\n", 0, 0);
  glUseProgram(tp);
  glUniform1i(glGetUniformLocation(tp, "t"), 0);
  glDrawArrays(4, 0, 3);
  glReadPixels(0, 0, 8, 8, 0x1908, 0x1401, direct);
  static const int eac[8] = {-1, -2, -3, -10, 0, 1, 2, 9};
  int texels = 0;
  for (int y = 0; y < 4; y++)
    for (int x = 0; x < 4; x++) {
      const uint8_t *t = direct + 4 * (y * 8 + x);
      int er = clamp255((x * 255 + 2) >> 2), eg = clamp255((y * 255 + 2) >> 2), eb = 130, ea = 200 + eac[(x * 4 + y) & 7];
      if (t[0] == er && t[1] == eg && t[2] == eb && t[3] == ea) texels++;
      else if (texels >= 0) { note("gl3 texel %d,%d %d %d %d %d", x, y, t[0], t[1], t[2], t[3]); texels = -100; }
    }
  note("gl3 etc2 %d %d", texels == 16, (int)glGetError());
  // Vulkan: the loader is there, without a driver
  void *vk = dlopen("libvulkan.so", 2);
  void *(*gipa)(void *, const char *) = vk ? (void *(*)(void *, const char *))dlsym(vk, "vkGetInstanceProcAddr") : 0;
  int (*create)(const void *, const void *, void **) = gipa ? (int (*)(const void *, const void *, void **))gipa(0, "vkCreateInstance") : 0;
  void *inst = 0;
  note("gl3 vulkan %d %d", vk != 0 && create != 0, create ? create(0, 0, &inst) : 0);
  glBindFramebuffer(0x8D40, 0);
  eglMakeCurrent(dpy, 0, 0, 0);
  eglDestroyContext(dpy, ctx);
}

static void draw(struct android_app *app) {
  ANativeWindow *w = app->window;
  note("window %d %d %d", ANativeWindow_getWidth(w) > 0, ANativeWindow_getHeight(w) > 0, ANativeWindow_getFormat(w));
  // GL on the window: a clear, and two swaps a frame apart
  EGLDisplay dpy = eglGetDisplay(0);
  int major = 0, minor = 0, n = 0;
  EGLConfig cfg = 0;
  const int attrs[] = {0x3040 /* RENDERABLE_TYPE */, 4 /* ES2 */, 0x3033 /* SURFACE_TYPE */, 4 /* WINDOW */, 0x3038};
  const int ctxAttrs[] = {0x3098 /* CONTEXT_CLIENT_VERSION */, 2, 0x3038};
  int ok = eglInitialize(dpy, &major, &minor) && eglChooseConfig(dpy, attrs, &cfg, 1, &n) && n > 0;
  EGLSurface surf = ok ? eglCreateWindowSurface(dpy, cfg, w, 0) : 0;
  EGLContext ctx = surf ? eglCreateContext(dpy, cfg, 0, ctxAttrs) : 0;
  ok = ctx && eglMakeCurrent(dpy, surf, surf, ctx);
  int64_t t0 = now_ms();
  if (ok) {
    glClearColor(0, 0, 1, 1);
    glClear(0x4000);
    eglSwapBuffers(dpy, surf);
    glClear(0x4000);
    eglSwapBuffers(dpy, surf);
  }
  int64_t dt = now_ms() - t0;
  if (ctx) { eglMakeCurrent(dpy, 0, 0, 0); eglDestroyContext(dpy, ctx); }
  if (surf) gles3(dpy, cfg, surf);
  if (surf) eglDestroySurface(dpy, surf);
  note("gl %d %d", ok, dt >= 12);
  // software: 16 x 16 RGBA buffers, red, scaled to the window
  int r = ANativeWindow_setBuffersGeometry(w, 16, 16, WINDOW_FORMAT_RGBA_8888);
  ANativeWindow_Buffer b;
  ARect dirty;
  int l = ANativeWindow_lock(w, &b, &dirty);
  note("lock %d %d %d %d %d %d %d %d", r, l, ANativeWindow_getWidth(w), b.width, b.height, b.stride, b.format, dirty.right);
  if (l == 0) {
    uint8_t *px = b.bits;
    for (int y = 0; y < b.height; y++)
      for (int x = 0; x < b.width; x++) {
        uint8_t *p = px + 4 * (y * b.stride + x);
        p[0] = 255; p[1] = 0; p[2] = 0; p[3] = 255;
      }
    note("drawn %d", ANativeWindow_unlockAndPost(w));
  }
}

// ---- native audio: OpenSL ES (a buffer queue player paced by the playback, a player of an asset's fd, a decoder to
// a buffer queue, a recorder) and AAudio, loaded with dlopen as Oboe loads it (a data callback stream, a blocking
// write, a blocking read)
static AAssetManager *audio_assets;
static volatile int bq_calls, bq_queued;
static volatile int64_t bq_t1;
static int16_t bq_buf[2][2205];
static void bq_cb(SLAndroidSimpleBufferQueueItf q, void *ctx) {
  int n = ++bq_calls;
  if (bq_queued < 10) { (*q)->Enqueue(q, bq_buf[bq_queued & 1], sizeof bq_buf[0]); bq_queued++; }
  if (n == 10) bq_t1 = now_ms();
}
static volatile int fd_prefetch, fd_end, dec_calls, dec_end, rec_calls;
static int16_t rec_buf[2][1600];
static volatile int rec_peak;
static void fd_prefetch_cb(SLPrefetchStatusItf p, void *ctx, SLuint32 ev) {
  SLuint32 st = 0;
  (*p)->GetPrefetchStatus(p, &st);
  if (st == SL_PREFETCHSTATUS_SUFFICIENTDATA) fd_prefetch = 1;
}
static void fd_play_cb(SLPlayItf p, void *ctx, SLuint32 ev) { if (ev & SL_PLAYEVENT_HEADATEND) *(volatile int *)ctx = 1; }
static uint8_t dec_buf[4][4096];
static void dec_cb(SLAndroidSimpleBufferQueueItf q, void *ctx) { int n = dec_calls++; (*q)->Enqueue(q, dec_buf[n & 3], sizeof dec_buf[0]); }
static void rec_cb(SLAndroidSimpleBufferQueueItf q, void *ctx) {
  int n = rec_calls++;
  for (int i = 0; i < 1600; i++) { int v = rec_buf[n & 1][i]; if (v < 0) v = -v; if (v > rec_peak) rec_peak = v; }
  if (n < 20) (*q)->Enqueue(q, rec_buf[n & 1], sizeof rec_buf[0]);
}
static volatile int aa_frames;
static aaudio_data_callback_result_t aa_cb(AAudioStream *s, void *ctx, void *data, int32_t n) {
  float *f = data;
  for (int i = 0; i < n; i++) f[2 * i] = f[2 * i + 1] = 0.1f * sinf((float)(aa_frames + i) * 0.0575f);
  aa_frames += n;
  return AAUDIO_CALLBACK_RESULT_CONTINUE;
}
static int asset_fd(const char *name, off_t *start, off_t *len) {
  AAsset *a = AAssetManager_open(audio_assets, name, AASSET_MODE_UNKNOWN);
  int fd = a ? AAsset_openFileDescriptor(a, start, len) : -1;
  if (a) AAsset_close(a);
  return fd;
}
static void wait_for(volatile int *flag, int ms) { for (int64_t end = now_ms() + ms; !*flag && now_ms() < end;) usleep(10000); }
static void *audio_test(void *arg) {
  SLObjectItf eng = 0, mix = 0, pl = 0, fdp = 0, dec = 0, rec = 0, bad = 0;
  SLEngineItf e = 0;
  SLresult r = slCreateEngine(&eng, 0, 0, 0, 0, 0);
  if (r == SL_RESULT_SUCCESS) r = (*eng)->Realize(eng, SL_BOOLEAN_FALSE);
  if (r == SL_RESULT_SUCCESS) r = (*eng)->GetInterface(eng, SL_IID_ENGINE, &e);
  const SLInterfaceID rev[] = {SL_IID_ENVIRONMENTALREVERB};
  const SLboolean no[] = {SL_BOOLEAN_FALSE, SL_BOOLEAN_FALSE, SL_BOOLEAN_FALSE}, yes[] = {SL_BOOLEAN_TRUE, SL_BOOLEAN_TRUE, SL_BOOLEAN_TRUE};
  if (r == SL_RESULT_SUCCESS) r = (*e)->CreateOutputMix(e, &mix, 1, rev, no);
  if (r == SL_RESULT_SUCCESS) r = (*mix)->Realize(mix, SL_BOOLEAN_FALSE);
  note("audio engine %d", (int)r);
  if (r != SL_RESULT_SUCCESS) { note("audio done"); return 0; }
  // a buffer queue player: 22050 Hz mono, ten buffers of 100 ms, two queued at a time
  for (int i = 0; i < 2205; i++) bq_buf[0][i] = bq_buf[1][i] = (int16_t)(3000 * sinf(i * 0.1254f));
  SLDataLocator_AndroidSimpleBufferQueue bql = {SL_DATALOCATOR_ANDROIDSIMPLEBUFFERQUEUE, 2};
  SLDataFormat_PCM pcm = {SL_DATAFORMAT_PCM, 1, SL_SAMPLINGRATE_22_05, SL_PCMSAMPLEFORMAT_FIXED_16, SL_PCMSAMPLEFORMAT_FIXED_16, SL_SPEAKER_FRONT_CENTER,
      SL_BYTEORDER_LITTLEENDIAN};
  SLDataSource src = {&bql, &pcm};
  SLDataLocator_OutputMix oml = {SL_DATALOCATOR_OUTPUTMIX, mix};
  SLDataSink snk = {&oml, 0};
  const SLInterfaceID eq[] = {SL_IID_EQUALIZER};
  SLresult rbad = (*e)->CreateAudioPlayer(e, &bad, &src, &snk, 1, eq, yes);
  const SLInterfaceID bqids[] = {SL_IID_ANDROIDSIMPLEBUFFERQUEUE, SL_IID_VOLUME};
  SLPlayItf play = 0;
  SLAndroidSimpleBufferQueueItf q = 0;
  SLVolumeItf vol = 0;
  r = (*e)->CreateAudioPlayer(e, &pl, &src, &snk, 2, bqids, yes);
  if (r == SL_RESULT_SUCCESS) r = (*pl)->Realize(pl, SL_BOOLEAN_FALSE);
  if (r == SL_RESULT_SUCCESS) r = (*pl)->GetInterface(pl, SL_IID_PLAY, &play);
  if (r == SL_RESULT_SUCCESS) r = (*pl)->GetInterface(pl, SL_IID_ANDROIDSIMPLEBUFFERQUEUE, &q);
  if (r == SL_RESULT_SUCCESS) r = (*pl)->GetInterface(pl, SL_IID_VOLUME, &vol);
  SLmillisecond pos = 0;
  int64_t t0 = now_ms();
  if (r == SL_RESULT_SUCCESS) {
    (*vol)->SetVolumeLevel(vol, -600);
    (*q)->RegisterCallback(q, bq_cb, 0);
    (*q)->Enqueue(q, bq_buf[0], sizeof bq_buf[0]);
    (*q)->Enqueue(q, bq_buf[1], sizeof bq_buf[1]);
    bq_queued = 2;
    (*play)->SetPlayState(play, SL_PLAYSTATE_PLAYING);
    for (int64_t end = now_ms() + 6000; bq_calls < 10 && now_ms() < end;) usleep(20000);
    usleep(150000);
    (*play)->GetPosition(play, &pos);
    (*play)->SetPlayState(play, SL_PLAYSTATE_STOPPED);
  }
  SLAndroidSimpleBufferQueueState qs = {9, 9};
  if (q) (*q)->GetState(q, &qs);
  note("audio bq %d %d %d %d %d %d", (int)r, rbad == SL_RESULT_FEATURE_UNSUPPORTED && bad == 0, bq_calls >= 10, bq_t1 - t0 >= 600, pos >= 500,
       qs.count == 0 && qs.index >= 10);
  if (pl) (*pl)->Destroy(pl);
  // a player of an asset's fd (Ogg Vorbis): prefetched, its duration, played to the end
  off_t start = 0, len = 0;
  int fd = asset_fd("media/tone.ogg", &start, &len);
  SLDataLocator_AndroidFD fdl = {SL_DATALOCATOR_ANDROIDFD, fd, start, len};
  SLDataFormat_MIME mime = {SL_DATAFORMAT_MIME, 0, SL_CONTAINERTYPE_UNSPECIFIED};
  SLDataSource fsrc = {&fdl, &mime};
  const SLInterfaceID fdids[] = {SL_IID_SEEK, SL_IID_PREFETCHSTATUS};
  SLPrefetchStatusItf pf = 0;
  SLmillisecond dur = 0;
  play = 0;
  r = fd >= 0 ? (*e)->CreateAudioPlayer(e, &fdp, &fsrc, &snk, 2, fdids, yes) : SL_RESULT_CONTENT_NOT_FOUND;
  if (r == SL_RESULT_SUCCESS) r = (*fdp)->Realize(fdp, SL_BOOLEAN_FALSE);
  if (r == SL_RESULT_SUCCESS) r = (*fdp)->GetInterface(fdp, SL_IID_PLAY, &play);
  if (r == SL_RESULT_SUCCESS) r = (*fdp)->GetInterface(fdp, SL_IID_PREFETCHSTATUS, &pf);
  if (r == SL_RESULT_SUCCESS) {
    (*pf)->RegisterCallback(pf, fd_prefetch_cb, 0);
    (*pf)->SetCallbackEventsMask(pf, SL_PREFETCHEVENT_STATUSCHANGE);
    (*play)->RegisterCallback(play, fd_play_cb, (void *)&fd_end);
    (*play)->SetCallbackEventsMask(play, SL_PLAYEVENT_HEADATEND);
    (*play)->SetPlayState(play, SL_PLAYSTATE_PAUSED);
    wait_for(&fd_prefetch, 5000);
    (*play)->GetDuration(play, &dur);
    (*play)->SetPlayState(play, SL_PLAYSTATE_PLAYING);
    wait_for(&fd_end, 5000);
  }
  SLuint32 ps = 0;
  if (play) (*play)->GetPlayState(play, &ps);
  note("audio fd %d %d %d %d %d", (int)r, fd_prefetch, dur > 100 && dur < 2000, fd_end, ps == SL_PLAYSTATE_PAUSED);
  if (fdp) (*fdp)->Destroy(fdp);
  if (fd >= 0) close(fd);
  // decoding an asset (MP3) to PCM in a buffer queue: its format from the metadata
  fd = asset_fd("media/tone.mp3", &start, &len);
  SLDataLocator_AndroidFD dfl = {SL_DATALOCATOR_ANDROIDFD, fd, start, len};
  SLDataSource dsrc = {&dfl, &mime};
  SLDataLocator_AndroidSimpleBufferQueue dql = {SL_DATALOCATOR_ANDROIDSIMPLEBUFFERQUEUE, 4};
  SLDataSink dsnk = {&dql, &pcm};
  const SLInterfaceID decids[] = {SL_IID_ANDROIDSIMPLEBUFFERQUEUE, SL_IID_PREFETCHSTATUS, SL_IID_METADATAEXTRACTION};
  SLMetadataExtractionItf md = 0;
  q = 0; play = 0;
  r = fd >= 0 ? (*e)->CreateAudioPlayer(e, &dec, &dsrc, &dsnk, 3, decids, yes) : SL_RESULT_CONTENT_NOT_FOUND;
  if (r == SL_RESULT_SUCCESS) r = (*dec)->Realize(dec, SL_BOOLEAN_FALSE);
  if (r == SL_RESULT_SUCCESS) r = (*dec)->GetInterface(dec, SL_IID_PLAY, &play);
  if (r == SL_RESULT_SUCCESS) r = (*dec)->GetInterface(dec, SL_IID_ANDROIDSIMPLEBUFFERQUEUE, &q);
  if (r == SL_RESULT_SUCCESS) r = (*dec)->GetInterface(dec, SL_IID_METADATAEXTRACTION, &md);
  SLuint32 rate = 0, chans = 0;
  if (r == SL_RESULT_SUCCESS) {
    (*q)->RegisterCallback(q, dec_cb, 0);
    for (int i = 0; i < 4; i++) (*q)->Enqueue(q, dec_buf[i], sizeof dec_buf[i]);
    (*play)->RegisterCallback(play, fd_play_cb, (void *)&dec_end);
    (*play)->SetCallbackEventsMask(play, SL_PLAYEVENT_HEADATEND);
    (*play)->SetPlayState(play, SL_PLAYSTATE_PLAYING);
    wait_for(&dec_end, 8000);
    SLuint32 items = 0;
    (*md)->GetItemCount(md, &items);
    for (SLuint32 i = 0; i < items; i++) {
      union { SLMetadataInfo m; char b[64]; } k, v;
      (*md)->GetKey(md, i, sizeof k, &k.m);
      (*md)->GetValue(md, i, sizeof v, &v.m);
      SLuint32 x;
      memcpy(&x, v.m.data, 4);
      if (!strcmp((char *)k.m.data, ANDROID_KEY_PCMFORMAT_SAMPLERATE)) rate = x;
      if (!strcmp((char *)k.m.data, ANDROID_KEY_PCMFORMAT_NUMCHANNELS)) chans = x;
    }
  }
  note("audio decode %d %d %d %d", (int)r, dec_end, dec_calls >= 2, rate >= 8000 && (chans == 1 || chans == 2));
  if (dec) (*dec)->Destroy(dec);
  if (fd >= 0) close(fd);
  // a recorder: 16 kHz mono, buffers of 100 ms, 1.5 s (the test browser's fake microphone beeps now and then)
  SLDataLocator_IODevice iod = {SL_DATALOCATOR_IODEVICE, SL_IODEVICE_AUDIOINPUT, SL_DEFAULTDEVICEID_AUDIOINPUT, 0};
  SLDataSource rsrc = {&iod, 0};
  SLDataLocator_AndroidSimpleBufferQueue rql = {SL_DATALOCATOR_ANDROIDSIMPLEBUFFERQUEUE, 2};
  SLDataFormat_PCM rpcm = {SL_DATAFORMAT_PCM, 1, SL_SAMPLINGRATE_16, SL_PCMSAMPLEFORMAT_FIXED_16, SL_PCMSAMPLEFORMAT_FIXED_16, SL_SPEAKER_FRONT_CENTER,
      SL_BYTEORDER_LITTLEENDIAN};
  SLDataSink rsnk = {&rql, &rpcm};
  const SLInterfaceID recids[] = {SL_IID_ANDROIDSIMPLEBUFFERQUEUE};
  SLRecordItf reci = 0;
  q = 0;
  r = (*e)->CreateAudioRecorder(e, &rec, &rsrc, &rsnk, 1, recids, yes);
  if (r == SL_RESULT_SUCCESS) r = (*rec)->Realize(rec, SL_BOOLEAN_FALSE);
  if (r == SL_RESULT_SUCCESS) r = (*rec)->GetInterface(rec, SL_IID_RECORD, &reci);
  if (r == SL_RESULT_SUCCESS) r = (*rec)->GetInterface(rec, SL_IID_ANDROIDSIMPLEBUFFERQUEUE, &q);
  if (r == SL_RESULT_SUCCESS) {
    (*q)->RegisterCallback(q, rec_cb, 0);
    (*q)->Enqueue(q, rec_buf[0], sizeof rec_buf[0]);
    (*q)->Enqueue(q, rec_buf[1], sizeof rec_buf[1]);
    r = (*reci)->SetRecordState(reci, SL_RECORDSTATE_RECORDING);
    for (int64_t end = now_ms() + 6000; rec_calls < 15 && now_ms() < end;) usleep(20000);
    (*reci)->SetRecordState(reci, SL_RECORDSTATE_STOPPED);
  }
  note("audio record %d %d %d", (int)r, rec_calls >= 15, rec_peak > 100);
  if (rec) (*rec)->Destroy(rec);
  (*mix)->Destroy(mix);
  (*eng)->Destroy(eng);
  // AAudio from dlopen (as Oboe and FMOD find it)
  void *aa = dlopen("libaaudio.so", RTLD_NOW);
#define AA(f) __typeof__(&f) p_##f = aa ? (__typeof__(&f))dlsym(aa, #f) : 0
  AA(AAudio_createStreamBuilder); AA(AAudioStreamBuilder_setFormat); AA(AAudioStreamBuilder_setChannelCount); AA(AAudioStreamBuilder_setSampleRate);
  AA(AAudioStreamBuilder_setDataCallback); AA(AAudioStreamBuilder_setDirection); AA(AAudioStreamBuilder_setPerformanceMode);
  AA(AAudioStreamBuilder_openStream); AA(AAudioStreamBuilder_delete); AA(AAudioStream_requestStart); AA(AAudioStream_requestStop);
  AA(AAudioStream_waitForStateChange); AA(AAudioStream_getState); AA(AAudioStream_getSampleRate); AA(AAudioStream_getFramesPerBurst);
  AA(AAudioStream_getFramesWritten); AA(AAudioStream_write); AA(AAudioStream_read); AA(AAudioStream_close); AA(AAudio_convertResultToText);
#undef AA
  int loaded = aa && p_AAudio_createStreamBuilder && p_AAudioStream_read && p_AAudio_convertResultToText
      && !strcmp(p_AAudio_convertResultToText(AAUDIO_ERROR_TIMEOUT), "AAUDIO_ERROR_TIMEOUT");
  int cbok = 0, writeok = 0, readok = 0;
  if (loaded) {
    // a callback stream: float stereo, 48 kHz, low latency
    AAudioStreamBuilder *b = 0;
    AAudioStream *st = 0;
    p_AAudio_createStreamBuilder(&b);
    p_AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_FLOAT);
    p_AAudioStreamBuilder_setChannelCount(b, 2);
    p_AAudioStreamBuilder_setSampleRate(b, 48000);
    p_AAudioStreamBuilder_setPerformanceMode(b, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    p_AAudioStreamBuilder_setDataCallback(b, aa_cb, 0);
    if (p_AAudioStreamBuilder_openStream(b, &st) == AAUDIO_OK) {
      int rateok = p_AAudioStream_getSampleRate(st) == 48000 && p_AAudioStream_getFramesPerBurst(st) > 0;
      p_AAudioStream_requestStart(st);
      usleep(500000);
      p_AAudioStream_requestStop(st);
      aaudio_stream_state_t next = AAUDIO_STREAM_STATE_UNINITIALIZED;
      p_AAudioStream_waitForStateChange(st, AAUDIO_STREAM_STATE_STOPPING, &next, 1000000000LL);
      cbok = rateok && aa_frames > 4800 && p_AAudioStream_getFramesWritten(st) > 0 && p_AAudioStream_getState(st) == AAUDIO_STREAM_STATE_STOPPED;
      p_AAudioStream_close(st);
    }
    p_AAudioStreamBuilder_delete(b);
    // blocking writes: 16-bit mono, 22.05 kHz, 0.3 s
    b = 0; st = 0;
    p_AAudio_createStreamBuilder(&b);
    p_AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_I16);
    p_AAudioStreamBuilder_setChannelCount(b, 1);
    p_AAudioStreamBuilder_setSampleRate(b, 22050);
    if (p_AAudioStreamBuilder_openStream(b, &st) == AAUDIO_OK) {
      static int16_t tone[6615];
      for (int i = 0; i < 6615; i++) tone[i] = (int16_t)(2000 * sinf(i * 0.1254f));
      p_AAudioStream_requestStart(st);
      int64_t w0 = now_ms();
      int n = p_AAudioStream_write(st, tone, 6615, 2000000000LL);
      writeok = n == 6615 && p_AAudioStream_getFramesWritten(st) == 6615 && now_ms() - w0 < 2000;
      p_AAudioStream_requestStop(st);
      p_AAudioStream_close(st);
    }
    p_AAudioStreamBuilder_delete(b);
    // a blocking read: 16-bit mono, 16 kHz, 1.5 s
    b = 0; st = 0;
    p_AAudio_createStreamBuilder(&b);
    p_AAudioStreamBuilder_setDirection(b, AAUDIO_DIRECTION_INPUT);
    p_AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_I16);
    p_AAudioStreamBuilder_setChannelCount(b, 1);
    p_AAudioStreamBuilder_setSampleRate(b, 16000);
    if (p_AAudioStreamBuilder_openStream(b, &st) == AAUDIO_OK) {
      static int16_t in[24000];
      p_AAudioStream_requestStart(st);
      int n = p_AAudioStream_read(st, in, 24000, 3000000000LL), peak = 0;
      for (int i = 0; i < n; i++) { int v = in[i] < 0 ? -in[i] : in[i]; if (v > peak) peak = v; }
      readok = n == 24000 && peak > 100;
      p_AAudioStream_requestStop(st);
      p_AAudioStream_close(st);
    }
    p_AAudioStreamBuilder_delete(b);
  }
  note("audio aaudio %d %d %d %d", loaded, cbok, writeok, readok);
  note("audio done");
  return 0;
}
JNIEXPORT void JNICALL Java_com_a2w_jnitest_NativeActivityChecks_nativeAudio(JNIEnv *env, jclass c, jobject assets) {
  audio_assets = AAssetManager_fromJava(env, assets);
  pthread_t t;
  pthread_create(&t, 0, audio_test, 0);
}

// ---------------------------------------------------------------------------------------------------- the camera
// camera2's NDK and an AImageReader (as native camera apps and engines' camera plugins use them), on a thread of
// their own: notes "cam <part> <numbers>", 1 where a part held (0 first for a status)
static volatile int cam_images, cam_image_ok, cam_started, cam_completed, cam_result_ok, cam_ctx_ok, cam_ready, cam_active, cam_closed, cam_avail;
static volatile int cam_seq_done = -1, cam_still_done, cam_still_seq = -2, cam_device_err;
static int32_t cam_w, cam_h;
static void cam_image(void *ctx, AImageReader *r) {
  AImage *im = 0;
  if (AImageReader_acquireLatestImage(r, &im) != AMEDIA_OK || !im) return;
  int32_t fmt = 0, w = 0, h = 0, n = 0, rs = 0, ps = 0, urs = 0, ups = 0;
  int64_t ts = 0;
  uint8_t *y = 0, *u = 0;
  int ylen = 0, ulen = 0;
  AImage_getFormat(im, &fmt); AImage_getWidth(im, &w); AImage_getHeight(im, &h); AImage_getNumberOfPlanes(im, &n); AImage_getTimestamp(im, &ts);
  AImage_getPlaneData(im, 0, &y, &ylen); AImage_getPlaneRowStride(im, 0, &rs); AImage_getPlanePixelStride(im, 0, &ps);
  AImage_getPlaneData(im, 1, &u, &ulen); AImage_getPlaneRowStride(im, 1, &urs); AImage_getPlanePixelStride(im, 1, &ups);
  AImageCropRect crop = {0, 0, 0, 0};
  AImage_getCropRect(im, &crop);
  int lit = 0;
  for (int i = 0; y && i < ylen; i += 97) lit |= y[i];
  if (fmt == AIMAGE_FORMAT_YUV_420_888 && w == cam_w && h == cam_h && n == 3 && ts > 0 && rs >= w && ps == 1 && ylen >= rs * (h - 1) + w
      && ulen > 0 && urs >= w / 2 && (ups == 1 || ups == 2) && crop.right == w && crop.bottom == h && lit > 16) cam_image_ok++;
  AImage_delete(im);
  cam_images++;
}
static void cam_dev_disconnected(void *ctx, ACameraDevice *d) { cam_device_err = -1; }
static void cam_dev_error(void *ctx, ACameraDevice *d, int e) { cam_device_err = e; }
static void cam_s_closed(void *ctx, ACameraCaptureSession *s) { cam_closed++; }
static void cam_s_ready(void *ctx, ACameraCaptureSession *s) { cam_ready++; }
static void cam_s_active(void *ctx, ACameraCaptureSession *s) { cam_active++; }
static void cam_started_cb(void *ctx, ACameraCaptureSession *s, const ACaptureRequest *r, int64_t ts) { cam_started++; }
static void cam_completed_cb(void *ctx, ACameraCaptureSession *s, ACaptureRequest *r, const ACameraMetadata *m) {
  ACameraMetadata_const_entry e;
  void *uc = 0;
  ACaptureRequest_getUserContext(r, &uc);
  if (uc == (void *)&cam_w) cam_ctx_ok++;
  if (ACameraMetadata_getConstEntry(m, ACAMERA_SENSOR_TIMESTAMP, &e) == ACAMERA_OK && e.type == ACAMERA_TYPE_INT64 && e.count == 1 && e.data.i64[0] > 0
      && ACameraMetadata_getConstEntry(m, ACAMERA_CONTROL_MODE, &e) == ACAMERA_OK && e.data.u8[0] == ACAMERA_CONTROL_MODE_AUTO
      && ACameraMetadata_getConstEntry(m, ACAMERA_CONTROL_AE_TARGET_FPS_RANGE, &e) == ACAMERA_OK && e.count == 2 && e.data.i32[0] == 10 && e.data.i32[1] == 30)
    cam_result_ok++;
  cam_completed++;
}
static void cam_seq_cb(void *ctx, ACameraCaptureSession *s, int seq, int64_t frame) {
  if (ctx == (void *)&cam_still_done) { if (seq == cam_still_seq) cam_still_done = 1; }
  else cam_seq_done = seq;
}
static void cam_seq_abort(void *ctx, ACameraCaptureSession *s, int seq) { if (ctx != (void *)&cam_still_done) cam_seq_done = seq; }
static void cam_avail_cb(void *ctx, const char *id) { cam_avail++; }
static void *camera_test(void *arg) {
  ACameraManager *m = ACameraManager_create();
  ACameraIdList *ids = 0;
  camera_status_t r = ACameraManager_getCameraIdList(m, &ids);
  int n = ids ? ids->numCameras : 0;
  ACameraManager_AvailabilityCallbacks acb = {0, cam_avail_cb, cam_avail_cb};
  ACameraManager_registerAvailabilityCallback(m, &acb);
  note("cam ids %d %d", (int)r, n > 0);
  if (n <= 0) { note("cam done"); return 0; }
  char id[32];
  snprintf(id, sizeof id, "%s", ids->cameraIds[0]);
  ACameraManager_deleteCameraIdList(ids);
  // characteristics: facing, the YUV outputs (the smallest of at least 320x240), the hardware level, the active
  // array, the frame rate ranges, tags by name
  ACameraMetadata *ch = 0;
  r = ACameraManager_getCameraCharacteristics(m, id, &ch);
  ACameraMetadata_const_entry e;
  int facing = ch && ACameraMetadata_getConstEntry(ch, ACAMERA_LENS_FACING, &e) == ACAMERA_OK && e.type == ACAMERA_TYPE_BYTE && e.count == 1 && e.data.u8[0] <= 2;
  if (ch && ACameraMetadata_getConstEntry(ch, ACAMERA_SCALER_AVAILABLE_STREAM_CONFIGURATIONS, &e) == ACAMERA_OK)
    for (uint32_t i = 0; i + 3 < e.count; i += 4) {
      const int32_t *c = e.data.i32 + i;
      if (c[0] == AIMAGE_FORMAT_YUV_420_888 && c[3] == ACAMERA_SCALER_AVAILABLE_STREAM_CONFIGURATIONS_OUTPUT && c[1] * c[2] >= 320 * 240
          && (!cam_w || c[1] * c[2] < cam_w * cam_h)) { cam_w = c[1]; cam_h = c[2]; }
    }
  int level = ch && ACameraMetadata_getConstEntry(ch, ACAMERA_INFO_SUPPORTED_HARDWARE_LEVEL, &e) == ACAMERA_OK
      && e.data.u8[0] == ACAMERA_INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED;
  int active = ch && ACameraMetadata_getConstEntry(ch, ACAMERA_SENSOR_INFO_ACTIVE_ARRAY_SIZE, &e) == ACAMERA_OK && e.count == 4 && e.data.i32[2] >= cam_w;
  int fps = ch && ACameraMetadata_getConstEntry(ch, ACAMERA_CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES, &e) == ACAMERA_OK && e.count >= 2 && e.count % 2 == 0;
  int32_t ntags = 0;
  const uint32_t *tags = 0;
  if (ch) ACameraMetadata_getAllTags(ch, &ntags, &tags);
  ACameraMetadata *copy = ch ? ACameraMetadata_copy(ch) : 0;
  int copied = copy && ACameraMetadata_getConstEntry(copy, ACAMERA_LENS_FACING, &e) == ACAMERA_OK;
  ACameraMetadata_free(copy);
  uint32_t tag = 0;
  int named = ACameraMetadata_getTagFromName(ch, "android.lens.facing", &tag) == ACAMERA_OK && tag == ACAMERA_LENS_FACING;
  int missing = ACameraManager_getCameraCharacteristics(m, "no-such-camera", &copy) != ACAMERA_OK;
  note("cam meta %d %d %d %d %d %d %d %d", (int)r, facing, cam_w > 0, level, active && fps, ntags > 30, copied && named, missing);
  ACameraMetadata_free(ch);
  if (!cam_w) { ACameraManager_delete(m); note("cam done"); return 0; }
  // a YUV reader and its window
  AImageReader *rd = 0;
  media_status_t mr = AImageReader_new(cam_w, cam_h, AIMAGE_FORMAT_YUV_420_888, 4, &rd);
  AImageReader_ImageListener il = {0, cam_image};
  ANativeWindow *win = 0;
  if (mr == AMEDIA_OK) mr = AImageReader_setImageListener(rd, &il);
  if (mr == AMEDIA_OK) mr = AImageReader_getWindow(rd, &win);
  int32_t rw = 0, rmax = 0;
  if (rd) { AImageReader_getWidth(rd, &rw); AImageReader_getMaxImages(rd, &rmax); }
  AImage *none = 0;
  media_status_t empty = rd ? AImageReader_acquireNextImage(rd, &none) : 0;
  note("cam reader %d %d %d", (int)mr, win != 0 && rw == cam_w && rmax == 4, empty == AMEDIA_IMGREADER_NO_BUFFER_AVAILABLE);
  // open it (the device is usable at once; it opens as the session configures)
  ACameraDevice_StateCallbacks dcb = {0, cam_dev_disconnected, cam_dev_error};
  ACameraDevice *dev = 0;
  r = win ? ACameraManager_openCamera(m, id, &dcb, &dev) : ACAMERA_ERROR_UNKNOWN;
  ACaptureSessionOutputContainer *outs = 0;
  ACaptureSessionOutput *out = 0;
  ACameraCaptureSession *ses = 0;
  ACameraCaptureSession_stateCallbacks scb = {0, cam_s_closed, cam_s_ready, cam_s_active};
  if (r == ACAMERA_OK) r = ACaptureSessionOutputContainer_create(&outs);
  if (r == ACAMERA_OK) r = ACaptureSessionOutput_create(win, &out);
  if (r == ACAMERA_OK) r = ACaptureSessionOutputContainer_add(outs, out);
  if (r == ACAMERA_OK) r = ACameraDevice_createCaptureSession(dev, outs, &scb, &ses);
  note("cam open %d %d", (int)r, dev && !strcmp(ACameraDevice_getId(dev), id));
  // a preview request: its template's settings, a frame rate range of its own, a type mismatch refused, the
  // manual template refused (a LIMITED camera's)
  ACaptureRequest *req = 0, *bad = 0;
  ACameraOutputTarget *tgt = 0;
  if (r == ACAMERA_OK) r = ACameraDevice_createCaptureRequest(dev, TEMPLATE_PREVIEW, &req);
  int intent = req && ACaptureRequest_getConstEntry(req, ACAMERA_CONTROL_CAPTURE_INTENT, &e) == ACAMERA_OK && e.data.u8[0] == ACAMERA_CONTROL_CAPTURE_INTENT_PREVIEW;
  const int32_t range[2] = {10, 30};
  const uint8_t u8 = 1;
  int set = req && ACaptureRequest_setEntry_i32(req, ACAMERA_CONTROL_AE_TARGET_FPS_RANGE, 2, range) == ACAMERA_OK
      && ACaptureRequest_setEntry_u8(req, ACAMERA_CONTROL_AE_TARGET_FPS_RANGE, 1, &u8) == ACAMERA_ERROR_INVALID_PARAMETER;
  int manual = dev && ACameraDevice_createCaptureRequest(dev, TEMPLATE_MANUAL, &bad) == ACAMERA_ERROR_INVALID_PARAMETER && !bad;
  if (r == ACAMERA_OK) r = ACameraOutputTarget_create(win, &tgt);
  if (r == ACAMERA_OK) r = ACaptureRequest_addTarget(req, tgt);
  if (r == ACAMERA_OK) r = ACaptureRequest_setUserContext(req, (void *)&cam_w);
  ACameraCaptureSession_captureCallbacks ccb = {0, cam_started_cb, 0, cam_completed_cb, 0, cam_seq_cb, cam_seq_abort, 0};
  int seq = -1;
  if (r == ACAMERA_OK) r = ACameraCaptureSession_setRepeatingRequest(ses, &ccb, 1, &req, &seq);
  ACaptureRequest_free(req);   // (the session keeps its own copy)
  note("cam request %d %d %d %d", (int)r, intent, set, manual);
  for (int64_t end = now_ms() + 10000; (cam_image_ok < 5 || cam_result_ok < 5) && now_ms() < end;) usleep(20000);
  // a still into the same reader; then the end of the repeating request, the session's and the device's close
  ACaptureRequest *still = 0;
  ACameraOutputTarget *tgt2 = 0;
  camera_status_t sr = dev ? ACameraDevice_createCaptureRequest(dev, TEMPLATE_STILL_CAPTURE, &still) : ACAMERA_ERROR_UNKNOWN;
  if (sr == ACAMERA_OK) sr = ACameraOutputTarget_create(win, &tgt2);
  if (sr == ACAMERA_OK) sr = ACaptureRequest_addTarget(still, tgt2);
  ACameraCaptureSession_captureCallbacks scb2 = {(void *)&cam_still_done, 0, 0, 0, 0, cam_seq_cb, cam_seq_abort, 0};
  int sseq = -1;
  if (sr == ACAMERA_OK) sr = ACameraCaptureSession_capture(ses, &scb2, 1, &still, &sseq);
  cam_still_seq = sseq;
  for (int64_t end = now_ms() + 5000; !cam_still_done && now_ms() < end;) usleep(20000);
  ACaptureRequest_free(still);
  ACameraOutputTarget_free(tgt2);
  if (ses) ACameraCaptureSession_stopRepeating(ses);
  for (int64_t end = now_ms() + 3000; cam_seq_done != seq && now_ms() < end;) usleep(20000);
  note("cam frames %d %d %d %d %d %d %d", cam_images >= 5, cam_image_ok >= 5, cam_started >= 5, cam_result_ok >= 5, cam_ctx_ok >= 5,
       sr == ACAMERA_OK && cam_still_done && sseq != seq, cam_seq_done == seq);
  if (ses) ACameraCaptureSession_close(ses);
  for (int64_t end = now_ms() + 3000; !cam_closed && now_ms() < end;) usleep(20000);
  ACameraDevice *got = 0;
  int after = ses && ACameraCaptureSession_getDevice(ses, &got) == ACAMERA_ERROR_SESSION_CLOSED;
  ACaptureRequest *none_req = 0;
  int r2 = ses ? ACameraCaptureSession_setRepeatingRequest(ses, 0, 1, &none_req, 0) : 0;
  note("cam session %d %d %d %d %d %d", cam_ready > 0, cam_active > 0, cam_closed == 1, after, r2 == ACAMERA_ERROR_SESSION_CLOSED, cam_device_err == 0);
  if (dev) ACameraDevice_close(dev);
  ACameraOutputTarget_free(tgt);
  if (outs) ACaptureSessionOutputContainer_free(outs);
  if (out) ACaptureSessionOutput_free(out);
  if (rd) AImageReader_delete(rd);
  note("cam avail %d", cam_avail > 0);
  ACameraManager_delete(m);
  note("cam done");
  return 0;
}
JNIEXPORT void JNICALL Java_com_a2w_jnitest_NativeActivityChecks_nativeCamera(JNIEnv *env, jclass c) {
  pthread_t t;
  pthread_create(&t, 0, camera_test, 0);
}

// ---------------------------------------------------------------------------------------------------- media
// libmediandk (as native players and engines' video plugins use it), on a thread of its own: notes "media <part>
// <numbers>", 1 where a part held (0 first for a status)
static char media_dir[256];
static uint8_t *asset_bytes(const char *name, size_t *n) {
  AAsset *a = AAssetManager_open(audio_assets, name, AASSET_MODE_BUFFER);
  if (!a) return 0;
  *n = (size_t)AAsset_getLength(a);
  uint8_t *d = malloc(*n ? *n : 1);
  if (d) memcpy(d, AAsset_getBuffer(a), *n);
  AAsset_close(a);
  return d;
}
static int pcm_peak(const uint8_t *p, size_t n) {
  int peak = 0;
  for (size_t i = 0; i + 1 < n; i += 2) { int v = (int16_t)(p[i] | p[i + 1] << 8); if (v < 0) v = -v; if (v > peak) peak = v; }
  return peak;
}
/* a track decoded in synchronous mode (crypto: queued as the extractor's samples say); the PCM's bytes and peak */
static int decode_sync(AMediaExtractor *x, AMediaFormat *tf, AMediaCrypto *crypto, size_t *pcm, int *peak, int *formats) {
  const char *mime = 0;
  AMediaFormat_getString(tf, AMEDIAFORMAT_KEY_MIME, &mime);
  AMediaCodec *c = mime ? AMediaCodec_createDecoderByType(mime) : 0;
  if (!c) return -1;
  media_status_t st = AMediaCodec_configure(c, tf, 0, crypto, 0);
  if (st == AMEDIA_OK) st = AMediaCodec_start(c);
  int in_eos = 0, out_eos = 0;
  *pcm = 0; *peak = 0; *formats = 0;
  for (int64_t end = now_ms() + 15000; st == AMEDIA_OK && !out_eos && now_ms() < end;) {
    if (!in_eos) {
      ssize_t i = AMediaCodec_dequeueInputBuffer(c, 2000);
      if (i >= 0) {
        size_t cap = 0;
        uint8_t *buf = AMediaCodec_getInputBuffer(c, (size_t)i, &cap);
        ssize_t n = buf ? AMediaExtractor_readSampleData(x, buf, cap) : -1;
        if (n < 0) { AMediaCodec_queueInputBuffer(c, (size_t)i, 0, 0, 0, AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM); in_eos = 1; }
        else {
          int64_t t = AMediaExtractor_getSampleTime(x);
          AMediaCodecCryptoInfo *ci = (AMediaExtractor_getSampleFlags(x) & AMEDIAEXTRACTOR_SAMPLE_FLAG_ENCRYPTED) ? AMediaExtractor_getSampleCryptoInfo(x) : 0;
          if (ci) { AMediaCodec_queueSecureInputBuffer(c, (size_t)i, 0, ci, (uint64_t)t, 0); AMediaCodecCryptoInfo_delete(ci); }
          else AMediaCodec_queueInputBuffer(c, (size_t)i, 0, (size_t)n, (uint64_t)t, 0);
          AMediaExtractor_advance(x);
        }
      }
    }
    AMediaCodecBufferInfo info;
    ssize_t o = AMediaCodec_dequeueOutputBuffer(c, &info, 2000);
    if (o >= 0) {
      size_t size = 0;
      uint8_t *buf = AMediaCodec_getOutputBuffer(c, (size_t)o, &size);
      if (buf && info.size > 0 && (size_t)(info.offset + info.size) <= size) {
        *pcm += (size_t)info.size;
        int p = pcm_peak(buf + info.offset, (size_t)info.size);
        if (p > *peak) *peak = p;
      }
      if (info.flags & AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM) out_eos = 1;
      AMediaCodec_releaseOutputBuffer(c, (size_t)o, false);
    } else if (o == AMEDIACODEC_INFO_OUTPUT_FORMAT_CHANGED) {
      AMediaFormat *f = AMediaCodec_getOutputFormat(c);
      int32_t rate = 0, ch = 0;
      if (f && AMediaFormat_getInt32(f, AMEDIAFORMAT_KEY_SAMPLE_RATE, &rate) && AMediaFormat_getInt32(f, AMEDIAFORMAT_KEY_CHANNEL_COUNT, &ch) && rate > 0 && ch > 0) (*formats)++;
      if (f) AMediaFormat_delete(f);
    } else if (o != AMEDIACODEC_INFO_TRY_AGAIN_LATER && o != AMEDIACODEC_INFO_OUTPUT_BUFFERS_CHANGED) st = (media_status_t)o;
  }
  char *name = 0;
  int named = AMediaCodec_getName(c, &name) == AMEDIA_OK && name && name[0];
  AMediaCodec_releaseName(c, name);
  AMediaCodec_stop(c);
  AMediaCodec_delete(c);
  return st == AMEDIA_OK && out_eos && named ? 0 : st ? (int)st : -2;
}
// asynchronous decoding: the callbacks feed the codec from the extractor
static AMediaExtractor *ax;
static volatile int a_inputs, a_eos, a_err, a_formats;
static volatile size_t a_bytes;
static void a_input(AMediaCodec *c, void *ud, int32_t i) {
  a_inputs++;
  size_t cap = 0;
  uint8_t *buf = AMediaCodec_getInputBuffer(c, (size_t)i, &cap);
  ssize_t n = buf ? AMediaExtractor_readSampleData(ax, buf, cap) : -1;
  if (n < 0) { AMediaCodec_queueInputBuffer(c, (size_t)i, 0, 0, 0, AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM); return; }
  AMediaCodec_queueInputBuffer(c, (size_t)i, 0, (size_t)n, (uint64_t)AMediaExtractor_getSampleTime(ax), 0);
  AMediaExtractor_advance(ax);
}
static void a_output(AMediaCodec *c, void *ud, int32_t i, AMediaCodecBufferInfo *info) {
  size_t size = 0;
  if (AMediaCodec_getOutputBuffer(c, (size_t)i, &size) && info->size > 0) a_bytes += (size_t)info->size;
  if (info->flags & AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM) a_eos = 1;
  AMediaCodec_releaseOutputBuffer(c, (size_t)i, false);
}
static void a_format(AMediaCodec *c, void *ud, AMediaFormat *f) { a_formats++; }
static void a_error(AMediaCodec *c, void *ud, media_status_t e, int32_t action, const char *detail) { a_err++; }
static uint8_t *ds_data;
static size_t ds_len;
static ssize_t ds_read(void *ud, off64_t off, void *buf, size_t n) {
  if (off < 0 || (size_t)off >= ds_len) return -1;   /* (the end) */
  if (n > ds_len - (size_t)off) n = ds_len - (size_t)off;
  memcpy(buf, ds_data + off, n);
  return (ssize_t)n;
}
static ssize_t ds_size(void *ud) { return (ssize_t)ds_len; }
static volatile int drm_usable;
static void drm_keys(AMediaDrm *d, const AMediaDrmSessionId *s, const AMediaDrmKeyStatus *k, size_t n, bool hasNew) {
  for (size_t i = 0; i < n; i++) if (k[i].keyType == KEY_STATUS_TYPE_USABLE && k[i].keyId.length == 16 && k[i].keyId.ptr[0] == 0xa0) drm_usable++;
}
static void *media_test(void *arg) {
  // formats
  AMediaFormat *f = AMediaFormat_new(), *g = AMediaFormat_new();
  const uint8_t csd[3] = {1, 2, 3};
  AMediaFormat_setString(f, AMEDIAFORMAT_KEY_MIME, "audio/raw");
  AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_SAMPLE_RATE, 44100);
  AMediaFormat_setInt64(f, AMEDIAFORMAT_KEY_DURATION, 1234567);
  AMediaFormat_setFloat(f, "f", 1.5f);
  AMediaFormat_setDouble(f, "d", 2.25);
  AMediaFormat_setSize(f, "s", 7);
  AMediaFormat_setBuffer(f, "csd-0", csd, 3);
  AMediaFormat_setRect(f, "crop", 1, 2, 3, 4);
  AMediaFormat_copy(g, f);
  int32_t i32 = 0, r0 = 0, r1 = 0, r2 = 0, r3 = 0;
  int64_t i64 = 0;
  float fl = 0;
  double db = 0;
  size_t sz = 0, blen = 0;
  const char *str = 0;
  void *buf = 0;
  int fmt = AMediaFormat_getInt32(g, AMEDIAFORMAT_KEY_SAMPLE_RATE, &i32) && i32 == 44100 && AMediaFormat_getInt64(g, AMEDIAFORMAT_KEY_DURATION, &i64) && i64 == 1234567
      && AMediaFormat_getFloat(g, "f", &fl) && fl == 1.5f && AMediaFormat_getDouble(g, "d", &db) && db == 2.25 && AMediaFormat_getSize(g, "s", &sz) && sz == 7
      && AMediaFormat_getString(g, AMEDIAFORMAT_KEY_MIME, &str) && !strcmp(str, "audio/raw") && AMediaFormat_getBuffer(g, "csd-0", &buf, &blen) && blen == 3
      && !memcmp(buf, csd, 3) && AMediaFormat_getRect(g, "crop", &r0, &r1, &r2, &r3) && r0 == 1 && r3 == 4 && !AMediaFormat_getInt32(g, AMEDIAFORMAT_KEY_MIME, &i32)
      && strstr(AMediaFormat_toString(g), "mime: string(audio/raw)") && strstr(AMediaFormat_toString(g), "sample-rate: int32(44100)");
  AMediaFormat_delete(f);
  AMediaFormat_delete(g);
  note("media format %d", fmt);
  // an MP3 from an asset's fd, decoded in synchronous mode
  off_t start = 0, len = 0;
  int fd = asset_fd("media/tone.mp3", &start, &len);
  AMediaExtractor *x = AMediaExtractor_new();
  media_status_t st = fd >= 0 ? AMediaExtractor_setDataSourceFd(x, fd, start, len) : AMEDIA_ERROR_IO;
  size_t tracks = AMediaExtractor_getTrackCount(x);
  AMediaFormat *tf = tracks ? AMediaExtractor_getTrackFormat(x, 0) : 0;
  const char *mime = 0;
  int32_t rate = 0;
  int track = tf && AMediaFormat_getString(tf, AMEDIAFORMAT_KEY_MIME, &mime) && !strcmp(mime, "audio/mpeg") && AMediaFormat_getInt32(tf, AMEDIAFORMAT_KEY_SAMPLE_RATE, &rate) && rate > 0;
  AMediaExtractor_selectTrack(x, 0);
  AMediaFormat *ff = AMediaExtractor_getFileFormat(x);
  int container = ff && AMediaFormat_getString(ff, AMEDIAFORMAT_KEY_MIME, &str) && strlen(str) > 6;
  if (ff) AMediaFormat_delete(ff);
  size_t pcm = 0;
  int peak = 0, formats = 0;
  int dec = st == AMEDIA_OK && tf ? decode_sync(x, tf, 0, &pcm, &peak, &formats) : -1;
  note("media decode %d %d %d %d %d", (int)st, tracks == 1 && track && container, dec == 0, pcm > 8000 && peak > 1000, formats > 0);
  if (tf) AMediaFormat_delete(tf);
  AMediaExtractor_delete(x);
  if (fd >= 0) close(fd);
  // Ogg Vorbis from the app's own data source, decoded in asynchronous mode
  ds_data = asset_bytes("media/tone.ogg", &ds_len);
  AMediaDataSource *src = AMediaDataSource_new();
  AMediaDataSource_setReadAt(src, ds_read);
  AMediaDataSource_setGetSize(src, ds_size);
  ax = AMediaExtractor_new();
  st = ds_data ? AMediaExtractor_setDataSourceCustom(ax, src) : AMEDIA_ERROR_IO;
  tf = st == AMEDIA_OK ? AMediaExtractor_getTrackFormat(ax, 0) : 0;
  mime = 0;
  if (tf) AMediaFormat_getString(tf, AMEDIAFORMAT_KEY_MIME, &mime);
  AMediaExtractor_selectTrack(ax, 0);
  AMediaCodec *c = mime ? AMediaCodec_createDecoderByType(mime) : 0;
  AMediaCodecOnAsyncNotifyCallback acb = {a_input, a_output, a_format, a_error};
  media_status_t ast = c ? AMediaCodec_setAsyncNotifyCallback(c, acb, 0) : AMEDIA_ERROR_UNKNOWN;
  if (ast == AMEDIA_OK) ast = AMediaCodec_configure(c, tf, 0, 0, 0);
  if (ast == AMEDIA_OK) ast = AMediaCodec_start(c);
  for (int64_t end = now_ms() + 15000; ast == AMEDIA_OK && !a_eos && !a_err && now_ms() < end;) usleep(20000);
  if (c) { AMediaCodec_stop(c); AMediaCodec_delete(c); }
  note("media async %d %d %d %d %d", (int)st, (int)ast, a_inputs > 2, a_bytes > 8000 && a_formats > 0, a_eos && !a_err);
  if (tf) AMediaFormat_delete(tf);
  AMediaExtractor_delete(ax);
  AMediaDataSource_delete(src);
  free(ds_data);
  // clip.mp4's tracks (H.264, AAC) remuxed into an MP4 file, then read back
  char path[300];
  snprintf(path, sizeof path, "%s/remux.mp4", media_dir);
  fd = asset_fd("media/clip.mp4", &start, &len);
  x = AMediaExtractor_new();
  st = fd >= 0 ? AMediaExtractor_setDataSourceFd(x, fd, start, len) : AMEDIA_ERROR_IO;
  tracks = AMediaExtractor_getTrackCount(x);
  int out = open(path, O_CREAT | O_TRUNC | O_RDWR, 0600);
  AMediaMuxer *m = out >= 0 ? AMediaMuxer_new(out, AMEDIAMUXER_OUTPUT_FORMAT_MPEG_4) : 0;
  ssize_t map[4] = {-1, -1, -1, -1};
  for (size_t t = 0; m && t < tracks && t < 4; t++) {
    AMediaFormat *f2 = AMediaExtractor_getTrackFormat(x, t);
    map[t] = AMediaMuxer_addTrack(m, f2);
    AMediaFormat_delete(f2);
    AMediaExtractor_selectTrack(x, t);
  }
  media_status_t mst = m ? AMediaMuxer_start(m) : AMEDIA_ERROR_UNKNOWN;
  int written = 0;
  static uint8_t sample[1 << 18];
  for (; mst == AMEDIA_OK;) {
    int t = AMediaExtractor_getSampleTrackIndex(x);
    if (t < 0) break;
    ssize_t n = AMediaExtractor_readSampleData(x, sample, sizeof sample);
    if (n < 0) break;
    AMediaCodecBufferInfo info = {0, (int32_t)n, AMediaExtractor_getSampleTime(x), (AMediaExtractor_getSampleFlags(x) & AMEDIAEXTRACTOR_SAMPLE_FLAG_SYNC) ? 1u : 0u};
    if (t < 4 && map[t] >= 0 && AMediaMuxer_writeSampleData(m, (size_t)map[t], sample, &info) == AMEDIA_OK) written++;
    AMediaExtractor_advance(x);
  }
  if (mst == AMEDIA_OK) mst = AMediaMuxer_stop(m);
  if (m) AMediaMuxer_delete(m);
  AMediaExtractor_delete(x);
  if (fd >= 0) close(fd);
  off_t size = out >= 0 ? lseek(out, 0, SEEK_END) : 0;
  x = AMediaExtractor_new();
  st = out >= 0 && size > 0 ? AMediaExtractor_setDataSourceFd(x, out, 0, size) : AMEDIA_ERROR_IO;
  size_t back = AMediaExtractor_getTrackCount(x);
  for (size_t t = 0; t < back; t++) AMediaExtractor_selectTrack(x, t);
  int reread = 0;
  while (st == AMEDIA_OK && AMediaExtractor_getSampleTrackIndex(x) >= 0) { reread++; if (!AMediaExtractor_advance(x)) break; }
  AMediaExtractor_delete(x);
  if (out >= 0) close(out);
  note("media mux %d %d %d %d", (int)mst, tracks == 2 && map[0] >= 0 && map[1] >= 0, written > 20, back == tracks && reread == written);
  // ClearKey: a key request for a CENC key id, its response, and an encrypted AAC track decrypted as it decodes
  static const uint8_t CLEARKEY[16] = {0xe2, 0x71, 0x9d, 0x58, 0xa9, 0x85, 0xb3, 0xc9, 0x78, 0x1a, 0xb0, 0x30, 0xaf, 0x78, 0xd3, 0x0e};
  static const uint8_t WIDEVINE[16] = {0xed, 0xef, 0x8b, 0xa9, 0x79, 0xd6, 0x4a, 0xce, 0xa3, 0xc8, 0x27, 0xdc, 0xd5, 0x1d, 0x21, 0xed};
  int schemes = AMediaDrm_isCryptoSchemeSupported(CLEARKEY, 0) && !AMediaDrm_isCryptoSchemeSupported(WIDEVINE, 0) && AMediaCrypto_isCryptoSchemeSupported(CLEARKEY);
  AMediaDrm *d = AMediaDrm_createByUUID(CLEARKEY);
  AMediaDrmSessionId sid = {0, 0};
  st = d ? AMediaDrm_openSession(d, &sid) : AMEDIA_ERROR_UNKNOWN;
  if (d) AMediaDrm_setOnKeysChangeListener(d, drm_keys);
  uint8_t pssh[52] = {0, 0, 0, 52, 'p', 's', 's', 'h', 1, 0, 0, 0, 0x10, 0x77, 0xef, 0xec, 0xc0, 0xb2, 0x4d, 0x02, 0xac, 0xe3, 0x3c, 0x1e, 0x52, 0xe2, 0xfb, 0x4b, 0, 0, 0, 1};
  for (int k = 0; k < 16; k++) pssh[32 + k] = (uint8_t)(0xa0 + k);
  const uint8_t *req = 0;
  size_t reqlen = 0;
  media_status_t rst = st == AMEDIA_OK ? AMediaDrm_getKeyRequest(d, &sid, pssh, sizeof pssh, "cenc", KEY_TYPE_STREAMING, 0, 0, &req, &reqlen) : st;
  int request = rst == AMEDIA_OK && reqlen > 10 && memmem(req, reqlen, "oKGio6SlpqeoqaqrrK2urw", 22);
  const char *resp = "{\"keys\":[{\"kty\":\"oct\",\"kid\":\"oKGio6SlpqeoqaqrrK2urw\",\"k\":\"ABEiM0RVZneImaq7zN3u_w\"}],\"type\":\"temporary\"}";
  AMediaDrmKeySetId ks = {0, 0};
  media_status_t pst = request ? AMediaDrm_provideKeyResponse(d, &sid, (const uint8_t *)resp, strlen(resp), &ks) : AMEDIA_ERROR_UNKNOWN;
  for (int64_t end = now_ms() + 3000; pst == AMEDIA_OK && !drm_usable && now_ms() < end;) usleep(20000);
  AMediaCrypto *cr = pst == AMEDIA_OK ? AMediaCrypto_new(CLEARKEY, sid.ptr, sid.length) : 0;
  fd = asset_fd("media/tone-cenc.mp4", &start, &len);
  x = AMediaExtractor_new();
  st = fd >= 0 ? AMediaExtractor_setDataSourceFd(x, fd, start, len) : AMEDIA_ERROR_IO;
  PsshInfo *pi = st == AMEDIA_OK ? AMediaExtractor_getPsshInfo(x) : 0;
  tf = st == AMEDIA_OK ? AMediaExtractor_getTrackFormat(x, 0) : 0;
  AMediaExtractor_selectTrack(x, 0);
  pcm = 0; peak = 0; formats = 0;
  dec = cr && tf ? decode_sync(x, tf, cr, &pcm, &peak, &formats) : -1;
  note("media drm %d %d %d %d %d %d %d", schemes, (int)rst, request, (int)pst, drm_usable > 0, pi != 0 || st == AMEDIA_OK, dec == 0 && pcm > 4000 && peak > 1000);
  if (tf) AMediaFormat_delete(tf);
  AMediaExtractor_delete(x);
  if (fd >= 0) close(fd);
  if (cr) AMediaCrypto_delete(cr);
  if (d) { if (sid.ptr) AMediaDrm_closeSession(d, &sid); AMediaDrm_release(d); }
  // a FLAC encoder: a second of a tone in, frames and the stream header out
  c = AMediaCodec_createEncoderByType("audio/flac");
  f = AMediaFormat_new();
  AMediaFormat_setString(f, AMEDIAFORMAT_KEY_MIME, "audio/flac");
  AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_SAMPLE_RATE, 16000);
  AMediaFormat_setInt32(f, AMEDIAFORMAT_KEY_CHANNEL_COUNT, 1);
  st = c ? AMediaCodec_configure(c, f, 0, 0, AMEDIACODEC_CONFIGURE_FLAG_ENCODE) : AMEDIA_ERROR_UNKNOWN;
  AMediaFormat_delete(f);
  if (st == AMEDIA_OK) st = AMediaCodec_start(c);
  int frames = 0, csd0 = 0, in_done = 0, eos = 0, fed = 0;
  for (int64_t end = now_ms() + 10000; st == AMEDIA_OK && !eos && now_ms() < end;) {
    if (!in_done) {
      ssize_t i = AMediaCodec_dequeueInputBuffer(c, 2000);
      if (i >= 0) {
        size_t cap = 0;
        int16_t *pb = (int16_t *)AMediaCodec_getInputBuffer(c, (size_t)i, &cap);
        int n = (int)(cap / 2) < 4000 ? (int)(cap / 2) : 4000;
        if (fed >= 16000 || !pb) { AMediaCodec_queueInputBuffer(c, (size_t)i, 0, 0, 0, AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM); in_done = 1; }
        else {
          for (int k = 0; k < n; k++) pb[k] = (int16_t)(8000 * sinf((fed + k) * 0.1728f));
          AMediaCodec_queueInputBuffer(c, (size_t)i, 0, (size_t)n * 2, (uint64_t)fed * 1000000 / 16000, 0);
          fed += n;
        }
      }
    }
    AMediaCodecBufferInfo info;
    ssize_t o = AMediaCodec_dequeueOutputBuffer(c, &info, 2000);
    if (o >= 0) {
      if (info.flags & AMEDIACODEC_BUFFER_FLAG_CODEC_CONFIG) csd0++;
      else if (info.size > 0) frames++;
      if (info.flags & AMEDIACODEC_BUFFER_FLAG_END_OF_STREAM) eos = 1;
      AMediaCodec_releaseOutputBuffer(c, (size_t)o, false);
    } else if (o == AMEDIACODEC_INFO_OUTPUT_FORMAT_CHANGED) {
      AMediaFormat *of = AMediaCodec_getOutputFormat(c);
      void *b2 = 0;
      size_t l2 = 0;
      if (of && AMediaFormat_getBuffer(of, "csd-0", &b2, &l2) && l2 > 0) csd0++;
      if (of) AMediaFormat_delete(of);
    }
  }
  if (c) { AMediaCodec_stop(c); AMediaCodec_delete(c); }
  note("media encode %d %d %d %d", (int)st, frames > 0, csd0 > 0, eos);
  note("media done");
  return 0;
}
JNIEXPORT void JNICALL Java_com_a2w_jnitest_NativeActivityChecks_nativeMedia(JNIEnv *env, jclass c, jobject assets, jstring dir) {
  audio_assets = AAssetManager_fromJava(env, assets);
  const char *d = (*env)->GetStringUTFChars(env, dir, 0);
  snprintf(media_dir, sizeof media_dir, "%s", d ? d : "/data/local/tmp");
  if (d) (*env)->ReleaseStringUTFChars(env, dir, d);
  pthread_t t;
  pthread_create(&t, 0, media_test, 0);
}

static const char *const CMDS[] = {"input", "init-window", "term-window", "resized", "redraw", "content-rect", "focus",
  "lost-focus", "config", "low-memory", "start", "resume", "save", "pause", "stop", "destroy"};
static void on_cmd(struct android_app *app, int32_t cmd) {
  note("cmd %s", cmd >= 0 && cmd < 16 ? CMDS[cmd] : "?");
  if (cmd == APP_CMD_INIT_WINDOW && app->window) draw(app);
}
static int32_t on_input(struct android_app *app, AInputEvent *e) {
  if (AInputEvent_getType(e) == AINPUT_EVENT_TYPE_MOTION) {
    float x = AMotionEvent_getX(e, 0), y = AMotionEvent_getY(e, 0);
    note("motion %d %d,%d n%d id%d raw%d t%d", AMotionEvent_getAction(e) & AMOTION_EVENT_ACTION_MASK, (int)(x + 0.5f), (int)(y + 0.5f),
         (int)AMotionEvent_getPointerCount(e), AMotionEvent_getPointerId(e, 0),
         AMotionEvent_getRawX(e, 0) == x + AMotionEvent_getXOffset(e), AMotionEvent_getEventTime(e) >= AMotionEvent_getDownTime(e));
    return 1;
  }
  int code = AKeyEvent_getKeyCode(e);
  note("key %d %d", AKeyEvent_getAction(e), code);
  return code != AKEYCODE_BACK;   // back goes on to the activity, which finishes
}

static int frames;
static void on_frame(int64_t t, void *data) { frames++; note("frame %d", t > 0); }
static int fd_calls;
static int on_fd(int fd, int events, void *data) {
  char c;
  fd_calls++;
  note("fd %d %d", events == ALOOPER_EVENT_INPUT, (int)read(fd, &c, 1));
  return 0;   // once
}

void android_main(struct android_app *app) {
  ANativeActivity *a = app->activity;
  note("main %d %d %d %d %d", a->sdkVersion >= 19, a->internalDataPath != 0, a->assetManager != 0, a->vm != 0, a->clazz != 0);
  char lang[3] = {0};
  AConfiguration_getLanguage(app->config, lang);
  note("config %d %d %d %d", AConfiguration_getDensity(app->config) > 0, AConfiguration_getSdkVersion(app->config) >= 19,
       AConfiguration_getOrientation(app->config) > 0, lang[0] != 0);
  // assets
  AAsset *as = AAssetManager_open(a->assetManager, "natest.txt", AASSET_MODE_BUFFER);
  char buf[64] = {0}, rest[16] = {0};
  int n = as ? AAsset_read(as, buf, sizeof buf - 1) : -1;
  long len = as ? (long)AAsset_getLength(as) : -1, at = as ? (long)AAsset_seek(as, 7, SEEK_SET) : -1;
  if (as) { AAsset_read(as, rest, 5); AAsset_close(as); }
  if (n > 0 && buf[n - 1] == '\n') buf[n - 1] = 0;
  note("asset %d %ld %ld %s/%s", n, len, at, buf, rest);
  AAssetDir *d = AAssetManager_openDir(a->assetManager, "");
  const char *f;
  int found = 0, dirs = 0;
  while (d && (f = AAssetDir_getNextFileName(d))) { if (!strcmp(f, "natest.txt")) found = 1; if (!strcmp(f, "media")) dirs = 1; }
  AAssetDir_close(d);
  note("dir %d %d %d", found, dirs, AAssetManager_open(a->assetManager, "nope.bin", AASSET_MODE_UNKNOWN) == 0);
  // the looper: a pipe's fd with a callback, the choreographer, sensors
  int p[2];
  int piped = pipe(p) == 0;
  if (piped) { ALooper_addFd(app->looper, p[0], 0, ALOOPER_EVENT_INPUT, on_fd, 0); write(p[1], "x", 1); }
  AChoreographer *ch = AChoreographer_getInstance();
  if (ch) AChoreographer_postFrameCallback64(ch, on_frame, app);
  ASensorManager *sm = ASensorManager_getInstance();
  ASensorList list = 0;
  note("looper %d %d %d", piped, ch != 0, sm != 0 && ASensorManager_getSensorList(sm, &list) >= 0);
  ANativeActivity_setWindowFlags(a, 0x80 /* KEEP_SCREEN_ON */, 0);
  app->onAppCmd = on_cmd;
  app->onInputEvent = on_input;
  for (;;) {
    int events;
    struct android_poll_source *src = 0;
    int ident = ALooper_pollOnce(-1, 0, &events, (void **)&src);
    if (ident >= 0 && src) src->process(app, src);
    if (app->destroyRequested) {
      note("end %d %d", frames > 0, fd_calls == 1);
      if (piped) { close(p[0]); close(p[1]); }
      return;
    }
  }
}
