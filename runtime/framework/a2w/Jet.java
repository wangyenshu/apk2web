package a2w;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import java.util.ArrayList;

/**
 * (not API) JetPlayer's engine: Sonivox's JET (external/sonivox arm-wt-22k/lib_src/jet.c, Apache License 2.0: its
 * segment queue, mute flags, clips, events and status, as Java) over the runtime's own Standard MIDI File sequencer
 * and a small General MIDI synthesizer (oscillators by instrument family, drums from noise), rendered at 22.05 kHz
 * stereo into an AudioTrack by a render thread, as the native JetPlayer renders EAS's output. A JET file's DLS
 * instruments are not loaded: the synthesizer plays every program.
 */
public final class Jet {
    public interface Callback { void event(int what, int arg1, int arg2); }

    public static final int JET_EVENT = 1, JET_USERID_UPDATE = 2, JET_NUMQUEUEDSEGMENT_UPDATE = 3, JET_PAUSE_UPDATE = 4;
    static final int SEG_QUEUE_DEPTH = 3, JET_MAX_SEGMENTS = 32, JET_MAX_DLS_COLLECTIONS = 4, JET_MUTE_QUEUE_SIZE = 8;
    static final int APP_EVENT_QUEUE_SIZE = 32, JET_EVENT_QUEUE_SIZE = 32;
    static final int JET_EVENT_APP_LOW = 80, JET_EVENT_APP_HIGH = 83, JET_EVENT_LOW = 102, JET_EVENT_HIGH = 119;
    static final int JET_EVENT_MARKER = 102, JET_EVENT_TRIGGER_CLIP = 103, JET_MARKER_LOOP_END = 0;
    static final int JET_CLIP_ACTIVE_FLAG = 0x80, JET_CLIP_TRIGGER_FLAG = 0x40, JET_CLIP_ID_MASK = 0x3f;
    static final int JET_EVENT_TRACK_MASK = 0x00fc0000, JET_EVENT_SEG_MASK = 0xff000000;
    static final int JET_EVENT_CTRL_SHIFT = 7, JET_EVENT_CHAN_SHIFT = 14, JET_EVENT_TRACK_SHIFT = 18, JET_EVENT_SEG_SHIFT = 24;
    static final int JET_SEG_FLAG_MUTE_UPDATE = 0x01, JET_FLAGS_PLAYING = 1;
    static final int CLOSED = 0, OPEN = 1, READY = 2, PLAYING = 3, PAUSED = 4, STOPPING = 5;
    static final int SAMPLE_RATE = 22050, BLOCK = 128, BLOCKS = 4;

    /** a queued segment (S_JET_SEGMENT) and its stream */
    static final class Segment {
        Sequence stream;
        int state = CLOSED;
        int flags;
        int muteFlags;
        int repeatCount;
        int transpose;
        int libNum;
        int userID;
    }

    private final Object mLock = new Object();
    private final Callback mCallback;
    private byte[] mFile;
    private int numSegments, numLibraries;
    private final int[] segmentOffsets = new int[JET_MAX_SEGMENTS];
    private final Segment[] segQueue = new Segment[SEG_QUEUE_DEPTH];
    private int playSegment, queueSegment, numQueuedSegments, flags;
    private final int[] muteQueue = new int[JET_MUTE_QUEUE_SIZE];
    private final int[] appQueue = new int[APP_EVENT_QUEUE_SIZE];
    private int appRead, appWrite;
    private final int[] jetQueue = new int[JET_EVENT_QUEUE_SIZE];
    private int jetRead, jetWrite;
    private final Synth mSynth = new Synth();
    // the status the last update reported (JetPlayer::fireUpdateOnStatusChange)
    private int prevUserID = -1, prevRepeat, prevQueued, prevPaused = 1;
    private boolean mRender, mQuit;
    private Thread mThread;

    public Jet(Callback callback) {
        mCallback = callback;
        for (int i = 0; i < SEG_QUEUE_DEPTH; i++) segQueue[i] = new Segment();
    }

    // ---------------------------------------------------------------- the file (JET_OpenFile)

