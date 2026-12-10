// Ported from AOSP platform/frameworks/base@cc8bb19595c6 opengl/java/android/opengl/EGL15.java (Apache License 2.0): its
// constants as they are, and core/jni/android_opengl_EGL15.cpp's natives in Java over the page's EGL (EGL14's handles):
// fence syncs are signaled when made (the page's GL commands are done when the calls return), the platform display is
// the default display, and window surfaces, pixmaps and images from native pointers can't be made.
// Ported from AOSP platform/frameworks/base@cc8bb19595c6 opengl/java/android/opengl/EGL15.java (Apache License 2.0); annotations removed.
/*
** Copyright 2018, The Android Open Source Project
**
** Licensed under the Apache License, Version 2.0 (the "License");
** you may not use this file except in compliance with the License.
** You may obtain a copy of the License at
**
**     http://www.apache.org/licenses/LICENSE-2.0
**
** Unless required by applicable law or agreed to in writing, software
** distributed under the License is distributed on an "AS IS" BASIS,
** WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
** See the License for the specific language governing permissions and
** limitations under the License.
*/

package android.opengl;

/**
 * EGL 1.5
 *
 */
public final class EGL15 {

    private EGL15() {};

    public static final int EGL_CONTEXT_OPENGL_CORE_PROFILE_BIT = 0x00000001;
    public static final int EGL_CONTEXT_OPENGL_COMPATIBILITY_PROFILE_BIT = 0x00000002;
    public static final int EGL_OPENGL_ES3_BIT = 0x00000040;
    public static final int EGL_SYNC_FLUSH_COMMANDS_BIT = 0x0001;
    public static final int EGL_GL_COLORSPACE_SRGB = 0x3089;
    public static final int EGL_GL_COLORSPACE_LINEAR = 0x308A;
    public static final int EGL_CONTEXT_MAJOR_VERSION = 0x3098;
    public static final int EGL_CL_EVENT_HANDLE = 0x309C;
    public static final int EGL_GL_COLORSPACE = 0x309D;
    public static final int EGL_GL_TEXTURE_2D = 0x30B1;
    public static final int EGL_GL_TEXTURE_3D = 0x30B2;
    public static final int EGL_GL_TEXTURE_CUBE_MAP_POSITIVE_X = 0x30B3;
    public static final int EGL_GL_TEXTURE_CUBE_MAP_NEGATIVE_X = 0x30B4;
    public static final int EGL_GL_TEXTURE_CUBE_MAP_POSITIVE_Y = 0x30B5;
    public static final int EGL_GL_TEXTURE_CUBE_MAP_NEGATIVE_Y = 0x30B6;
    public static final int EGL_GL_TEXTURE_CUBE_MAP_POSITIVE_Z = 0x30B7;
    public static final int EGL_GL_TEXTURE_CUBE_MAP_NEGATIVE_Z = 0x30B8;
    public static final int EGL_GL_RENDERBUFFER = 0x30B9;
    public static final int EGL_GL_TEXTURE_LEVEL = 0x30BC;
    public static final int EGL_GL_TEXTURE_ZOFFSET = 0x30BD;
    public static final int EGL_IMAGE_PRESERVED = 0x30D2;
    public static final int EGL_SYNC_PRIOR_COMMANDS_COMPLETE = 0x30F0;
    public static final int EGL_SYNC_STATUS = 0x30F1;
    public static final int EGL_SIGNALED = 0x30F2;
    public static final int EGL_UNSIGNALED = 0x30F3;
    public static final int EGL_TIMEOUT_EXPIRED = 0x30F5;
    public static final int EGL_CONDITION_SATISFIED = 0x30F6;
    public static final int EGL_SYNC_TYPE = 0x30F7;
    public static final int EGL_SYNC_CONDITION = 0x30F8;
    public static final int EGL_SYNC_FENCE = 0x30F9;
    public static final int EGL_CONTEXT_MINOR_VERSION = 0x30FB;
    public static final int EGL_CONTEXT_OPENGL_PROFILE_MASK = 0x30FD;
    public static final int EGL_SYNC_CL_EVENT = 0x30FE;
    public static final int EGL_SYNC_CL_EVENT_COMPLETE = 0x30FF;
    public static final int EGL_CONTEXT_OPENGL_DEBUG = 0x31B0;
    public static final int EGL_CONTEXT_OPENGL_FORWARD_COMPATIBLE = 0x31B1;
    public static final int EGL_CONTEXT_OPENGL_ROBUST_ACCESS = 0x31B2;
    public static final int EGL_CONTEXT_OPENGL_RESET_NOTIFICATION_STRATEGY = 0x31BD;
    public static final int EGL_NO_RESET_NOTIFICATION = 0x31BE;
    public static final int EGL_LOSE_CONTEXT_ON_RESET = 0x31BF;
    public static final int EGL_PLATFORM_ANDROID_KHR = 0x3141;
    public static final long EGL_FOREVER                                   = 0xFFFFFFFFFFFFFFFFL;
    // (the platform's class init sets these to objects with the null handle)
    public static final EGLImage EGL_NO_IMAGE                              = new EGLImage(0);
    public static final EGLSync EGL_NO_SYNC                                = new EGLSync(0);
    public static final EGLContext EGL_NO_CONTEXT                          = new EGLContext(0);
    public static final EGLDisplay EGL_NO_DISPLAY                          = new EGLDisplay(0);
    public static final EGLSurface EGL_NO_SURFACE                          = new EGLSurface(0);

