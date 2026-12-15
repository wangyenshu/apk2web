// Ported from AOSP platform/frameworks/opt/net/voip@92e8eaa7ff67 src/java/android/net/rtp/AudioGroup.java (Apache License 2.0);
// librtp_jni's audio engine is a2w's (AudioGroup.Engine).
package android.net.rtp;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Process;
import android.util.Log;
import a2w.jdk.net.DatagramPacket;
import a2w.jdk.net.DatagramSocket;
import a2w.jdk.net.InetAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * An AudioGroup is an audio hub for the speaker, the microphone, and {@link AudioStream}s. Each of these components
 * can be logically turned on or off by calling {@link #setMode(int)} or {@link RtpStream#setMode(int)}. The group
 * mixes them as librtp_jni does: every 20 ms the microphone's frame (8 kHz, 16 bits) and the other streams' audio go
 * out to each stream (encoded with its codec, in an RTP packet), and the streams' received audio, through a small
 * jitter buffer, goes to the speaker. The page's codecs are G.711's (PCMU, PCMA); a stream with GSM or AMR cannot
 * join. DTMF goes out as RFC 2833 events on the streams that have a DTMF type.
 */
public class AudioGroup {
    public static final int MODE_ON_HOLD = 0;
    public static final int MODE_MUTED = 1;
    public static final int MODE_NORMAL = 2;
    public static final int MODE_ECHO_SUPPRESSION = 3;
    private static final int MODE_LAST = 3;
    private static final String TAG = "AudioGroup";

    private final Map<AudioStream, Long> mStreams;
    private int mMode = MODE_ON_HOLD;
    private final Context mContext;
    private Engine mEngine;
    private long mNextId = 1;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public AudioGroup(a2w.Hidden hidden) { mContext = null; mStreams = new HashMap<>(); }

    @Deprecated
    public AudioGroup() {
        this((Context) null);
    }

    public AudioGroup(Context context) {
        mContext = context;
        mStreams = new HashMap<AudioStream, Long>();
    }

    public AudioStream[] getStreams() {
        synchronized (this) {
            return mStreams.keySet().toArray(new AudioStream[mStreams.size()]);
        }
    }

    public int getMode() {
        return mMode;
    }

    public void setMode(int mode) {
        if (mode < 0 || mode > MODE_LAST) {
            throw new IllegalArgumentException("Invalid mode");
        }
        synchronized (this) {
            mMode = mode;
            if (mEngine != null) mEngine.mMode = mode;
        }
    }

    // Package-private method used by AudioStream.join().
    synchronized void add(AudioStream stream) {
        if (!mStreams.containsKey(stream)) {
            try {
                AudioCodec codec = stream.getCodec();
                Codec c = Codec.of(codec.type, codec.rtpmap);
                if (c == null) throw new IllegalStateException("Cannot initialize audio codec " + codec.rtpmap);
                DatagramSocket socket = stream.getSocket();
                if (socket == null) throw new IllegalStateException("The stream is released");
                Track t = new Track(stream.getMode(), socket, stream.getRemoteAddress(), stream.getRemotePort(), c, stream.getDtmfType());
                long id = mNextId++;
                t.mId = id;
                if (mEngine == null) {
                    mEngine = new Engine(mMode);
                    mEngine.start();
                }
                mEngine.add(t);
                mStreams.put(stream, id);
            } catch (NullPointerException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    // Package-private method used by AudioStream.join().
    synchronized void remove(AudioStream stream) {
        Long id = mStreams.remove(stream);
        if (id != null && mEngine != null) {
            mEngine.remove(id);
            if (mStreams.isEmpty()) {
                mEngine.quit();
                mEngine = null;
            }
        }
    }

    public void sendDtmf(int event) {
        if (event < 0 || event > 15) {
            throw new IllegalArgumentException("Invalid event");
        }
        synchronized (this) {
            if (mEngine != null) mEngine.mDtmfEvent = event;
        }
    }

    public void clear() {
        for (AudioStream stream : getStreams()) {
            stream.join(null);
        }
    }

    @Override
    protected void finalize() throws Throwable {
        synchronized (this) {
            if (mEngine != null) mEngine.quit();
            mEngine = null;
        }
        super.finalize();
    }

    // ---------------------------------------------------------------- librtp_jni's engine

    static final int SAMPLE_RATE = 8000, FRAME = 160;   // 20 ms

    /** G.711 (ITU-T): mu-law and A-law */
    static final class Codec {
        final int type;
        final boolean alaw;
        Codec(int type, boolean alaw) { this.type = type; this.alaw = alaw; }
        static Codec of(int type, String rtpmap) {
            String name = rtpmap == null ? "" : rtpmap.trim().toUpperCase(java.util.Locale.US);
            if (name.startsWith("PCMU/8000")) return new Codec(type, false);
            if (name.startsWith("PCMA/8000")) return new Codec(type, true);
            return null;
        }
        byte[] encode(short[] pcm) {
            byte[] out = new byte[pcm.length];
            for (int i = 0; i < pcm.length; i++) out[i] = alaw ? linearToAlaw(pcm[i]) : linearToUlaw(pcm[i]);
            return out;
        }
        short[] decode(byte[] data, int off, int len) {
            short[] out = new short[len];
            for (int i = 0; i < len; i++) out[i] = alaw ? alawToLinear(data[off + i]) : ulawToLinear(data[off + i]);
            return out;
        }
    }

    static byte linearToUlaw(int sample) {
        final int BIAS = 0x84, CLIP = 32635;
        int sign = (sample >> 8) & 0x80;
        if (sign != 0) sample = -sample;
        if (sample > CLIP) sample = CLIP;
        sample += BIAS;
        int exponent = 7;
        for (int mask = 0x4000; (sample & mask) == 0 && exponent > 0; mask >>= 1) exponent--;
        int mantissa = (sample >> (exponent + 3)) & 0x0F;
        return (byte) ~(sign | (exponent << 4) | mantissa);
    }
    static short ulawToLinear(byte b) {
        int u = ~b & 0xFF;
        int sign = u & 0x80, exponent = (u >> 4) & 0x07, mantissa = u & 0x0F;
        int sample = ((mantissa << 3) + 0x84) << exponent;
        sample -= 0x84;
        return (short) (sign != 0 ? -sample : sample);
    }
    static byte linearToAlaw(int sample) {
        int sign = (~sample >> 8) & 0x80;
        if (sign == 0) sample = -sample;
        if (sample > 32635) sample = 32635;
        int out;
        if (sample >= 256) {
            int exponent = 7;
            for (int mask = 0x4000; (sample & mask) == 0 && exponent > 1; mask >>= 1) exponent--;
            int mantissa = (sample >> (exponent + 3)) & 0x0F;
            out = (exponent << 4) | mantissa;
        } else {
            out = sample >> 4;
        }
        return (byte) ((out | sign) ^ 0x55);
    }
    static short alawToLinear(byte b) {
        int a = (b ^ 0x55) & 0xFF;
        int sign = a & 0x80, exponent = (a >> 4) & 0x07, mantissa = a & 0x0F;
        int sample = exponent == 0 ? (mantissa << 4) + 8 : ((mantissa << 4) + 0x108) << (exponent - 1);
        return (short) (sign != 0 ? sample : -sample);
    }

    /** a joined stream: its socket, remote end, codec, RTP sequence and the audio it received */
    static final class Track {
        final int mode;
        final DatagramSocket socket;
        final InetAddress remote;
        final int remotePort;
        final Codec codec;
        final int dtmfType;
        long mId;
        final int ssrc;
        int sequence, timestamp;
        // the jitter buffer: received frames in order of their timestamps (at most a few)
        final java.util.TreeMap<Long, short[]> buffer = new java.util.TreeMap<>();
        long nextTimestamp = -1;
        boolean dtmfStarted;
        int dtmfDuration;
        short[] last = new short[FRAME];

        Track(int mode, DatagramSocket socket, InetAddress remote, int remotePort, Codec codec, int dtmfType) {
            this.mode = mode;
            this.socket = socket;
            this.remote = remote;
            this.remotePort = remotePort;
            this.codec = codec;
            this.dtmfType = dtmfType;
            Random r = new Random();
            ssrc = r.nextInt();
            sequence = r.nextInt() & 0xFFFF;
            timestamp = r.nextInt();
        }

        /** the packets that arrived: their payload in the jitter buffer */
        void receive() {
            byte[] buf = new byte[1500];
            try {
                while (socket.a2w$readable() && !socket.isClosed()) {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    socket.receive(p);
                    int len = p.getLength();
                    if (len < 12 || (buf[0] & 0xC0) != 0x80) continue;   // (not RTP version 2)
                    int payloadType = buf[1] & 0x7F;
                    if (payloadType != codec.type || mode == RtpStream.MODE_SEND_ONLY) continue;
                    int cc = buf[0] & 0x0F;
                    int off = 12 + cc * 4;
                    if ((buf[0] & 0x10) != 0 && len >= off + 4) off += 4 + (((buf[off + 2] & 0xFF) << 8 | (buf[off + 3] & 0xFF)) * 4);
                    int end = len;
                    if ((buf[0] & 0x20) != 0 && len > off) end -= buf[len - 1] & 0xFF;   // padding
                    if (end <= off) continue;
                    long ts = ((buf[4] & 0xFFL) << 24) | ((buf[5] & 0xFF) << 16) | ((buf[6] & 0xFF) << 8) | (buf[7] & 0xFF);
                    short[] pcm = codec.decode(buf, off, end - off);
                    if (nextTimestamp >= 0 && after(nextTimestamp, ts)) continue;   // (too late)
                    buffer.put(ts, pcm);
                    while (buffer.size() > 8) buffer.pollFirstEntry();
                }
            } catch (java.io.IOException e) {
                // (closed)
            }
        }
        /** ts is before ref (32-bit wrapping) */
        static boolean after(long ref, long ts) { return ((int) (ref - ts)) > 0; }

        /** the next 20 ms of received audio (silence when nothing came) */
        short[] take() {
            if (buffer.isEmpty()) return null;
            java.util.Map.Entry<Long, short[]> e = buffer.pollFirstEntry();
            nextTimestamp = (e.getKey() + e.getValue().length) & 0xFFFFFFFFL;
            return e.getValue();
        }

        void send(short[] pcm) throws java.io.IOException {
            byte[] payload = codec.encode(pcm);
            byte[] p = header(codec.type, false, payload.length);
            System.arraycopy(payload, 0, p, 12, payload.length);
            sendPacket(p);
            timestamp += pcm.length;
        }

        /** an RFC 2833 telephone event (event, end flag, volume 10, duration in samples) */
        void sendDtmf(int event, boolean end, int duration, boolean marker) throws java.io.IOException {
            byte[] p = header(dtmfType, marker, 4);
            p[12] = (byte) event;
            p[13] = (byte) ((end ? 0x80 : 0) | 10);
            p[14] = (byte) (duration >> 8);
            p[15] = (byte) duration;
            sendPacket(p);
        }

        private byte[] header(int payloadType, boolean marker, int payloadLength) {
            byte[] p = new byte[12 + payloadLength];
            p[0] = (byte) 0x80;
            p[1] = (byte) ((marker ? 0x80 : 0) | (payloadType & 0x7F));
            p[2] = (byte) (sequence >> 8);
            p[3] = (byte) sequence;
            p[4] = (byte) (timestamp >> 24);
            p[5] = (byte) (timestamp >> 16);
            p[6] = (byte) (timestamp >> 8);
            p[7] = (byte) timestamp;
            p[8] = (byte) (ssrc >> 24);
            p[9] = (byte) (ssrc >> 16);
            p[10] = (byte) (ssrc >> 8);
            p[11] = (byte) ssrc;
            sequence = (sequence + 1) & 0xFFFF;
            return p;
        }

        private void sendPacket(byte[] p) throws java.io.IOException {
            if (remote == null || remotePort <= 0 || socket.isClosed()) return;
            socket.send(new DatagramPacket(p, p.length, remote, remotePort));
        }
    }

    /** the mixing thread: microphone, streams, speaker */
    static final class Engine extends Thread {
        final ArrayList<Track> tracks = new ArrayList<>();
        volatile int mMode;
        volatile int mDtmfEvent = -1;
        volatile boolean mQuit;
        private AudioRecord mRecord;
        private AudioTrack mSpeaker;
        private int mDtmfFrames;
        private int mDtmfStartTimestampOffset;

        Engine(int mode) {
            super("AudioGroup");
            mMode = mode;
            setDaemon(true);
        }
        synchronized void add(Track t) { tracks.add(t); }
        synchronized void remove(long id) { tracks.removeIf(t -> t.mId == id); }
        void quit() { mQuit = true; interrupt(); }

        private void openAudio() {
            try {
                if (mSpeaker == null) {
                    int size = Math.max(AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), FRAME * 2 * 4);
                    mSpeaker = new AudioTrack(android.media.AudioManager.STREAM_VOICE_CALL, SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, size, AudioTrack.MODE_STREAM);
                    mSpeaker.play();
                }
            } catch (RuntimeException e) {
                Log.w(TAG, "No speaker", e);
            }
            try {
                if (mRecord == null) {
                    int size = Math.max(AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT), FRAME * 2 * 4);
                    mRecord = new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT, size);
                    if (mRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                        mRecord.release();
                        mRecord = null;
                    } else {
                        mRecord.startRecording();
                    }
                }
            } catch (RuntimeException e) {
                // (no microphone, or no permission: the group sends silence)
                mRecord = null;
            }
        }

        private void closeAudio() {
            if (mRecord != null) { try { mRecord.stop(); } catch (RuntimeException e) { } mRecord.release(); mRecord = null; }
            if (mSpeaker != null) { try { mSpeaker.stop(); } catch (RuntimeException e) { } mSpeaker.release(); mSpeaker = null; }
        }

        @Override public void run() {
            try { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO); } catch (RuntimeException e) { }
            long next = android.os.SystemClock.uptimeMillis();
            short[] mic = new short[FRAME];
            try {
                while (!mQuit) {
                    int mode = mMode;
                    Track[] ts;
                    synchronized (this) { ts = tracks.toArray(new Track[0]); }
                    if (mode == MODE_ON_HOLD) {
                        // (no audio: received packets are dropped)
                        closeAudio();
                        for (Track t : ts) { t.receive(); t.buffer.clear(); }
                    } else {
                        openAudio();
                        java.util.Arrays.fill(mic, (short) 0);
                        if (mode != MODE_MUTED && mRecord != null) {
                            int n = 0;
                            while (n < FRAME) {
                                int r = mRecord.read(mic, n, FRAME - n, AudioRecord.READ_NON_BLOCKING);
                                if (r <= 0) break;
                                n += r;
                            }
                        }
                        short[][] received = new short[ts.length][];
                        for (int i = 0; i < ts.length; i++) {
                            ts[i].receive();
                            received[i] = ts[i].mode == RtpStream.MODE_SEND_ONLY ? null : ts[i].take();
                        }
                        // the speaker: every stream's audio
                        if (mSpeaker != null) {
                            short[] out = new short[FRAME];
                            for (short[] r : received) mix(out, r);
                            mSpeaker.write(out, 0, FRAME, AudioTrack.WRITE_NON_BLOCKING);
                        }
                        // each stream: the microphone and the other streams
                        int event = mDtmfEvent;
                        for (int i = 0; i < ts.length; i++) {
                            Track t = ts[i];
                            if (t.mode == RtpStream.MODE_RECEIVE_ONLY) continue;
                            short[] out = mic.clone();
                            for (int j = 0; j < ts.length; j++) if (j != i) mix(out, received[j]);
                            try {
                                if (event >= 0 && t.dtmfType >= 0) {
                                    // 200 ms of the event (its duration growing), then three end packets
                                    int duration = (mDtmfFrames + 1) * FRAME;
                                    if (mDtmfFrames < 10) t.sendDtmf(event, false, duration, mDtmfFrames == 0);
                                    else for (int k = 0; k < 3; k++) t.sendDtmf(event, true, 10 * FRAME, false);
                                    if (mDtmfFrames >= 10) t.timestamp += 10 * FRAME;
                                } else {
                                    t.send(out);
                                }
                            } catch (java.io.IOException e) {
                                Log.w(TAG, "send", e);
                            }
                        }
                        if (event >= 0) {
                            if (mDtmfFrames++ >= 10) { mDtmfEvent = -1; mDtmfFrames = 0; }
                        }
                    }
                    next += 20;
                    long wait = next - android.os.SystemClock.uptimeMillis();
                    if (wait > 0) Thread.sleep(wait);
                    else if (wait < -200) next = android.os.SystemClock.uptimeMillis();   // (fell behind: start again)
                }
            } catch (InterruptedException e) {
                // quit
            } finally {
                closeAudio();
            }
        }

        static void mix(short[] out, short[] in) {
            if (in == null) return;
            int n = Math.min(out.length, in.length);
            for (int i = 0; i < n; i++) {
                int v = out[i] + in[i];
                out[i] = (short) (v > 32767 ? 32767 : v < -32768 ? -32768 : v);
            }
        }
    }
}