    private static int tag(byte[] b, int p) { return (b[p] & 0xff) << 24 | (b[p + 1] & 0xff) << 16 | (b[p + 2] & 0xff) << 8 | (b[p + 3] & 0xff); }
    private static int le32(byte[] b, int p) { return (b[p] & 0xff) | (b[p + 1] & 0xff) << 8 | (b[p + 2] & 0xff) << 16 | (b[p + 3] & 0xff) << 24; }
    private static int tag(String s) { return s.charAt(0) << 24 | s.charAt(1) << 16 | s.charAt(2) << 8 | s.charAt(3); }

    public boolean open(byte[] data) {
        synchronized (mLock) {
            if (mFile != null) return false;   // (EAS_ERROR_FILE_ALREADY_OPEN)
            if (data == null || data.length < 8 || tag(data, 0) != tag("JET ")) return false;
            int dataSize = le32(data, 4);
            int smf = 0;
            numSegments = numLibraries = 0;
            int pos = 8;
            try {
                while (pos < dataSize && pos + 8 <= data.length) {
                    int type = tag(data, pos), size = le32(data, pos + 4);
                    pos += 8;
                    if (type == tag("JINF")) {
                        for (int p = pos, left = size; left > 0; left -= 8, p += 8) {
                            int infoType = tag(data, p), value = le32(data, p + 4);
                            if (infoType == tag("SMF#")) {
                                if (value >= JET_MAX_SEGMENTS) return false;
                                numSegments = value;
                            } else if (infoType == tag("DLS#")) {
                                if (value >= JET_MAX_DLS_COLLECTIONS) return false;
                                numLibraries = value;
                            } else if (infoType == tag("JVER")) {
                                if ((value & 0xff000000) != 0x01000000) return false;
                            }
                        }
                    } else if (type == tag("JSMF")) {
                        if (smf < numSegments) segmentOffsets[smf++] = pos;
                    }
                    pos += size;
                }
            } catch (ArrayIndexOutOfBoundsException e) {
                return false;
            }
            mFile = data;
            return true;
        }
    }

    public boolean close() {
        synchronized (mLock) {
            for (int i = 0; i < SEG_QUEUE_DEPTH; i++) if (segQueue[i].stream != null) closeSegment(i);
            boolean was = mFile != null;
            mFile = null;
            return was;
        }
    }

    // ---------------------------------------------------------------- the queue

    private void closeSegment(int q) {
        Segment s = segQueue[q];
        if (s.stream != null) mSynth.stopStream(s.stream);
        s.stream = null;
        s.state = CLOSED;
        numQueuedSegments--;
    }

    private void prepareSegment(int q) {
        Segment s = segQueue[q];
        s.stream.reset();
        s.stream.paused = true;
        s.stream.queueNum = q;
        s.stream.transpose = s.transpose;
        s.state = READY;
    }

    private void startPlayback(int q) {
        Segment s = segQueue[q];
        if (s.stream != null) {
            s.stream.paused = false;
            s.state = PLAYING;
            if (s.muteFlags != 0) s.stream.setMuteFlags(s.muteFlags, mSynth);
        }
    }

    public boolean queueSegment(int segmentNum, int libNum, int repeatCount, int transpose, int muteFlags, int userID) {
        synchronized (mLock) {
            if (mFile == null || segmentNum < 0 || segmentNum >= numSegments) return false;
            if (libNum >= numLibraries) return false;
            Segment p = segQueue[queueSegment];
            if (p.stream != null) return false;   // (the queue is full)
            p.userID = userID & 0xff;
            p.repeatCount = (short) repeatCount;
            p.transpose = (byte) transpose;
            p.libNum = libNum;
            p.muteFlags = muteFlags;
            p.state = CLOSED;
            p.flags = 0;
            Sequence seq = Sequence.parse(mFile, segmentOffsets[segmentNum]);
            if (seq == null) return false;
            p.stream = seq;
            p.state = OPEN;
            if (++numQueuedSegments < SEG_QUEUE_DEPTH) prepareSegment(queueSegment);
            queueSegment = (queueSegment + 1) % SEG_QUEUE_DEPTH;
            return true;
        }
    }