    private static final int EGL_NONE = 0x3038, EGL_SUCCESS = 0x3000, EGL_BAD_ATTRIBUTE = 0x3004, EGL_BAD_DISPLAY = 0x3008,
            EGL_BAD_MATCH = 0x3009, EGL_BAD_NATIVE_WINDOW = 0x300B, EGL_BAD_PARAMETER = 0x300C, EGL_BAD_CONFIG = 0x3005,
            EGL_BAD_CONTEXT = 0x3006;
    private static final int EGL_SYNC_NATIVE_FENCE_ANDROID = 0x3144, EGL_SYNC_NATIVE_FENCE_FD_ANDROID = 0x3145,
            EGL_SYNC_NATIVE_FENCE_SIGNALED_ANDROID = 0x3146;

    /** a live sync object */
    static final class Sync {
        final int type;
        final long fd;
        Sync(int type, long fd) { this.type = type; this.fd = fd; }
    }
    private static final java.util.HashMap<Long, Sync> sSyncs = new java.util.HashMap<>();
    private static final java.util.HashSet<Long> sImages = new java.util.HashSet<>();
    private static long sNextHandle = 0x15000001L;

    /** the sync behind a handle, or null (EGL_BAD_PARAMETER) */
    static Sync sync(EGLSync sync) {
        synchronized (sSyncs) {
            return sSyncs.get(EGL14.handleOf(sync));
        }
    }
    private static boolean validDisplay(EGLDisplay dpy) {
        return EGL14.d(dpy) != javax.microedition.khronos.egl.EGL10.EGL_NO_DISPLAY;
    }
    private static void attribs(long[] attrib_list, int offset, String name) {
        if (attrib_list == null) throw new IllegalArgumentException(name + " == null");
        if (offset < 0) throw new IllegalArgumentException("offset < 0");
    }
    /** the value of an attribute in an EGL_NONE-terminated list, or dflt */
    private static long attrib(long[] list, int offset, int name, long dflt) {
        for (int i = offset; i + 1 < list.length && list[i] != EGL_NONE; i += 2) if (list[i] == name) return list[i + 1];
        return dflt;
    }
    private static void ok() { javax.microedition.khronos.egl.EGLContext.a2w$setError(EGL_SUCCESS); }

    // C function EGLSync eglCreateSync ( EGLDisplay dpy, EGLenum type, const EGLAttrib *attrib_list )

    public static EGLSync eglCreateSync(
        EGLDisplay dpy,
        int type,
        long[] attrib_list,
        int offset
    ) {
        EGL14.handleOf(dpy);
        attribs(attrib_list, offset, "attrib_list");
        if (!validDisplay(dpy)) { EGL14.error(EGL_BAD_DISPLAY); return EGL_NO_SYNC; }
        long fd = -1;
        for (int i = offset; i + 1 < attrib_list.length && attrib_list[i] != EGL_NONE; i += 2) {
            if (type == EGL_SYNC_NATIVE_FENCE_ANDROID && attrib_list[i] == EGL_SYNC_NATIVE_FENCE_FD_ANDROID) { fd = attrib_list[i + 1]; continue; }
            EGL14.error(EGL_BAD_ATTRIBUTE);
            return EGL_NO_SYNC;
        }
        if (type != EGL_SYNC_FENCE && type != EGL_SYNC_NATIVE_FENCE_ANDROID) { EGL14.error(EGL_BAD_PARAMETER); return EGL_NO_SYNC; }
        synchronized (sSyncs) {
            long h = sNextHandle++;
            sSyncs.put(h, new Sync(type, fd));
            ok();
            return new EGLSync(h);
        }
    }

