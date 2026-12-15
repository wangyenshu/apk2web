/* The NDK's libandroid API (native activity, looper, input, configuration, assets, windows, sensors, choreographer,
 * trace) and liblog, as 32-bit ARM code sees it: the types, layouts, constants and functions native/libandroid
 * implements, written from the NDK's headers. The android/*.h headers beside it include this one. */
#ifndef A2W_NDK_H
#define A2W_NDK_H
#include <a2w_libc.h>
#include <jni.h>
#ifdef __cplusplus
extern "C" {
#endif

/* ---- log */
typedef enum android_LogPriority {
  ANDROID_LOG_UNKNOWN = 0, ANDROID_LOG_DEFAULT, ANDROID_LOG_VERBOSE, ANDROID_LOG_DEBUG, ANDROID_LOG_INFO,
  ANDROID_LOG_WARN, ANDROID_LOG_ERROR, ANDROID_LOG_FATAL, ANDROID_LOG_SILENT
} android_LogPriority;
int __android_log_write(int prio, const char *tag, const char *text);
int __android_log_print(int prio, const char *tag, const char *fmt, ...);
int __android_log_vprint(int prio, const char *tag, const char *fmt, va_list ap);

/* ---- rect */
typedef struct ARect { int32_t left, top, right, bottom; } ARect;

/* ---- looper */
typedef struct ALooper ALooper;
typedef int (*ALooper_callbackFunc)(int fd, int events, void *data);
enum { ALOOPER_PREPARE_ALLOW_NON_CALLBACKS = 1 << 0 };
enum { ALOOPER_POLL_WAKE = -1, ALOOPER_POLL_CALLBACK = -2, ALOOPER_POLL_TIMEOUT = -3, ALOOPER_POLL_ERROR = -4 };
enum { ALOOPER_EVENT_INPUT = 1 << 0, ALOOPER_EVENT_OUTPUT = 1 << 1, ALOOPER_EVENT_ERROR = 1 << 2,
       ALOOPER_EVENT_HANGUP = 1 << 3, ALOOPER_EVENT_INVALID = 1 << 4 };
ALooper *ALooper_forThread(void);
ALooper *ALooper_prepare(int opts);
void ALooper_acquire(ALooper *looper);
void ALooper_release(ALooper *looper);
int ALooper_pollOnce(int timeoutMillis, int *outFd, int *outEvents, void **outData);
int ALooper_pollAll(int timeoutMillis, int *outFd, int *outEvents, void **outData);
void ALooper_wake(ALooper *looper);
int ALooper_addFd(ALooper *looper, int fd, int ident, int events, ALooper_callbackFunc callback, void *data);
int ALooper_removeFd(ALooper *looper, int fd);

/* ---- keycodes (a few) */
enum { AKEYCODE_UNKNOWN = 0, AKEYCODE_HOME = 3, AKEYCODE_BACK = 4, AKEYCODE_DPAD_UP = 19, AKEYCODE_DPAD_DOWN = 20,
       AKEYCODE_DPAD_LEFT = 21, AKEYCODE_DPAD_RIGHT = 22, AKEYCODE_DPAD_CENTER = 23, AKEYCODE_VOLUME_UP = 24,
       AKEYCODE_VOLUME_DOWN = 25, AKEYCODE_A = 29, AKEYCODE_SPACE = 62, AKEYCODE_ENTER = 66, AKEYCODE_MENU = 82 };

/* ---- input */
typedef struct AInputEvent AInputEvent;
typedef struct AInputQueue AInputQueue;
enum { AMETA_NONE = 0, AMETA_ALT_ON = 0x02, AMETA_SHIFT_ON = 0x01, AMETA_SYM_ON = 0x04, AMETA_FUNCTION_ON = 0x08,
       AMETA_CTRL_ON = 0x1000, AMETA_META_ON = 0x10000, AMETA_CAPS_LOCK_ON = 0x100000 };
enum { AINPUT_EVENT_TYPE_KEY = 1, AINPUT_EVENT_TYPE_MOTION = 2, AINPUT_EVENT_TYPE_FOCUS = 3, AINPUT_EVENT_TYPE_CAPTURE = 4,
       AINPUT_EVENT_TYPE_DRAG = 5, AINPUT_EVENT_TYPE_TOUCH_MODE = 6 };
enum { AKEY_EVENT_ACTION_DOWN = 0, AKEY_EVENT_ACTION_UP = 1, AKEY_EVENT_ACTION_MULTIPLE = 2 };
enum { AKEY_EVENT_FLAG_SOFT_KEYBOARD = 0x2, AKEY_EVENT_FLAG_CANCELED = 0x20, AKEY_EVENT_FLAG_LONG_PRESS = 0x80 };
#define AMOTION_EVENT_ACTION_POINTER_INDEX_SHIFT 8
enum { AMOTION_EVENT_ACTION_MASK = 0xff, AMOTION_EVENT_ACTION_POINTER_INDEX_MASK = 0xff00,
       AMOTION_EVENT_ACTION_DOWN = 0, AMOTION_EVENT_ACTION_UP = 1, AMOTION_EVENT_ACTION_MOVE = 2,
       AMOTION_EVENT_ACTION_CANCEL = 3, AMOTION_EVENT_ACTION_OUTSIDE = 4, AMOTION_EVENT_ACTION_POINTER_DOWN = 5,
       AMOTION_EVENT_ACTION_POINTER_UP = 6, AMOTION_EVENT_ACTION_HOVER_MOVE = 7, AMOTION_EVENT_ACTION_SCROLL = 8,
       AMOTION_EVENT_ACTION_HOVER_ENTER = 9, AMOTION_EVENT_ACTION_HOVER_EXIT = 10,
       AMOTION_EVENT_ACTION_BUTTON_PRESS = 11, AMOTION_EVENT_ACTION_BUTTON_RELEASE = 12 };
enum { AMOTION_EVENT_AXIS_X = 0, AMOTION_EVENT_AXIS_Y = 1, AMOTION_EVENT_AXIS_PRESSURE = 2, AMOTION_EVENT_AXIS_SIZE = 3,
       AMOTION_EVENT_AXIS_TOUCH_MAJOR = 4, AMOTION_EVENT_AXIS_TOUCH_MINOR = 5, AMOTION_EVENT_AXIS_TOOL_MAJOR = 6,
       AMOTION_EVENT_AXIS_TOOL_MINOR = 7, AMOTION_EVENT_AXIS_ORIENTATION = 8, AMOTION_EVENT_AXIS_VSCROLL = 9,
       AMOTION_EVENT_AXIS_HSCROLL = 10, AMOTION_EVENT_AXIS_Z = 11, AMOTION_EVENT_AXIS_RX = 12, AMOTION_EVENT_AXIS_RY = 13,
       AMOTION_EVENT_AXIS_RZ = 14, AMOTION_EVENT_AXIS_HAT_X = 15, AMOTION_EVENT_AXIS_HAT_Y = 16,
       AMOTION_EVENT_AXIS_LTRIGGER = 17, AMOTION_EVENT_AXIS_RTRIGGER = 18, AMOTION_EVENT_AXIS_RELATIVE_X = 27,
       AMOTION_EVENT_AXIS_RELATIVE_Y = 28, AMOTION_EVENT_AXIS_GESTURE_SWIPE_FINGER_COUNT = 53 };
#define A2W_AXES 54   /* AMOTION_EVENT_AXIS_X .. AMOTION_EVENT_AXIS_GESTURE_SWIPE_FINGER_COUNT */
enum { AMOTION_EVENT_BUTTON_PRIMARY = 1 << 0, AMOTION_EVENT_BUTTON_SECONDARY = 1 << 1, AMOTION_EVENT_BUTTON_TERTIARY = 1 << 2 };
enum { AMOTION_EVENT_TOOL_TYPE_UNKNOWN = 0, AMOTION_EVENT_TOOL_TYPE_FINGER = 1, AMOTION_EVENT_TOOL_TYPE_STYLUS = 2,
       AMOTION_EVENT_TOOL_TYPE_MOUSE = 3, AMOTION_EVENT_TOOL_TYPE_ERASER = 4, AMOTION_EVENT_TOOL_TYPE_PALM = 5 };
enum { AINPUT_SOURCE_CLASS_BUTTON = 0x1, AINPUT_SOURCE_CLASS_POINTER = 0x2, AINPUT_SOURCE_KEYBOARD = 0x101,
       AINPUT_SOURCE_DPAD = 0x201, AINPUT_SOURCE_GAMEPAD = 0x401, AINPUT_SOURCE_TOUCHSCREEN = 0x1002,
       AINPUT_SOURCE_MOUSE = 0x2002, AINPUT_SOURCE_STYLUS = 0x4002, AINPUT_SOURCE_JOYSTICK = 0x1000010 };
int32_t AInputEvent_getType(const AInputEvent *event);
int32_t AInputEvent_getDeviceId(const AInputEvent *event);
int32_t AInputEvent_getSource(const AInputEvent *event);
void AInputEvent_release(const AInputEvent *event);
jobject AInputEvent_toJava(JNIEnv *env, const AInputEvent *aInputEvent);
int32_t AKeyEvent_getAction(const AInputEvent *key_event);
int32_t AKeyEvent_getFlags(const AInputEvent *key_event);
int32_t AKeyEvent_getKeyCode(const AInputEvent *key_event);
int32_t AKeyEvent_getScanCode(const AInputEvent *key_event);
int32_t AKeyEvent_getMetaState(const AInputEvent *key_event);
int32_t AKeyEvent_getRepeatCount(const AInputEvent *key_event);
int64_t AKeyEvent_getDownTime(const AInputEvent *key_event);
int64_t AKeyEvent_getEventTime(const AInputEvent *key_event);
const AInputEvent *AKeyEvent_fromJava(JNIEnv *env, jobject keyEvent);
int32_t AMotionEvent_getAction(const AInputEvent *motion_event);
int32_t AMotionEvent_getFlags(const AInputEvent *motion_event);
int32_t AMotionEvent_getMetaState(const AInputEvent *motion_event);
int32_t AMotionEvent_getButtonState(const AInputEvent *motion_event);
int32_t AMotionEvent_getEdgeFlags(const AInputEvent *motion_event);
int64_t AMotionEvent_getDownTime(const AInputEvent *motion_event);
int64_t AMotionEvent_getEventTime(const AInputEvent *motion_event);
float AMotionEvent_getXOffset(const AInputEvent *motion_event);
float AMotionEvent_getYOffset(const AInputEvent *motion_event);
float AMotionEvent_getXPrecision(const AInputEvent *motion_event);
float AMotionEvent_getYPrecision(const AInputEvent *motion_event);
size_t AMotionEvent_getPointerCount(const AInputEvent *motion_event);
int32_t AMotionEvent_getPointerId(const AInputEvent *motion_event, size_t pointer_index);
int32_t AMotionEvent_getToolType(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getRawX(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getRawY(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getX(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getY(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getPressure(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getSize(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getTouchMajor(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getTouchMinor(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getToolMajor(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getToolMinor(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getOrientation(const AInputEvent *motion_event, size_t pointer_index);
float AMotionEvent_getAxisValue(const AInputEvent *motion_event, int32_t axis, size_t pointer_index);
size_t AMotionEvent_getHistorySize(const AInputEvent *motion_event);
int64_t AMotionEvent_getHistoricalEventTime(const AInputEvent *motion_event, size_t history_index);
float AMotionEvent_getHistoricalRawX(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalRawY(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalX(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalY(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalPressure(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalSize(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalTouchMajor(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalTouchMinor(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalToolMajor(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalToolMinor(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalOrientation(const AInputEvent *motion_event, size_t pointer_index, size_t history_index);
float AMotionEvent_getHistoricalAxisValue(const AInputEvent *motion_event, int32_t axis, size_t pointer_index, size_t history_index);
int32_t AMotionEvent_getActionButton(const AInputEvent *motion_event);
int32_t AMotionEvent_getClassification(const AInputEvent *motion_event);
const AInputEvent *AMotionEvent_fromJava(JNIEnv *env, jobject motionEvent);
void AInputQueue_attachLooper(AInputQueue *queue, ALooper *looper, int ident, ALooper_callbackFunc callback, void *data);
void AInputQueue_detachLooper(AInputQueue *queue);
int32_t AInputQueue_hasEvents(AInputQueue *queue);
int32_t AInputQueue_getEvent(AInputQueue *queue, AInputEvent **outEvent);
int32_t AInputQueue_preDispatchEvent(AInputQueue *queue, AInputEvent *event);
void AInputQueue_finishEvent(AInputQueue *queue, AInputEvent *event, int handled);
AInputQueue *AInputQueue_fromJava(JNIEnv *env, jobject inputQueue);

/* ---- configuration */
typedef struct AConfiguration AConfiguration;
enum { ACONFIGURATION_ORIENTATION_ANY = 0, ACONFIGURATION_ORIENTATION_PORT = 1, ACONFIGURATION_ORIENTATION_LAND = 2,
       ACONFIGURATION_TOUCHSCREEN_NOTOUCH = 1, ACONFIGURATION_TOUCHSCREEN_FINGER = 3,
       ACONFIGURATION_DENSITY_DEFAULT = 0, ACONFIGURATION_DENSITY_MEDIUM = 160, ACONFIGURATION_DENSITY_HIGH = 240,
       ACONFIGURATION_DENSITY_ANY = 0xfffe, ACONFIGURATION_DENSITY_NONE = 0xffff,
       ACONFIGURATION_KEYBOARD_NOKEYS = 1, ACONFIGURATION_KEYBOARD_QWERTY = 2, ACONFIGURATION_NAVIGATION_NONAV = 1,
       ACONFIGURATION_KEYSHIDDEN_NO = 1, ACONFIGURATION_KEYSHIDDEN_YES = 2, ACONFIGURATION_NAVHIDDEN_NO = 1,
       ACONFIGURATION_NAVHIDDEN_YES = 2, ACONFIGURATION_SCREENSIZE_SMALL = 1, ACONFIGURATION_SCREENSIZE_NORMAL = 2,
       ACONFIGURATION_SCREENSIZE_LARGE = 3, ACONFIGURATION_SCREENSIZE_XLARGE = 4, ACONFIGURATION_SCREENLONG_NO = 1,
       ACONFIGURATION_SCREENLONG_YES = 2, ACONFIGURATION_SCREENROUND_NO = 1, ACONFIGURATION_SCREENROUND_YES = 2,
       ACONFIGURATION_UI_MODE_TYPE_NORMAL = 1, ACONFIGURATION_UI_MODE_NIGHT_NO = 1, ACONFIGURATION_UI_MODE_NIGHT_YES = 2,
       ACONFIGURATION_LAYOUTDIR_LTR = 1, ACONFIGURATION_LAYOUTDIR_RTL = 2, ACONFIGURATION_MNC_ZERO = 0xffff };
enum { ACONFIGURATION_MCC = 0x0001, ACONFIGURATION_MNC = 0x0002, ACONFIGURATION_LOCALE = 0x0004,
       ACONFIGURATION_TOUCHSCREEN = 0x0008, ACONFIGURATION_KEYBOARD = 0x0010, ACONFIGURATION_KEYBOARD_HIDDEN = 0x0020,
       ACONFIGURATION_NAVIGATION = 0x0040, ACONFIGURATION_ORIENTATION = 0x0080, ACONFIGURATION_DENSITY = 0x0100,
       ACONFIGURATION_SCREEN_SIZE = 0x0200, ACONFIGURATION_VERSION = 0x0400, ACONFIGURATION_SCREEN_LAYOUT = 0x0800,
       ACONFIGURATION_UI_MODE = 0x1000, ACONFIGURATION_SMALLEST_SCREEN_SIZE = 0x2000, ACONFIGURATION_LAYOUTDIR = 0x4000,
       ACONFIGURATION_SCREEN_ROUND = 0x8000, ACONFIGURATION_COLOR_MODE = 0x10000, ACONFIGURATION_GRAMMATICAL_GENDER = 0x20000 };
typedef struct AAssetManager AAssetManager;
AConfiguration *AConfiguration_new(void);
void AConfiguration_delete(AConfiguration *config);
void AConfiguration_fromAssetManager(AConfiguration *out, AAssetManager *am);
void AConfiguration_copy(AConfiguration *dest, AConfiguration *src);
int32_t AConfiguration_getMcc(AConfiguration *config);
void AConfiguration_setMcc(AConfiguration *config, int32_t mcc);
int32_t AConfiguration_getMnc(AConfiguration *config);
void AConfiguration_setMnc(AConfiguration *config, int32_t mnc);
void AConfiguration_getLanguage(AConfiguration *config, char *outLanguage);
void AConfiguration_setLanguage(AConfiguration *config, const char *language);
void AConfiguration_getCountry(AConfiguration *config, char *outCountry);
void AConfiguration_setCountry(AConfiguration *config, const char *country);
int32_t AConfiguration_getOrientation(AConfiguration *config);
void AConfiguration_setOrientation(AConfiguration *config, int32_t orientation);
int32_t AConfiguration_getTouchscreen(AConfiguration *config);
void AConfiguration_setTouchscreen(AConfiguration *config, int32_t touchscreen);
int32_t AConfiguration_getDensity(AConfiguration *config);
void AConfiguration_setDensity(AConfiguration *config, int32_t density);
int32_t AConfiguration_getKeyboard(AConfiguration *config);
void AConfiguration_setKeyboard(AConfiguration *config, int32_t keyboard);
int32_t AConfiguration_getNavigation(AConfiguration *config);
void AConfiguration_setNavigation(AConfiguration *config, int32_t navigation);
int32_t AConfiguration_getKeysHidden(AConfiguration *config);
void AConfiguration_setKeysHidden(AConfiguration *config, int32_t keysHidden);
int32_t AConfiguration_getNavHidden(AConfiguration *config);
void AConfiguration_setNavHidden(AConfiguration *config, int32_t navHidden);
int32_t AConfiguration_getSdkVersion(AConfiguration *config);
void AConfiguration_setSdkVersion(AConfiguration *config, int32_t sdkVersion);
int32_t AConfiguration_getScreenSize(AConfiguration *config);
void AConfiguration_setScreenSize(AConfiguration *config, int32_t screenSize);
int32_t AConfiguration_getScreenLong(AConfiguration *config);
void AConfiguration_setScreenLong(AConfiguration *config, int32_t screenLong);
int32_t AConfiguration_getScreenRound(AConfiguration *config);
void AConfiguration_setScreenRound(AConfiguration *config, int32_t screenRound);
int32_t AConfiguration_getUiModeType(AConfiguration *config);
void AConfiguration_setUiModeType(AConfiguration *config, int32_t uiModeType);
int32_t AConfiguration_getUiModeNight(AConfiguration *config);
void AConfiguration_setUiModeNight(AConfiguration *config, int32_t uiModeNight);
int32_t AConfiguration_getScreenWidthDp(AConfiguration *config);
void AConfiguration_setScreenWidthDp(AConfiguration *config, int32_t value);
int32_t AConfiguration_getScreenHeightDp(AConfiguration *config);
void AConfiguration_setScreenHeightDp(AConfiguration *config, int32_t value);
int32_t AConfiguration_getSmallestScreenWidthDp(AConfiguration *config);
void AConfiguration_setSmallestScreenWidthDp(AConfiguration *config, int32_t value);
int32_t AConfiguration_getLayoutDirection(AConfiguration *config);
void AConfiguration_setLayoutDirection(AConfiguration *config, int32_t value);
int32_t AConfiguration_getGrammaticalGender(AConfiguration *config);
void AConfiguration_setGrammaticalGender(AConfiguration *config, int32_t value);
int32_t AConfiguration_diff(AConfiguration *config1, AConfiguration *config2);
int32_t AConfiguration_match(AConfiguration *base, AConfiguration *requested);
int32_t AConfiguration_isBetterThan(AConfiguration *base, AConfiguration *test, AConfiguration *requested);

/* ---- assets */
typedef struct AAssetDir AAssetDir;
typedef struct AAsset AAsset;
enum { AASSET_MODE_UNKNOWN = 0, AASSET_MODE_RANDOM = 1, AASSET_MODE_STREAMING = 2, AASSET_MODE_BUFFER = 3 };
AAssetManager *AAssetManager_fromJava(JNIEnv *env, jobject assetManager);
AAssetDir *AAssetManager_openDir(AAssetManager *mgr, const char *dirName);
AAsset *AAssetManager_open(AAssetManager *mgr, const char *filename, int mode);
const char *AAssetDir_getNextFileName(AAssetDir *assetDir);
void AAssetDir_rewind(AAssetDir *assetDir);
void AAssetDir_close(AAssetDir *assetDir);
int AAsset_read(AAsset *asset, void *buf, size_t count);
off_t AAsset_seek(AAsset *asset, off_t offset, int whence);
off64_t AAsset_seek64(AAsset *asset, off64_t offset, int whence);
void AAsset_close(AAsset *asset);
const void *AAsset_getBuffer(AAsset *asset);
off_t AAsset_getLength(AAsset *asset);
off64_t AAsset_getLength64(AAsset *asset);
off_t AAsset_getRemainingLength(AAsset *asset);
off64_t AAsset_getRemainingLength64(AAsset *asset);
int AAsset_openFileDescriptor(AAsset *asset, off_t *outStart, off_t *outLength);
int AAsset_openFileDescriptor64(AAsset *asset, off64_t *outStart, off64_t *outLength);
int AAsset_isAllocated(AAsset *asset);

/* ---- native windows */
typedef struct ANativeWindow ANativeWindow;
enum { WINDOW_FORMAT_RGBA_8888 = 1, WINDOW_FORMAT_RGBX_8888 = 2, WINDOW_FORMAT_RGB_565 = 4 };
typedef struct ANativeWindow_Buffer { int32_t width, height, stride, format; void *bits; uint32_t reserved[6]; } ANativeWindow_Buffer;
void ANativeWindow_acquire(ANativeWindow *window);
void ANativeWindow_release(ANativeWindow *window);
int32_t ANativeWindow_getWidth(ANativeWindow *window);
int32_t ANativeWindow_getHeight(ANativeWindow *window);
int32_t ANativeWindow_getFormat(ANativeWindow *window);
int32_t ANativeWindow_setBuffersGeometry(ANativeWindow *window, int32_t width, int32_t height, int32_t format);
int32_t ANativeWindow_lock(ANativeWindow *window, ANativeWindow_Buffer *outBuffer, ARect *inOutDirtyBounds);
int32_t ANativeWindow_unlockAndPost(ANativeWindow *window);
int32_t ANativeWindow_setBuffersTransform(ANativeWindow *window, int32_t transform);
int32_t ANativeWindow_setBuffersDataSpace(ANativeWindow *window, int32_t dataSpace);
int32_t ANativeWindow_getBuffersDataSpace(ANativeWindow *window);
int32_t ANativeWindow_getBuffersDefaultDataSpace(ANativeWindow *window);
int32_t ANativeWindow_setFrameRate(ANativeWindow *window, float frameRate, int8_t compatibility);
int32_t ANativeWindow_setFrameRateWithChangeStrategy(ANativeWindow *window, float frameRate, int8_t compatibility, int8_t changeFrameRateStrategy);
void ANativeWindow_tryAllocateBuffers(ANativeWindow *window);
ANativeWindow *ANativeWindow_fromSurface(JNIEnv *env, jobject surface);
jobject ANativeWindow_toSurface(JNIEnv *env, ANativeWindow *window);

/* ---- native activity */
struct ANativeActivityCallbacks;
typedef struct ANativeActivity {
  struct ANativeActivityCallbacks *callbacks;
  JavaVM *vm;
  JNIEnv *env;
  jobject clazz;
  const char *internalDataPath;
  const char *externalDataPath;
  int32_t sdkVersion;
  void *instance;
  AAssetManager *assetManager;
  const char *obbPath;
} ANativeActivity;
typedef struct ANativeActivityCallbacks {
  void (*onStart)(ANativeActivity *activity);
  void (*onResume)(ANativeActivity *activity);
  void *(*onSaveInstanceState)(ANativeActivity *activity, size_t *outSize);
  void (*onPause)(ANativeActivity *activity);
  void (*onStop)(ANativeActivity *activity);
  void (*onDestroy)(ANativeActivity *activity);
  void (*onWindowFocusChanged)(ANativeActivity *activity, int hasFocus);
  void (*onNativeWindowCreated)(ANativeActivity *activity, ANativeWindow *window);
  void (*onNativeWindowResized)(ANativeActivity *activity, ANativeWindow *window);
  void (*onNativeWindowRedrawNeeded)(ANativeActivity *activity, ANativeWindow *window);
  void (*onNativeWindowDestroyed)(ANativeActivity *activity, ANativeWindow *window);
  void (*onInputQueueCreated)(ANativeActivity *activity, AInputQueue *queue);
  void (*onInputQueueDestroyed)(ANativeActivity *activity, AInputQueue *queue);
  void (*onContentRectChanged)(ANativeActivity *activity, const ARect *rect);
  void (*onConfigurationChanged)(ANativeActivity *activity);
  void (*onLowMemory)(ANativeActivity *activity);
} ANativeActivityCallbacks;
typedef void ANativeActivity_createFunc(ANativeActivity *activity, void *savedState, size_t savedStateSize);
extern ANativeActivity_createFunc ANativeActivity_onCreate;
enum { ANATIVEACTIVITY_SHOW_SOFT_INPUT_IMPLICIT = 1, ANATIVEACTIVITY_SHOW_SOFT_INPUT_FORCED = 2,
       ANATIVEACTIVITY_HIDE_SOFT_INPUT_IMPLICIT_ONLY = 1, ANATIVEACTIVITY_HIDE_SOFT_INPUT_NOT_ALWAYS = 2 };
void ANativeActivity_finish(ANativeActivity *activity);
void ANativeActivity_setWindowFormat(ANativeActivity *activity, int32_t format);
void ANativeActivity_setWindowFlags(ANativeActivity *activity, uint32_t addFlags, uint32_t removeFlags);
void ANativeActivity_showSoftInput(ANativeActivity *activity, uint32_t flags);
void ANativeActivity_hideSoftInput(ANativeActivity *activity, uint32_t flags);

/* ---- sensors */
enum { ASENSOR_TYPE_INVALID = -1, ASENSOR_TYPE_ACCELEROMETER = 1, ASENSOR_TYPE_MAGNETIC_FIELD = 2,
       ASENSOR_TYPE_GYROSCOPE = 4, ASENSOR_TYPE_LIGHT = 5, ASENSOR_TYPE_PRESSURE = 6, ASENSOR_TYPE_PROXIMITY = 8,
       ASENSOR_TYPE_GRAVITY = 9, ASENSOR_TYPE_LINEAR_ACCELERATION = 10, ASENSOR_TYPE_ROTATION_VECTOR = 11,
       ASENSOR_TYPE_RELATIVE_HUMIDITY = 12, ASENSOR_TYPE_AMBIENT_TEMPERATURE = 13, ASENSOR_TYPE_GAME_ROTATION_VECTOR = 15,
       ASENSOR_TYPE_STEP_DETECTOR = 18, ASENSOR_TYPE_STEP_COUNTER = 19 };
enum { ASENSOR_STATUS_NO_CONTACT = -1, ASENSOR_STATUS_UNRELIABLE = 0, ASENSOR_STATUS_ACCURACY_LOW = 1,
       ASENSOR_STATUS_ACCURACY_MEDIUM = 2, ASENSOR_STATUS_ACCURACY_HIGH = 3 };
enum { AREPORTING_MODE_INVALID = -1, AREPORTING_MODE_CONTINUOUS = 0, AREPORTING_MODE_ON_CHANGE = 1,
       AREPORTING_MODE_ONE_SHOT = 2, AREPORTING_MODE_SPECIAL_TRIGGER = 3 };
#define ASENSOR_STANDARD_GRAVITY (9.80665f)
typedef struct ASensorVector {
  union { float v[3]; struct { float x, y, z; }; struct { float azimuth, pitch, roll; }; };
  int8_t status;
  uint8_t reserved[3];
} ASensorVector;
typedef struct ASensorEvent {
  int32_t version;   /* sizeof(ASensorEvent) */
  int32_t sensor;
  int32_t type;
  int32_t reserved0;
  int64_t timestamp;
  union {
    union { float data[16]; ASensorVector vector, acceleration, gyro, magnetic; float temperature, distance, light, pressure, relative_humidity; };
    union { uint64_t data[8]; uint64_t step_counter; } u64;
  };
  uint32_t flags;
  int32_t reserved1[3];
} ASensorEvent;
typedef struct ASensorManager ASensorManager;
typedef struct ASensorEventQueue ASensorEventQueue;
typedef struct ASensor ASensor;
typedef ASensor const *ASensorRef;
typedef ASensorRef const *ASensorList;
ASensorManager *ASensorManager_getInstance(void);
ASensorManager *ASensorManager_getInstanceForPackage(const char *packageName);
int ASensorManager_getSensorList(ASensorManager *manager, ASensorList *list);
ssize_t ASensorManager_getDynamicSensorList(ASensorManager *manager, ASensorList *list);
ASensor const *ASensorManager_getDefaultSensor(ASensorManager *manager, int type);
ASensor const *ASensorManager_getDefaultSensorEx(ASensorManager *manager, int type, bool wakeUp);
ASensorEventQueue *ASensorManager_createEventQueue(ASensorManager *manager, ALooper *looper, int ident, ALooper_callbackFunc callback, void *data);
int ASensorManager_destroyEventQueue(ASensorManager *manager, ASensorEventQueue *queue);
int ASensorManager_createSharedMemoryDirectChannel(ASensorManager *manager, int fd, size_t size);
int ASensorManager_createHardwareBufferDirectChannel(ASensorManager *manager, const void *buffer, size_t size);
void ASensorManager_destroyDirectChannel(ASensorManager *manager, int channelId);
int ASensorManager_configureDirectReport(ASensorManager *manager, ASensor const *sensor, int channelId, int rate);
int ASensorEventQueue_registerSensor(ASensorEventQueue *queue, ASensor const *sensor, int32_t samplingPeriodUs, int64_t maxBatchReportLatencyUs);
int ASensorEventQueue_enableSensor(ASensorEventQueue *queue, ASensor const *sensor);
int ASensorEventQueue_disableSensor(ASensorEventQueue *queue, ASensor const *sensor);
int ASensorEventQueue_setEventRate(ASensorEventQueue *queue, ASensor const *sensor, int32_t usec);
int ASensorEventQueue_hasEvents(ASensorEventQueue *queue);
ssize_t ASensorEventQueue_getEvents(ASensorEventQueue *queue, ASensorEvent *events, size_t count);
int ASensorEventQueue_requestAdditionalInfoEvents(ASensorEventQueue *queue, bool enable);
const char *ASensor_getName(ASensor const *sensor);
const char *ASensor_getVendor(ASensor const *sensor);
int ASensor_getType(ASensor const *sensor);
float ASensor_getResolution(ASensor const *sensor);
int ASensor_getMinDelay(ASensor const *sensor);
int ASensor_getFifoMaxEventCount(ASensor const *sensor);
int ASensor_getFifoReservedEventCount(ASensor const *sensor);
const char *ASensor_getStringType(ASensor const *sensor);
int ASensor_getReportingMode(ASensor const *sensor);
bool ASensor_isWakeUpSensor(ASensor const *sensor);
bool ASensor_isDirectChannelTypeSupported(ASensor const *sensor, int channelType);
int ASensor_getHighestDirectReportRateLevel(ASensor const *sensor);
int ASensor_getHandle(ASensor const *sensor);

/* ---- choreographer */
typedef struct AChoreographer AChoreographer;
typedef struct AChoreographerFrameCallbackData AChoreographerFrameCallbackData;
typedef int64_t AVsyncId;
typedef void (*AChoreographer_frameCallback)(long frameTimeNanos, void *data);
typedef void (*AChoreographer_frameCallback64)(int64_t frameTimeNanos, void *data);
typedef void (*AChoreographer_vsyncCallback)(const AChoreographerFrameCallbackData *callbackData, void *data);
typedef void (*AChoreographer_refreshRateCallback)(int64_t vsyncPeriodNanos, void *data);
AChoreographer *AChoreographer_getInstance(void);
void AChoreographer_postFrameCallback(AChoreographer *choreographer, AChoreographer_frameCallback callback, void *data);
void AChoreographer_postFrameCallbackDelayed(AChoreographer *choreographer, AChoreographer_frameCallback callback, void *data, long delayMillis);
void AChoreographer_postFrameCallback64(AChoreographer *choreographer, AChoreographer_frameCallback64 callback, void *data);
void AChoreographer_postFrameCallbackDelayed64(AChoreographer *choreographer, AChoreographer_frameCallback64 callback, void *data, uint32_t delayMillis);
void AChoreographer_postVsyncCallback(AChoreographer *choreographer, AChoreographer_vsyncCallback callback, void *data);
void AChoreographer_registerRefreshRateCallback(AChoreographer *choreographer, AChoreographer_refreshRateCallback callback, void *data);
void AChoreographer_unregisterRefreshRateCallback(AChoreographer *choreographer, AChoreographer_refreshRateCallback callback, void *data);
int64_t AChoreographerFrameCallbackData_getFrameTimeNanos(const AChoreographerFrameCallbackData *data);
size_t AChoreographerFrameCallbackData_getFrameTimelinesLength(const AChoreographerFrameCallbackData *data);
size_t AChoreographerFrameCallbackData_getPreferredFrameTimelineIndex(const AChoreographerFrameCallbackData *data);
AVsyncId AChoreographerFrameCallbackData_getFrameTimelineVsyncId(const AChoreographerFrameCallbackData *data, size_t index);
int64_t AChoreographerFrameCallbackData_getFrameTimelineExpectedPresentationTimeNanos(const AChoreographerFrameCallbackData *data, size_t index);
int64_t AChoreographerFrameCallbackData_getFrameTimelineDeadlineNanos(const AChoreographerFrameCallbackData *data, size_t index);

/* ---- trace */
bool ATrace_isEnabled(void);
void ATrace_beginSection(const char *sectionName);
void ATrace_endSection(void);
void ATrace_beginAsyncSection(const char *sectionName, int32_t cookie);
void ATrace_endAsyncSection(const char *sectionName, int32_t cookie);
void ATrace_setCounter(const char *counterName, int64_t counterValue);

#ifdef __cplusplus
}
#endif
#endif