    public boolean play() {
        synchronized (mLock) {
            boolean ok = false;
            if ((flags & JET_FLAGS_PLAYING) == 0) {
                int count = 0;
                for (int i = 0; i < SEG_QUEUE_DEPTH; i++) {
                    if ((i == playSegment && segQueue[i].state == READY) || segQueue[i].state == PAUSED) {
                        startPlayback(i);
                        count++;
                    }
                }
                if (count > 0) {
                    flags |= JET_FLAGS_PLAYING;
                    ok = true;
                }
            }
            mRender = true;
            statusChanged();
            mLock.notifyAll();
            ensureThread();
            return ok;
        }
    }

    public boolean pause() {
        synchronized (mLock) {
            boolean ok = false;
            if ((flags & JET_FLAGS_PLAYING) != 0) {
                int count = 0;
                for (int i = 0; i < SEG_QUEUE_DEPTH; i++) {
                    if (segQueue[i].state == PLAYING) {
                        // (jet.c pauses the play segment's stream for each playing one)
                        Segment ps = segQueue[playSegment];
                        if (ps.stream != null) ps.stream.paused = true;
                        ps.state = PAUSED;
                        count++;
                    }
                }
                if (count > 0) {
                    flags &= ~JET_FLAGS_PLAYING;
                    ok = true;
                }
            }
            mRender = false;
            mSynth.allNotesOff();
            statusChanged();
            return ok;
        }
    }

    public boolean setMuteFlags(int muteFlags, boolean sync) {
        synchronized (mLock) {
            Segment s = segQueue[playSegment];
            if (!sync) {
                if (s.stream == null) return false;
                s.muteFlags = muteFlags;
                s.stream.setMuteFlags(muteFlags, mSynth);
                return true;
            }
            if (s.state == CLOSED) return false;
            s.muteFlags = muteFlags;
            s.flags |= JET_SEG_FLAG_MUTE_UPDATE;
            return true;
        }
    }

    public boolean setMuteFlag(int trackNum, boolean muteFlag, boolean sync) {
        synchronized (mLock) {
            if (trackNum < 0 || trackNum > 31) return false;
            int bit = 1 << trackNum;
            Segment s = segQueue[playSegment];
            if (!sync) {
                if (s.stream == null) return false;
                s.muteFlags = muteFlag ? s.muteFlags | bit : s.muteFlags & ~bit;
                s.stream.setMuteFlags(s.muteFlags, mSynth);
                return true;
            }
            if (s.state == CLOSED) return false;
            s.muteFlags = muteFlag ? s.muteFlags | bit : s.muteFlags & ~bit;
            s.flags |= JET_SEG_FLAG_MUTE_UPDATE;
            return true;
        }
    }

    public boolean triggerClip(int clipID) {
        synchronized (mLock) {
            if (clipID < 0 || clipID > 63) return false;
            clipID |= JET_CLIP_ACTIVE_FLAG;
            int index = -1;
            for (int i = JET_MUTE_QUEUE_SIZE - 1; i >= 0; i--) {
                if (muteQueue[i] == clipID) { index = i; break; }
                if (muteQueue[i] == 0) index = i;
            }
            if (index < 0) return false;
            muteQueue[index] = (clipID | JET_CLIP_TRIGGER_FLAG) & 0xff;
            return true;
        }
    }

    public boolean clearQueue() {
        synchronized (mLock) {
            for (int i = 0; i < SEG_QUEUE_DEPTH; i++) {
                if (segQueue[i].state == PLAYING) {
                    if (segQueue[i].stream != null) segQueue[i].stream.paused = true;
                    segQueue[i].state = PAUSED;
                }
            }
            for (int i = 0; i < SEG_QUEUE_DEPTH; i++) if (segQueue[i].stream != null) closeSegment(i);
            java.util.Arrays.fill(muteQueue, 0);
            flags &= ~JET_FLAGS_PLAYING;
            playSegment = queueSegment = 0;
            mSynth.allNotesOff();
            return true;
        }
    }

    public void release() {
        synchronized (mLock) {
            mQuit = true;
            mRender = false;
            mLock.notifyAll();
        }
        close();
    }

    // ---------------------------------------------------------------- events (JET_Event) and processing (JET_Process)

