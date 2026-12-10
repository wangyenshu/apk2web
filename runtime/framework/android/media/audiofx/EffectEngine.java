package android.media.audiofx;

import android.os.Handler;
import android.os.Looper;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * The effects AudioFlinger and the platform's software effect libraries provide, in the app's process: the effects'
 * descriptors (the NXP bundle's equalizer, bass boost and virtualizer, the NXP reverbs, AOSP's loudness enhancer,
 * dynamics processing, visualizer and, where the browser applies them to the microphone, echo cancellation, gain
 * control and noise suppression), one instance per session and effect shared by its handles with AudioFlinger's
 * control rules (the highest priority handle controls it; the others hear of its state and parameter changes), and
 * each library's parameters with its checks, defaults and quantization. The sound itself goes through Web Audio nodes
 * on the page ({@link a2w.AudioFx}): peaking filters at the equalizer's centre frequencies, a low shelf at 90 Hz for
 * the bass boost, mid/side widening for the virtualizer (only where virtualization is forced to headphones: the page
 * does not say what the output is), a gain and limiter for the loudness enhancer, a convolution reverb, filters and
 * compressors for dynamics processing (channel 0's settings for every channel), and an analyser for the visualizer.
 * @hide
 */
final class EffectEngine {
    private EffectEngine() {}

    static final int SUCCESS = 0, ERROR = -1, ALREADY_EXISTS = -2, ERROR_NO_INIT = -3, ERROR_BAD_VALUE = -4,
            ERROR_INVALID_OPERATION = -5;
    private static final int EINVAL = ERROR_BAD_VALUE;
    static final String NULL_TYPE = "ec7178ec-e5e1-4432-a3f4-4657e6795210";
    private static final String NXP = "NXP Software Ltd.", AOSP = "The Android Open Source Project";

    /** an effect of the libraries */
    static final class Kind {
        final String key, type, uuid, connect, name, implementor;

        Kind(String key, String type, String uuid, String connect, String name, String implementor) {
            this.key = key;
            this.type = type;
            this.uuid = uuid;
            this.connect = connect;
            this.name = name;
            this.implementor = implementor;
        }

        boolean aux() { return AudioEffect.EFFECT_AUXILIARY.equals(connect); }
        boolean pre() { return AudioEffect.EFFECT_PRE_PROCESSING.equals(connect); }

        AudioEffect.Descriptor descriptor() {
            return new AudioEffect.Descriptor(type, uuid, connect, name, implementor);
        }

        /** pre-processing is there when the browser applies it to the microphone */
        boolean available() {
            switch (key) {
                case "aec": return a2w.AudioFx.preSupported("echoCancellation");
                case "agc": return a2w.AudioFx.preSupported("autoGainControl");
                case "ns": return a2w.AudioFx.preSupported("noiseSuppression");
                default: return true;
            }
        }
    }

    static final Kind[] KINDS = {
        new Kind("bass", "0634f220-ddd4-11db-a0fc-0002a5d5c51b", "8631f300-72e2-11df-b57e-0002a5d5c51b",
            AudioEffect.EFFECT_INSERT, "Dynamic Bass Boost", NXP),
        new Kind("virt", "37cc2c00-dddd-11db-8577-0002a5d5c51b", "1d4033c0-8557-11df-9f2d-0002a5d5c51b",
            AudioEffect.EFFECT_INSERT, "Virtualizer", NXP),
        new Kind("eq", "0bed4300-ddd6-11db-8f34-0002a5d5c51b", "ce772f20-847d-11df-bb17-0002a5d5c51b",
            AudioEffect.EFFECT_INSERT, "Equalizer", NXP),
        new Kind("envAux", "c2e5d5f0-94bd-4763-9cac-4e234d06839e", "4a387fc0-8ab3-11df-8bad-0002a5d5c51b",
            AudioEffect.EFFECT_AUXILIARY, "Auxiliary Environmental Reverb", NXP),
        new Kind("env", "c2e5d5f0-94bd-4763-9cac-4e234d06839e", "c7a511a0-a3bb-11df-860e-0002a5d5c51b",
            AudioEffect.EFFECT_INSERT, "Insert Environmental Reverb", NXP),
        new Kind("presetAux", "47382d60-ddd8-11db-bf3a-0002a5d5c51b", "f29a1400-a3bb-11df-8ddc-0002a5d5c51b",
            AudioEffect.EFFECT_AUXILIARY, "Auxiliary Preset Reverb", NXP),
        new Kind("preset", "47382d60-ddd8-11db-bf3a-0002a5d5c51b", "172cdf00-a3bc-11df-a72f-0002a5d5c51b",
            AudioEffect.EFFECT_INSERT, "Insert Preset Reverb", NXP),
        new Kind("loud", "fe3199be-aed0-413f-87bb-11260eb63cf1", "fa415329-2034-4bea-b5dc-5b381c8d1e2c",
            AudioEffect.EFFECT_INSERT, "Loudness Enhancer", AOSP),
        new Kind("dp", "7261676f-6d75-7369-6364-28e2fd3ac39e", "e0e6539b-1781-7261-676f-6d7573696340",
            AudioEffect.EFFECT_INSERT, "Dynamics Processing", AOSP),
        new Kind("vis", "e46b26a0-dddd-11db-8afd-0002a5d5c51b", "d069d9e0-8329-11df-9168-0002a5d5c51b",
            AudioEffect.EFFECT_INSERT, "Visualizer", AOSP),
        new Kind("agc", "0a8abfe0-654c-11e0-ba26-0002a5d5c51b", "aa8130e0-66fc-11e0-bad0-0002a5d5c51b",
            AudioEffect.EFFECT_PRE_PROCESSING, "Automatic Gain Control", AOSP),
        new Kind("aec", "7b491460-8d4d-11e0-bd61-0002a5d5c51b", "bb392ec0-8d4d-11e0-a896-0002a5d5c51b",
            AudioEffect.EFFECT_PRE_PROCESSING, "Acoustic Echo Canceler", AOSP),
        new Kind("ns", "58b4b260-8e06-11e0-aa8e-0002a5d5c51b", "c06c8400-8e06-11e0-9cb6-0002a5d5c51b",
            AudioEffect.EFFECT_PRE_PROCESSING, "Noise Suppression", AOSP),
    };

    static AudioEffect.Descriptor[] queryEffects() {
        ArrayList<AudioEffect.Descriptor> l = new ArrayList<>();
        for (Kind k : KINDS) if (k.available()) l.add(k.descriptor());
        return l.toArray(new AudioEffect.Descriptor[0]);
    }

    /** the effect a type or uuid names (by type: the auxiliary variant on the output mix, else the insert one) */
    static Kind find(String type, String uuid, int session) {
        if (uuid != null && !uuid.equalsIgnoreCase(NULL_TYPE)) {
            for (Kind k : KINDS) if (k.uuid.equalsIgnoreCase(uuid) && k.available()) return k;
            return null;
        }
        Kind found = null;
        for (Kind k : KINDS) {
            if (!k.type.equalsIgnoreCase(type) || !k.available()) continue;
            if (found == null || (session == 0 ? k.aux() : !k.aux() && found.aux())) found = k;
        }
        return found;
    }

    // ---- instances and handles

    private static int sNextId = 1;
    private static final HashMap<String, Instance> sInstances = new HashMap<>();
    private static final Handler sHandler = new Handler(Looper.getMainLooper());

    /** an effect on a session, shared by the handles that asked for it */
    abstract static class Instance {
        final Kind kind;
        final int session;
        final int id;
        final ArrayList<Handle> handles = new ArrayList<>();
        boolean enabled;
        int fx;

        Instance(Kind kind, int session) {
            this.kind = kind;
            this.session = session;
            id = sNextId++;
            if (!kind.pre()) fx = a2w.AudioFx.create(jsKind(), session, kind.aux());
        }

        String jsKind() {
            switch (kind.key) {
                case "env": case "envAux": case "preset": case "presetAux": return "reverb";
                default: return kind.key;
            }
        }

        /** the library's get-parameter: the value's size, or a negative status */
        abstract int get(ByteBuffer p, int psize, ByteBuffer v, int vsize);

        /** the library's set-parameter: a status */
        abstract int set(ByteBuffer p, int psize, ByteBuffer v, int vsize);

        /** the settings for the page's nodes, as JSON (null: none) */
        String settings() { return null; }

        void push() {
            String s = settings();
            if (fx != 0 && s != null) a2w.AudioFx.set(fx, s);
        }

        void setEnabled(boolean on) {
            enabled = on;
            if (fx != 0) a2w.AudioFx.enable(fx, on);
            push();
        }

        void release() {
            if (fx != 0) a2w.AudioFx.release(fx);
            fx = 0;
        }
    }

    /** an AudioEffect's (or Visualizer's) hold on an instance */
    static final class Handle {
        final Instance inst;
        final WeakReference<Object> owner;
        final int priority;
        final boolean visualizer;
        boolean control;
        boolean released;

        Handle(Instance inst, Object owner, int priority, boolean visualizer) {
            this.inst = inst;
            this.owner = new WeakReference<>(owner);
            this.priority = priority;
            this.visualizer = visualizer;
        }

        int id() { return inst.id; }

        int setEnabled(boolean on) {
            if (released) return ERROR_INVALID_OPERATION;
            if (!control) return ERROR_INVALID_OPERATION;
            if (inst.enabled == on) return SUCCESS;
            inst.setEnabled(on);
            for (Handle h : new ArrayList<>(inst.handles)) {
                if (h != this && !h.control) h.post(AudioEffect.NATIVE_EVENT_ENABLED_STATUS, on ? 1 : 0, 0, null);
            }
            return SUCCESS;
        }

        boolean getEnabled() { return !released && inst.enabled; }

        int setParameter(byte[] param, int psize, byte[] value, int vsize) {
            if (released) return ERROR_NO_INIT;
            if (!control) return ERROR_INVALID_OPERATION;
            if (psize == 0 || vsize == 0 || param == null || value == null) return ERROR_BAD_VALUE;
            int status = inst.set(order(param, psize), psize, order(value, vsize), vsize);
            if (status == SUCCESS) inst.push();
            // the other handles hear of the change (AudioEffect's commandExecuted)
            byte[] p = changed(status, param, psize, value, vsize);
            int vOffset = 12 + ((psize - 1) / 4 + 1) * 4;
            for (Handle h : new ArrayList<>(inst.handles)) {
                if (h != this) h.post(AudioEffect.NATIVE_EVENT_PARAMETER_CHANGED, vOffset, 0, p);
            }
            return status;
        }

        int getParameter(byte[] param, int psize, byte[] value, int vsize) {
            if (released) return ERROR_NO_INIT;
            if (psize == 0 || vsize == 0 || param == null || value == null) return ERROR_BAD_VALUE;
            ByteBuffer v = order(value, vsize);
            return inst.get(order(param, psize), psize, v, vsize);
        }

        void post(int what, int arg1, int arg2, Object obj) {
            Object o = owner.get();
            if (o instanceof AudioEffect) {
                final Object ref = new WeakReference<>(o);
                AudioEffect.postEventFromNative(ref, what, arg1, arg2, obj);
            }
        }

        void release() {
            if (released) return;
            released = true;
            synchronized (sInstances) {
                boolean hadControl = control;
                control = false;
                inst.handles.remove(this);
                if (inst.handles.isEmpty()) {
                    inst.setEnabled(false);
                    inst.release();
                    sInstances.remove(key(inst.session, inst.kind));
                } else if (hadControl) {
                    Handle next = highest(inst);
                    next.control = true;
                    next.post(AudioEffect.NATIVE_EVENT_CONTROL_STATUS, 1, 0, null);
                }
            }
        }
    }

    private static ByteBuffer order(byte[] b, int size) {
        return ByteBuffer.wrap(b, 0, Math.min(size, b.length)).order(ByteOrder.nativeOrder());
    }

    private static byte[] changed(int status, byte[] param, int psize, byte[] value, int vsize) {
        int padded = ((psize - 1) / 4 + 1) * 4;
        ByteBuffer b = ByteBuffer.allocate(12 + padded + vsize).order(ByteOrder.nativeOrder());
        b.putInt(status).putInt(psize).putInt(vsize);
        b.put(param, 0, psize);
        b.position(12 + padded);
        b.put(value, 0, vsize);
        return b.array();
    }

    private static String key(int session, Kind kind) {
        return session + "/" + kind.uuid;
    }

    private static Handle highest(Instance inst) {
        Handle best = null;
        for (Handle h : inst.handles) if (best == null || h.priority > best.priority) best = h;
        return best;
    }

    /** AudioFlinger's createEffect: the handle and its status (SUCCESS with control, ALREADY_EXISTS without) */
    static int create(Object owner, String type, String uuid, int priority, int session, boolean probe, boolean visualizer,
            Handle[] handleOut, AudioEffect.Descriptor[] descOut) {
        Kind kind = find(type, uuid, session);
        if (kind == null) return ERROR_BAD_VALUE;
        if (kind.aux() && session != 0) return ERROR_BAD_VALUE;
        if (descOut != null) descOut[0] = kind.descriptor();
        if (probe) return SUCCESS;
        synchronized (sInstances) {
            Instance inst = sInstances.get(key(session, kind));
            if (inst == null) {
                inst = newInstance(kind, session);
                sInstances.put(key(session, kind), inst);
                inst.push();
            }
            Handle h = new Handle(inst, owner, priority, visualizer);
            Handle current = null;
            for (Handle o : inst.handles) if (o.control) current = o;
            inst.handles.add(h);
            handleOut[0] = h;
            if (current == null || priority > current.priority) {
                if (current != null) {
                    current.control = false;
                    current.post(AudioEffect.NATIVE_EVENT_CONTROL_STATUS, 0, 0, null);
                }
                h.control = true;
                return SUCCESS;
            }
            return ALREADY_EXISTS;
        }
    }

    private static Instance newInstance(Kind kind, int session) {
        switch (kind.key) {
            case "eq": return new Equalizer(kind, session);
            case "bass": return new BassBoost(kind, session);
            case "virt": return new Virtualizer(kind, session);
            case "env": case "envAux": return new Reverb(kind, session, false);
            case "preset": case "presetAux": return new Reverb(kind, session, true);
            case "loud": return new Loudness(kind, session);
            case "dp": return new Dynamics(kind, session);
            case "vis": return new Visualizer(kind, session);
            default: return new PreProcessing(kind, session);
        }
    }

    /**
     * the page's node for the auxiliary effect an AudioTrack or MediaPlayer attaches to: -1 when no effect on the output
     * mix has that id, -2 when it is not an auxiliary effect
     */
    static int auxEffectFx(int effectId) {
        synchronized (sInstances) {
            for (Instance i : sInstances.values()) {
                if (i.id == effectId && i.session == 0) return i.kind.aux() ? i.fx : -2;
            }
        }
        return -1;
    }

    static java.util.List<AudioEffect.Descriptor> enabledEffects(int session) {
        ArrayList<AudioEffect.Descriptor> l = new ArrayList<>();
        synchronized (sInstances) {
            for (Instance i : sInstances.values()) if (i.session == session && i.enabled) l.add(i.kind.descriptor());
        }
        return l;
    }

    // ---- the effects

    /** the NXP bundle's equalizer: five bands, gains kept in whole dB, ten presets */
    static final class Equalizer extends Instance {
        static final int NUM_BANDS = 5;
        static final int[] FREQS = {60, 230, 910, 3600, 14000};
        static final int[][] RANGES = {{30000, 120000}, {120001, 460000}, {460001, 1800000}, {1800001, 7000000}, {7000001, 20000000}};
        static final int[] SOFT_PRESETS = {3, 0, 0, 0, 3, 5, 3, -2, 4, 4, 6, 0, 2, 4, 1, 0, 0, 0, 0, 0, 3, 0, 0, 2, -1,
            4, 1, 9, 3, 0, 5, 3, 0, 1, 3, 4, 2, -2, 2, 5, -1, 2, 5, 1, -2, 5, 3, -1, 3, 5};
        static final String[] PRESETS = {"Normal", "Classical", "Dance", "Flat", "Folk", "Heavy Metal", "Hip Hop", "Jazz", "Pop", "Rock"};
        static final int PRESET_CUSTOM = -1;
        final int[] gaindB = new int[NUM_BANDS];
        int preset = PRESET_CUSTOM;

        Equalizer(Kind kind, int session) {
            super(kind, session);
            for (int i = 0; i < NUM_BANDS; i++) gaindB[i] = SOFT_PRESETS[i];
        }

        @Override
        String settings() {
            StringBuilder b = new StringBuilder("{\"gains\":[");
            for (int i = 0; i < NUM_BANDS; i++) b.append(i == 0 ? "" : ",").append(gaindB[i]);
            return b.append("]}").toString();
        }

        private void setBand(int band, int level) {
            gaindB[band] = level > 0 ? (level + 50) / 100 : (level - 50) / 100;
            preset = PRESET_CUSTOM;
        }

        private void setPreset(int p) {
            preset = p;
            for (int i = 0; i < NUM_BANDS; i++) gaindB[i] = SOFT_PRESETS[i + p * NUM_BANDS];
        }

        private static int getBand(int targetFreq) {
            long freq = targetFreq & 0xffffffffL;
            if (freq < RANGES[0][0]) return -22; // -EINVAL
            if (freq == RANGES[0][0]) return 0;
            int band = 0;
            for (int i = 0; i < NUM_BANDS; i++) if (freq > RANGES[i][0] && freq <= RANGES[i][1]) band = i;
            return band;
        }

        @Override
        int get(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize < 4) return EINVAL;
            int param = p.getInt(0);
            switch (param) {
                case 0: // EQ_PARAM_NUM_BANDS
                    if (vsize < 2) return EINVAL;
                    v.putShort(0, (short) NUM_BANDS);
                    return 2;
                case 1: // EQ_PARAM_LEVEL_RANGE
                    if (vsize < 4) return EINVAL;
                    v.putShort(0, (short) -1500).putShort(2, (short) 1500);
                    return 4;
                case 2: { // EQ_PARAM_BAND_LEVEL
                    if (psize < 8 || vsize < 2) return EINVAL;
                    int band = p.getInt(4);
                    if (band < 0 || band >= NUM_BANDS) return EINVAL;
                    v.putShort(0, (short) (gaindB[band] * 100));
                    return 2;
                }
                case 3: { // EQ_PARAM_CENTER_FREQ
                    if (psize < 8 || vsize < 4) return EINVAL;
                    int band = p.getInt(4);
                    if (band < 0 || band >= NUM_BANDS) return EINVAL;
                    v.putInt(0, FREQS[band] * 1000);
                    return 4;
                }
                case 4: { // EQ_PARAM_BAND_FREQ_RANGE
                    if (psize < 8 || vsize < 8) return EINVAL;
                    int band = p.getInt(4);
                    if (band < 0 || band >= NUM_BANDS) return EINVAL;
                    v.putInt(0, RANGES[band][0]).putInt(4, RANGES[band][1]);
                    return 8;
                }
                case 5: { // EQ_PARAM_GET_BAND
                    if (psize < 8 || vsize < 2) return EINVAL;
                    v.putShort(0, (short) getBand(p.getInt(4)));
                    return 2;
                }
                case 6: // EQ_PARAM_CUR_PRESET
                    if (vsize < 2) return EINVAL;
                    v.putShort(0, (short) preset);
                    return 2;
                case 7: // EQ_PARAM_GET_NUM_OF_PRESETS
                    if (vsize < 2) return EINVAL;
                    v.putShort(0, (short) PRESETS.length);
                    return 2;
                case 8: { // EQ_PARAM_GET_PRESET_NAME
                    if (psize < 8 || vsize < 1) return EINVAL;
                    int pr = p.getInt(4);
                    if ((pr < 0 && pr != PRESET_CUSTOM) || pr >= PRESETS.length) return EINVAL;
                    String name = pr == PRESET_CUSTOM ? "Custom" : PRESETS[pr];
                    int n = Math.min(name.length(), vsize - 1);
                    for (int i = 0; i < n; i++) v.put(i, (byte) name.charAt(i));
                    v.put(n, (byte) 0);
                    return n + 1;
                }
                case 9: { // EQ_PARAM_PROPERTIES
                    int required = (2 + NUM_BANDS) * 2;
                    if (vsize < required) return EINVAL;
                    v.putShort(0, (short) preset).putShort(2, (short) NUM_BANDS);
                    for (int i = 0; i < NUM_BANDS; i++) v.putShort(4 + 2 * i, (short) (gaindB[i] * 100));
                    return required;
                }
                default:
                    return EINVAL;
            }
        }

        @Override
        int set(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize < 4) return EINVAL;
            switch (p.getInt(0)) {
                case 6: { // EQ_PARAM_CUR_PRESET
                    if (vsize < 2) return EINVAL;
                    int pr = v.getShort(0) & 0xffff;
                    if (pr >= PRESETS.length || pr < 0) return EINVAL;
                    setPreset(pr);
                    return SUCCESS;
                }
                case 2: { // EQ_PARAM_BAND_LEVEL
                    if (psize < 8 || vsize < 2) return EINVAL;
                    int band = p.getInt(4);
                    if (band < 0 || band >= NUM_BANDS) return EINVAL;
                    setBand(band, v.getShort(0));
                    return SUCCESS;
                }
                case 9: { // EQ_PARAM_PROPERTIES
                    if (vsize < 2) return EINVAL;
                    int pr = v.getShort(0);
                    if (pr >= PRESETS.length) return EINVAL;
                    if (pr >= 0) {
                        setPreset(pr);
                    } else {
                        if (vsize < (2 + NUM_BANDS) * 2) return EINVAL;
                        if (v.getShort(2) != NUM_BANDS) return EINVAL;
                        for (int i = 0; i < NUM_BANDS; i++) setBand(i, v.getShort(4 + 2 * i));
                    }
                    return SUCCESS;
                }
                default:
                    return EINVAL;
            }
        }
    }

    /** the NXP bundle's bass boost: a strength of 0-1000, 15 dB at 90 Hz at full strength */
    static final class BassBoost extends Instance {
        int strength;

        BassBoost(Kind kind, int session) { super(kind, session); }

        @Override
        String settings() { return "{\"gain\":" + (15 * strength / 1000) + "}"; }

        @Override
        int get(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize < 4) return EINVAL;
            switch (p.getInt(0)) {
                case 0: // BASSBOOST_PARAM_STRENGTH_SUPPORTED
                    if (vsize != 4) return EINVAL;
                    v.putInt(0, 1);
                    return 4;
                case 1: // BASSBOOST_PARAM_STRENGTH
                    if (vsize != 2) return EINVAL;
                    v.putShort(0, (short) strength);
                    return 2;
                default:
                    return EINVAL;
            }
        }

        @Override
        int set(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize != 4) return EINVAL;
            if (p.getInt(0) != 1 || vsize < 2) return EINVAL;
            strength = v.getShort(0);
            return SUCCESS;
        }
    }

    /** the NXP bundle's virtualizer: active where the output is headphones; the page's output is not known */
    static final class Virtualizer extends Instance {
        static final int DEVICE_NONE = 0, WIRED_HEADSET = 0x4, WIRED_HEADPHONE = 0x8, A2DP_HEADPHONES = 0x100,
                USB_HEADSET = 0x4000000, BLE_HEADSET = 0x20000000;
        int strength;
        int forced = DEVICE_NONE;

        Virtualizer(Kind kind, int session) { super(kind, session); }

        static boolean supported(int device) {
            return device == WIRED_HEADSET || device == WIRED_HEADPHONE || device == A2DP_HEADPHONES || device == USB_HEADSET
                || device == BLE_HEADSET;
        }

        int mode() { return enabled && forced != DEVICE_NONE ? forced : DEVICE_NONE; }

        @Override
        String settings() { return "{\"width\":" + (mode() != DEVICE_NONE ? 1 + strength / 1000.0 : 1) + "}"; }

        @Override
        int get(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize < 4) return EINVAL;
            switch (p.getInt(0)) {
                case 0: // VIRTUALIZER_PARAM_STRENGTH_SUPPORTED
                    if (vsize != 4) return EINVAL;
                    v.putInt(0, 1);
                    return 4;
                case 1: // VIRTUALIZER_PARAM_STRENGTH
                    if (vsize != 2) return EINVAL;
                    v.putShort(0, (short) strength);
                    return 2;
                case 2: { // VIRTUALIZER_PARAM_VIRTUAL_SPEAKER_ANGLES
                    if (psize < 12) return EINVAL;
                    int mask = p.getInt(4), device = p.getInt(8), channels = Integer.bitCount(mask);
                    if (vsize < 3 * channels * 4) return EINVAL;
                    if (channels < 1 || channels > 2 || !supported(device)) return EINVAL;
                    if (channels == 1) {
                        v.putInt(0, 0x1).putInt(4, 0).putInt(8, 0); // AUDIO_CHANNEL_OUT_MONO
                    } else {
                        v.putInt(0, 0x1).putInt(4, -90).putInt(8, 0).putInt(12, 0x2).putInt(16, 90).putInt(20, 0);
                    }
                    return 3 * channels * 4;
                }
                case 4: // VIRTUALIZER_PARAM_VIRTUALIZATION_MODE
                    if (vsize != 4) return EINVAL;
                    v.putInt(0, mode());
                    return 4;
                default:
                    return EINVAL;
            }
        }

        @Override
        int set(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize != 4) return EINVAL;
            switch (p.getInt(0)) {
                case 1: // VIRTUALIZER_PARAM_STRENGTH
                    if (vsize < 2) return EINVAL;
                    strength = v.getShort(0);
                    return SUCCESS;
                case 3: { // VIRTUALIZER_PARAM_FORCE_VIRTUALIZATION_MODE
                    if (vsize < 4) return EINVAL;
                    int device = v.getInt(0), status = SUCCESS;
                    if (!supported(device) && device != DEVICE_NONE) {
                        device = DEVICE_NONE;
                        status = EINVAL;
                    }
                    forced = device == DEVICE_NONE ? DEVICE_NONE : WIRED_HEADPHONE;
                    return status;
                }
                default:
                    return EINVAL;
            }
        }
    }

    /** the NXP reverbs: environmental (OpenSL ES's properties) or preset */
    static final class Reverb extends Instance {
        static final int[][] PRESETS = {
            {0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
            {-400, -600, 1100, 830, -400, 5, 500, 10, 1000, 1000},
            {-400, -600, 1300, 830, -1000, 20, -200, 20, 1000, 1000},
            {-400, -600, 1500, 830, -1600, 5, -1000, 40, 1000, 1000},
            {-400, -600, 1800, 700, -1300, 15, -800, 30, 1000, 1000},
            {-400, -600, 1800, 700, -2000, 30, -1400, 60, 1000, 1000},
            {-400, -200, 1300, 900, 0, 2, 0, 10, 1000, 750}};
        static final int MAX_T60 = 7000;
        final boolean preset;
        int nextPreset = 0;
        int room = -6000, hf = 0, decay = 1490, hfRatio = 21 * 20, density = 100 * 10, diffusion = 100 * 10, level = -6000;

        Reverb(Kind kind, int session, boolean preset) {
            super(kind, session);
            this.preset = preset;
        }

        @Override
        String settings() {
            int r = room, rv = level, d = decay, h = hfRatio, dn = density;
            if (preset) {
                if (nextPreset == 0) return "{\"preset\":0}";
                int[] s = PRESETS[nextPreset];
                r = s[0];
                d = Math.min(s[2], MAX_T60);
                h = s[3];
                rv = s[6];
                dn = s[9];
            }
            return "{\"levelmB\":" + (r + rv) + ",\"decay\":" + d + ",\"hfRatio\":" + h + ",\"density\":" + dn + "}";
        }

        private static int valueSize(int param) {
            switch (param) {
                case 0: case 1: case 3: case 4: case 6: case 8: case 9: return 2;
                case 2: case 5: case 7: return 4;
                case 10: return 26;
                default: return 4;
            }
        }

        @Override
        int get(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            int param = p.getInt(0);
            if (preset) {
                if (param != 0 || vsize < 2) return EINVAL; // REVERB_PARAM_PRESET
                v.putShort(0, (short) nextPreset);
                return 2;
            }
            if (param < 0 || param > 10 || vsize != valueSize(param)) return EINVAL;
            switch (param) {
                case 0: v.putShort(0, (short) room); break;
                case 1: v.putShort(0, (short) hf); break;
                case 2: v.putInt(0, decay); break;
                case 3: v.putShort(0, (short) hfRatio); break;
                case 4: v.putShort(0, (short) 0); break; // reflections: not implemented by the library
                case 5: v.putInt(0, 0); break;
                case 6: v.putShort(0, (short) level); break;
                case 7: v.putInt(0, 0); break;
                case 8: v.putShort(0, (short) diffusion); break;
                case 9: v.putShort(0, (short) density); break;
                case 10:
                    v.putShort(0, (short) room).putShort(2, (short) hf).putInt(4, decay).putShort(8, (short) hfRatio)
                        .putShort(10, (short) 0).putInt(12, 0).putShort(16, (short) level).putInt(18, 0)
                        .putShort(22, (short) diffusion).putShort(24, (short) density);
                    break;
                default: return EINVAL;
            }
            return vsize;
        }

        @Override
        int set(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            int param = p.getInt(0);
            if (preset) {
                if (param != 0 || vsize < 2) return EINVAL;
                int pr = v.getShort(0) & 0xffff;
                if (pr > 6) return EINVAL;
                nextPreset = pr;
                return SUCCESS;
            }
            if (vsize < valueSize(param)) return EINVAL;
            switch (param) {
                case 10:
                    room = v.getShort(0);
                    hf = v.getShort(2);
                    setDecay(v.getInt(4));
                    hfRatio = v.getShort(8);
                    level = v.getShort(16);
                    diffusion = v.getShort(22);
                    density = v.getShort(24);
                    break;
                case 0: room = v.getShort(0); break;
                case 1: hf = v.getShort(0); break;
                case 2: setDecay(v.getInt(0)); break;
                case 3: hfRatio = v.getShort(0); break;
                case 6: level = v.getShort(0); break;
                case 8: diffusion = v.getShort(0); break;
                case 9: density = v.getShort(0); break;
                default: break; // reflections and the reverb delay: ignored by the library
            }
            return SUCCESS;
        }

        private void setDecay(int time) {
            decay = Integer.compareUnsigned(time, MAX_T60) <= 0 ? time : MAX_T60;
        }
    }

    /** AOSP's loudness enhancer: a target gain in mB */
    static final class Loudness extends Instance {
        int targetGainmB;

        Loudness(Kind kind, int session) { super(kind, session); }

        @Override
        String settings() { return "{\"gainmB\":" + targetGainmB + "}"; }

        @Override
        int get(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize != 4 || vsize < 4) return EINVAL;
            if (p.getInt(0) != 0) return EINVAL;
            v.putInt(0, targetGainmB);
            return 4;
        }

        @Override
        int set(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize != 4 || vsize != 4) return EINVAL;
            if (p.getInt(0) != 0) return EINVAL;
            targetGainmB = v.getInt(0);
            return SUCCESS;
        }
    }

    /** AOSP's dynamics processing: the engine's architecture and each channel's stages, as the Java class sets them */
    static final class Dynamics extends Instance {
        static final int CHANNELS = 2;
        boolean configured;
        int variant;
        float frameDuration;
        boolean preEqInUse, mbcInUse, postEqInUse, limiterInUse;
        int preEqBands, mbcBands, postEqBands;
        float[] inputGain = new float[CHANNELS];
        Stage[] preEq = new Stage[CHANNELS], postEq = new Stage[CHANNELS], mbc = new Stage[CHANNELS];
        float[][] limiter = new float[CHANNELS][];
        int[][] limiterInts = new int[CHANNELS][];

        /** an EQ or MBC: enabled, and per band an enabled flag and floats */
        static final class Stage {
            boolean enabled;
            boolean[] bandEnabled;
            float[][] bands;

            Stage(int n, int floats) {
                bandEnabled = new boolean[n];
                bands = new float[n][floats];
            }
        }

        Dynamics(Kind kind, int session) { super(kind, session); }

        @Override
        String settings() {
            if (!configured) return null;
            StringBuilder b = new StringBuilder("{\"inputGain\":").append(num(inputGain[0]));
            b.append(",\"preEq\":").append(eq(preEqInUse, preEq[0]));
            b.append(",\"postEq\":").append(eq(postEqInUse, postEq[0]));
            Stage m = mbc[0];
            b.append(",\"mbc\":{\"inUse\":").append(mbcInUse).append(",\"enabled\":").append(m.enabled).append(",\"bands\":[");
            for (int i = 0; i < m.bands.length; i++) {
                float[] f = m.bands[i];
                b.append(i == 0 ? "" : ",").append("{\"enabled\":").append(m.bandEnabled[i]).append(",\"cutoff\":").append(num(f[0]))
                    .append(",\"attack\":").append(num(f[1])).append(",\"release\":").append(num(f[2])).append(",\"ratio\":").append(num(f[3]))
                    .append(",\"threshold\":").append(num(f[4])).append(",\"knee\":").append(num(f[5])).append(",\"preGain\":").append(num(f[8]))
                    .append(",\"postGain\":").append(num(f[9])).append('}');
            }
            b.append("]}");
            float[] l = limiter[0];
            b.append(",\"limiter\":{\"inUse\":").append(limiterInUse).append(",\"enabled\":").append(limiterInts[0][0] != 0)
                .append(",\"attack\":").append(num(l[0])).append(",\"release\":").append(num(l[1])).append(",\"ratio\":").append(num(l[2]))
                .append(",\"threshold\":").append(num(l[3])).append(",\"postGain\":").append(num(l[4])).append("}}");
            return b.toString();
        }

        private static String num(float f) {
            return Float.isFinite(f) ? Float.toString(f) : "0";
        }

        private static String eq(boolean inUse, Stage s) {
            StringBuilder b = new StringBuilder("{\"inUse\":").append(inUse).append(",\"enabled\":").append(s.enabled).append(",\"bands\":[");
            for (int i = 0; i < s.bands.length; i++) {
                b.append(i == 0 ? "" : ",").append("{\"enabled\":").append(s.bandEnabled[i]).append(",\"cutoff\":").append(num(s.bands[i][0]))
                    .append(",\"gain\":").append(num(s.bands[i][1])).append('}');
            }
            return b.append("]}").toString();
        }

        private static boolean sizes(int psize, int vsize, int params, int values) {
            return psize >= params * 4 && vsize >= values * 4;
        }

        private Stage eqStage(int command, int channel) {
            if (!configured || channel < 0 || channel >= CHANNELS) return null;
            // a stage that is not in use is still there (DPChannel's members), with the architecture's band count
            if (command == 0x40 || command == 0x45) return preEq[channel];   // DP_PARAM_PRE_EQ(_BAND)
            if (command == 0x60 || command == 0x65) return postEq[channel];  // DP_PARAM_POST_EQ(_BAND)
            return null;
        }

        @Override
        int get(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize < 4) return EINVAL;
            int command = p.getInt(0);
            switch (command) {
                case 0x10: // DP_PARAM_GET_CHANNEL_COUNT
                    if (!sizes(psize, vsize, 1, 1)) return EINVAL;
                    v.putInt(0, CHANNELS);
                    return 4;
                case 0x30: // DP_PARAM_ENGINE_ARCHITECTURE
                    if (!sizes(psize, vsize, 1, 9) || !configured) return EINVAL;
                    v.putInt(0, variant).putFloat(4, frameDuration).putInt(8, preEqInUse ? 1 : 0).putInt(12, preEqBands)
                        .putInt(16, mbcInUse ? 1 : 0).putInt(20, mbcBands).putInt(24, postEqInUse ? 1 : 0).putInt(28, postEqBands)
                        .putInt(32, limiterInUse ? 1 : 0);
                    return 36;
                case 0x20: { // DP_PARAM_INPUT_GAIN
                    if (!sizes(psize, vsize, 2, 1)) return EINVAL;
                    int ch = p.getInt(4);
                    if (!configured || ch < 0 || ch >= CHANNELS) return EINVAL;
                    v.putFloat(0, inputGain[ch]);
                    return 4;
                }
                case 0x40: case 0x60: { // DP_PARAM_PRE_EQ, DP_PARAM_POST_EQ
                    if (!sizes(psize, vsize, 2, 3)) return EINVAL;
                    Stage s = eqStage(command, p.getInt(4));
                    if (s == null) return EINVAL;
                    v.putInt(0, (command == 0x40 ? preEqInUse : postEqInUse) ? 1 : 0).putInt(4, s.enabled ? 1 : 0).putInt(8, s.bands.length);
                    return 12;
                }
                case 0x45: case 0x65: { // DP_PARAM_PRE_EQ_BAND, DP_PARAM_POST_EQ_BAND
                    if (!sizes(psize, vsize, 3, 3)) return EINVAL;
                    Stage s = eqStage(command, p.getInt(4));
                    int band = p.getInt(8);
                    if (s == null || band < 0 || band >= s.bands.length) return EINVAL;
                    v.putInt(0, s.bandEnabled[band] ? 1 : 0).putFloat(4, s.bands[band][0]).putFloat(8, s.bands[band][1]);
                    return 12;
                }
                case 0x50: { // DP_PARAM_MBC
                    if (!sizes(psize, vsize, 2, 3)) return EINVAL;
                    int ch = p.getInt(4);
                    if (!configured || ch < 0 || ch >= CHANNELS) return EINVAL;
                    v.putInt(0, mbcInUse ? 1 : 0).putInt(4, mbc[ch].enabled ? 1 : 0).putInt(8, mbc[ch].bands.length);
                    return 12;
                }
                case 0x55: { // DP_PARAM_MBC_BAND
                    if (!sizes(psize, vsize, 3, 11)) return EINVAL;
                    int ch = p.getInt(4), band = p.getInt(8);
                    if (!configured || ch < 0 || ch >= CHANNELS || band < 0 || band >= mbc[ch].bands.length) return EINVAL;
                    v.putInt(0, mbc[ch].bandEnabled[band] ? 1 : 0);
                    for (int i = 0; i < 10; i++) v.putFloat(4 + 4 * i, mbc[ch].bands[band][i]);
                    return 44;
                }
                case 0x70: { // DP_PARAM_LIMITER
                    if (!sizes(psize, vsize, 2, 8)) return EINVAL;
                    int ch = p.getInt(4);
                    if (!configured || ch < 0 || ch >= CHANNELS) return EINVAL;
                    v.putInt(0, limiterInUse ? 1 : 0).putInt(4, limiterInts[ch][0]).putInt(8, limiterInts[ch][1]);
                    for (int i = 0; i < 5; i++) v.putFloat(12 + 4 * i, limiter[ch][i]);
                    return 32;
                }
                default:
                    return EINVAL;
            }
        }

        @Override
        int set(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize < 4) return EINVAL;
            int command = p.getInt(0);
            switch (command) {
                case 0x30: { // DP_PARAM_ENGINE_ARCHITECTURE
                    if (!sizes(psize, vsize, 1, 9)) return EINVAL;
                    variant = v.getInt(0);
                    frameDuration = v.getFloat(4);
                    preEqInUse = v.getInt(8) != 0;
                    preEqBands = v.getInt(12);
                    mbcInUse = v.getInt(16) != 0;
                    mbcBands = v.getInt(20);
                    postEqInUse = v.getInt(24) != 0;
                    postEqBands = v.getInt(28);
                    limiterInUse = v.getInt(32) != 0;
                    for (int c = 0; c < CHANNELS; c++) {
                        preEq[c] = new Stage(Math.max(0, preEqBands), 2);
                        postEq[c] = new Stage(Math.max(0, postEqBands), 2);
                        mbc[c] = new Stage(Math.max(0, mbcBands), 10);
                        limiter[c] = new float[5];
                        limiterInts[c] = new int[2];
                        inputGain[c] = 0;
                    }
                    configured = true;
                    return SUCCESS;
                }
                case 0x20: { // DP_PARAM_INPUT_GAIN
                    if (!sizes(psize, vsize, 2, 1)) return EINVAL;
                    int ch = p.getInt(4);
                    if (!configured || ch < 0 || ch >= CHANNELS) return EINVAL;
                    inputGain[ch] = v.getFloat(0);
                    return SUCCESS;
                }
                case 0x40: case 0x60: { // DP_PARAM_PRE_EQ, DP_PARAM_POST_EQ
                    if (!sizes(psize, vsize, 2, 3)) return EINVAL;
                    Stage s = eqStage(command, p.getInt(4));
                    if (s == null) return EINVAL;
                    s.enabled = v.getInt(4) != 0;
                    return SUCCESS;
                }
                case 0x45: case 0x65: { // DP_PARAM_PRE_EQ_BAND, DP_PARAM_POST_EQ_BAND
                    if (!sizes(psize, vsize, 3, 3)) return EINVAL;
                    Stage s = eqStage(command, p.getInt(4));
                    int band = p.getInt(8);
                    if (s == null || band < 0 || band >= s.bands.length) return EINVAL;
                    s.bandEnabled[band] = v.getInt(0) != 0;
                    s.bands[band][0] = v.getFloat(4);
                    s.bands[band][1] = v.getFloat(8);
                    return SUCCESS;
                }
                case 0x50: { // DP_PARAM_MBC
                    if (!sizes(psize, vsize, 2, 3)) return EINVAL;
                    int ch = p.getInt(4);
                    if (!configured || ch < 0 || ch >= CHANNELS) return EINVAL;
                    mbc[ch].enabled = v.getInt(4) != 0;
                    return SUCCESS;
                }
                case 0x55: { // DP_PARAM_MBC_BAND
                    if (!sizes(psize, vsize, 3, 11)) return EINVAL;
                    int ch = p.getInt(4), band = p.getInt(8);
                    if (!configured || ch < 0 || ch >= CHANNELS || band < 0 || band >= mbc[ch].bands.length) {
                        return EINVAL;
                    }
                    mbc[ch].bandEnabled[band] = v.getInt(0) != 0;
                    for (int i = 0; i < 10; i++) mbc[ch].bands[band][i] = v.getFloat(4 + 4 * i);
                    return SUCCESS;
                }
                case 0x70: { // DP_PARAM_LIMITER
                    if (!sizes(psize, vsize, 2, 8)) return EINVAL;
                    int ch = p.getInt(4);
                    if (!configured || ch < 0 || ch >= CHANNELS) return EINVAL;
                    limiterInts[ch][0] = v.getInt(4);
                    limiterInts[ch][1] = v.getInt(8);
                    for (int i = 0; i < 5; i++) limiter[ch][i] = v.getFloat(12 + 4 * i);
                    return SUCCESS;
                }
                default:
                    return EINVAL;
            }
        }
    }

    /** the browser's microphone processing: enabled on a recording session, it constrains the microphone's stream */
    static final class PreProcessing extends Instance {
        final HashMap<Integer, Integer> params = new HashMap<>();
        static final HashMap<Integer, boolean[]> sSessions = new HashMap<>();

        PreProcessing(Kind kind, int session) { super(kind, session); }

        @Override
        void setEnabled(boolean on) {
            enabled = on;
            boolean[] s = sSessions.get(session);
            if (s == null) sSessions.put(session, s = new boolean[3]);
            s["aec".equals(kind.key) ? 0 : "agc".equals(kind.key) ? 1 : 2] = on;
            a2w.AudioFx.recordingPreProcessing(session, s[0], s[1], s[2]);
        }

        @Override
        int get(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize < 4 || vsize < 4) return EINVAL;
            Integer val = params.get(p.getInt(0));
            v.putInt(0, val == null ? 0 : val);
            return 4;
        }

        @Override
        int set(ByteBuffer p, int psize, ByteBuffer v, int vsize) {
            if (psize < 4 || vsize < 4) return EINVAL;
            params.put(p.getInt(0), v.getInt(0));
            return SUCCESS;
        }
    }

    // ---- the visualizer (the Visualizer class talks to it directly)

    static final class Visualizer extends Instance {
        static final int SIZE_MIN = 128, SIZE_MAX = 1024, MAX_RATE = 20000;
        int captureSize = SIZE_MAX;
        int scalingMode = 0; // VISUALIZER_SCALING_MODE_NORMALIZED
        int measurementMode = 0;
        int captureRate;
        boolean captureWave, captureFft;
        private Runnable mCapture;

        Visualizer(Kind kind, int session) { super(kind, session); }

        @Override int get(ByteBuffer p, int psize, ByteBuffer v, int vsize) { return EINVAL; }
        @Override int set(ByteBuffer p, int psize, ByteBuffer v, int vsize) { return EINVAL; }

        int samplingRate() { return (int) Math.round(a2w.AudioFx.sampleRate() * 1000); }

        /** the 8-bit capture of the last captureSize frames, scaled as the library does */
        void waveForm(byte[] out) {
            int n = Math.min(out.length, captureSize);
            if (!enabled) {
                java.util.Arrays.fill(out, 0, n, (byte) 0x80);
                return;
            }
            float[] w = a2w.AudioFx.wave(fx, captureSize);
            float scale;
            if (scalingMode == 0) {
                float max = 0;
                for (float f : w) max = Math.max(max, Math.abs(f));
                if (max > 0) {
                    scale = 0.99f / max;
                    if (Math.getExponent(scale) >= -126 && Float.intBitsToFloat(Float.floatToIntBits(scale) & 0x7fffff | 0x3f000000) == 0.5f) {
                        scale *= 255f / 256f; // avoid returning unaltered PCM
                    }
                } else {
                    scale = 1f;
                }
            } else {
                scale = 1f;
            }
            for (int i = 0; i < n; i++) out[i] = (byte) Math.max(0, Math.min(255, (int) Math.rint(w[i] * scale * 128) + 128));
        }

        /** VISUALIZER_CMD_MEASURE: peak and RMS of the last window, in mB */
        void measure(int[] peakRms) {
            float[] w = a2w.AudioFx.wave(fx, 2048);
            float max = 0, sq = 0;
            for (float f : w) {
                max = Math.max(max, Math.abs(f));
                sq += f * f;
            }
            float rms = (float) Math.sqrt(sq / w.length) * 32768;
            float peak = max * 32768;
            peakRms[0] = peak < 1 ? -9600 : (int) (2000 * Math.log10(Math.min(peak, 65535) / 32767.0));
            peakRms[1] = rms < 0.000016f ? -9600 : (int) (2000 * Math.log10(rms / 32767.0));
        }

        void startCapture(final Handle h) {
            stopCapture();
            if (captureRate <= 0 || !(captureWave || captureFft)) return;
            final long period = Math.max(1, 1000000L / captureRate);
            mCapture = new Runnable() {
                @Override
                public void run() {
                    if (mCapture != this || !enabled || h.released) return;
                    byte[] wave = new byte[captureSize];
                    waveForm(wave);
                    Object o = h.owner.get();
                    if (o instanceof android.media.audiofx.Visualizer) {
                        WeakReference<Object> ref = new WeakReference<>(o);
                        int rate = samplingRate();
                        if (captureWave) android.media.audiofx.Visualizer.postEventFromNative(ref, 0, rate, wave.clone());
                        if (captureFft) {
                            byte[] fft = new byte[captureSize];
                            doFft(fft, wave, captureSize);
                            android.media.audiofx.Visualizer.postEventFromNative(ref, 1, rate, fft);
                        }
                    }
                    sHandler.postDelayed(this, period);
                }
            };
            sHandler.postDelayed(mCapture, period);
        }

        void stopCapture() {
            if (mCapture != null) sHandler.removeCallbacks(mCapture);
            mCapture = null;
        }
    }

    // ---- the visualizer's FFT (Visualizer::doFft over audio_utils' fixed_fft_real)

    static void doFft(byte[] fft, byte[] waveform, int captureSize) {
        int[] workspace = new int[captureSize >> 1];
        int nonzero = 0;
        for (int i = 0; i < captureSize; i += 2) {
            workspace[i >> 1] = (((waveform[i] & 0xff) ^ 0x80) << 24) | (((waveform[i + 1] & 0xff) ^ 0x80) << 8);
            nonzero |= workspace[i >> 1];
        }
        if (nonzero != 0) FixedFft.fixedFftReal(captureSize >> 1, workspace);
        for (int i = 0; i < captureSize && i < fft.length; i += 2) {
            short tmp = (short) (workspace[i >> 1] >> 21);
            while (tmp > 127 || tmp < -128) tmp >>= 1;
            fft[i] = (byte) tmp;
            tmp = (short) workspace[i >> 1];
            tmp >>= 5;
            while (tmp > 127 || tmp < -128) tmp >>= 1;
            if (i + 1 < fft.length) fft[i + 1] = (byte) tmp;
        }
    }
}