    /**
    * C function EGLBoolean eglGetSyncAttrib ( EGLDisplay dpy, EGLSync sync, EGLint attribute,
    *                                          EGLAttrib *value )
    */

    public static boolean eglGetSyncAttrib(
            EGLDisplay dpy,
            EGLSync sync,
            int attribute,
            long[] value,
            int offset
    ) {
        EGL14.handleOf(dpy);
        Sync s = sync(sync);
        attribs(value, offset, "value");
        if (!validDisplay(dpy)) return EGL14.error(EGL_BAD_DISPLAY);
        if (s == null) return EGL14.error(EGL_BAD_PARAMETER);
        long v;
        switch (attribute) {
            case EGL_SYNC_TYPE: v = s.type; break;
            case EGL_SYNC_STATUS: v = EGL_SIGNALED; break;
            case EGL_SYNC_CONDITION:
                v = s.type == EGL_SYNC_FENCE ? EGL_SYNC_PRIOR_COMMANDS_COMPLETE : EGL_SYNC_NATIVE_FENCE_SIGNALED_ANDROID;
                break;
            default: return EGL14.error(EGL_BAD_ATTRIBUTE);
        }
        value[offset] = v;
        ok();
        return true;
    }

    // C function EGLBoolean eglDestroySync ( EGLDisplay dpy, EGLSync sync )

    public static boolean eglDestroySync(
        EGLDisplay dpy,
        EGLSync sync
    ) {
        EGL14.handleOf(dpy);
        long h = EGL14.handleOf(sync);
        if (!validDisplay(dpy)) return EGL14.error(EGL_BAD_DISPLAY);
        synchronized (sSyncs) {
            if (sSyncs.remove(h) == null) return EGL14.error(EGL_BAD_PARAMETER);
        }
        ok();
        return true;
    }

    // C function EGLint eglClientWaitSync ( EGLDisplay dpy, EGLSync sync, EGLint flags, EGLTime timeout )

    public static int eglClientWaitSync(
        EGLDisplay dpy,
        EGLSync sync,
        int flags,
        long timeout
    ) {
        EGL14.handleOf(dpy);
        Sync s = sync(sync);
        if (!validDisplay(dpy)) { EGL14.error(EGL_BAD_DISPLAY); return 0; }
        if (s == null) { EGL14.error(EGL_BAD_PARAMETER); return 0; }
        ok();
        return EGL_CONDITION_SATISFIED;
    }

    // C function EGLDisplay eglGetPlatformDisplay ( EGLenum platform, EGLAttrib native_display, const EGLAttrib *attrib_list )

    public static EGLDisplay eglGetPlatformDisplay(
        int platform,
        long native_display,
        long[] attrib_list,
        int offset
    ) {
        attribs(attrib_list, offset, "attrib_list");
        if (platform != EGL_PLATFORM_ANDROID_KHR || native_display != 0 /* EGL_DEFAULT_DISPLAY */) {
            EGL14.error(EGL_BAD_PARAMETER);
            return EGL_NO_DISPLAY;
        }
        if (attrib_list.length > offset && attrib_list[offset] != EGL_NONE) {
            EGL14.error(EGL_BAD_ATTRIBUTE);
            return EGL_NO_DISPLAY;
        }
        return EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
    }

    // C function EGLSurface eglCreatePlatformWindowSurface ( EGLDisplay dpy, EGLConfig config, void *native_window, const EGLAttrib *attrib_list )

    /** a Buffer holds no ANativeWindow here: EGL_BAD_NATIVE_WINDOW (EGL14.eglCreateWindowSurface takes a Surface) */
    public static EGLSurface eglCreatePlatformWindowSurface(
        EGLDisplay dpy,
        EGLConfig config,
        java.nio.Buffer native_window,
        long[] attrib_list,
        int offset
    ) {
        EGL14.handleOf(dpy);
        EGL14.handleOf(config);
        if (native_window == null) throw new IllegalArgumentException("native_window == null");
        attribs(attrib_list, offset, "attrib_list");
        if (!validDisplay(dpy)) { EGL14.error(EGL_BAD_DISPLAY); return EGL_NO_SURFACE; }
        if (EGL14.c(config) == null) { EGL14.error(EGL_BAD_CONFIG); return EGL_NO_SURFACE; }
        EGL14.error(EGL_BAD_NATIVE_WINDOW);
        return EGL_NO_SURFACE;
    }