    /** a controller event of a JET stream: clip triggers, the app's events (80-83) and JET's own (102-119) */
    void event(int segTrack, int channel, int controller, int value) {
        if (controller == JET_EVENT_TRIGGER_CLIP) {
            for (int i = 0; i < JET_MUTE_QUEUE_SIZE; i++) {
                if ((muteQueue[i] & JET_CLIP_ID_MASK) == (value & JET_CLIP_ID_MASK)) {
                    Segment s = segQueue[segTrack >>> JET_EVENT_SEG_SHIFT];
                    int muteFlag = 1 << ((segTrack & JET_EVENT_TRACK_MASK) >> JET_EVENT_TRACK_SHIFT);
                    if ((muteQueue[i] & JET_CLIP_TRIGGER_FLAG) != 0 && (value & 0x40) > 0) {
                        s.muteFlags &= ~muteFlag;
                        muteQueue[i] &= ~JET_CLIP_TRIGGER_FLAG;
                    } else {
                        int before = s.muteFlags;
                        s.muteFlags |= muteFlag;
                        if (before != s.muteFlags) muteQueue[i] = 0;
                    }
                    if (s.stream != null) s.stream.setMuteFlags(s.muteFlags, mSynth);
                    return;
                }
            }
            return;
        }
        int ev = (channel << JET_EVENT_CHAN_SHIFT) | (controller << JET_EVENT_CTRL_SHIFT) | value;
        if (controller >= JET_EVENT_APP_LOW && controller <= JET_EVENT_APP_HIGH) {
            ev |= segQueue[(segTrack & JET_EVENT_SEG_MASK) >>> JET_EVENT_SEG_SHIFT].userID << JET_EVENT_SEG_SHIFT;
            int next = (appWrite + 1) % APP_EVENT_QUEUE_SIZE;
            if (next != appRead) { appQueue[appWrite] = ev; appWrite = next; }
        } else if (controller >= JET_EVENT_LOW && controller <= JET_EVENT_HIGH) {
            ev |= segTrack;
            int next = (jetWrite + 1) % JET_EVENT_QUEUE_SIZE;
            if (next != jetRead) { jetQueue[jetWrite] = ev; jetWrite = next; }
        }
    }

    private void process() {
        boolean endOfLoop = false, startNext = false, prepareNext = false;
        while (jetRead != jetWrite) {
            int ev = jetQueue[jetRead];
            jetRead = (jetRead + 1) % JET_EVENT_QUEUE_SIZE;
            int controller = (ev >> JET_EVENT_CTRL_SHIFT) & 0x7f, value = ev & 0x7f;
            if (controller == JET_EVENT_MARKER && value == JET_MARKER_LOOP_END && segQueue[playSegment].stream != null) endOfLoop = true;
        }
        int index = playSegment, playIndex = playSegment;
        for (;;) {
            Segment s = segQueue[index];
            if (s.state != CLOSED) {
                boolean stopped = s.stream == null || s.stream.ended;
                switch (s.state) {
                    case PLAYING:
                        if (endOfLoop || stopped) {
                            if (s.repeatCount != 0) {
                                s.stream.locate0(mSynth);
                                if (s.repeatCount > 0) s.repeatCount--;
                                if ((s.flags & JET_SEG_FLAG_MUTE_UPDATE) != 0) {
                                    s.stream.setMuteFlags(s.muteFlags, mSynth);
                                    s.flags &= ~JET_SEG_FLAG_MUTE_UPDATE;
                                }
                            } else {
                                startNext = true;
                                s.state = STOPPING;
                                if (s.stream != null) { s.stream.ended = true; mSynth.stopStream(s.stream); }
                                playSegment = (index + 1) % SEG_QUEUE_DEPTH;
                            }
                        }
                        break;
                    case STOPPING:
                        if (stopped) closeSegment(index);
                        break;
                    case READY:
                        if (startNext) {
                            startPlayback(index);
                            startNext = false;
                            prepareNext = true;
                        }
                        break;
                    case OPEN:
                        if (prepareNext) {
                            prepareSegment(index);
                            prepareNext = false;
                        }
                        break;
                    default:
                        break;
                }
            }
            index = (index + 1) % SEG_QUEUE_DEPTH;
            if (index == playIndex) break;
        }
        if (numQueuedSegments == 0) flags &= ~JET_FLAGS_PLAYING;
    }

