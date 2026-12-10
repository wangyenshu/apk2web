package android.media;

import a2w.media.CodecList;
import a2w.media.Engine;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.view.Surface;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;

/**
 * MediaCodec's native side (JMediaCodec and the codec's MediaCodec.cpp): the states, the input and output buffer
 * slots, synchronous dequeues and the callbacks of asynchronous mode (a thread that hands out free input slots and
 * outputs as they come), output surfaces and input surfaces, over an a2w.media.Engine that runs the data.
 */
final class MediaCodecCore {
  static final int UNINITIALIZED = 0, CONFIGURED = 1, STARTED = 2, FLUSHED = 3, RELEASED = 4, ERROR = 5;
  // MediaCodec's event codes (postEventFromNative)
  static final int EVENT_CALLBACK = 1, EVENT_FRAME_RENDERED = 3;
  static final int CB_INPUT_AVAILABLE = 1, CB_OUTPUT_AVAILABLE = 2, CB_ERROR = 3, CB_OUTPUT_FORMAT_CHANGE = 4;

  final MediaCodec codec;
  final CodecList.Entry entry;
  Engine engine;
  int state = UNINITIALIZED;
  boolean async, frameRendered;
  Surface surface;
  boolean encoderMode;
  MediaFormat inputFormat, outputFormat;
  ByteBuffer[] in, out;
  boolean[] inClient, outClient, inOffered;
  Engine.Out[] outHeld;
  MediaCodec.BufferInfo[] outInfo;
  Surface inputSurface;
  int generation;
  boolean inputEos;
  String lastError;
  long configuredAtNs;

  MediaCodecCore(MediaCodec codec, String name, boolean nameIsType, boolean encoder) throws java.io.IOException {
    this.codec = codec;
    CodecList.Entry e = nameIsType ? CodecList.forType(name, encoder) : CodecList.byName(name);
    if (e == null) {
      if (nameIsType) throw new IllegalArgumentException("Failed to initialize " + name + ", error 0xfffffffe");
      throw new java.io.IOException("Failed to allocate component instance");
    }
    entry = e;
  }

  // ------------------------------------------------------------------ states
  void check(int... allowed) {
    for (int s : allowed) if (state == s) return;
    if (state == RELEASED) throw new IllegalStateException("Codec is released");
    throw new IllegalStateException(stateName() + " state");
  }
  String stateName() {
    switch (state) {
      case UNINITIALIZED: return "Uninitialized"; case CONFIGURED: return "Configured"; case STARTED: return "Executing";
      case FLUSHED: return "Flushed"; case RELEASED: return "Released"; default: return "Error";
    }
  }
  MediaCodec.CodecException error(String msg) {
    state = ERROR;
    lastError = msg;
    return codec.a2w$codecException(-38 /* INVALID_OPERATION */, 0 /* fatal */, msg);
  }

  synchronized void configure(String[] keys, Object[] values, Surface s, MediaCrypto crypto, int flags) {
    check(UNINITIALIZED);
    MediaFormat f = new MediaFormat();
    for (int i = 0; keys != null && i < keys.length; i++) {
      Object v = values[i];
      if (v instanceof Integer) f.setInteger(keys[i], (Integer) v);
      else if (v instanceof Long) f.setLong(keys[i], (Long) v);
      else if (v instanceof Float) f.setFloat(keys[i], (Float) v);
      else if (v instanceof String) f.setString(keys[i], (String) v);
      else if (v instanceof ByteBuffer) f.setByteBuffer(keys[i], (ByteBuffer) v);
    }
    encoderMode = (flags & MediaCodec.CONFIGURE_FLAG_ENCODE) != 0;
    if (encoderMode != entry.encoder) throw new IllegalArgumentException("configure: encoder flag does not match the codec");
    String mime = f.getString(MediaFormat.KEY_MIME, entry.mime);
    if (!mime.equalsIgnoreCase(entry.mime)) throw codec.a2w$codecException(-22, 0, "Failed to configure: " + mime + " is not " + entry.mime);
    Engine en = Engine.create(entry);
    try {
      en.configure(f, s != null && entry.mime.startsWith("video/") && !entry.encoder);
    } catch (IllegalArgumentException e) {
      en.release();
      throw e;
    } catch (RuntimeException e) {
      en.release();
      throw codec.a2w$codecException(-22, 0, "Failed to configure codec: " + e.getMessage());
    }
    engine = en;
    surface = s;
    inputFormat = inputFormatFor(f);
    outputFormat = en.output != null ? new MediaFormat(en.output) : outputFormatFor(f);
    state = CONFIGURED;
    configuredAtNs = System.nanoTime();
  }