    // C function EGLSurface eglCreatePlatformPixmapSurface ( EGLDisplay dpy, EGLConfig config, void *native_pixmap, const EGLAttrib *attrib_list )

    public static EGLSurface eglCreatePlatformPixmapSurface(
        EGLDisplay dpy,
        EGLConfig config,
        java.nio.Buffer native_pixmap,
        long[] attrib_list,
        int offset
    ) {
        throw new UnsupportedOperationException("eglCreatePlatformPixmapSurface");
    }

    // C function EGLBoolean eglWaitSync ( EGLDisplay dpy, EGLSync sync, EGLint flags )

    public static boolean eglWaitSync(
        EGLDisplay dpy,
        EGLSync sync,
        int flags
    ) {
        EGL14.handleOf(dpy);
        Sync s = sync(sync);
        if (!validDisplay(dpy)) return EGL14.error(EGL_BAD_DISPLAY);
        if (s == null || flags != 0) return EGL14.error(EGL_BAD_PARAMETER);
        ok();
        return true;
    }

    // C function EGLImage eglCreateImage ( EGLDisplay dpy, EGLContext context, EGLenum target, EGLClientBuffer buffer, const EGLAttrib *attrib_list )

    /**
     * an image of a GL texture or renderbuffer of the current context (a handle EGL can destroy; WebGL has no
     * EGLImage targets to use it with); client buffers (native pointers) can't be: EGL_BAD_PARAMETER
     */
    public static EGLImage eglCreateImage(
        EGLDisplay dpy,
        EGLContext context,
        int target,
        long buffer,
        long[] attrib_list,
        int offset
    ) {
        EGL14.handleOf(dpy);
        long ctx = EGL14.handleOf(context);
        attribs(attrib_list, offset, "attrib_list");
        if (!validDisplay(dpy)) { EGL14.error(EGL_BAD_DISPLAY); return EGL_NO_IMAGE; }
        boolean gl = target == EGL_GL_TEXTURE_2D || target == EGL_GL_TEXTURE_3D || target == EGL_GL_RENDERBUFFER
                || target >= EGL_GL_TEXTURE_CUBE_MAP_POSITIVE_X && target <= EGL_GL_TEXTURE_CUBE_MAP_NEGATIVE_Z;
        if (!gl) { EGL14.error(EGL_BAD_PARAMETER); return EGL_NO_IMAGE; }
        if (ctx == 0 || EGL14.x(context) == javax.microedition.khronos.egl.EGL10.EGL_NO_CONTEXT) { EGL14.error(EGL_BAD_CONTEXT); return EGL_NO_IMAGE; }
        if (buffer == 0) { EGL14.error(EGL_BAD_PARAMETER); return EGL_NO_IMAGE; }
        for (int i = offset; i + 1 < attrib_list.length && attrib_list[i] != EGL_NONE; i += 2) {
            long a = attrib_list[i];
            if (a != EGL_GL_TEXTURE_LEVEL && a != EGL_GL_TEXTURE_ZOFFSET && a != EGL_IMAGE_PRESERVED) {
                EGL14.error(EGL_BAD_PARAMETER);
                return EGL_NO_IMAGE;
            }
        }
        synchronized (sImages) {
            long h = sNextHandle++;
            sImages.add(h);
            ok();
            return new EGLImage(h);
        }
    }

    // C function EGLBoolean eglDestroyImage ( EGLDisplay dpy, EGLImage image )

    public static boolean eglDestroyImage(
        EGLDisplay dpy,
        EGLImage image
    ) {
        EGL14.handleOf(dpy);
        long h = EGL14.handleOf(image);
        if (!validDisplay(dpy)) return EGL14.error(EGL_BAD_DISPLAY);
        synchronized (sImages) {
            if (!sImages.remove(h)) return EGL14.error(EGL_BAD_PARAMETER);
        }
        ok();
        return true;
    }
}