    /** JetPlayer::fireUpdateOnStatusChange (JET_Status's user id, repeat count, queued segments, pause) */
    private void statusChanged() {
        Segment s = segQueue[playSegment];
        int userID = s.stream != null ? s.userID : -1, repeat = s.stream != null ? s.repeatCount : 0;
        int paused = (flags & JET_FLAGS_PLAYING) == 0 ? 1 : 0;
        if (userID != prevUserID || repeat != prevRepeat) {
            mCallback.event(JET_USERID_UPDATE, userID, repeat);
            prevUserID = userID;
            prevRepeat = repeat;
        }
        if (numQueuedSegments != prevQueued) {
            mCallback.event(JET_NUMQUEUEDSEGMENT_UPDATE, numQueuedSegments, -1);
            prevQueued = numQueuedSegments;
        }
        if (paused != prevPaused) {
            mCallback.event(JET_PAUSE_UPDATE, paused, -1);
            prevPaused = paused;
        }
    }

    private void fireAppEvents() {
        while (appRead != appWrite) {
            int ev = appQueue[appRead];
            appRead = (appRead + 1) % APP_EVENT_QUEUE_SIZE;
            mCallback.event(JET_EVENT, ev, -1);
        }
    }

    // ---------------------------------------------------------------- rendering (JetPlayer::render)

    private void ensureThread() {
        if (mThread != null) return;
        mThread = new Thread(this::render, "jetRenderThread");
        mThread.setDaemon(true);
        mThread.start();
    }