  /** what the codec takes: the configured format with the buffer sizes and raw layouts the platform reports */
  MediaFormat inputFormatFor(MediaFormat f) {
    MediaFormat r = new MediaFormat(f);
    boolean video = entry.mime.startsWith("video/");
    if (entry.encoder && video) {
      int w = Engine_int(f, MediaFormat.KEY_WIDTH, 0), h = Engine_int(f, MediaFormat.KEY_HEIGHT, 0);
      r.setString(MediaFormat.KEY_MIME, MediaFormat.MIMETYPE_VIDEO_RAW);
      r.setInteger(MediaFormat.KEY_STRIDE, w); r.setInteger(MediaFormat.KEY_SLICE_HEIGHT, h);
      int cf = Engine_int(f, MediaFormat.KEY_COLOR_FORMAT, 0x7F420888);
      r.setByteBuffer("image-data", ByteBuffer.wrap(imageData(w, h, cf == 21 || cf == 39)));
    }
    int max = Engine_int(f, MediaFormat.KEY_MAX_INPUT_SIZE, 0);
    r.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, Math.max(max, inputCapacity(f)));
    return r;
  }
  MediaFormat outputFormatFor(MediaFormat f) {
    MediaFormat r = new MediaFormat();
    r.setString(MediaFormat.KEY_MIME, entry.encoder ? entry.mime : entry.mime.startsWith("video/") ? MediaFormat.MIMETYPE_VIDEO_RAW : MediaFormat.MIMETYPE_AUDIO_RAW);
    for (String k : new String[] {MediaFormat.KEY_WIDTH, MediaFormat.KEY_HEIGHT, MediaFormat.KEY_SAMPLE_RATE, MediaFormat.KEY_CHANNEL_COUNT}) {
      if (f.containsKey(k)) r.setInteger(k, f.getInteger(k));
    }
    return r;
  }
  static int Engine_int(MediaFormat f, String k, int def) { try { return f.containsKey(k) ? f.getInteger(k) : def; } catch (RuntimeException e) { return def; } }
  static byte[] imageData(int w, int h, boolean nv12) {
    ByteBuffer b = ByteBuffer.allocate(104).order(ByteOrder.nativeOrder());
    int cw = (w + 1) / 2, ch = (h + 1) / 2;
    b.putInt(1).putInt(3).putInt(w).putInt(h).putInt(8).putInt(8);
    b.putInt(0).putInt(1).putInt(w).putInt(1).putInt(1);
    if (nv12) { b.putInt(w * h).putInt(2).putInt(2 * cw).putInt(2).putInt(2); b.putInt(w * h + 1).putInt(2).putInt(2 * cw).putInt(2).putInt(2); }
    else { b.putInt(w * h).putInt(1).putInt(cw).putInt(2).putInt(2); b.putInt(w * h + cw * ch).putInt(1).putInt(cw).putInt(2).putInt(2); }
    return b.array();
  }

  int inputCapacity(MediaFormat f) {
    boolean video = entry.mime.startsWith("video/");
    int w = Engine_int(f, MediaFormat.KEY_WIDTH, 320), h = Engine_int(f, MediaFormat.KEY_HEIGHT, 240);
    if (video) return entry.encoder ? w * h + 2 * ((w + 1) / 2) * ((h + 1) / 2) : Math.max(1024 * 1024, w * h * 3 / 2);
    return entry.encoder ? 65536 : 65536;
  }
  int outputCapacity() {
    boolean video = entry.mime.startsWith("video/");
    int w = Engine_int(inputFormat, MediaFormat.KEY_WIDTH, 320), h = Engine_int(inputFormat, MediaFormat.KEY_HEIGHT, 240);
    if (video) return entry.encoder ? Math.max(1024 * 1024, w * h * 3 / 2) : w * h + 2 * ((w + 1) / 2) * ((h + 1) / 2);
    return 8 * 8192 * 4;
  }

  synchronized void start() {
    check(CONFIGURED, FLUSHED);
    boolean video = entry.mime.startsWith("video/");
    if (in == null) {
      int ni = video ? 4 : 8, no = video ? 8 : 16;
      in = new ByteBuffer[ni]; inClient = new boolean[ni]; inOffered = new boolean[ni];
      int cap = Engine_int(inputFormat, MediaFormat.KEY_MAX_INPUT_SIZE, inputCapacity(inputFormat));
      for (int i = 0; i < ni; i++) in[i] = ByteBuffer.allocateDirect(cap).order(ByteOrder.nativeOrder());
      out = new ByteBuffer[no]; outClient = new boolean[no]; outHeld = new Engine.Out[no]; outInfo = new MediaCodec.BufferInfo[no];
      for (int i = 0; i < no; i++) out[i] = ByteBuffer.allocateDirect(1).order(ByteOrder.nativeOrder());
    }
    if (state == CONFIGURED) engine.start();
    state = STARTED;
    inputEos = false;
    if (async) startPump();
  }

  synchronized void stop() {
    if (state == RELEASED) throw new IllegalStateException("Codec is released");
    if (state == UNINITIALIZED) throw new IllegalStateException("Uninitialized state");
    generation++;
    stopPump();
    if (engine != null) engine.release();
    engine = null;
    clearSlots();
    in = null; out = null;
    // back to configured: the engine is set up again on the same format
    if (inputFormat != null) {
      Engine en = Engine.create(entry);
      MediaFormat cfg = new MediaFormat(inputFormat);
      try { en.configure(cfg, surface != null && entry.mime.startsWith("video/") && !entry.encoder); engine = en; } catch (RuntimeException e) { en.release(); }
    }
    state = engine != null ? CONFIGURED : UNINITIALIZED;
    notifyAll();
  }

  void clearSlots() {
    if (outHeld != null) for (int i = 0; i < outHeld.length; i++) { if (outHeld[i] != null && engine != null) engine.dropFrame(outHeld[i]); outHeld[i] = null; outClient[i] = false; }
    if (inClient != null) for (int i = 0; i < inClient.length; i++) { inClient[i] = false; inOffered[i] = false; }
  }

  synchronized void flush() {
    check(STARTED, FLUSHED);
    generation++;
    engine.flush();
    clearSlots();
    inputEos = false;
    if (async) { stopPump(); state = FLUSHED; }
    notifyAll();
  }

  synchronized void reset() {
    generation++;
    stopPump();
    if (engine != null) engine.release();
    engine = null;
    in = null; out = null;
    surface = null;
    async = false;
    state = UNINITIALIZED;
    notifyAll();
  }

  synchronized void release() {
    generation++;
    stopPump();
    if (engine != null) engine.release();
    engine = null;
    in = null; out = null;
    state = RELEASED;
    notifyAll();
  }

  void setCallback(boolean set) {
    synchronized (this) {
      if (state != UNINITIALIZED && state != FLUSHED && state != CONFIGURED) throw new IllegalStateException("setCallback: " + stateName() + " state");
      async = set;
    }
  }

  // ------------------------------------------------------------------ input
  int dequeueInput(long timeoutUs) {
    long deadline = timeoutUs < 0 ? Long.MAX_VALUE : System.nanoTime() / 1000 + timeoutUs;
    while (true) {
      int gen;
      synchronized (this) {
        check(STARTED);
        if (async) throw new IllegalStateException("dequeueInputBuffer is not allowed in asynchronous mode");
        if (inputSurface != null) throw new IllegalStateException("the codec has an input surface");
        gen = generation;
        if (!inputEos && engine.canQueue()) {
          for (int i = 0; i < in.length; i++) if (!inClient[i]) { inClient[i] = true; in[i].clear(); return i; }
        }
      }
      long now = System.nanoTime() / 1000;
      if (timeoutUs == 0 || now >= deadline) return MediaCodec.INFO_TRY_AGAIN_LATER;
      long ms = Math.max(1, Math.min(100, (deadline - now) / 1000));
      // the codec's room (a browser codec's queue), else a slot the client gives back: wait, so other threads run
      Engine en = engine;
      boolean room = en != null && en.canQueue();
      if (room || en == null || !en.waitsOnBrowser()) { synchronized (this) { try { wait(Math.min(ms, 20)); } catch (InterruptedException e) { } } }
      else if (!en.awaitInput(ms)) sleep(Math.min(ms, 10));
      synchronized (this) { if (gen != generation && state != STARTED) return MediaCodec.INFO_TRY_AGAIN_LATER; }
    }
  }
  static void sleep(long ms) { try { Thread.sleep(Math.max(1, ms)); } catch (InterruptedException e) { } }

  void queueInput(int index, int offset, int size, long pts, int flags) {
    synchronized (this) {
      check(STARTED);
      if (in == null || index < 0 || index >= in.length || !inClient[index]) throw new IllegalStateException("queueInputBuffer: buffer " + index + " is not owned by the client");
      ByteBuffer b = in[index];
      if (offset < 0 || size < 0 || offset + size > b.capacity()) throw new IllegalArgumentException("queueInputBuffer: bad offset or size: " + offset + "+" + size);
      if (inputEos) {   // (as CCodec: input after the end of the stream is dropped, the buffer given back)
        inClient[index] = false; inOffered[index] = false;
        return;
      }
      byte[] d = new byte[size];
      ByteBuffer dup = b.duplicate(); dup.clear(); dup.position(offset); dup.get(d);
      inClient[index] = false; inOffered[index] = false;
      if ((flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) inputEos = true;
      engine.queue(d, pts, flags);
      notifyAll();
    }
  }

  // ------------------------------------------------------------------ output
  int dequeueOutput(MediaCodec.BufferInfo info, long timeoutUs) {
    long deadline = timeoutUs < 0 ? Long.MAX_VALUE : System.nanoTime() / 1000 + timeoutUs;
    while (true) {
      synchronized (this) {
        check(STARTED);
        if (async) throw new IllegalStateException("dequeueOutputBuffer is not allowed in asynchronous mode");
        int r = nextOutput(info);
        if (r != MediaCodec.INFO_TRY_AGAIN_LATER) return r;
      }
      long now = System.nanoTime() / 1000;
      if (timeoutUs == 0 || now >= deadline) return MediaCodec.INFO_TRY_AGAIN_LATER;
      long ms = Math.max(1, Math.min(200, (deadline - now) / 1000));
      waitForOutput(ms);
    }
  }
  /**
   * Waits for an output or a released output slot. Outputs already waiting (with every slot held) or a Java engine
   * mean waiting on this core, which the client's releases and queues wake: other threads only run while this one
   * waits.
   */
  void waitForOutput(long ms) {
    Engine en = engine;
    if (en == null || !en.waitsOnBrowser() || en.peek() != null) { synchronized (this) { try { wait(ms); } catch (InterruptedException e) { } } return; }
    en.awaitOutput(ms);
  }

  /** the next output into a free slot (or a format change, or nothing) */
  int nextOutput(MediaCodec.BufferInfo info) {
    Engine.Out o = engine.peek();
    if (o == null) return MediaCodec.INFO_TRY_AGAIN_LATER;
    if (o.error != null) { engine.take(); throw error(o.error); }
    if (o.format != null) {
      engine.take();
      outputFormat = new MediaFormat(o.format);
      return MediaCodec.INFO_OUTPUT_FORMAT_CHANGED;
    }
    int slot = -1;
    for (int i = 0; i < out.length; i++) if (!outClient[i]) { slot = i; break; }
    if (slot < 0) return MediaCodec.INFO_TRY_AGAIN_LATER;
    engine.take();
    fill(slot, o);
    // a frame kept for the surface counts as a whole frame of data (as a graphic buffer's size does)
    int size = o.frame != null ? o.width * o.height * 3 / 2 : o.data.length;
    info.set(0, size, o.ptsUs, o.flags);
    outInfo[slot] = info.dup();
    return slot;
  }

  void fill(int slot, Engine.Out o) {
    ByteBuffer b = out[slot];
    if (b.capacity() < o.data.length) b = out[slot] = ByteBuffer.allocateDirect(Math.max(o.data.length, outputCapacity())).order(ByteOrder.nativeOrder());
    b.clear(); b.put(o.data); b.flip();
    outClient[slot] = true;
    outHeld[slot] = o;
  }

  void releaseOutput(int index, boolean render, boolean updatePts, long timeNs) {
    Engine.Out o;
    synchronized (this) {
      check(STARTED, FLUSHED);
      if (out == null || index < 0 || index >= out.length || !outClient[index]) throw new IllegalStateException("releaseOutputBuffer: buffer " + index + " is not owned by the client");
      o = outHeld[index];
      outHeld[index] = null;
      outClient[index] = false;
      notifyAll();
    }
    if (o == null) return;
    if (o.frame != null) {
      if (render && surface != null && surface.isValid()) {
        org.teavm.jso.JSObject c = engine.frameCanvas(o);
        // (the frame carries its presentation time, or the render time given)
        if (c != null) draw(c, o.width, o.height, updatePts ? timeNs : o.ptsUs * 1000);
        if (frameRendered) {
          HashMap<String, Object> m = new HashMap<>();
          m.put("0-media-time-us", o.ptsUs);
          m.put("0-system-nano", System.nanoTime());
          codec.a2w$post(EVENT_FRAME_RENDERED, 0, 0, m);
        }
      } else engine.dropFrame(o);
    }
  }

  void draw(org.teavm.jso.JSObject canvas, int w, int h, long timestampNs) {
    try {
      Canvas c = surface.a2w$lockCanvas(w, h);
      if (c == null) return;
      Bitmap b = Bitmap.wrap(canvas, w, h);
      c.drawBitmap(b, null, new Rect(0, 0, c.getWidth() > 0 ? c.getWidth() : w, c.getHeight() > 0 ? c.getHeight() : h), null);
      surface.a2w$setTimestamp(timestampNs);
      surface.unlockCanvasAndPost(c);
    } catch (RuntimeException e) {
      android.util.Log.w("MediaCodec", "cannot render to the surface: " + e);
    }
  }

  synchronized void setSurface(Surface s) {
    check(CONFIGURED, STARTED, FLUSHED);
    surface = s;
  }

  // ------------------------------------------------------------------ buffers
  synchronized ByteBuffer[] buffers(boolean input) {
    check(STARTED);
    if (async) throw new IllegalStateException("getBuffers is not allowed in asynchronous mode");
    if (!input && surface != null && !entry.encoder) return null;
    ByteBuffer[] src = input ? in : out;
    ByteBuffer[] r = new ByteBuffer[src.length];
    for (int i = 0; i < src.length; i++) r[i] = input ? src[i] : src[i].asReadOnlyBuffer().order(ByteOrder.nativeOrder());
    return r;
  }
  synchronized ByteBuffer buffer(boolean input, int index) {
    check(STARTED);
    if (input) {
      if (in == null || index < 0 || index >= in.length || !inClient[index]) return null;
      ByteBuffer b = in[index].duplicate().order(ByteOrder.nativeOrder());
      b.clear();
      return b;
    }
    if (out == null || index < 0 || index >= out.length || !outClient[index]) return null;
    if (outHeld[index] != null && outHeld[index].frame != null) return null;
    if (surface != null && !entry.encoder && entry.mime.startsWith("video/")) return null;
    ByteBuffer b = out[index].asReadOnlyBuffer().order(ByteOrder.nativeOrder());
    MediaCodec.BufferInfo i = outInfo[index];
    if (i != null) { b.limit(i.offset + i.size); b.position(i.offset); }
    return b;
  }
  synchronized android.media.Image image(boolean input, int index) {
    check(STARTED);
    MediaFormat f = input ? inputFormat : outputFormat;
    ByteBuffer info = f != null && f.containsKey("image-data") ? f.getByteBuffer("image-data") : null;
    if (info == null) return null;
    ByteBuffer b;
    long ts = 0;
    if (input) {
      if (in == null || index < 0 || index >= in.length || !inClient[index]) return null;
      b = in[index].duplicate().order(ByteOrder.nativeOrder());
      b.clear();
    } else {
      if (out == null || index < 0 || index >= out.length || !outClient[index] || outHeld[index] == null || outHeld[index].frame != null) return null;
      b = out[index].asReadOnlyBuffer().order(ByteOrder.nativeOrder());
      b.clear();
      ts = outHeld[index].ptsUs * 1000;
    }
    ByteBuffer inf = info.duplicate().order(ByteOrder.nativeOrder());
    inf.rewind();
    int w = Engine_int(f, MediaFormat.KEY_WIDTH, 0), h = Engine_int(f, MediaFormat.KEY_HEIGHT, 0);
    return new MediaCodec.MediaImage(b, inf, !input, ts, 0, 0, new Rect(0, 0, w, h));
  }
  synchronized MediaFormat format(boolean input) {
    check(CONFIGURED, STARTED, FLUSHED);
    return new MediaFormat(input ? inputFormat : outputFormat);
  }

  // ------------------------------------------------------------------ input surfaces
  synchronized Surface createInputSurface() {
    check(CONFIGURED);
    if (!entry.encoder || !entry.mime.startsWith("video/")) throw new IllegalStateException("createInputSurface: not a video encoder");
    if (inputSurface != null) throw new IllegalStateException("createInputSurface: already created");
    inputSurface = inputSurfaceFor(this);
    return inputSurface;
  }
  static Surface inputSurfaceFor(MediaCodecCore core) {
    final MediaCodecCore[] target = {core};
    return Surface.a2w$forConsumer(new Surface.A2wConsumer() {
      Bitmap frame;
      @Override public Canvas lock(int width, int height) {
        MediaCodecCore c = target[0];
        int w = c == null ? Math.max(1, width) : Engine_int(c.inputFormat, MediaFormat.KEY_WIDTH, 1), h = c == null ? Math.max(1, height) : Engine_int(c.inputFormat, MediaFormat.KEY_HEIGHT, 1);
        if (frame == null || frame.getWidth() != w || frame.getHeight() != h) frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        return new Canvas(frame);
      }
      @Override public void post(Canvas canvas, long timestampNs) {
        MediaCodecCore c = target[0];
        if (c == null || frame == null) return;
        synchronized (c) {
          if (c.state != STARTED || c.inputEos || c.engine == null) return;
          c.engine.queueCanvas(frame.a2wImage(), timestampNs / 1000);
          c.notifyAll();
        }
      }
      @Override public boolean valid() { return target[0] != null && target[0].state != RELEASED; }
      @Override public int[] info() {
        MediaCodecCore c = target[0];
        int w = c == null ? 0 : Engine_int(c.inputFormat, MediaFormat.KEY_WIDTH, 0), h = c == null ? 0 : Engine_int(c.inputFormat, MediaFormat.KEY_HEIGHT, 0);
        return new int[] {w, h, 0x22, 2};
      }
    }, "MediaCodec input surface");
  }
  synchronized void signalEndOfInputStream() {
    check(STARTED);
    if (inputSurface == null) throw new IllegalStateException("signalEndOfInputStream: no input surface");
    inputEos = true;
    engine.queue(new byte[0], System.nanoTime() / 1000, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
    notifyAll();
  }

  synchronized void setParameters(String[] keys, Object[] values) {
    check(STARTED, CONFIGURED, FLUSHED);
    for (int i = 0; keys != null && i < keys.length; i++) {
      if (MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME.equals(keys[i]) && engine != null) engine.requestSync();
      else if (MediaCodec.PARAMETER_KEY_VIDEO_BITRATE.equals(keys[i]) && engine != null && values[i] instanceof Integer) engine.setBitrate((Integer) values[i]);
    }
  }

  // ------------------------------------------------------------------ asynchronous mode
  Thread pump;
  void startPump() {
    final int gen = generation;
    pump = new Thread(() -> pumpLoop(gen), "MediaCodec_looper");
    pump.setDaemon(true);
    pump.start();
  }
  void stopPump() { pump = null; }

  void pumpLoop(int gen) {
    MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    while (true) {
      boolean progressed = false;
      synchronized (this) {
        if (gen != generation || state != STARTED || engine == null) return;
        // free input slots go to the client while the codec has room
        if (inputSurface == null && !inputEos) {
          for (int i = 0; i < in.length; i++) {
            if (inClient[i] || inOffered[i] || !engine.canQueue()) continue;
            inClient[i] = true; inOffered[i] = true;
            in[i].clear();
            codec.a2w$post(EVENT_CALLBACK, CB_INPUT_AVAILABLE, i, null);
            progressed = true;
          }
        }
        try {
          int r = nextOutput(info);
          if (r == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            codec.a2w$post(EVENT_CALLBACK, CB_OUTPUT_FORMAT_CHANGE, 0, outputFormat.getMap());
            progressed = true;
          } else if (r >= 0) {
            codec.a2w$post(EVENT_CALLBACK, CB_OUTPUT_AVAILABLE, r, info.dup());
            progressed = true;
          }
        } catch (MediaCodec.CodecException e) {
          codec.a2w$post(EVENT_CALLBACK, CB_ERROR, 0, e);
          return;
        }
      }
      if (!progressed) waitForOutput(20);
      else Thread.yield();
    }
  }

  synchronized String canonicalName() {
    if (state == RELEASED) throw new IllegalStateException("Codec is released");
    return entry.canonical;
  }
  MediaCodecInfo ownCodecInfo() {
    try { return MediaCodecList.getInfoFor(entry.name); } catch (RuntimeException e) { return null; }
  }
  synchronized android.os.PersistableBundle metrics() {
    android.os.PersistableBundle b = new android.os.PersistableBundle();
    b.putString(MediaCodec.MetricsConstants.CODEC, entry.canonical);
    b.putString(MediaCodec.MetricsConstants.MIME_TYPE, entry.mime);
    b.putString(MediaCodec.MetricsConstants.MODE, entry.mime.startsWith("video/") ? MediaCodec.MetricsConstants.MODE_VIDEO : MediaCodec.MetricsConstants.MODE_AUDIO);
    b.putInt(MediaCodec.MetricsConstants.ENCODER, entry.encoder ? 1 : 0);
    b.putInt(MediaCodec.MetricsConstants.SECURE, 0);
    if (inputFormat != null) {
      if (inputFormat.containsKey(MediaFormat.KEY_WIDTH)) b.putInt(MediaCodec.MetricsConstants.WIDTH, inputFormat.getInteger(MediaFormat.KEY_WIDTH));
      if (inputFormat.containsKey(MediaFormat.KEY_HEIGHT)) b.putInt(MediaCodec.MetricsConstants.HEIGHT, inputFormat.getInteger(MediaFormat.KEY_HEIGHT));
    }
    return b;
  }

  // ------------------------------------------------------------------ the rest of the natives
  synchronized void checkLive() { if (state == RELEASED) throw new IllegalStateException("Codec is released"); }

  /** one part of a buffer of several access units; the buffer goes back to the codec with the last */
  void queueInputPart(int index, int offset, int size, long pts, int flags, boolean last) {
    synchronized (this) {
      check(STARTED);
      if (in == null || index < 0 || index >= in.length || !inClient[index]) throw new IllegalStateException("queueInputBuffers: buffer " + index + " is not owned by the client");
      ByteBuffer b = in[index];
      if (offset < 0 || size < 0 || offset + size > b.capacity()) throw new IllegalArgumentException("queueInputBuffers: bad offset or size");
      byte[] d = new byte[size];
      ByteBuffer dup = b.duplicate(); dup.clear(); dup.position(offset); dup.get(d);
      if ((flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) inputEos = true;
      engine.queue(d, pts, flags);
      if (last) { inClient[index] = false; inOffered[index] = false; }
      notifyAll();
    }
  }

  /** an encrypted buffer: decrypted with the session's keys (MediaCrypto), then queued as a clear one */
  void queueSecureInput(int index, int offset, MediaCodec.CryptoInfo info, long pts, int flags, MediaCrypto crypto) {
    queueSecureInputPart(index, offset, -1, info, pts, flags, crypto, true);
  }
  void queueSecureInputPart(int index, int offset, int size, MediaCodec.CryptoInfo info, long pts, int flags, MediaCrypto crypto, boolean last) {
    synchronized (this) {
      check(STARTED);
      if (in == null || index < 0 || index >= in.length || !inClient[index]) throw new IllegalStateException("queueSecureInputBuffer: buffer " + index + " is not owned by the client");
      if (info == null) throw new IllegalArgumentException("cryptoInfo must not be null");
      int total = 0;
      for (int i = 0; i < info.numSubSamples; i++) {
        total += (info.numBytesOfClearData == null ? 0 : info.numBytesOfClearData[i]) + (info.numBytesOfEncryptedData == null ? 0 : info.numBytesOfEncryptedData[i]);
      }
      if (size >= 0 && total != size) throw new IllegalArgumentException("queueSecureInputBuffer: subsample sizes do not add up to the buffer size");
      ByteBuffer b = in[index];
      if (offset < 0 || offset + total > b.capacity()) throw new IllegalArgumentException("queueSecureInputBuffer: bad offset or size");
      byte[] d = new byte[total];
      ByteBuffer dup = b.duplicate(); dup.clear(); dup.position(offset); dup.get(d);
      d = decrypt(d, info, crypto);
      if ((flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) inputEos = true;
      engine.queue(d, pts, flags);
      if (last) { inClient[index] = false; inOffered[index] = false; }
      notifyAll();
    }
  }
  /** encrypted buffers need a MediaCrypto session's keys */
  byte[] decrypt(byte[] d, MediaCodec.CryptoInfo info, MediaCrypto crypto) {
    if (info.mode == MediaCodec.CRYPTO_MODE_UNENCRYPTED) return d;
    if (crypto == null) throw new MediaCodec.CryptoException(MediaCodec.CryptoException.ERROR_NO_KEY, "no MediaCrypto for an encrypted buffer");
    return a2w.media.Cenc.decrypt(crypto, d, info);
  }

  /** a linear block's access units (the block model) */
  void queueLinearBlock(int index, ByteBuffer block, Object[] cryptoInfos, Object[] bufferInfos, java.util.ArrayList<String> keys, java.util.ArrayList<Object> values, MediaCrypto crypto) {
    synchronized (this) {
      check(STARTED);
      if (block == null) throw new IllegalArgumentException("The linear block is invalid");
      if (keys != null && !keys.isEmpty()) setParameters(keys.toArray(new String[0]), values.toArray());
      for (int i = 0; i < bufferInfos.length; i++) {
        MediaCodec.BufferInfo bi = (MediaCodec.BufferInfo) bufferInfos[i];
        if (bi.offset < 0 || bi.size < 0 || bi.offset + bi.size > block.capacity()) throw new IllegalArgumentException("queueLinearBlock: bad offset or size");
        byte[] d = new byte[bi.size];
        ByteBuffer dup = block.duplicate(); dup.clear(); dup.position(bi.offset); dup.get(d);
        if (cryptoInfos != null && i < cryptoInfos.length && cryptoInfos[i] != null) d = decrypt(d, (MediaCodec.CryptoInfo) cryptoInfos[i], crypto);
        if ((bi.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) inputEos = true;
        engine.queue(d, bi.presentationTimeUs, bi.flags);
      }
      if (index >= 0 && inClient != null && index < inClient.length) { inClient[index] = false; inOffered[index] = false; }
      notifyAll();
    }
  }
  /** a hardware buffer's pixels (an RGBA buffer, its HardwareBuffer pixels) as an encoder's frame */
  void queueHardwareBuffer(int index, android.hardware.HardwareBuffer buffer, long pts, int flags) {
    synchronized (this) {
      check(STARTED);
      if (buffer == null) throw new IllegalArgumentException("hardware buffer must not be null");
      Bitmap bm = buffer.a2w$pixels();
      if (bm == null) throw new IllegalArgumentException("the hardware buffer has no pixels here");
      bm.ctx();
      if ((flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) inputEos = true;
      engine.queueCanvas(bm.a2wImage(), pts);
      if ((flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) engine.queue(new byte[0], pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
      if (index >= 0 && inClient != null && index < inClient.length) { inClient[index] = false; inOffered[index] = false; }
      notifyAll();
    }
  }

  /** a dequeued output's format (the output format it was handed out under) */
  synchronized MediaFormat outputFormat(int index) {
    check(STARTED, FLUSHED);
    if (out == null || index < 0 || index >= out.length || !outClient[index]) throw new IllegalStateException("getOutputFormat: buffer " + index + " is not owned by the client");
    return new MediaFormat(outputFormat);
  }

  /** the block model's output frame: its data as a linear block, its format */
  synchronized void outputFrame(MediaCodec.OutputFrame frame, int index) {
    check(STARTED, FLUSHED);
    if (out == null || index < 0 || index >= out.length || !outClient[index]) throw new IllegalArgumentException("getOutputFrame: no output at " + index);
    codec.a2w$fillOutputFrame(frame, outHeld[index] == null || outHeld[index].frame != null ? null : out[index].duplicate(), new MediaFormat(outputFormat));
  }

  /** a persistent input surface given to this encoder */
  synchronized void setPersistentInputSurface(Surface s) {
    check(CONFIGURED);
    if (!entry.encoder || !entry.mime.startsWith("video/")) throw new IllegalStateException("setInputSurface: not a video encoder");
    ((MediaCodec.PersistentSurface) s).a2w$target = this;
    inputSurface = s;
  }
  /** a persistent surface's frames go to the encoder it is set on */
  static Surface.A2wConsumer persistentConsumer(MediaCodec.PersistentSurface ps) {
    return new Surface.A2wConsumer() {
      Surface.A2wConsumer cur; MediaCodecCore curCore;
      Surface.A2wConsumer target() {
        if (ps.a2w$recorder != null) return ps.a2w$recorder;
        if (ps.a2w$target != curCore) { curCore = ps.a2w$target; cur = curCore == null ? null : inputSurfaceFor(curCore).a2w$consumer(); }
        return cur;
      }
      @Override public Canvas lock(int w, int h) {
        Surface.A2wConsumer t = target();
        if (t != null) return t.lock(w, h);
        return new Canvas(Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888));
      }
      @Override public void post(Canvas c, long timestampNs) { Surface.A2wConsumer t = target(); if (t != null) t.post(c, timestampNs); }
      @Override public boolean valid() { return true; }
    };
  }

  /** MediaCodec.mapHardwareBuffer: an RGBA hardware buffer's pixels as an image of one plane */
  static android.media.Image mapHardwareBuffer(android.hardware.HardwareBuffer hb) {
    if (hb == null) throw new IllegalArgumentException("hardwareBuffer must not be null");
    Bitmap bm = hb.a2w$pixels();
    if (bm == null || hb.getFormat() != android.hardware.HardwareBuffer.RGBA_8888) return null;
    int w = hb.getWidth(), h = hb.getHeight();
    int[] px = new int[w * h];
    bm.getPixels(px, 0, w, 0, 0, w, h);
    ByteBuffer b = ByteBuffer.allocateDirect(w * h * 4);
    for (int p : px) { b.put((byte) (p >> 16)); b.put((byte) (p >> 8)); b.put((byte) p); b.put((byte) (p >>> 24)); }
    b.flip();
    return new a2w.media.Images.Planar(android.graphics.PixelFormat.RGBA_8888, w, h, 0,
        new ByteBuffer[] {b}, new int[] {w * 4}, new int[] {4}, null);
  }
}