    private void render() {
        AudioTrack track = null;
        boolean started = false;
        short[] out = new short[BLOCK * BLOCKS * 2];
        try {
            int size = Math.max(AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT),
                1200 * 4);
            track = new AudioTrack(AudioManager.STREAM_MUSIC, SAMPLE_RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT,
                size, AudioTrack.MODE_STREAM);
            while (true) {
                synchronized (mLock) {
                    if (mQuit) break;
                    while (!mRender && !mQuit) {
                        if (started) { track.pause(); started = false; }
                        try { mLock.wait(); } catch (InterruptedException e) { return; }
                    }
                    if (mQuit) break;
                    for (int b = 0; b < BLOCKS; b++) {
                        // the playing segments' events up to the end of the block, then its audio
                        for (int i = 0; i < SEG_QUEUE_DEPTH; i++) {
                            Segment s = segQueue[i];
                            if (s.stream != null && !s.stream.paused && (s.state == PLAYING)) {
                                s.stream.advance(BLOCK, this, mSynth, (i << JET_EVENT_SEG_SHIFT));
                            }
                        }
                        mSynth.render(out, b * BLOCK * 2, BLOCK);
                        process();
                        fireAppEvents();
                    }
                    statusChanged();
                }
                track.write(out, 0, out.length);
                if (!started) { track.play(); started = true; }
            }
        } catch (RuntimeException e) {
            android.util.Log.e("JetPlayer", "render", e);
        } finally {
            if (track != null) { try { track.stop(); } catch (RuntimeException e) { } track.release(); }
            synchronized (mLock) { mThread = null; }
        }
    }

    // ---------------------------------------------------------------- a Standard MIDI File segment

    /** an SMF's events in time order, played from its start (one segment's stream) */
    static final class Sequence {
        int division;
        // events: [tick, track, status, data1, data2] (meta tempo: status 0x51, data = microseconds per quarter)
        int[][] events;
        int pos;
        double tick;   // the playing position, in ticks
        int tempo = 500000;
        boolean paused, ended;
        int queueNum, transpose, muteFlags;

        static Sequence parse(byte[] b, int off) {
            try {
                if (tag(b, off) != tag("MThd")) return null;
                int hlen = be32(b, off + 4);
                int ntracks = be16(b, off + 10), division = be16(b, off + 12);
                if ((division & 0x8000) != 0) division = 96;   // (SMPTE time: not used by JET content)
                int p = off + 8 + hlen;
                ArrayList<int[]> ev = new ArrayList<>();
                for (int t = 0; t < ntracks; t++) {
                    if (tag(b, p) != tag("MTrk")) return null;
                    int len = be32(b, p + 4);
                    int q = p + 8, end = q + len;
                    long tick = 0;
                    int running = 0;
                    while (q < end) {
                        int[] vl = varlen(b, q);
                        tick += vl[0];
                        q = vl[1];
                        int status = b[q] & 0xff;
                        if (status >= 0x80) q++; else status = running;
                        if (status == 0xff) {
                            int type = b[q++] & 0xff;
                            int[] l = varlen(b, q);
                            q = l[1];
                            if (type == 0x51 && l[0] == 3) ev.add(new int[] {(int) tick, t, 0x51, (b[q] & 0xff) << 16 | (b[q + 1] & 0xff) << 8 | (b[q + 2] & 0xff), 0});
                            if (type == 0x2f) { q += l[0]; break; }
                            q += l[0];
                        } else if (status == 0xf0 || status == 0xf7) {
                            int[] l = varlen(b, q);
                            q = l[1] + l[0];
                        } else {
                            running = status;
                            int kind = status & 0xf0;
                            int d1 = b[q++] & 0x7f, d2 = 0;
                            if (kind != 0xc0 && kind != 0xd0) d2 = b[q++] & 0x7f;
                            ev.add(new int[] {(int) tick, t, status, d1, d2});
                        }
                    }
                    p = end;
                }
                ev.sort((x, y) -> x[0] != y[0] ? Integer.compare(x[0], y[0]) : Integer.compare(x[1], y[1]));
                Sequence s = new Sequence();
                s.division = Math.max(1, division);
                s.events = ev.toArray(new int[0][]);
                return s;
            } catch (ArrayIndexOutOfBoundsException e) {
                return null;
            }
        }
        static int be32(byte[] b, int p) { return (b[p] & 0xff) << 24 | (b[p + 1] & 0xff) << 16 | (b[p + 2] & 0xff) << 8 | (b[p + 3] & 0xff); }
        static int be16(byte[] b, int p) { return (b[p] & 0xff) << 8 | (b[p + 1] & 0xff); }
        static int[] varlen(byte[] b, int p) {
            int v = 0;
            for (int i = 0; i < 4; i++) {
                int c = b[p++] & 0xff;
                v = (v << 7) | (c & 0x7f);
                if ((c & 0x80) == 0) break;
            }
            return new int[] {v, p};
        }

        void reset() { pos = 0; tick = 0; tempo = 500000; ended = false; }
        /** EAS_Locate(0): from the start again (notes off) */
        void locate0(Synth synth) { synth.stopStream(this); reset(); }

        void setMuteFlags(int flags, Synth synth) {
            int newly = flags & ~muteFlags;
            muteFlags = flags;
            if (newly != 0) synth.muteTracks(this, newly);
        }

        /** the events of the next frames: notes to the synthesizer, controllers to JET */
        void advance(int frames, Jet jet, Synth synth, int segBits) {
            double ticksPerFrame = division * 1e6 / tempo / SAMPLE_RATE;
            double end = tick + ticksPerFrame * frames;
            while (pos < events.length && events[pos][0] <= end) {
                int[] e = events[pos++];
                if (e[2] == 0x51) {
                    tempo = Math.max(1, e[3]);
                    continue;
                }
                int status = e[2], kind = status & 0xf0, ch = status & 0x0f, track = e[1];
                boolean muted = (muteFlags & (1 << (track & 31))) != 0;
                if (kind == 0xb0) {
                    int ctrl = e[3], value = e[4];
                    if ((ctrl >= JET_EVENT_APP_LOW && ctrl <= JET_EVENT_APP_HIGH) || (ctrl >= JET_EVENT_LOW && ctrl <= JET_EVENT_HIGH)) {
                        jet.event(segBits | ((track & 0x3f) << JET_EVENT_TRACK_SHIFT), ch, ctrl, value);
                    }
                    synth.controller(this, ch, ctrl, value);
                } else if (kind == 0x90 && e[4] > 0) {
                    if (!muted) synth.noteOn(this, track, ch, ch == 9 ? e[3] : e[3] + transpose, e[4]);
                } else if (kind == 0x80 || kind == 0x90) {
                    synth.noteOff(this, ch, ch == 9 ? e[3] : e[3] + transpose);
                } else if (kind == 0xc0) {
                    synth.program(this, ch, e[3]);
                } else if (kind == 0xe0) {
                    synth.pitchBend(this, ch, (e[4] << 7 | e[3]) - 8192);
                }
            }
            tick = end;
            if (pos >= events.length) ended = true;
        }
    }

    // ---------------------------------------------------------------- the synthesizer

    /** General MIDI by instrument family: oscillators with envelopes, drums from noise; per-stream channel state */
    static final class Synth {
        static final int MAX_VOICES = 32;
        final Voice[] voices = new Voice[MAX_VOICES];
        final java.util.IdentityHashMap<Sequence, int[][]> channels = new java.util.IdentityHashMap<>();
        final java.util.Random noise = new java.util.Random(1);
        Synth() { for (int i = 0; i < MAX_VOICES; i++) voices[i] = new Voice(); }

        static final class Voice {
            boolean on, released;
            Sequence owner;
            int track, channel, note, program;
            double phase, freq, amp, env, pan;
            double attack, decay, sustain, release;
            boolean drum;
            int age;
        }

        /** per channel: program, volume, expression, pan, pitch bend */
        int[][] state(Sequence s) {
            int[][] c = channels.get(s);
            if (c == null) {
                c = new int[16][];
                for (int i = 0; i < 16; i++) c[i] = new int[] {0, 100, 127, 64, 0};
                channels.put(s, c);
            }
            return c;
        }
        void program(Sequence s, int ch, int p) { state(s)[ch][0] = p; }
        void controller(Sequence s, int ch, int ctrl, int value) {
            int[] c = state(s)[ch];
            if (ctrl == 7) c[1] = value;
            else if (ctrl == 11) c[2] = value;
            else if (ctrl == 10) c[3] = value;
            else if (ctrl == 120 || ctrl == 123) {
                for (Voice v : voices) if (v.on && v.owner == s && v.channel == ch) { if (ctrl == 120) v.on = false; else v.released = true; }
            }
        }
        void pitchBend(Sequence s, int ch, int bend) {
            state(s)[ch][4] = bend;
            for (Voice v : voices) if (v.on && v.owner == s && v.channel == ch && !v.drum) v.freq = freq(v.note, bend);
        }
        static double freq(int note, int bend) { return 440.0 * Math.pow(2, (note - 69 + bend / 4096.0) / 12.0); }

        void noteOn(Sequence s, int track, int ch, int note, int velocity) {
            int[] c = state(s)[ch];
            Voice v = null;
            for (Voice x : voices) if (!x.on) { v = x; break; }
            if (v == null) {   // (steal the oldest)
                v = voices[0];
                for (Voice x : voices) if (x.age > v.age) v = x;
            }
            v.on = true;
            v.released = false;
            v.owner = s;
            v.track = track;
            v.channel = ch;
            v.note = note;
            v.program = c[0];
            v.drum = ch == 9;
            v.phase = 0;
            v.env = 0;
            v.age = 0;
            v.freq = v.drum ? drumFreq(note) : freq(note, c[4]);
            v.amp = (velocity / 127.0) * (c[1] / 127.0) * (c[2] / 127.0) * 0.25;
            v.pan = c[3] / 127.0;
            int family = v.drum ? -1 : v.program >> 3;
            // envelope per family (seconds): attack, decay, sustain level, release
            if (v.drum) { v.attack = 0.001; v.decay = drumDecay(note); v.sustain = 0; v.release = 0.05; }
            else if (family <= 1 || family == 3) { v.attack = 0.005; v.decay = 1.2; v.sustain = 0.0; v.release = 0.2; }   // pianos, chromatic percussion, guitars
            else if (family == 5 || family == 6 || family == 11) { v.attack = 0.08; v.decay = 0.3; v.sustain = 0.8; v.release = 0.3; }   // strings, ensembles, pads
            else { v.attack = 0.01; v.decay = 0.2; v.sustain = 0.7; v.release = 0.1; }
        }
        static double drumFreq(int note) {
            if (note == 35 || note == 36) return 60;   // kick
            if (note == 41 || note == 43 || note == 45 || note == 47 || note == 48 || note == 50) return 80 + (note - 41) * 12;   // toms
            return 0;   // (noise)
        }
        static double drumDecay(int note) {
            if (note == 42 || note == 44) return 0.05;   // closed hi-hat
            if (note == 46) return 0.3;
            if (note == 49 || note == 51 || note == 52 || note == 55 || note == 57 || note == 59) return 0.8;   // cymbals
            return 0.2;
        }
        void noteOff(Sequence s, int ch, int note) {
            for (Voice v : voices) if (v.on && !v.released && v.owner == s && v.channel == ch && v.note == note) v.released = true;
        }
        void muteTracks(Sequence s, int tracks) {
            for (Voice v : voices) if (v.on && v.owner == s && (tracks & (1 << (v.track & 31))) != 0) v.released = true;
        }
        void stopStream(Sequence s) {
            for (Voice v : voices) if (v.on && v.owner == s) v.released = true;
            channels.remove(s);
        }
        void allNotesOff() { for (Voice v : voices) v.on = false; }

        /** frames of stereo 16-bit audio at out[off...] */
        void render(short[] out, int off, int frames) {
            double dt = 1.0 / SAMPLE_RATE;
            for (int i = 0; i < frames; i++) {
                double l = 0, r = 0;
                for (Voice v : voices) {
                    if (!v.on) continue;
                    // envelope
                    if (v.released) {
                        v.env -= dt / Math.max(0.005, v.release);
                        if (v.env <= 0) { v.on = false; continue; }
                    } else if (v.age * dt < v.attack) {
                        v.env = Math.min(1, v.env + dt / v.attack);
                    } else {
                        v.env = Math.max(v.sustain, v.env - dt / Math.max(0.01, v.decay) * (1 - v.sustain));
                        if (v.sustain == 0 && v.env <= 0.0005) { v.on = false; continue; }
                    }
                    v.age++;
                    double s;
                    if (v.drum) {
                        double n = noise.nextDouble() * 2 - 1;
                        if (v.freq > 0) {
                            // (kick and toms: a falling sine with a little noise)
                            double f = v.freq * (1 + 2 * Math.exp(-v.age * dt * 40));
                            v.phase += f * dt;
                            s = Math.sin(2 * Math.PI * v.phase) * 0.9 + n * 0.1;
                        } else {
                            s = n;
                        }
                    } else {
                        v.phase += v.freq * dt;
                        v.phase -= Math.floor(v.phase);
                        double p = v.phase;
                        int family = v.program >> 3;
                        switch (family) {
                            case 0: case 1: s = Math.sin(2 * Math.PI * p) * 0.7 + Math.sin(4 * Math.PI * p) * 0.3; break;   // piano, bells
                            case 2: case 9: case 10: s = p < 0.5 ? 0.6 : -0.6; break;   // organ, reed, synth lead
                            case 3: case 4: case 7: case 14: s = 2 * p - 1; break;   // guitar, bass, brass, ethnic
                            case 5: case 6: s = (2 * p - 1) * 0.6 + Math.sin(2 * Math.PI * p) * 0.4; break;   // strings, ensembles
                            case 8: s = 1 - 4 * Math.abs(p - 0.5); break;   // pipes
                            case 11: s = 1 - 4 * Math.abs(p - 0.5); break;   // pads
                            default: s = Math.sin(2 * Math.PI * p); break;
                        }
                    }
                    double a = s * v.amp * v.env;
                    l += a * (1 - v.pan) * 1.4;
                    r += a * v.pan * 1.4;
                }
                out[off + 2 * i] = clip(l);
                out[off + 2 * i + 1] = clip(r);
            }
        }
        static short clip(double v) {
            int s = (int) (v * 32767);
            return (short) (s > 32767 ? 32767 : s < -32768 ? -32768 : s);
        }
    }
}
