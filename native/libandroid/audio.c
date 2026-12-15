// OpenSL ES (Android's profile of 1.0.1) and AAudio for the apk2web emulator, over the page's audio through
// a2w.NativeBridge's naAudio* calls. Included by android.c (it shares its JNI state).
//
// PCM goes to an AudioTrack and comes from an AudioRecord as 16-bit samples, converted here from and to the app's 8,
// 16, 24 and 32-bit integer and float formats (more than two channels: the first two). Players of files, asset fds
// and URIs are MediaPlayers; a player whose sink is a buffer queue decodes with MediaExtractor and MediaCodec. Each
// playing or recording stream has a thread that moves its PCM and calls the app's callbacks, as Android's audio
// threads do: AudioTrack's blocking write paces it to the playback; a recording thread waits for the microphone
// between reads. Effects (reverb, effect sends) keep their settings without changing the sound.
#include <SLES/OpenSLES.h>
#include <SLES/OpenSLES_Android.h>
#include <aaudio/AAudio.h>
#include <math.h>

static jmethodID m_aOut, m_aWrite, m_aIn, m_aRead, m_aOp, m_aPlayer, m_aDecoded;
static void audio_init(JNIEnv *e) {
#define M(v, n, s) v = (*e)->GetStaticMethodID(e, bridge, n, s); jcheck(e)
  M(m_aOut, "naAudioOut", "(IIIII)Ljava/lang/Object;");
  M(m_aWrite, "naAudioWrite", "(Ljava/lang/Object;[BII)I");
  M(m_aIn, "naAudioIn", "(IIIII)Ljava/lang/Object;");
  M(m_aRead, "naAudioRead", "(Ljava/lang/Object;[BII)I");
  M(m_aOp, "naAudioOp", "(Ljava/lang/Object;IFF)I");
  M(m_aPlayer, "naAudioPlayer", "(Ljava/lang/String;[BI)Ljava/lang/Object;");
  M(m_aDecoded, "naAudioDecoded", "(Ljava/lang/Object;I)[B");
#undef M
}

// ---- one lock for the audio objects; a change of state signals AC
static pthread_mutex_t AM = PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t AC = PTHREAD_COND_INITIALIZER;
static void alock(void) { pthread_mutex_lock(&AM); }
static void aunlock(void) { pthread_mutex_unlock(&AM); }
static void achanged(void) { pthread_cond_broadcast(&AC); }
static void await_ns(int64_t ns) {   /* AM held: wait for a change, at most ns */
  struct timespec rt;
  clock_gettime(CLOCK_REALTIME, &rt);
  int64_t abs = (int64_t)rt.tv_sec * 1000000000LL + rt.tv_nsec + (ns > 0 ? ns : 0);
  struct timespec ts = { (time_t)(abs / 1000000000LL), (long)(abs % 1000000000LL) };
  pthread_cond_timedwait(&AC, &AM, &ts);
}

// ---- Java
static jobject jg(jobject o) {   /* a local reference -> a global one */
  JNIEnv *e = jenv;
  if (jcheck(e) || !o) return 0;
  jobject g = (*e)->NewGlobalRef(e, o);
  (*e)->DeleteLocalRef(e, o);
  return g;
}
static void jfree(jobject *o) { if (*o) { (*jenv)->DeleteGlobalRef(jenv, *o); *o = 0; } }
static int aop(jobject o, int op, double a, double b) {
  if (!bridge || !m_aOp) return -1;
  int r = (*jenv)->CallStaticIntMethod(jenv, bridge, m_aOp, o, op, a, b);
  return jcheck(jenv) ? -1 : r;
}
static int device_rate(void) { int r = aop(0, 50, 0, 0); return r > 0 ? r : 48000; }
static int device_burst(void) { int r = aop(0, 51, 0, 0); return r > 0 ? r : 256; }

// ---- PCM
enum { PCM_U8 = 1, PCM_S16, PCM_S24, PCM_S32, PCM_F32 };
static int pcm_bytes(int f) { return f == PCM_U8 ? 1 : f == PCM_S16 ? 2 : f == PCM_S24 ? 3 : 4; }
/* n frames of ch channels in format f (swap: big-endian) -> 16-bit samples, the first two channels */
static void pcm_to16(const uint8_t *s, int f, int swap, int ch, int n, int16_t *d) {
  int och = ch > 2 ? 2 : ch, bs = pcm_bytes(f);
  for (int i = 0; i < n; i++)
    for (int c = 0; c < och; c++) {
      const uint8_t *p = s + ((size_t)i * ch + c) * bs;
      int v;
      switch (f) {
        case PCM_U8: v = ((int)p[0] - 128) * 256; break;
        case PCM_S16: v = swap ? (int16_t)(p[0] << 8 | p[1]) : (int16_t)(p[1] << 8 | p[0]); break;
        case PCM_S24: v = swap ? (int16_t)(p[0] << 8 | p[1]) : (int16_t)(p[2] << 8 | p[1]); break;
        case PCM_S32: v = swap ? (int16_t)(p[0] << 8 | p[1]) : (int16_t)(p[3] << 8 | p[2]); break;
        default: {
          uint8_t b[4] = {p[0], p[1], p[2], p[3]};
          if (swap) { b[0] = p[3]; b[1] = p[2]; b[2] = p[1]; b[3] = p[0]; }
          float x;
          memcpy(&x, b, 4);
          v = !(x == x) ? 0 : x >= 1.0f ? 32767 : x <= -1.0f ? -32768 : (int)(x * 32767.0f + (x >= 0 ? 0.5f : -0.5f));
        }
      }
      d[(size_t)i * och + c] = (int16_t)v;
    }
}
/* n frames of 16-bit samples (ich channels) -> format f, och channels (more than ich: the last repeated) */
static void pcm_from16(const int16_t *s, int ich, int n, uint8_t *d, int f, int och) {
  int bs = pcm_bytes(f);
  for (int i = 0; i < n; i++)
    for (int c = 0; c < och; c++) {
      int v = s[(size_t)i * ich + (c < ich ? c : ich - 1)];
      uint8_t *p = d + ((size_t)i * och + c) * bs;
      switch (f) {
        case PCM_U8: p[0] = (uint8_t)((v >> 8) + 128); break;
        case PCM_S16: p[0] = (uint8_t)v; p[1] = (uint8_t)(v >> 8); break;
        case PCM_S24: p[0] = 0; p[1] = (uint8_t)v; p[2] = (uint8_t)(v >> 8); break;
        case PCM_S32: p[0] = 0; p[1] = 0; p[2] = (uint8_t)v; p[3] = (uint8_t)(v >> 8); break;
        default: { float x = v / 32768.0f; memcpy(p, &x, 4); }
      }
    }
}

// ---- output: an AudioTrack of 16-bit PCM (1 or 2 channels)
typedef struct { jobject track; jbyteArray jb; int jcap, rate, ch; int64_t base; } Out;
static int out_open(Out *o, int rate, int ch, int frames, int usage, int content) {
  o->rate = rate; o->ch = ch > 2 ? 2 : ch < 1 ? 1 : ch;
  if (!bridge || !m_aOut) return -1;
  o->track = jg((*jenv)->CallStaticObjectMethod(jenv, bridge, m_aOut, rate, o->ch, frames, usage, content));
  return o->track ? 0 : -1;
}
static int jbuf(jbyteArray *jb, int *cap, int len) {   /* a Java byte[] of at least len bytes */
  if (len <= *cap && *jb) return 0;
  if (*jb) jfree((jobject *)jb);
  *jb = (jbyteArray)jg((*jenv)->NewByteArray(jenv, len));
  *cap = *jb ? len : 0;
  return *jb ? 0 : -1;
}
/* frames of 16-bit PCM to the track: the frames written (blocking: all of them, the thread paced to the playback) */
static int out_write16(Out *o, const int16_t *pcm, int frames, int blocking) {
  int len = frames * o->ch * 2;
  if (!o->track || len <= 0 || jbuf(&o->jb, &o->jcap, len)) return 0;
  (*jenv)->SetByteArrayRegion(jenv, o->jb, 0, len, (const jbyte *)pcm);
  int r = (*jenv)->CallStaticIntMethod(jenv, bridge, m_aWrite, o->track, o->jb, len, blocking);
  if (jcheck(jenv) || r < 0) return -1;
  return r / (o->ch * 2);
}
static int64_t out_head(Out *o) { int r = o->track ? aop(o->track, 6, 0, 0) : 0; return r > 0 ? r : 0; }
static void out_close(Out *o) {
  if (o->track) { aop(o->track, 7, 0, 0); jfree(&o->track); }
  if (o->jb) jfree((jobject *)&o->jb);
  o->jcap = 0;
}

// ---- input: an AudioRecord of 16-bit PCM
typedef struct { jobject rec; jbyteArray jb; int jcap, rate, ch; } In;
static int in_open(In *r, int rate, int ch, int frames, int source) {
  r->rate = rate; r->ch = ch > 2 ? 2 : ch < 1 ? 1 : ch;
  if (!bridge || !m_aIn) return -1;
  r->rec = jg((*jenv)->CallStaticObjectMethod(jenv, bridge, m_aIn, rate, r->ch, frames, source, 0));
  return r->rec ? 0 : -1;
}
/* up to frames frames of what has been recorded (it doesn't wait) */
static int in_read16(In *r, int16_t *pcm, int frames) {
  int len = frames * r->ch * 2;
  if (!r->rec || len <= 0 || jbuf(&r->jb, &r->jcap, len)) return 0;
  int n = (*jenv)->CallStaticIntMethod(jenv, bridge, m_aRead, r->rec, r->jb, len, 0);
  if (jcheck(jenv) || n <= 0) return 0;
  (*jenv)->GetByteArrayRegion(jenv, r->jb, 0, n, (jbyte *)pcm);
  return n / (r->ch * 2);
}
static void in_close(In *r) {
  if (r->rec) { aop(r->rec, 22, 0, 0); aop(r->rec, 23, 0, 0); jfree(&r->rec); }
  if (r->jb) jfree((jobject *)&r->jb);
  r->jcap = 0;
}
static void sleep_ms(int ms) { sleep_ns((int64_t)ms * 1000000); }

// ==================================================================================================== OpenSL ES
#include "sl_iids.inc"
static int iid_index(const SLInterfaceID id) {
  if (!id) return -1;
  for (int i = 0; i < I_COUNT; i++) if (id == &iids[i] || !memcmp(id, &iids[i], sizeof iids[i])) return i;
  return -1;
}
#define BIT(i) ((uint64_t)1 << (i))
enum { K_ENGINE = 1, K_MIX, K_PLAYER, K_RECORDER };
enum { SRC_PCM = 1, SRC_MEDIA, SRC_DECODE };   /* players: PCM from a buffer queue, a file played, a file decoded */
#define SLQ 256
typedef struct SLObj SLObj;
typedef struct { const void *vt; SLObj *o; } Itf;   /* an interface: the app's SL...Itf points at vt */
#define SELF(i) (((const Itf *)(i))->o)
struct SLObj {
  Itf object, engine, play, bq, volume, seek, record, config, prefetch, mix, dim, mutesolo, send, ratei, envrev, presetrev,
      meta, caps, devcaps;
  int kind, src;
  SLuint32 state;
  slObjectCallback ocb; void *octx;
  SLint32 priority; SLboolean preemptable;
  uint64_t has, implicit;   /* the interfaces it has (made with, or always there) */
  pthread_t thread; int thread_on, quit;
  /* play / record */
  SLuint32 pstate; slPlayCallback pcb; void *pctx; SLuint32 pmask;
  SLmillisecond marker, period, lastpos; int marker_on, marker_done;
  /* buffer queue */
  struct { const void *p; SLuint32 size; } q[SLQ];
  SLuint32 qcap, qn, qhead, qindex, qpos, qgen;
  slAndroidSimpleBufferQueueCallback bcb; void *bctx;
  /* PCM format */
  int rate, ch, fmt, swap;
  /* volume */
  SLmillibel level; SLboolean mute, stereo; SLpermille pan; uint8_t chmute[2], chsolo[2];
  Out out; In in;
  int64_t frames;
  /* file and URI players, decoders */
  char *uri; uint8_t *data; int datalen;
  jobject media; SLboolean looping; SLmillisecond loop_start, loop_end;
  slPrefetchCallback fcb; void *fctx; SLuint32 fmask, fstatus; SLpermille ffill;
  int dec_rate, dec_ch, at_end;
  /* recorder */
  slRecordCallback rcb; void *rctx; SLuint32 rmask; SLmillisecond limit; int limit_done;
  /* Android configuration */
  SLint32 stream_type; SLuint32 rec_preset, perf;
  /* effects: kept, not applied */
  SLEnvironmentalReverbSettings rev; SLuint16 preset; SLboolean send_on; SLmillibel direct, send_level; SLpermille prate;
  slDynamicInterfaceManagementCallback dcb; void *dctx;
};
static Itf *itf_at(SLObj *o, int i) {
  switch (i) {
    case I_OBJECT: return &o->object;
    case I_ENGINE: return &o->engine;
    case I_PLAY: return &o->play;
    case I_BUFFERQUEUE: case I_ANDROIDSIMPLEBUFFERQUEUE: return &o->bq;
    case I_VOLUME: return &o->volume;
    case I_SEEK: return &o->seek;
    case I_RECORD: return &o->record;
    case I_ANDROIDCONFIGURATION: return &o->config;
    case I_PREFETCHSTATUS: return &o->prefetch;
    case I_OUTPUTMIX: return &o->mix;
    case I_DYNAMICINTERFACEMANAGEMENT: return &o->dim;
    case I_MUTESOLO: return &o->mutesolo;
    case I_EFFECTSEND: return &o->send;
    case I_PLAYBACKRATE: return &o->ratei;
    case I_ENVIRONMENTALREVERB: return &o->envrev;
    case I_PRESETREVERB: return &o->presetrev;
    case I_METADATAEXTRACTION: return &o->meta;
    case I_ENGINECAPABILITIES: return &o->caps;
    case I_AUDIOIODEVICECAPABILITIES: return &o->devcaps;
    default: return 0;
  }
}
/* the interfaces each kind of object can have */
static uint64_t supported(int kind, int src) {
  uint64_t common = BIT(I_OBJECT) | BIT(I_DYNAMICINTERFACEMANAGEMENT);
  switch (kind) {
    case K_ENGINE: return common | BIT(I_ENGINE) | BIT(I_ENGINECAPABILITIES) | BIT(I_AUDIOIODEVICECAPABILITIES);
    case K_MIX: return common | BIT(I_OUTPUTMIX) | BIT(I_ENVIRONMENTALREVERB) | BIT(I_PRESETREVERB);
    case K_RECORDER: return common | BIT(I_RECORD) | BIT(I_ANDROIDSIMPLEBUFFERQUEUE) | BIT(I_ANDROIDCONFIGURATION);
    default:
      if (src == SRC_PCM)
        return common | BIT(I_PLAY) | BIT(I_BUFFERQUEUE) | BIT(I_ANDROIDSIMPLEBUFFERQUEUE) | BIT(I_VOLUME) | BIT(I_MUTESOLO)
            | BIT(I_EFFECTSEND) | BIT(I_ANDROIDCONFIGURATION) | BIT(I_PLAYBACKRATE) | BIT(I_METADATAEXTRACTION);
      if (src == SRC_DECODE)
        return common | BIT(I_PLAY) | BIT(I_BUFFERQUEUE) | BIT(I_ANDROIDSIMPLEBUFFERQUEUE) | BIT(I_SEEK) | BIT(I_PREFETCHSTATUS)
            | BIT(I_METADATAEXTRACTION) | BIT(I_ANDROIDCONFIGURATION);
      return common | BIT(I_PLAY) | BIT(I_SEEK) | BIT(I_VOLUME) | BIT(I_MUTESOLO) | BIT(I_PREFETCHSTATUS) | BIT(I_EFFECTSEND)
          | BIT(I_ANDROIDCONFIGURATION) | BIT(I_PLAYBACKRATE) | BIT(I_METADATAEXTRACTION);
  }
}
static const struct SLObjectItf_ obj_vt;
static const struct SLEngineItf_ engine_vt;
static const struct SLPlayItf_ play_vt;
static const struct SLAndroidSimpleBufferQueueItf_ bq_vt;
static const struct SLVolumeItf_ volume_vt;
static const struct SLSeekItf_ seek_vt;
static const struct SLRecordItf_ record_vt;
static const struct SLAndroidConfigurationItf_ config_vt;
static const struct SLPrefetchStatusItf_ prefetch_vt;
static const struct SLOutputMixItf_ mix_vt;
static const struct SLDynamicInterfaceManagementItf_ dim_vt;
static const struct SLMuteSoloItf_ mutesolo_vt;
static const struct SLEffectSendItf_ send_vt;
static const struct SLPlaybackRateItf_ rate_vt;
static const struct SLEnvironmentalReverbItf_ envrev_vt;
static const struct SLPresetReverbItf_ presetrev_vt;
static const struct SLMetadataExtractionItf_ meta_vt;
static const struct SLEngineCapabilitiesItf_ caps_vt;
static const struct SLAudioIODeviceCapabilitiesItf_ devcaps_vt;
/* a new object with the interfaces asked for: SL_RESULT_FEATURE_UNSUPPORTED if one it can't have is required */
static SLresult new_obj(int kind, int src, SLuint32 n, const SLInterfaceID *ids, const SLboolean *req, SLObj **out) {
  uint64_t can = supported(kind, src), has = 0;
  for (SLuint32 i = 0; i < n; i++) {
    if (!ids || !ids[i]) return SL_RESULT_PARAMETER_INVALID;
    int k = iid_index(ids[i]);
    if (k >= 0 && (can & BIT(k))) has |= BIT(k);
    else if (req && req[i]) return SL_RESULT_FEATURE_UNSUPPORTED;
  }
  SLObj *o = calloc(1, sizeof *o);
  if (!o) return SL_RESULT_MEMORY_FAILURE;
  o->kind = kind; o->src = src;
  o->implicit = BIT(I_OBJECT) | BIT(I_DYNAMICINTERFACEMANAGEMENT) | (kind == K_ENGINE ? BIT(I_ENGINE) | BIT(I_ENGINECAPABILITIES) : 0)
      | (kind == K_MIX ? BIT(I_OUTPUTMIX) : 0) | (kind == K_PLAYER ? BIT(I_PLAY) | BIT(I_VOLUME) : 0) | (kind == K_RECORDER ? BIT(I_RECORD) : 0);
  if (kind == K_RECORDER || (kind == K_PLAYER && src != SRC_MEDIA))   /* (a buffer queue: one queue, both names) */
    o->implicit |= BIT(I_ANDROIDSIMPLEBUFFERQUEUE) | (kind == K_PLAYER ? BIT(I_BUFFERQUEUE) : 0);
  if (kind == K_PLAYER && src == SRC_DECODE) o->implicit &= ~BIT(I_VOLUME);
  o->has = has | o->implicit;
  o->state = SL_OBJECT_STATE_UNREALIZED;
  o->pstate = kind == K_RECORDER ? SL_RECORDSTATE_STOPPED : SL_PLAYSTATE_STOPPED;
  o->stream_type = SL_ANDROID_STREAM_MEDIA; o->rec_preset = SL_ANDROID_RECORDING_PRESET_GENERIC;
  o->perf = SL_ANDROID_PERFORMANCE_LATENCY;
  o->fstatus = SL_PREFETCHSTATUS_UNDERFLOW; o->prate = 1000;
  o->rev = (SLEnvironmentalReverbSettings)SL_I3DL2_ENVIRONMENT_PRESET_DEFAULT;
  o->direct = 0; o->send_level = SL_MILLIBEL_MIN;
  o->marker = SL_TIME_UNKNOWN; o->period = 1000;
  o->object = (Itf){&obj_vt, o}; o->engine = (Itf){&engine_vt, o}; o->play = (Itf){&play_vt, o}; o->bq = (Itf){&bq_vt, o};
  o->volume = (Itf){&volume_vt, o}; o->seek = (Itf){&seek_vt, o}; o->record = (Itf){&record_vt, o}; o->config = (Itf){&config_vt, o};
  o->prefetch = (Itf){&prefetch_vt, o}; o->mix = (Itf){&mix_vt, o}; o->dim = (Itf){&dim_vt, o}; o->mutesolo = (Itf){&mutesolo_vt, o};
  o->send = (Itf){&send_vt, o}; o->ratei = (Itf){&rate_vt, o}; o->envrev = (Itf){&envrev_vt, o}; o->presetrev = (Itf){&presetrev_vt, o};
  o->meta = (Itf){&meta_vt, o}; o->caps = (Itf){&caps_vt, o}; o->devcaps = (Itf){&devcaps_vt, o};
  *out = o;
  return SL_RESULT_SUCCESS;
}

// ---- volume: the track's left and right gains
static void apply_volume(SLObj *o) {
  float g = o->mute ? 0.0f : powf(10.0f, o->level / 2000.0f), l = g, r = g;
  if (o->stereo) { if (o->pan > 0) l *= (1000 - o->pan) / 1000.0f; else r *= (1000 + o->pan) / 1000.0f; }
  int solo = o->chsolo[0] || o->chsolo[1];
  if (o->chmute[0] || (solo && !o->chsolo[0])) l = 0;
  if (o->chmute[1] || (solo && !o->chsolo[1])) r = 0;
  if (o->ch == 1 && o->src == SRC_PCM) r = l;
  if (o->out.track) aop(o->out.track, 5, l, r);
  if (o->media) aop(o->media, 38, l, r);
}

// ---- play events: position (ms), marker and periodic updates (called without AM)
static SLmillisecond position_ms(SLObj *o) {
  if (o->src == SRC_MEDIA) { int p = o->media ? aop(o->media, 35, 0, 0) : 0; return p > 0 ? (SLmillisecond)p : 0; }
  if (o->src == SRC_DECODE) return (SLmillisecond)(o->dec_rate > 0 ? o->frames * 1000 / o->dec_rate : 0);
  int64_t f = o->out.track ? out_head(&o->out) - o->out.base : 0;
  return (SLmillisecond)(o->rate > 0 && f > 0 ? f * 1000 / o->rate : 0);
}
static void play_events(SLObj *o) {
  slPlayCallback cb = o->pcb;
  if (!cb || !o->pmask) return;
  SLmillisecond pos = position_ms(o);
  if ((o->pmask & SL_PLAYEVENT_HEADATMARKER) && o->marker_on && !o->marker_done && pos >= o->marker) {
    o->marker_done = 1;
    cb((SLPlayItf)&o->play, o->pctx, SL_PLAYEVENT_HEADATMARKER);
  }
  if ((o->pmask & SL_PLAYEVENT_HEADATNEWPOS) && o->period && pos >= o->lastpos + o->period) {
    o->lastpos = pos - pos % o->period;
    cb((SLPlayItf)&o->play, o->pctx, SL_PLAYEVENT_HEADATNEWPOS);
  }
}
static void play_event(SLObj *o, SLuint32 ev) { if (o->pcb && (o->pmask & ev)) o->pcb((SLPlayItf)&o->play, o->pctx, ev); }

// ---- the stream threads
#define CHUNK 1024
static void *pcm_thread(void *arg) {   /* a buffer queue player: the queued PCM to the track */
  SLObj *o = arg;
  int bs = pcm_bytes(o->fmt) * o->ch;
  int16_t *pcm = malloc((size_t)CHUNK * 2 * sizeof(int16_t));
  alock();
  for (;;) {
    while (!o->quit && (o->pstate != SL_PLAYSTATE_PLAYING || !o->qn)) pthread_cond_wait(&AC, &AM);
    if (o->quit) break;
    const uint8_t *p = (const uint8_t *)o->q[o->qhead].p + o->qpos;
    SLuint32 left = o->q[o->qhead].size - o->qpos, gen = o->qgen;
    int frames = (int)(left / bs);
    if (frames > CHUNK) frames = CHUNK;
    aunlock();
    if (frames > 0 && pcm) {
      pcm_to16(p, o->fmt, o->swap, o->ch, frames, pcm);
      out_write16(&o->out, pcm, frames, 1);
    }
    play_events(o);
    alock();
    if (gen != o->qgen || !o->qn) continue;   /* cleared meanwhile */
    o->qpos += (SLuint32)frames * bs;
    if (frames <= 0 || o->qpos + bs > o->q[o->qhead].size) {   /* this buffer is done: the next, and the callback */
      o->qhead = (o->qhead + 1) % SLQ; o->qn--; o->qpos = 0; o->qindex++;
      slAndroidSimpleBufferQueueCallback cb = o->bcb;
      void *ctx = o->bctx;
      achanged();
      aunlock();
      if (cb) cb((SLAndroidSimpleBufferQueueItf)&o->bq, ctx);
      alock();
    }
  }
  aunlock();
  free(pcm);
  return 0;
}
static void prefetch_event(SLObj *o, SLuint32 status, SLpermille fill) {
  int changed = o->fstatus != status, filled = o->ffill != fill;
  o->fstatus = status; o->ffill = fill;
  SLuint32 ev = (changed && (o->fmask & SL_PREFETCHEVENT_STATUSCHANGE) ? SL_PREFETCHEVENT_STATUSCHANGE : 0)
      | (filled && (o->fmask & SL_PREFETCHEVENT_FILLLEVELCHANGE) ? SL_PREFETCHEVENT_FILLLEVELCHANGE : 0);
  if (ev && o->fcb) o->fcb((SLPrefetchStatusItf)&o->prefetch, o->fctx, ev);
}
static void *media_thread(void *arg) {   /* a file player: prefetch status, the end, position events */
  SLObj *o = arg;
  int ready = 0, was_playing = 0;
  alock();
  while (!o->quit) {
    SLuint32 ps = o->pstate;
    aunlock();
    int st = aop(o->media, 39, 0, 0);
    if (!ready && st == 1) { ready = 1; prefetch_event(o, SL_PREFETCHSTATUS_SUFFICIENTDATA, 1000); if (ps == SL_PLAYSTATE_PLAYING) aop(o->media, 31, 0, 0); }
    if (!ready && st == 2) { ready = -1; prefetch_event(o, SL_PREFETCHSTATUS_UNDERFLOW, 0); }
    if (ready == 1 && ps == SL_PLAYSTATE_PLAYING) {
      if (st == 3 && was_playing) {   /* at the end: paused there */
        alock();
        if (o->pstate == SL_PLAYSTATE_PLAYING) o->pstate = SL_PLAYSTATE_PAUSED;
        aunlock();
        play_event(o, SL_PLAYEVENT_HEADATEND);
        was_playing = 0;
      } else { was_playing = st == 1; play_events(o); }
    }
    alock();
    if (!o->quit) await_ns(20000000);
  }
  aunlock();
  return 0;
}
static void *decode_thread(void *arg) {   /* a decoding player: the decoder's PCM into the app's buffers */
  SLObj *o = arg;
  int ready = 0;
  alock();
  while (!o->quit) {
    if (!ready) {
      aunlock();
      int st = aop(o->media, 60, 0, 0), r = aop(o->media, 61, 0, 0), c = aop(o->media, 62, 0, 0);
      alock();
      if (r > 0 && c > 0) { o->dec_rate = r; o->dec_ch = c; }
      if (st == 2 && !(r > 0)) { ready = -1; aunlock(); prefetch_event(o, SL_PREFETCHSTATUS_UNDERFLOW, 0); alock(); continue; }
      if (r > 0 || st == 1) { ready = 1; aunlock(); prefetch_event(o, SL_PREFETCHSTATUS_SUFFICIENTDATA, 1000); alock(); continue; }
      await_ns(10000000);
      continue;
    }
    if (ready < 0 || o->at_end || o->pstate != SL_PLAYSTATE_PLAYING || !o->qn) { pthread_cond_wait(&AC, &AM); continue; }
    uint8_t *dst = (uint8_t *)o->q[o->qhead].p + o->qpos;
    int room = (int)(o->q[o->qhead].size - o->qpos), gen = (int)o->qgen;
    aunlock();
    jbyteArray b = (jbyteArray)(*jenv)->CallStaticObjectMethod(jenv, bridge, m_aDecoded, o->media, room);
    int n = jcheck(jenv) || !b ? -1 : (*jenv)->GetArrayLength(jenv, b);
    alock();
    if (n < 0) { if (b) (*jenv)->DeleteLocalRef(jenv, b); await_ns(5000000); continue; }   /* none yet */
    if (gen != (int)o->qgen || !o->qn) { (*jenv)->DeleteLocalRef(jenv, b); continue; }
    if (n > 0) { (*jenv)->GetByteArrayRegion(jenv, b, 0, n, (jbyte *)dst); o->qpos += n; o->frames += n / (2 * (o->dec_ch > 0 ? o->dec_ch : 1)); }
    (*jenv)->DeleteLocalRef(jenv, b);
    int end = n == 0;
    if (!end && o->qpos < o->q[o->qhead].size) continue;   /* the buffer isn't full yet */
    /* the buffer is full, or the last one (partly filled) at the end: the next, and the callback */
    slAndroidSimpleBufferQueueCallback cb = 0;
    void *ctx = o->bctx;
    if (o->qpos > 0) { o->qhead = (o->qhead + 1) % SLQ; o->qn--; o->qpos = 0; o->qindex++; cb = o->bcb; }
    if (end) { o->at_end = 1; o->pstate = SL_PLAYSTATE_PAUSED; }
    achanged();
    aunlock();
    if (cb) cb((SLAndroidSimpleBufferQueueItf)&o->bq, ctx);
    if (end) play_event(o, SL_PLAYEVENT_HEADATEND); else play_events(o);
    alock();
  }
  aunlock();
  return 0;
}
static void *record_thread(void *arg) {   /* a recorder: the microphone's PCM into the app's buffers */
  SLObj *o = arg;
  int bs = pcm_bytes(o->fmt) * o->ch, ich = o->in.ch;
  int16_t *pcm = malloc((size_t)CHUNK * 2 * sizeof(int16_t));
  alock();
  while (!o->quit) {
    if (o->pstate != SL_RECORDSTATE_RECORDING || !o->qn) { pthread_cond_wait(&AC, &AM); continue; }
    uint8_t *dst = (uint8_t *)o->q[o->qhead].p + o->qpos;
    int want = (int)((o->q[o->qhead].size - o->qpos) / bs), gen = (int)o->qgen;
    if (want > CHUNK) want = CHUNK;
    aunlock();
    int n = want > 0 && pcm ? in_read16(&o->in, pcm, want) : 0;
    if (n > 0) pcm_from16(pcm, ich, n, dst, o->fmt, o->ch);
    alock();
    if (gen != (int)o->qgen || !o->qn) continue;
    if (n <= 0 && want > 0) { await_ns(5000000); continue; }
    o->qpos += (SLuint32)n * bs; o->frames += n;
    SLmillisecond pos = (SLmillisecond)(o->rate ? o->frames * 1000 / o->rate : 0);
    slRecordCallback rcb = o->rcb;
    SLuint32 ev = 0;
    if (o->limit && !o->limit_done && pos >= o->limit) { o->limit_done = 1; o->pstate = SL_RECORDSTATE_STOPPED; ev |= SL_RECORDEVENT_HEADATLIMIT; }
    if (o->marker_on && !o->marker_done && pos >= o->marker) { o->marker_done = 1; ev |= SL_RECORDEVENT_HEADATMARKER; }
    if (o->period && pos >= o->lastpos + o->period) { o->lastpos = pos - pos % o->period; ev |= SL_RECORDEVENT_HEADATNEWPOS; }
    ev &= o->rmask;
    slAndroidSimpleBufferQueueCallback cb = 0;
    void *ctx = o->bctx;
    if (want <= 0 || o->qpos + bs > o->q[o->qhead].size || (ev & SL_RECORDEVENT_HEADATLIMIT)) {
      o->qhead = (o->qhead + 1) % SLQ; o->qn--; o->qpos = 0; o->qindex++;
      cb = o->bcb;
    }
    achanged();
    aunlock();
    if (cb) cb((SLAndroidSimpleBufferQueueItf)&o->bq, ctx);
    for (SLuint32 b = 1; b; b <<= 1) if ((ev & b) && rcb) rcb((SLRecordItf)&o->record, o->rctx, b);
    alock();
  }
  aunlock();
  free(pcm);
  return 0;
}
static void start_thread(SLObj *o, void *(*fn)(void *)) {
  if (o->thread_on) return;
  o->thread_on = pthread_create(&o->thread, 0, fn, o) == 0;
}

// ---- reading a file's bytes (an fd's range, a file: URI)
static int read_range(int fd, int64_t off, int64_t len, uint8_t **out) {
  if (len < 0) { off_t end = lseek(fd, 0, SEEK_END); len = end > off ? end - off : 0; }
  if (len <= 0 || len > (256 << 20)) return -1;
  uint8_t *b = malloc((size_t)len);
  if (!b) return -1;
  int64_t got = 0;
  while (got < len) {
    ssize_t n = pread(fd, b + got, (size_t)(len - got), (off_t)(off + got));
    if (n <= 0) break;
    got += n;
  }
  *out = b;
  return (int)got;
}
static int read_file(const char *path, uint8_t **out) {
  int fd = open(path, O_RDONLY);
  if (fd < 0) return -1;
  int n = read_range(fd, 0, -1, out);
  close(fd);
  return n;
}

// ---- objects
static SLresult o_Realize(SLObjectItf self, SLboolean async) {
  SLObj *o = SELF(self);
  if (o->state != SL_OBJECT_STATE_UNREALIZED) return SL_RESULT_PRECONDITIONS_VIOLATED;
  SLresult r = SL_RESULT_SUCCESS;
  if (o->kind == K_PLAYER && o->src == SRC_PCM) {
    int usage = o->stream_type == SL_ANDROID_STREAM_VOICE ? 2 : o->stream_type == SL_ANDROID_STREAM_ALARM ? 4
        : o->stream_type == SL_ANDROID_STREAM_NOTIFICATION || o->stream_type == SL_ANDROID_STREAM_RING ? 5 : 1;
    if (out_open(&o->out, o->rate, o->ch, o->rate / 10, usage, 0)) r = SL_RESULT_CONTENT_UNSUPPORTED;
    else { apply_volume(o); start_thread(o, pcm_thread); }
  } else if (o->kind == K_PLAYER) {
    jstring u = o->uri && !o->data ? (*jenv)->NewStringUTF(jenv, o->uri) : 0;
    jbyteArray d = 0;
    if (o->data) { d = (*jenv)->NewByteArray(jenv, o->datalen); if (d) (*jenv)->SetByteArrayRegion(jenv, d, 0, o->datalen, (const jbyte *)o->data); }
    o->media = bridge && m_aPlayer ? jg((*jenv)->CallStaticObjectMethod(jenv, bridge, m_aPlayer, u, d, o->src == SRC_DECODE)) : 0;
    if (u) (*jenv)->DeleteLocalRef(jenv, u);
    if (d) (*jenv)->DeleteLocalRef(jenv, d);
    free(o->data); o->data = 0;
    if (!o->media) r = SL_RESULT_CONTENT_UNSUPPORTED;
    else if (o->src == SRC_MEDIA) { apply_volume(o); aop(o->media, 37, o->looping, 0); start_thread(o, media_thread); }
    else start_thread(o, decode_thread);
  } else if (o->kind == K_RECORDER) {
    int src = o->rec_preset == SL_ANDROID_RECORDING_PRESET_CAMCORDER ? 5 : o->rec_preset == SL_ANDROID_RECORDING_PRESET_VOICE_RECOGNITION ? 6
        : o->rec_preset == SL_ANDROID_RECORDING_PRESET_VOICE_COMMUNICATION ? 7 : o->rec_preset == SL_ANDROID_RECORDING_PRESET_UNPROCESSED ? 9 : 1;
    if (in_open(&o->in, o->rate, o->ch, o->rate / 10, src)) r = SL_RESULT_CONTENT_UNSUPPORTED;
    else start_thread(o, record_thread);
  }
  if (r == SL_RESULT_SUCCESS) o->state = SL_OBJECT_STATE_REALIZED;
  if (async && o->ocb) o->ocb(self, o->octx, SL_OBJECT_EVENT_ASYNC_TERMINATION, r, o->state, 0);
  return async ? SL_RESULT_SUCCESS : r;
}
static SLresult o_Resume(SLObjectItf self, SLboolean async) { return SELF(self)->state == SL_OBJECT_STATE_REALIZED ? SL_RESULT_SUCCESS : SL_RESULT_PRECONDITIONS_VIOLATED; }
static SLresult o_GetState(SLObjectItf self, SLuint32 *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->state; return SL_RESULT_SUCCESS; }
static SLresult o_GetInterface(SLObjectItf self, const SLInterfaceID iid, void *p) {
  SLObj *o = SELF(self);
  if (!p) return SL_RESULT_PARAMETER_INVALID;
  *(void **)p = 0;
  int i = iid_index(iid);
  if (i < 0 || !(o->has & BIT(i))) return SL_RESULT_FEATURE_UNSUPPORTED;
  if (o->state != SL_OBJECT_STATE_REALIZED) return SL_RESULT_PRECONDITIONS_VIOLATED;
  *(void **)p = itf_at(o, i);
  return SL_RESULT_SUCCESS;
}
static SLresult o_RegisterCallback(SLObjectItf self, slObjectCallback cb, void *ctx) { SLObj *o = SELF(self); o->ocb = cb; o->octx = ctx; return SL_RESULT_SUCCESS; }
static void o_AbortAsyncOperation(SLObjectItf self) {}
static void o_Destroy(SLObjectItf self) {
  SLObj *o = SELF(self);
  alock();
  o->quit = 1;
  achanged();
  aunlock();
  if (o->thread_on) {
    if (o->thread == pthread_self()) return;   /* (from its own callback: it ends, the object stays) */
    pthread_join(o->thread, 0);
  }
  if (o->media) { aop(o->media, o->src == SRC_DECODE ? 64 : 40, 0, 0); jfree(&o->media); }
  out_close(&o->out);
  in_close(&o->in);
  free(o->uri); free(o->data);
  o->object.vt = 0;
  free(o);
}
static SLresult o_SetPriority(SLObjectItf self, SLint32 p, SLboolean pre) { SLObj *o = SELF(self); o->priority = p; o->preemptable = pre; return SL_RESULT_SUCCESS; }
static SLresult o_GetPriority(SLObjectItf self, SLint32 *p, SLboolean *pre) {
  SLObj *o = SELF(self);
  if (!p || !pre) return SL_RESULT_PARAMETER_INVALID;
  *p = o->priority; *pre = o->preemptable;
  return SL_RESULT_SUCCESS;
}
static SLresult o_SetLossOfControlInterfaces(SLObjectItf self, SLint16 n, SLInterfaceID *ids, SLboolean on) { return SL_RESULT_FEATURE_UNSUPPORTED; }
static const struct SLObjectItf_ obj_vt = { o_Realize, o_Resume, o_GetState, o_GetInterface, o_RegisterCallback, o_AbortAsyncOperation,
    o_Destroy, o_SetPriority, o_GetPriority, o_SetLossOfControlInterfaces };

// ---- engine
/* a PCM data format (SLDataFormat_PCM, SLAndroidDataFormat_PCM_EX) -> rate (Hz), channels, sample format */
static SLresult pcm_format(const void *f, int *rate, int *ch, int *fmt, int *swap) {
  SLuint32 type = *(const SLuint32 *)f;
  if (type != SL_DATAFORMAT_PCM && type != SL_ANDROID_DATAFORMAT_PCM_EX) return SL_RESULT_CONTENT_UNSUPPORTED;
  const SLDataFormat_PCM *p = f;
  SLuint32 rep = type == SL_ANDROID_DATAFORMAT_PCM_EX ? ((const SLAndroidDataFormat_PCM_EX *)f)->representation : 0;
  if (p->numChannels < 1 || p->numChannels > 8) return SL_RESULT_CONTENT_UNSUPPORTED;
  *rate = (int)(p->samplesPerSec / 1000);
  if (*rate < 4000 || *rate > 192000) return SL_RESULT_CONTENT_UNSUPPORTED;
  *ch = (int)p->numChannels;
  *swap = p->endianness == SL_BYTEORDER_BIGENDIAN;
  SLuint32 bits = p->bitsPerSample, cont = p->containerSize ? p->containerSize : bits;
  if (rep == SL_ANDROID_PCM_REPRESENTATION_FLOAT) { if (bits != 32 || cont != 32) return SL_RESULT_CONTENT_UNSUPPORTED; *fmt = PCM_F32; return SL_RESULT_SUCCESS; }
  if (bits != cont) return SL_RESULT_CONTENT_UNSUPPORTED;
  *fmt = bits == 8 ? PCM_U8 : bits == 16 ? PCM_S16 : bits == 24 ? PCM_S24 : bits == 32 ? PCM_S32 : 0;
  return *fmt ? SL_RESULT_SUCCESS : SL_RESULT_CONTENT_UNSUPPORTED;
}
static SLuint32 locator(const void *p) { return p ? *(const SLuint32 *)p : 0; }
static SLresult e_CreateAudioPlayer(SLEngineItf self, SLObjectItf *pPlayer, SLDataSource *src, SLDataSink *snk, SLuint32 n,
                                    const SLInterfaceID *ids, const SLboolean *req) {
  if (!pPlayer || !src || !snk || !src->pLocator) return SL_RESULT_PARAMETER_INVALID;
  *pPlayer = 0;
  SLuint32 sl = locator(src->pLocator), kl = locator(snk->pLocator);
  int kind;
  if (sl == SL_DATALOCATOR_ANDROIDSIMPLEBUFFERQUEUE || sl == SL_DATALOCATOR_BUFFERQUEUE) {
    if (kl != SL_DATALOCATOR_OUTPUTMIX) return SL_RESULT_CONTENT_UNSUPPORTED;
    kind = SRC_PCM;
  } else if (sl == SL_DATALOCATOR_URI || sl == SL_DATALOCATOR_ANDROIDFD) {
    if (kl == SL_DATALOCATOR_OUTPUTMIX) kind = SRC_MEDIA;
    else if (kl == SL_DATALOCATOR_ANDROIDSIMPLEBUFFERQUEUE || kl == SL_DATALOCATOR_BUFFERQUEUE) kind = SRC_DECODE;
    else return SL_RESULT_CONTENT_UNSUPPORTED;
  } else return SL_RESULT_CONTENT_UNSUPPORTED;   /* (Android buffer queues of MPEG-2 TS / ADTS: not here) */
  SLObj *o;
  SLresult r = new_obj(K_PLAYER, kind, n, ids, req, &o);
  if (r != SL_RESULT_SUCCESS) return r;
  if (kind == SRC_PCM) {
    const SLDataLocator_BufferQueue *q = src->pLocator;
    o->qcap = q->numBuffers ? q->numBuffers : 1;
    if (o->qcap > SLQ) o->qcap = SLQ;
    r = src->pFormat ? pcm_format(src->pFormat, &o->rate, &o->ch, &o->fmt, &o->swap) : SL_RESULT_PARAMETER_INVALID;
  } else {
    if (sl == SL_DATALOCATOR_URI) {
      const char *u = (const char *)((const SLDataLocator_URI *)src->pLocator)->URI;
      if (!u) r = SL_RESULT_PARAMETER_INVALID;
      else if (!strncmp(u, "file://", 7) || u[0] == '/') {   /* a file of the app's: its bytes (the page's files are the emulator's) */
        o->datalen = read_file(u[0] == '/' ? u : u + 7, &o->data);
        if (o->datalen <= 0) r = SL_RESULT_CONTENT_NOT_FOUND;
      } else { o->uri = malloc(strlen(u) + 1); if (o->uri) strcpy(o->uri, u); }
    } else {
      const SLDataLocator_AndroidFD *d = src->pLocator;
      o->datalen = read_range(d->fd, d->offset, d->length == SL_DATALOCATOR_ANDROIDFD_USE_FILE_SIZE ? -1 : d->length, &o->data);
      if (o->datalen <= 0) r = SL_RESULT_CONTENT_NOT_FOUND;
    }
    if (kind == SRC_DECODE) {
      const SLDataLocator_BufferQueue *q = snk->pLocator;
      o->qcap = q->numBuffers ? q->numBuffers : 1;
      if (o->qcap > SLQ) o->qcap = SLQ;
    }
  }
  if (r != SL_RESULT_SUCCESS) { free(o->data); free(o->uri); free(o); return r; }
  *pPlayer = (SLObjectItf)&o->object;
  return SL_RESULT_SUCCESS;
}
static SLresult e_CreateAudioRecorder(SLEngineItf self, SLObjectItf *pRec, SLDataSource *src, SLDataSink *snk, SLuint32 n,
                                      const SLInterfaceID *ids, const SLboolean *req) {
  if (!pRec || !src || !snk) return SL_RESULT_PARAMETER_INVALID;
  *pRec = 0;
  if (locator(src->pLocator) != SL_DATALOCATOR_IODEVICE) return SL_RESULT_CONTENT_UNSUPPORTED;
  SLuint32 kl = locator(snk->pLocator);
  if (kl != SL_DATALOCATOR_ANDROIDSIMPLEBUFFERQUEUE && kl != SL_DATALOCATOR_BUFFERQUEUE) return SL_RESULT_CONTENT_UNSUPPORTED;
  SLObj *o;
  SLresult r = new_obj(K_RECORDER, 0, n, ids, req, &o);
  if (r != SL_RESULT_SUCCESS) return r;
  const SLDataLocator_BufferQueue *q = snk->pLocator;
  o->qcap = q->numBuffers ? q->numBuffers : 1;
  if (o->qcap > SLQ) o->qcap = SLQ;
  r = snk->pFormat ? pcm_format(snk->pFormat, &o->rate, &o->ch, &o->fmt, &o->swap) : SL_RESULT_PARAMETER_INVALID;
  if (r != SL_RESULT_SUCCESS) { free(o); return r; }
  *pRec = (SLObjectItf)&o->object;
  return SL_RESULT_SUCCESS;
}
static SLresult e_CreateOutputMix(SLEngineItf self, SLObjectItf *pMix, SLuint32 n, const SLInterfaceID *ids, const SLboolean *req) {
  if (!pMix) return SL_RESULT_PARAMETER_INVALID;
  *pMix = 0;
  SLObj *o;
  SLresult r = new_obj(K_MIX, 0, n, ids, req, &o);
  if (r == SL_RESULT_SUCCESS) *pMix = (SLObjectItf)&o->object;
  return r;
}
static SLresult e_unsupported(void) { return SL_RESULT_FEATURE_UNSUPPORTED; }
static SLresult e_CreateLEDDevice(SLEngineItf s, SLObjectItf *p, SLuint32 id, SLuint32 n, const SLInterfaceID *ids, const SLboolean *req) { if (p) *p = 0; return e_unsupported(); }
static SLresult e_CreateVibraDevice(SLEngineItf s, SLObjectItf *p, SLuint32 id, SLuint32 n, const SLInterfaceID *ids, const SLboolean *req) { if (p) *p = 0; return e_unsupported(); }
static SLresult e_CreateMidiPlayer(SLEngineItf s, SLObjectItf *p, SLDataSource *a, SLDataSource *b, SLDataSink *c, SLDataSink *d, SLDataSink *e,
                                   SLuint32 n, const SLInterfaceID *ids, const SLboolean *req) { if (p) *p = 0; return e_unsupported(); }
static SLresult e_CreateListener(SLEngineItf s, SLObjectItf *p, SLuint32 n, const SLInterfaceID *ids, const SLboolean *req) { if (p) *p = 0; return e_unsupported(); }
static SLresult e_Create3DGroup(SLEngineItf s, SLObjectItf *p, SLuint32 n, const SLInterfaceID *ids, const SLboolean *req) { if (p) *p = 0; return e_unsupported(); }
static SLresult e_CreateMetadataExtractor(SLEngineItf s, SLObjectItf *p, SLDataSource *d, SLuint32 n, const SLInterfaceID *ids, const SLboolean *req) { if (p) *p = 0; return e_unsupported(); }
static SLresult e_CreateExtensionObject(SLEngineItf s, SLObjectItf *p, void *a, SLuint32 id, SLuint32 n, const SLInterfaceID *ids, const SLboolean *req) { if (p) *p = 0; return e_unsupported(); }
static int object_kind(SLuint32 id, int *src) {
  *src = 0;
  switch (id) {
    case SL_OBJECTID_ENGINE: return K_ENGINE;
    case SL_OBJECTID_OUTPUTMIX: return K_MIX;
    case SL_OBJECTID_AUDIORECORDER: return K_RECORDER;
    case SL_OBJECTID_AUDIOPLAYER: *src = SRC_MEDIA; return K_PLAYER;
    default: return 0;
  }
}
static SLresult e_QueryNumSupportedInterfaces(SLEngineItf s, SLuint32 id, SLuint32 *pn) {
  int src, k = object_kind(id, &src);
  if (!pn) return SL_RESULT_PARAMETER_INVALID;
  if (!k) return SL_RESULT_FEATURE_UNSUPPORTED;
  uint64_t m = supported(k, src) | (k == K_PLAYER ? supported(K_PLAYER, SRC_PCM) : 0);
  SLuint32 c = 0;
  for (int i = 0; i < I_COUNT; i++) if (m & BIT(i)) c++;
  *pn = c;
  return SL_RESULT_SUCCESS;
}
static SLresult e_QuerySupportedInterfaces(SLEngineItf s, SLuint32 id, SLuint32 index, SLInterfaceID *pid) {
  int src, k = object_kind(id, &src);
  if (!pid) return SL_RESULT_PARAMETER_INVALID;
  if (!k) return SL_RESULT_FEATURE_UNSUPPORTED;
  uint64_t m = supported(k, src) | (k == K_PLAYER ? supported(K_PLAYER, SRC_PCM) : 0);
  for (int i = 0; i < I_COUNT; i++) if ((m & BIT(i)) && index-- == 0) { *pid = &iids[i]; return SL_RESULT_SUCCESS; }
  return SL_RESULT_PARAMETER_INVALID;
}
static SLresult e_QueryNumSupportedExtensions(SLEngineItf s, SLuint32 *pn) { if (!pn) return SL_RESULT_PARAMETER_INVALID; *pn = 0; return SL_RESULT_SUCCESS; }
static SLresult e_QuerySupportedExtension(SLEngineItf s, SLuint32 i, SLchar *name, SLint16 *len) { return SL_RESULT_PARAMETER_INVALID; }
static SLresult e_IsExtensionSupported(SLEngineItf s, const SLchar *name, SLboolean *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SL_BOOLEAN_FALSE; return SL_RESULT_SUCCESS; }
static const struct SLEngineItf_ engine_vt = { e_CreateLEDDevice, e_CreateVibraDevice, e_CreateAudioPlayer, e_CreateAudioRecorder, e_CreateMidiPlayer,
    e_CreateListener, e_Create3DGroup, e_CreateOutputMix, e_CreateMetadataExtractor, e_CreateExtensionObject, e_QueryNumSupportedInterfaces,
    e_QuerySupportedInterfaces, e_QueryNumSupportedExtensions, e_QuerySupportedExtension, e_IsExtensionSupported };

EXPORT SLresult slCreateEngine(SLObjectItf *pEngine, SLuint32 numOptions, const SLEngineOption *options, SLuint32 n,
                               const SLInterfaceID *ids, const SLboolean *req) {
  if (!pEngine) return SL_RESULT_PARAMETER_INVALID;
  *pEngine = 0;
  SLObj *o;
  SLresult r = new_obj(K_ENGINE, 0, n, ids, req, &o);
  if (r == SL_RESULT_SUCCESS) *pEngine = (SLObjectItf)&o->object;
  return r;
}
EXPORT SLresult slQueryNumSupportedEngineInterfaces(SLuint32 *pn) { return e_QueryNumSupportedInterfaces(0, SL_OBJECTID_ENGINE, pn); }
EXPORT SLresult slQuerySupportedEngineInterfaces(SLuint32 index, SLInterfaceID *pid) { return e_QuerySupportedInterfaces(0, SL_OBJECTID_ENGINE, index, pid); }

// ---- play
static SLresult p_SetPlayState(SLPlayItf self, SLuint32 st) {
  SLObj *o = SELF(self);
  if (st != SL_PLAYSTATE_STOPPED && st != SL_PLAYSTATE_PAUSED && st != SL_PLAYSTATE_PLAYING) return SL_RESULT_PARAMETER_INVALID;
  alock();
  SLuint32 was = o->pstate;
  o->pstate = st;
  if (st == SL_PLAYSTATE_STOPPED) { o->marker_done = 0; o->lastpos = 0; if (o->src == SRC_DECODE) o->at_end = 0; }
  if (st == SL_PLAYSTATE_PLAYING) o->at_end = 0;
  achanged();
  aunlock();
  if (o->src == SRC_PCM && o->out.track) {
    if (st == SL_PLAYSTATE_PLAYING && was != st) aop(o->out.track, 1, 0, 0);
    else if (st == SL_PLAYSTATE_PAUSED) aop(o->out.track, 2, 0, 0);
    else if (st == SL_PLAYSTATE_STOPPED) { aop(o->out.track, 3, 0, 0); o->out.base = out_head(&o->out); }
  } else if (o->src == SRC_MEDIA && o->media) {
    if (st == SL_PLAYSTATE_PLAYING) { int ms = aop(o->media, 39, 0, 0); if (ms == 1 || ms == 3) aop(o->media, 31, 0, 0); }
    else if (st == SL_PLAYSTATE_PAUSED) aop(o->media, 32, 0, 0);
    else aop(o->media, 33, 0, 0);
  }
  return SL_RESULT_SUCCESS;
}
static SLresult p_GetPlayState(SLPlayItf self, SLuint32 *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->pstate; return SL_RESULT_SUCCESS; }
static SLresult p_GetDuration(SLPlayItf self, SLmillisecond *p) {
  SLObj *o = SELF(self);
  if (!p) return SL_RESULT_PARAMETER_INVALID;
  int d = o->media ? aop(o->media, o->src == SRC_DECODE ? 63 : 36, 0, 0) : -1;
  *p = d >= 0 ? (SLmillisecond)d : SL_TIME_UNKNOWN;
  return SL_RESULT_SUCCESS;
}
static SLresult p_GetPosition(SLPlayItf self, SLmillisecond *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = position_ms(SELF(self)); return SL_RESULT_SUCCESS; }
static SLresult p_RegisterCallback(SLPlayItf self, slPlayCallback cb, void *ctx) { SLObj *o = SELF(self); o->pcb = cb; o->pctx = ctx; return SL_RESULT_SUCCESS; }
static SLresult p_SetCallbackEventsMask(SLPlayItf self, SLuint32 m) { SELF(self)->pmask = m; return SL_RESULT_SUCCESS; }
static SLresult p_GetCallbackEventsMask(SLPlayItf self, SLuint32 *m) { if (!m) return SL_RESULT_PARAMETER_INVALID; *m = SELF(self)->pmask; return SL_RESULT_SUCCESS; }
static SLresult p_SetMarkerPosition(SLPlayItf self, SLmillisecond ms) { SLObj *o = SELF(self); o->marker = ms; o->marker_on = 1; o->marker_done = position_ms(o) > ms; return SL_RESULT_SUCCESS; }
static SLresult p_ClearMarkerPosition(SLPlayItf self) { SELF(self)->marker_on = 0; return SL_RESULT_SUCCESS; }
static SLresult p_GetMarkerPosition(SLPlayItf self, SLmillisecond *p) {
  SLObj *o = SELF(self);
  if (!p) return SL_RESULT_PARAMETER_INVALID;
  if (!o->marker_on) { *p = SL_TIME_UNKNOWN; return SL_RESULT_PRECONDITIONS_VIOLATED; }
  *p = o->marker;
  return SL_RESULT_SUCCESS;
}
static SLresult p_SetPositionUpdatePeriod(SLPlayItf self, SLmillisecond ms) { if (!ms) return SL_RESULT_PARAMETER_INVALID; SELF(self)->period = ms; return SL_RESULT_SUCCESS; }
static SLresult p_GetPositionUpdatePeriod(SLPlayItf self, SLmillisecond *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->period; return SL_RESULT_SUCCESS; }
static const struct SLPlayItf_ play_vt = { p_SetPlayState, p_GetPlayState, p_GetDuration, p_GetPosition, p_RegisterCallback, p_SetCallbackEventsMask,
    p_GetCallbackEventsMask, p_SetMarkerPosition, p_ClearMarkerPosition, p_GetMarkerPosition, p_SetPositionUpdatePeriod, p_GetPositionUpdatePeriod };

// ---- buffer queue (SLBufferQueueItf and SLAndroidSimpleBufferQueueItf: the same functions)
static SLresult q_Enqueue(SLAndroidSimpleBufferQueueItf self, const void *buf, SLuint32 size) {
  SLObj *o = SELF(self);
  if (!buf || !size) return SL_RESULT_PARAMETER_INVALID;
  alock();
  if (o->qn >= o->qcap) { aunlock(); return SL_RESULT_BUFFER_INSUFFICIENT; }
  SLuint32 t = (o->qhead + o->qn) % SLQ;
  o->q[t].p = buf; o->q[t].size = size;
  o->qn++;
  achanged();
  aunlock();
  return SL_RESULT_SUCCESS;
}
static SLresult q_Clear(SLAndroidSimpleBufferQueueItf self) {
  SLObj *o = SELF(self);
  alock();
  o->qn = 0; o->qpos = 0; o->qgen++;
  if (o->src == SRC_DECODE) o->qindex = 0;
  achanged();
  aunlock();
  if (o->src == SRC_PCM && o->out.track && o->pstate != SL_PLAYSTATE_PLAYING) aop(o->out.track, 4, 0, 0);
  return SL_RESULT_SUCCESS;
}
static SLresult q_GetState(SLAndroidSimpleBufferQueueItf self, SLAndroidSimpleBufferQueueState *s) {
  SLObj *o = SELF(self);
  if (!s) return SL_RESULT_PARAMETER_INVALID;
  alock();
  s->count = o->qn; s->index = o->qindex;
  aunlock();
  return SL_RESULT_SUCCESS;
}
static SLresult q_RegisterCallback(SLAndroidSimpleBufferQueueItf self, slAndroidSimpleBufferQueueCallback cb, void *ctx) {
  SLObj *o = SELF(self);
  if (o->kind == K_PLAYER && o->pstate != SL_PLAYSTATE_STOPPED) return SL_RESULT_PRECONDITIONS_VIOLATED;
  alock();
  o->bcb = cb; o->bctx = ctx;
  aunlock();
  return SL_RESULT_SUCCESS;
}
static const struct SLAndroidSimpleBufferQueueItf_ bq_vt = { q_Enqueue, q_Clear, q_GetState, q_RegisterCallback };

// ---- volume, mute and solo
static SLresult v_SetVolumeLevel(SLVolumeItf self, SLmillibel l) { SLObj *o = SELF(self); if (l > 0) return SL_RESULT_PARAMETER_INVALID; o->level = l; apply_volume(o); return SL_RESULT_SUCCESS; }
static SLresult v_GetVolumeLevel(SLVolumeItf self, SLmillibel *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->level; return SL_RESULT_SUCCESS; }
static SLresult v_GetMaxVolumeLevel(SLVolumeItf self, SLmillibel *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = 0; return SL_RESULT_SUCCESS; }
static SLresult v_SetMute(SLVolumeItf self, SLboolean m) { SLObj *o = SELF(self); o->mute = m != 0; apply_volume(o); return SL_RESULT_SUCCESS; }
static SLresult v_GetMute(SLVolumeItf self, SLboolean *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->mute; return SL_RESULT_SUCCESS; }
static SLresult v_EnableStereoPosition(SLVolumeItf self, SLboolean e) { SLObj *o = SELF(self); o->stereo = e != 0; apply_volume(o); return SL_RESULT_SUCCESS; }
static SLresult v_IsEnabledStereoPosition(SLVolumeItf self, SLboolean *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->stereo; return SL_RESULT_SUCCESS; }
static SLresult v_SetStereoPosition(SLVolumeItf self, SLpermille pos) {
  SLObj *o = SELF(self);
  if (pos < -1000 || pos > 1000) return SL_RESULT_PARAMETER_INVALID;
  o->pan = pos; apply_volume(o);
  return SL_RESULT_SUCCESS;
}
static SLresult v_GetStereoPosition(SLVolumeItf self, SLpermille *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->pan; return SL_RESULT_SUCCESS; }
static const struct SLVolumeItf_ volume_vt = { v_SetVolumeLevel, v_GetVolumeLevel, v_GetMaxVolumeLevel, v_SetMute, v_GetMute, v_EnableStereoPosition,
    v_IsEnabledStereoPosition, v_SetStereoPosition, v_GetStereoPosition };
static int channels_of(SLObj *o) { return o->src == SRC_PCM ? o->ch : o->src == SRC_MEDIA ? 2 : o->dec_ch; }
static SLresult ms_SetChannelMute(SLMuteSoloItf self, SLuint8 c, SLboolean m) {
  SLObj *o = SELF(self);
  if (c >= channels_of(o) || c > 1) return SL_RESULT_PARAMETER_INVALID;
  o->chmute[c] = m != 0; apply_volume(o);
  return SL_RESULT_SUCCESS;
}
static SLresult ms_GetChannelMute(SLMuteSoloItf self, SLuint8 c, SLboolean *p) { if (!p || c > 1) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->chmute[c]; return SL_RESULT_SUCCESS; }
static SLresult ms_SetChannelSolo(SLMuteSoloItf self, SLuint8 c, SLboolean s) {
  SLObj *o = SELF(self);
  if (c >= channels_of(o) || c > 1) return SL_RESULT_PARAMETER_INVALID;
  o->chsolo[c] = s != 0; apply_volume(o);
  return SL_RESULT_SUCCESS;
}
static SLresult ms_GetChannelSolo(SLMuteSoloItf self, SLuint8 c, SLboolean *p) { if (!p || c > 1) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->chsolo[c]; return SL_RESULT_SUCCESS; }
static SLresult ms_GetNumChannels(SLMuteSoloItf self, SLuint8 *p) {
  SLObj *o = SELF(self);
  if (!p) return SL_RESULT_PARAMETER_INVALID;
  int c = channels_of(o);
  if (c <= 0) return SL_RESULT_PRECONDITIONS_VIOLATED;
  *p = (SLuint8)c;
  return SL_RESULT_SUCCESS;
}
static const struct SLMuteSoloItf_ mutesolo_vt = { ms_SetChannelMute, ms_GetChannelMute, ms_SetChannelSolo, ms_GetChannelSolo, ms_GetNumChannels };

// ---- seek (players of files)
static SLresult s_SetPosition(SLSeekItf self, SLmillisecond pos, SLuint32 mode) {
  SLObj *o = SELF(self);
  if (mode != SL_SEEKMODE_FAST && mode != SL_SEEKMODE_ACCURATE) return SL_RESULT_PARAMETER_INVALID;
  if (o->src == SRC_MEDIA && o->media) aop(o->media, 34, pos, 0);
  else if (o->src == SRC_DECODE) return SL_RESULT_FEATURE_UNSUPPORTED;
  return SL_RESULT_SUCCESS;
}
static SLresult s_SetLoop(SLSeekItf self, SLboolean on, SLmillisecond start, SLmillisecond end) {
  SLObj *o = SELF(self);
  if (on && (start != 0 || end != SL_TIME_UNKNOWN)) return SL_RESULT_FEATURE_UNSUPPORTED;   /* whole-file loops, as Android */
  o->looping = on != 0; o->loop_start = start; o->loop_end = end;
  if (o->media && o->src == SRC_MEDIA) aop(o->media, 37, o->looping, 0);
  return SL_RESULT_SUCCESS;
}
static SLresult s_GetLoop(SLSeekItf self, SLboolean *on, SLmillisecond *start, SLmillisecond *end) {
  SLObj *o = SELF(self);
  if (!on || !start || !end) return SL_RESULT_PARAMETER_INVALID;
  *on = o->looping; *start = o->looping ? o->loop_start : 0; *end = o->looping ? o->loop_end : SL_TIME_UNKNOWN;
  return SL_RESULT_SUCCESS;
}
static const struct SLSeekItf_ seek_vt = { s_SetPosition, s_SetLoop, s_GetLoop };

// ---- prefetch status
static SLresult f_GetPrefetchStatus(SLPrefetchStatusItf self, SLuint32 *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->fstatus; return SL_RESULT_SUCCESS; }
static SLresult f_GetFillLevel(SLPrefetchStatusItf self, SLpermille *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->ffill; return SL_RESULT_SUCCESS; }
static SLresult f_RegisterCallback(SLPrefetchStatusItf self, slPrefetchCallback cb, void *ctx) { SLObj *o = SELF(self); o->fcb = cb; o->fctx = ctx; return SL_RESULT_SUCCESS; }
static SLresult f_SetCallbackEventsMask(SLPrefetchStatusItf self, SLuint32 m) { SELF(self)->fmask = m; return SL_RESULT_SUCCESS; }
static SLresult f_GetCallbackEventsMask(SLPrefetchStatusItf self, SLuint32 *m) { if (!m) return SL_RESULT_PARAMETER_INVALID; *m = SELF(self)->fmask; return SL_RESULT_SUCCESS; }
static SLresult f_SetFillUpdatePeriod(SLPrefetchStatusItf self, SLpermille p) { if (!p || p > 1000) return SL_RESULT_PARAMETER_INVALID; return SL_RESULT_SUCCESS; }
static SLresult f_GetFillUpdatePeriod(SLPrefetchStatusItf self, SLpermille *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = 100; return SL_RESULT_SUCCESS; }
static const struct SLPrefetchStatusItf_ prefetch_vt = { f_GetPrefetchStatus, f_GetFillLevel, f_RegisterCallback, f_SetCallbackEventsMask,
    f_GetCallbackEventsMask, f_SetFillUpdatePeriod, f_GetFillUpdatePeriod };

// ---- record
static SLresult r_SetRecordState(SLRecordItf self, SLuint32 st) {
  SLObj *o = SELF(self);
  if (st != SL_RECORDSTATE_STOPPED && st != SL_RECORDSTATE_PAUSED && st != SL_RECORDSTATE_RECORDING) return SL_RESULT_PARAMETER_INVALID;
  if (st == SL_RECORDSTATE_RECORDING && o->in.rec && aop(o->in.rec, 21, 0, 0) < 0) return SL_RESULT_CONTENT_UNSUPPORTED;
  if (st != SL_RECORDSTATE_RECORDING && o->in.rec) aop(o->in.rec, 22, 0, 0);
  alock();
  o->pstate = st;
  if (st == SL_RECORDSTATE_STOPPED) { o->frames = 0; o->limit_done = 0; o->marker_done = 0; o->lastpos = 0; }
  achanged();
  aunlock();
  return SL_RESULT_SUCCESS;
}
static SLresult r_GetRecordState(SLRecordItf self, SLuint32 *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->pstate; return SL_RESULT_SUCCESS; }
static SLresult r_SetDurationLimit(SLRecordItf self, SLmillisecond ms) { SLObj *o = SELF(self); o->limit = ms; o->limit_done = 0; return SL_RESULT_SUCCESS; }
static SLresult r_GetPosition(SLRecordItf self, SLmillisecond *p) {
  SLObj *o = SELF(self);
  if (!p) return SL_RESULT_PARAMETER_INVALID;
  *p = (SLmillisecond)(o->rate ? o->frames * 1000 / o->rate : 0);
  return SL_RESULT_SUCCESS;
}
static SLresult r_RegisterCallback(SLRecordItf self, slRecordCallback cb, void *ctx) { SLObj *o = SELF(self); o->rcb = cb; o->rctx = ctx; return SL_RESULT_SUCCESS; }
static SLresult r_SetCallbackEventsMask(SLRecordItf self, SLuint32 m) { SELF(self)->rmask = m; return SL_RESULT_SUCCESS; }
static SLresult r_GetCallbackEventsMask(SLRecordItf self, SLuint32 *m) { if (!m) return SL_RESULT_PARAMETER_INVALID; *m = SELF(self)->rmask; return SL_RESULT_SUCCESS; }
static SLresult r_SetMarkerPosition(SLRecordItf self, SLmillisecond ms) { SLObj *o = SELF(self); o->marker = ms; o->marker_on = 1; o->marker_done = 0; return SL_RESULT_SUCCESS; }
static SLresult r_ClearMarkerPosition(SLRecordItf self) { SELF(self)->marker_on = 0; return SL_RESULT_SUCCESS; }
static SLresult r_GetMarkerPosition(SLRecordItf self, SLmillisecond *p) {
  SLObj *o = SELF(self);
  if (!p) return SL_RESULT_PARAMETER_INVALID;
  if (!o->marker_on) return SL_RESULT_PRECONDITIONS_VIOLATED;
  *p = o->marker;
  return SL_RESULT_SUCCESS;
}
static SLresult r_SetPositionUpdatePeriod(SLRecordItf self, SLmillisecond ms) { if (!ms) return SL_RESULT_PARAMETER_INVALID; SELF(self)->period = ms; return SL_RESULT_SUCCESS; }
static SLresult r_GetPositionUpdatePeriod(SLRecordItf self, SLmillisecond *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->period; return SL_RESULT_SUCCESS; }
static const struct SLRecordItf_ record_vt = { r_SetRecordState, r_GetRecordState, r_SetDurationLimit, r_GetPosition, r_RegisterCallback,
    r_SetCallbackEventsMask, r_GetCallbackEventsMask, r_SetMarkerPosition, r_ClearMarkerPosition, r_GetMarkerPosition, r_SetPositionUpdatePeriod,
    r_GetPositionUpdatePeriod };

// ---- Android configuration: stream type, recording preset, performance mode (before Realize); the routing proxy
static SLresult c_SetConfiguration(SLAndroidConfigurationItf self, const SLchar *key, const void *value, SLuint32 size) {
  SLObj *o = SELF(self);
  if (!key || !value || size < sizeof(SLuint32)) return SL_RESULT_PARAMETER_INVALID;
  if (o->state != SL_OBJECT_STATE_UNREALIZED) return SL_RESULT_PRECONDITIONS_VIOLATED;
  SLuint32 v = *(const SLuint32 *)value;
  if (!strcmp((const char *)key, (const char *)SL_ANDROID_KEY_STREAM_TYPE) && o->kind == K_PLAYER) o->stream_type = (SLint32)v;
  else if (!strcmp((const char *)key, (const char *)SL_ANDROID_KEY_RECORDING_PRESET) && o->kind == K_RECORDER) o->rec_preset = v;
  else if (!strcmp((const char *)key, (const char *)SL_ANDROID_KEY_PERFORMANCE_MODE)) o->perf = v;
  else return SL_RESULT_PARAMETER_INVALID;
  return SL_RESULT_SUCCESS;
}
static SLresult c_GetConfiguration(SLAndroidConfigurationItf self, const SLchar *key, SLuint32 *size, void *value) {
  SLObj *o = SELF(self);
  if (!key || !size) return SL_RESULT_PARAMETER_INVALID;
  SLuint32 v;
  if (!strcmp((const char *)key, (const char *)SL_ANDROID_KEY_STREAM_TYPE)) v = (SLuint32)o->stream_type;
  else if (!strcmp((const char *)key, (const char *)SL_ANDROID_KEY_RECORDING_PRESET)) v = o->rec_preset;
  else if (!strcmp((const char *)key, (const char *)SL_ANDROID_KEY_PERFORMANCE_MODE)) v = o->perf;
  else return SL_RESULT_PARAMETER_INVALID;
  if (!value) { *size = sizeof v; return SL_RESULT_SUCCESS; }
  if (*size < sizeof v) return SL_RESULT_BUFFER_INSUFFICIENT;
  memcpy(value, &v, sizeof v);
  *size = sizeof v;
  return SL_RESULT_SUCCESS;
}
static SLresult c_AcquireJavaProxy(SLAndroidConfigurationItf self, SLuint32 type, jobject *p) {
  SLObj *o = SELF(self);
  if (!p || type != SL_ANDROID_JAVA_PROXY_ROUTING) return SL_RESULT_PARAMETER_INVALID;
  jobject t = o->out.track ? o->out.track : o->in.rec;   /* (AudioTrack and AudioRecord are its AudioRouting) */
  if (!t || o->state != SL_OBJECT_STATE_REALIZED) return SL_RESULT_PRECONDITIONS_VIOLATED;
  *p = (*jenv)->NewGlobalRef(jenv, t);
  return SL_RESULT_SUCCESS;
}
static SLresult c_ReleaseJavaProxy(SLAndroidConfigurationItf self, SLuint32 type) { return type == SL_ANDROID_JAVA_PROXY_ROUTING ? SL_RESULT_SUCCESS : SL_RESULT_PARAMETER_INVALID; }
static const struct SLAndroidConfigurationItf_ config_vt = { c_SetConfiguration, c_GetConfiguration, c_AcquireJavaProxy, c_ReleaseJavaProxy };

// ---- output mix, dynamic interfaces
static SLresult m_GetDestinationOutputDeviceIDs(SLOutputMixItf self, SLint32 *n, SLuint32 *ids) {
  if (!n) return SL_RESULT_PARAMETER_INVALID;
  if (ids && *n >= 1) ids[0] = SL_DEFAULTDEVICEID_AUDIOOUTPUT;
  *n = 1;
  return SL_RESULT_SUCCESS;
}
static SLresult m_RegisterDeviceChangeCallback(SLOutputMixItf self, slMixDeviceChangeCallback cb, void *ctx) { return SL_RESULT_SUCCESS; }
static SLresult m_ReRoute(SLOutputMixItf self, SLint32 n, SLuint32 *ids) { return SL_RESULT_FEATURE_UNSUPPORTED; }
static const struct SLOutputMixItf_ mix_vt = { m_GetDestinationOutputDeviceIDs, m_RegisterDeviceChangeCallback, m_ReRoute };
static SLresult d_AddInterface(SLDynamicInterfaceManagementItf self, const SLInterfaceID iid, SLboolean async) {
  SLObj *o = SELF(self);
  int i = iid_index(iid);
  SLresult r = i >= 0 && (supported(o->kind, o->src) & BIT(i)) ? SL_RESULT_SUCCESS : SL_RESULT_FEATURE_UNSUPPORTED;
  if (r == SL_RESULT_SUCCESS) { if (o->has & BIT(i)) r = SL_RESULT_PRECONDITIONS_VIOLATED; else o->has |= BIT(i); }
  if (async && o->dcb) { o->dcb(self, o->dctx, SL_DYNAMIC_ITF_EVENT_ASYNC_TERMINATION, r, iid); return SL_RESULT_SUCCESS; }
  return r;
}
static SLresult d_RemoveInterface(SLDynamicInterfaceManagementItf self, const SLInterfaceID iid) {
  SLObj *o = SELF(self);
  int i = iid_index(iid);
  if (i < 0 || !(o->has & BIT(i)) || (o->implicit & BIT(i))) return SL_RESULT_PRECONDITIONS_VIOLATED;
  o->has &= ~BIT(i);
  return SL_RESULT_SUCCESS;
}
static SLresult d_ResumeInterface(SLDynamicInterfaceManagementItf self, const SLInterfaceID iid, SLboolean async) { return SL_RESULT_PRECONDITIONS_VIOLATED; }
static SLresult d_RegisterCallback(SLDynamicInterfaceManagementItf self, slDynamicInterfaceManagementCallback cb, void *ctx) { SLObj *o = SELF(self); o->dcb = cb; o->dctx = ctx; return SL_RESULT_SUCCESS; }
static const struct SLDynamicInterfaceManagementItf_ dim_vt = { d_AddInterface, d_RemoveInterface, d_ResumeInterface, d_RegisterCallback };

// ---- effect send, playback rate, reverbs (their settings kept)
static SLresult es_EnableEffectSend(SLEffectSendItf self, const void *fx, SLboolean on, SLmillibel level) { SLObj *o = SELF(self); o->send_on = on != 0; o->send_level = level; return SL_RESULT_SUCCESS; }
static SLresult es_IsEnabled(SLEffectSendItf self, const void *fx, SLboolean *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->send_on; return SL_RESULT_SUCCESS; }
static SLresult es_SetDirectLevel(SLEffectSendItf self, SLmillibel l) { SELF(self)->direct = l; return SL_RESULT_SUCCESS; }
static SLresult es_GetDirectLevel(SLEffectSendItf self, SLmillibel *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->direct; return SL_RESULT_SUCCESS; }
static SLresult es_SetSendLevel(SLEffectSendItf self, const void *fx, SLmillibel l) { SELF(self)->send_level = l; return SL_RESULT_SUCCESS; }
static SLresult es_GetSendLevel(SLEffectSendItf self, const void *fx, SLmillibel *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->send_level; return SL_RESULT_SUCCESS; }
static const struct SLEffectSendItf_ send_vt = { es_EnableEffectSend, es_IsEnabled, es_SetDirectLevel, es_GetDirectLevel, es_SetSendLevel, es_GetSendLevel };
static SLresult pr_SetRate(SLPlaybackRateItf self, SLpermille r) { if (r != 1000) return SL_RESULT_FEATURE_UNSUPPORTED; SELF(self)->prate = r; return SL_RESULT_SUCCESS; }
static SLresult pr_GetRate(SLPlaybackRateItf self, SLpermille *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->prate; return SL_RESULT_SUCCESS; }
static SLresult pr_SetPropertyConstraints(SLPlaybackRateItf self, SLuint32 c) { return SL_RESULT_SUCCESS; }
static SLresult pr_GetProperties(SLPlaybackRateItf self, SLuint32 *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SL_RATEPROP_NOPITCHCORAUDIO; return SL_RESULT_SUCCESS; }
static SLresult pr_GetCapabilitiesOfRate(SLPlaybackRateItf self, SLpermille r, SLuint32 *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = r == 1000 ? SL_RATEPROP_NOPITCHCORAUDIO : 0; return SL_RESULT_SUCCESS; }
static SLresult pr_GetRateRange(SLPlaybackRateItf self, SLuint8 i, SLpermille *min, SLpermille *max, SLpermille *step, SLuint32 *caps) {
  if (i != 0) return SL_RESULT_PARAMETER_INVALID;
  if (min) *min = 1000;
  if (max) *max = 1000;
  if (step) *step = 0;
  if (caps) *caps = SL_RATEPROP_NOPITCHCORAUDIO;
  return SL_RESULT_SUCCESS;
}
static const struct SLPlaybackRateItf_ rate_vt = { pr_SetRate, pr_GetRate, pr_SetPropertyConstraints, pr_GetProperties, pr_GetCapabilitiesOfRate, pr_GetRateRange };
#define REV(Name, field, T) \
  static SLresult rv_Set##Name(SLEnvironmentalReverbItf self, T v) { SELF(self)->rev.field = v; return SL_RESULT_SUCCESS; } \
  static SLresult rv_Get##Name(SLEnvironmentalReverbItf self, T *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->rev.field; return SL_RESULT_SUCCESS; }
REV(RoomLevel, roomLevel, SLmillibel) REV(RoomHFLevel, roomHFLevel, SLmillibel) REV(DecayTime, decayTime, SLmillisecond)
REV(DecayHFRatio, decayHFRatio, SLpermille) REV(ReflectionsLevel, reflectionsLevel, SLmillibel) REV(ReflectionsDelay, reflectionsDelay, SLmillisecond)
REV(ReverbLevel, reverbLevel, SLmillibel) REV(ReverbDelay, reverbDelay, SLmillisecond) REV(Diffusion, diffusion, SLpermille) REV(Density, density, SLpermille)
#undef REV
static SLresult rv_SetProps(SLEnvironmentalReverbItf self, const SLEnvironmentalReverbSettings *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; SELF(self)->rev = *p; return SL_RESULT_SUCCESS; }
static SLresult rv_GetProps(SLEnvironmentalReverbItf self, SLEnvironmentalReverbSettings *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->rev; return SL_RESULT_SUCCESS; }
static const struct SLEnvironmentalReverbItf_ envrev_vt = { rv_SetRoomLevel, rv_GetRoomLevel, rv_SetRoomHFLevel, rv_GetRoomHFLevel, rv_SetDecayTime,
    rv_GetDecayTime, rv_SetDecayHFRatio, rv_GetDecayHFRatio, rv_SetReflectionsLevel, rv_GetReflectionsLevel, rv_SetReflectionsDelay, rv_GetReflectionsDelay,
    rv_SetReverbLevel, rv_GetReverbLevel, rv_SetReverbDelay, rv_GetReverbDelay, rv_SetDiffusion, rv_GetDiffusion, rv_SetDensity, rv_GetDensity,
    rv_SetProps, rv_GetProps };
static SLresult ps_SetPreset(SLPresetReverbItf self, SLuint16 p) { if (p > SL_REVERBPRESET_PLATE) return SL_RESULT_PARAMETER_INVALID; SELF(self)->preset = p; return SL_RESULT_SUCCESS; }
static SLresult ps_GetPreset(SLPresetReverbItf self, SLuint16 *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SELF(self)->preset; return SL_RESULT_SUCCESS; }
static const struct SLPresetReverbItf_ presetrev_vt = { ps_SetPreset, ps_GetPreset };

// ---- metadata: a decoding player's PCM format (Android's keys)
static const char *const META_KEYS[] = {ANDROID_KEY_PCMFORMAT_NUMCHANNELS, ANDROID_KEY_PCMFORMAT_SAMPLERATE, ANDROID_KEY_PCMFORMAT_BITSPERSAMPLE,
    ANDROID_KEY_PCMFORMAT_CONTAINERSIZE, ANDROID_KEY_PCMFORMAT_CHANNELMASK, ANDROID_KEY_PCMFORMAT_ENDIANNESS};
#define NMETA 6
static SLuint32 meta_value(SLObj *o, SLuint32 i) {
  int ch = o->src == SRC_DECODE ? o->dec_ch : o->ch, rate = o->src == SRC_DECODE ? o->dec_rate : o->rate;
  switch (i) {
    case 0: return (SLuint32)ch;
    case 1: return (SLuint32)rate;
    case 2: case 3: return 16;
    case 4: return ch == 1 ? SL_SPEAKER_FRONT_CENTER : SL_SPEAKER_FRONT_LEFT | SL_SPEAKER_FRONT_RIGHT;
    default: return SL_BYTEORDER_LITTLEENDIAN;
  }
}
static SLresult md_GetItemCount(SLMetadataExtractionItf self, SLuint32 *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = NMETA; return SL_RESULT_SUCCESS; }
static SLresult md_GetKeySize(SLMetadataExtractionItf self, SLuint32 i, SLuint32 *p) {
  if (!p || i >= NMETA) return SL_RESULT_PARAMETER_INVALID;
  *p = (SLuint32)(sizeof(SLMetadataInfo) + strlen(META_KEYS[i]));
  return SL_RESULT_SUCCESS;
}
static SLresult md_GetKey(SLMetadataExtractionItf self, SLuint32 i, SLuint32 size, SLMetadataInfo *k) {
  if (!k || i >= NMETA) return SL_RESULT_PARAMETER_INVALID;
  SLuint32 n = (SLuint32)strlen(META_KEYS[i]) + 1;
  if (size < sizeof(SLMetadataInfo) - 1 + n) return SL_RESULT_BUFFER_INSUFFICIENT;
  k->size = n; k->encoding = SL_CHARACTERENCODING_ASCII;
  memset(k->langCountry, 0, sizeof k->langCountry);
  memcpy(k->data, META_KEYS[i], n);
  return SL_RESULT_SUCCESS;
}
static SLresult md_GetValueSize(SLMetadataExtractionItf self, SLuint32 i, SLuint32 *p) {
  if (!p || i >= NMETA) return SL_RESULT_PARAMETER_INVALID;
  *p = (SLuint32)(sizeof(SLMetadataInfo) - 1 + sizeof(SLuint32));
  return SL_RESULT_SUCCESS;
}
static SLresult md_GetValue(SLMetadataExtractionItf self, SLuint32 i, SLuint32 size, SLMetadataInfo *v) {
  if (!v || i >= NMETA) return SL_RESULT_PARAMETER_INVALID;
  if (size < sizeof(SLMetadataInfo) - 1 + sizeof(SLuint32)) return SL_RESULT_BUFFER_INSUFFICIENT;
  SLuint32 x = meta_value(SELF(self), i);
  v->size = sizeof x; v->encoding = SL_CHARACTERENCODING_BINARY;
  memset(v->langCountry, 0, sizeof v->langCountry);
  memcpy(v->data, &x, sizeof x);
  return SL_RESULT_SUCCESS;
}
static SLresult md_AddKeyFilter(SLMetadataExtractionItf self, SLuint32 ks, const void *k, SLuint32 ke, const SLchar *lc, SLuint32 ve, SLuint8 m) { return SL_RESULT_SUCCESS; }
static SLresult md_ClearKeyFilter(SLMetadataExtractionItf self) { return SL_RESULT_SUCCESS; }
static const struct SLMetadataExtractionItf_ meta_vt = { md_GetItemCount, md_GetKeySize, md_GetKey, md_GetValueSize, md_GetValue, md_AddKeyFilter, md_ClearKeyFilter };

// ---- engine capabilities, audio devices
static SLresult ec_QuerySupportedProfiles(SLEngineCapabilitiesItf self, SLuint16 *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SL_PROFILES_PHONE; return SL_RESULT_SUCCESS; }
static SLresult ec_QueryAvailableVoices(SLEngineCapabilitiesItf self, SLuint16 type, SLint16 *max, SLboolean *abs, SLint16 *free_) {
  if (type != SL_VOICETYPE_2D_AUDIO) { if (max) *max = 0; if (abs) *abs = SL_BOOLEAN_TRUE; if (free_) *free_ = 0; return SL_RESULT_SUCCESS; }
  if (max) *max = 32;
  if (abs) *abs = SL_BOOLEAN_FALSE;
  if (free_) *free_ = 32;
  return SL_RESULT_SUCCESS;
}
static SLresult ec_QueryNumberOfMIDISynthesizers(SLEngineCapabilitiesItf self, SLint16 *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = 0; return SL_RESULT_SUCCESS; }
static SLresult ec_QueryAPIVersion(SLEngineCapabilitiesItf self, SLint16 *ma, SLint16 *mi, SLint16 *st) {
  if (!ma || !mi || !st) return SL_RESULT_PARAMETER_INVALID;
  *ma = 1; *mi = 0; *st = 1;
  return SL_RESULT_SUCCESS;
}
static SLresult ec_QueryLEDCapabilities(SLEngineCapabilitiesItf self, SLuint32 *i, SLuint32 *id, SLLEDDescriptor *d) { if (i && !id && !d) { *i = 0; return SL_RESULT_SUCCESS; } return SL_RESULT_PARAMETER_INVALID; }
static SLresult ec_QueryVibraCapabilities(SLEngineCapabilitiesItf self, SLuint32 *i, SLuint32 *id, SLVibraDescriptor *d) { if (i && !id && !d) { *i = 0; return SL_RESULT_SUCCESS; } return SL_RESULT_PARAMETER_INVALID; }
static SLresult ec_IsThreadSafe(SLEngineCapabilitiesItf self, SLboolean *p) { if (!p) return SL_RESULT_PARAMETER_INVALID; *p = SL_BOOLEAN_TRUE; return SL_RESULT_SUCCESS; }
static const struct SLEngineCapabilitiesItf_ caps_vt = { ec_QuerySupportedProfiles, ec_QueryAvailableVoices, ec_QueryNumberOfMIDISynthesizers,
    ec_QueryAPIVersion, ec_QueryLEDCapabilities, ec_QueryVibraCapabilities, ec_IsThreadSafe };
static SLresult dc_devices(SLint32 *n, SLuint32 *ids, SLuint32 id) { if (!n) return SL_RESULT_PARAMETER_INVALID; if (ids && *n >= 1) ids[0] = id; *n = 1; return SL_RESULT_SUCCESS; }
static SLresult dc_GetAvailableAudioInputs(SLAudioIODeviceCapabilitiesItf self, SLint32 *n, SLuint32 *ids) { return dc_devices(n, ids, SL_DEFAULTDEVICEID_AUDIOINPUT); }
static SLresult dc_QueryAudioInputCapabilities(SLAudioIODeviceCapabilitiesItf self, SLuint32 id, SLAudioInputDescriptor *d) { return SL_RESULT_FEATURE_UNSUPPORTED; }
static SLresult dc_RegisterAvailableAudioInputsChangedCallback(SLAudioIODeviceCapabilitiesItf self, slAvailableAudioInputsChangedCallback cb, void *ctx) { return SL_RESULT_SUCCESS; }
static SLresult dc_GetAvailableAudioOutputs(SLAudioIODeviceCapabilitiesItf self, SLint32 *n, SLuint32 *ids) { return dc_devices(n, ids, SL_DEFAULTDEVICEID_AUDIOOUTPUT); }
static SLresult dc_QueryAudioOutputCapabilities(SLAudioIODeviceCapabilitiesItf self, SLuint32 id, SLAudioOutputDescriptor *d) { return SL_RESULT_FEATURE_UNSUPPORTED; }
static SLresult dc_RegisterAvailableAudioOutputsChangedCallback(SLAudioIODeviceCapabilitiesItf self, slAvailableAudioOutputsChangedCallback cb, void *ctx) { return SL_RESULT_SUCCESS; }
static SLresult dc_RegisterDefaultDeviceIDMapChangedCallback(SLAudioIODeviceCapabilitiesItf self, slDefaultDeviceIDMapChangedCallback cb, void *ctx) { return SL_RESULT_SUCCESS; }
static SLresult dc_GetAssociatedAudioInputs(SLAudioIODeviceCapabilitiesItf self, SLuint32 id, SLint32 *n, SLuint32 *ids) { if (!n) return SL_RESULT_PARAMETER_INVALID; *n = 0; return SL_RESULT_SUCCESS; }
static SLresult dc_GetAssociatedAudioOutputs(SLAudioIODeviceCapabilitiesItf self, SLuint32 id, SLint32 *n, SLuint32 *ids) { if (!n) return SL_RESULT_PARAMETER_INVALID; *n = 0; return SL_RESULT_SUCCESS; }
static SLresult dc_GetDefaultAudioDevices(SLAudioIODeviceCapabilitiesItf self, SLuint32 def, SLint32 *n, SLuint32 *ids) { return dc_devices(n, ids, def); }
static SLresult dc_QuerySampleFormatsSupported(SLAudioIODeviceCapabilitiesItf self, SLuint32 id, SLmilliHertz rate, SLint32 *f, SLint32 *n) {
  if (!n) return SL_RESULT_PARAMETER_INVALID;
  if (f && *n >= 1) f[0] = SL_PCMSAMPLEFORMAT_FIXED_16;
  *n = 1;
  return SL_RESULT_SUCCESS;
}
static const struct SLAudioIODeviceCapabilitiesItf_ devcaps_vt = { dc_GetAvailableAudioInputs, dc_QueryAudioInputCapabilities,
    dc_RegisterAvailableAudioInputsChangedCallback, dc_GetAvailableAudioOutputs, dc_QueryAudioOutputCapabilities,
    dc_RegisterAvailableAudioOutputsChangedCallback, dc_RegisterDefaultDeviceIDMapChangedCallback, dc_GetAssociatedAudioInputs,
    dc_GetAssociatedAudioOutputs, dc_GetDefaultAudioDevices, dc_QuerySampleFormatsSupported };

// ==================================================================================================== AAudio
typedef struct {
  int32_t device, rate, ch, sharing, dir, capacity, perf, usage, content, preset, session, cbframes, policy, spat;
  aaudio_format_t format;
  aaudio_channel_mask_t mask;
  bool privacy, spatialized;
  AAudioStream_dataCallback dcb; void *dctx;
  AAudioStream_errorCallback ecb; void *ectx;
} Builder;
struct AAudioStreamStruct {
  Builder b;
  aaudio_stream_state_t state;
  Out out; In in;
  int fmt;                         /* the app's sample format (PCM_*) */
  int64_t written, read;           /* frames */
  int32_t bufsize, burst;
  pthread_t thread; int thread_on, quit;
  int16_t *pcm; int pcmcap;        /* 16-bit conversion buffer */
  uint8_t *cb; int cbcap;          /* the data callback's buffer */
};
static int fmt_of(aaudio_format_t f) {
  return f == AAUDIO_FORMAT_PCM_FLOAT ? PCM_F32 : f == AAUDIO_FORMAT_PCM_I24_PACKED ? PCM_S24 : f == AAUDIO_FORMAT_PCM_I32 ? PCM_S32 : PCM_S16;
}
static int16_t *pcm_buf(AAudioStream *s, int frames) {
  int need = frames * 2;
  if (need > s->pcmcap) { int16_t *p = realloc(s->pcm, (size_t)need * sizeof(int16_t)); if (!p) return 0; s->pcm = p; s->pcmcap = need; }
  return s->pcm;
}
static void set_state(AAudioStream *s, aaudio_stream_state_t st) { alock(); s->state = st; achanged(); aunlock(); }

EXPORT const char *AAudio_convertResultToText(aaudio_result_t r) {
  switch (r) {
    case AAUDIO_OK: return "AAUDIO_OK";
    case AAUDIO_ERROR_DISCONNECTED: return "AAUDIO_ERROR_DISCONNECTED";
    case AAUDIO_ERROR_ILLEGAL_ARGUMENT: return "AAUDIO_ERROR_ILLEGAL_ARGUMENT";
    case AAUDIO_ERROR_INTERNAL: return "AAUDIO_ERROR_INTERNAL";
    case AAUDIO_ERROR_INVALID_STATE: return "AAUDIO_ERROR_INVALID_STATE";
    case AAUDIO_ERROR_INVALID_HANDLE: return "AAUDIO_ERROR_INVALID_HANDLE";
    case AAUDIO_ERROR_UNIMPLEMENTED: return "AAUDIO_ERROR_UNIMPLEMENTED";
    case AAUDIO_ERROR_UNAVAILABLE: return "AAUDIO_ERROR_UNAVAILABLE";
    case AAUDIO_ERROR_NO_FREE_HANDLES: return "AAUDIO_ERROR_NO_FREE_HANDLES";
    case AAUDIO_ERROR_NO_MEMORY: return "AAUDIO_ERROR_NO_MEMORY";
    case AAUDIO_ERROR_NULL: return "AAUDIO_ERROR_NULL";
    case AAUDIO_ERROR_TIMEOUT: return "AAUDIO_ERROR_TIMEOUT";
    case AAUDIO_ERROR_WOULD_BLOCK: return "AAUDIO_ERROR_WOULD_BLOCK";
    case AAUDIO_ERROR_INVALID_FORMAT: return "AAUDIO_ERROR_INVALID_FORMAT";
    case AAUDIO_ERROR_OUT_OF_RANGE: return "AAUDIO_ERROR_OUT_OF_RANGE";
    case AAUDIO_ERROR_NO_SERVICE: return "AAUDIO_ERROR_NO_SERVICE";
    case AAUDIO_ERROR_INVALID_RATE: return "AAUDIO_ERROR_INVALID_RATE";
    default: return "Unrecognized AAudio error.";
  }
}
EXPORT const char *AAudio_convertStreamStateToText(aaudio_stream_state_t s) {
  static const char *const names[] = {"AAUDIO_STREAM_STATE_UNINITIALIZED", "AAUDIO_STREAM_STATE_UNKNOWN", "AAUDIO_STREAM_STATE_OPEN",
      "AAUDIO_STREAM_STATE_STARTING", "AAUDIO_STREAM_STATE_STARTED", "AAUDIO_STREAM_STATE_PAUSING", "AAUDIO_STREAM_STATE_PAUSED",
      "AAUDIO_STREAM_STATE_FLUSHING", "AAUDIO_STREAM_STATE_FLUSHED", "AAUDIO_STREAM_STATE_STOPPING", "AAUDIO_STREAM_STATE_STOPPED",
      "AAUDIO_STREAM_STATE_CLOSING", "AAUDIO_STREAM_STATE_CLOSED", "AAUDIO_STREAM_STATE_DISCONNECTED"};
  return s >= 0 && s < (int)(sizeof names / sizeof names[0]) ? names[s] : "Unrecognized AAudio state.";
}

// ---- builder
EXPORT aaudio_result_t AAudio_createStreamBuilder(AAudioStreamBuilder **out) {
  if (!out) return AAUDIO_ERROR_NULL;
  Builder *b = calloc(1, sizeof *b);
  if (!b) return AAUDIO_ERROR_NO_MEMORY;
  b->device = AAUDIO_UNSPECIFIED; b->dir = AAUDIO_DIRECTION_OUTPUT; b->sharing = AAUDIO_SHARING_MODE_SHARED;
  b->perf = AAUDIO_PERFORMANCE_MODE_NONE; b->usage = AAUDIO_USAGE_MEDIA; b->content = AAUDIO_CONTENT_TYPE_MUSIC;
  b->preset = AAUDIO_INPUT_PRESET_VOICE_RECOGNITION; b->session = AAUDIO_SESSION_ID_NONE; b->policy = AAUDIO_ALLOW_CAPTURE_BY_ALL;
  b->spat = AAUDIO_SPATIALIZATION_BEHAVIOR_AUTO;
  *out = (AAudioStreamBuilder *)b;
  return AAUDIO_OK;
}
#define BSET(Name, field, T) EXPORT void AAudioStreamBuilder_set##Name(AAudioStreamBuilder *b, T v) { if (b) ((Builder *)b)->field = v; }
BSET(DeviceId, device, int32_t) BSET(SampleRate, rate, int32_t) BSET(ChannelCount, ch, int32_t) BSET(SamplesPerFrame, ch, int32_t)
BSET(Format, format, aaudio_format_t) BSET(SharingMode, sharing, aaudio_sharing_mode_t) BSET(Direction, dir, aaudio_direction_t)
BSET(BufferCapacityInFrames, capacity, int32_t) BSET(PerformanceMode, perf, aaudio_performance_mode_t) BSET(Usage, usage, aaudio_usage_t)
BSET(ContentType, content, aaudio_content_type_t) BSET(SpatializationBehavior, spat, aaudio_spatialization_behavior_t)
BSET(IsContentSpatialized, spatialized, bool) BSET(InputPreset, preset, aaudio_input_preset_t)
BSET(AllowedCapturePolicy, policy, aaudio_allowed_capture_policy_t) BSET(SessionId, session, aaudio_session_id_t)
BSET(PrivacySensitive, privacy, bool) BSET(FramesPerDataCallback, cbframes, int32_t)
#undef BSET
EXPORT void AAudioStreamBuilder_setChannelMask(AAudioStreamBuilder *b, aaudio_channel_mask_t m) {
  if (!b) return;
  ((Builder *)b)->mask = m;
  int n = 0;
  for (uint32_t x = (uint32_t)m & 0x7FFFFFFF; x; x &= x - 1) n++;
  if (n) ((Builder *)b)->ch = n;
}
EXPORT void AAudioStreamBuilder_setPackageName(AAudioStreamBuilder *b, const char *n) {}
EXPORT void AAudioStreamBuilder_setAttributionTag(AAudioStreamBuilder *b, const char *t) {}
EXPORT void AAudioStreamBuilder_setDataCallback(AAudioStreamBuilder *b, AAudioStream_dataCallback cb, void *ctx) { if (b) { ((Builder *)b)->dcb = cb; ((Builder *)b)->dctx = ctx; } }
EXPORT void AAudioStreamBuilder_setErrorCallback(AAudioStreamBuilder *b, AAudioStream_errorCallback cb, void *ctx) { if (b) { ((Builder *)b)->ecb = cb; ((Builder *)b)->ectx = ctx; } }
EXPORT aaudio_result_t AAudioStreamBuilder_delete(AAudioStreamBuilder *b) { free(b); return AAUDIO_OK; }

// ---- the callback threads
static void *aaudio_out_thread(void *arg) {   /* the app's data callback fills, the track plays (paced by its writes) */
  AAudioStream *s = arg;
  int bs = pcm_bytes(s->fmt) * s->b.ch;
  alock();
  while (!s->quit) {
    if (s->state != AAUDIO_STREAM_STATE_STARTED) { pthread_cond_wait(&AC, &AM); continue; }
    aunlock();
    int n = s->b.cbframes > 0 ? s->b.cbframes : s->burst;
    if (n * bs > s->cbcap) { uint8_t *p = realloc(s->cb, (size_t)n * bs); if (p) { s->cb = p; s->cbcap = n * bs; } }
    int16_t *pcm = pcm_buf(s, n);
    aaudio_data_callback_result_t r = s->cb && pcm && n * bs <= s->cbcap ? s->b.dcb(s, s->b.dctx, s->cb, n) : AAUDIO_CALLBACK_RESULT_STOP;
    if (r == AAUDIO_CALLBACK_RESULT_CONTINUE) {
      pcm_to16(s->cb, s->fmt, 0, s->b.ch, n, pcm);
      out_write16(&s->out, pcm, n, 1);
      alock();
      s->written += n;
      continue;
    }
    aop(s->out.track, 12, 0, 0);   /* stop: what was written plays out */
    alock();
    if (s->state == AAUDIO_STREAM_STATE_STARTED) { s->state = AAUDIO_STREAM_STATE_STOPPED; achanged(); }
  }
  aunlock();
  return 0;
}
static void *aaudio_in_thread(void *arg) {   /* recorded PCM to the app's data callback, a callback's worth at a time */
  AAudioStream *s = arg;
  int bs = pcm_bytes(s->fmt) * s->b.ch, got = 0;
  alock();
  while (!s->quit) {
    if (s->state != AAUDIO_STREAM_STATE_STARTED) { pthread_cond_wait(&AC, &AM); got = 0; continue; }
    aunlock();
    int n = s->b.cbframes > 0 ? s->b.cbframes : s->burst;
    if (n * bs > s->cbcap) { uint8_t *p = realloc(s->cb, (size_t)n * bs); if (p) { s->cb = p; s->cbcap = n * bs; } }
    int16_t *pcm = pcm_buf(s, n);
    int k = pcm && s->cb && n * bs <= s->cbcap ? in_read16(&s->in, pcm, n - got) : 0;
    if (k > 0) { pcm_from16(pcm, s->in.ch, k, s->cb + (size_t)got * bs, s->fmt, s->b.ch); got += k; }
    aaudio_data_callback_result_t r = AAUDIO_CALLBACK_RESULT_CONTINUE;
    if (got >= n) { got = 0; r = s->b.dcb(s, s->b.dctx, s->cb, n); }
    else if (k <= 0) sleep_ms(5);
    alock();
    if (k > 0) s->read += k;
    if (r != AAUDIO_CALLBACK_RESULT_CONTINUE && s->state == AAUDIO_STREAM_STATE_STARTED) { s->state = AAUDIO_STREAM_STATE_STOPPED; achanged(); aunlock(); aop(s->in.rec, 22, 0, 0); alock(); }
  }
  aunlock();
  return 0;
}

EXPORT aaudio_result_t AAudioStreamBuilder_openStream(AAudioStreamBuilder *builder, AAudioStream **out) {
  if (!builder || !out) return AAUDIO_ERROR_NULL;
  *out = 0;
  Builder *b = (Builder *)builder;
  if (b->dir != AAUDIO_DIRECTION_OUTPUT && b->dir != AAUDIO_DIRECTION_INPUT) return AAUDIO_ERROR_ILLEGAL_ARGUMENT;
  if (b->format != AAUDIO_FORMAT_UNSPECIFIED && b->format != AAUDIO_FORMAT_PCM_I16 && b->format != AAUDIO_FORMAT_PCM_FLOAT
      && b->format != AAUDIO_FORMAT_PCM_I24_PACKED && b->format != AAUDIO_FORMAT_PCM_I32) return AAUDIO_ERROR_INVALID_FORMAT;
  if (b->rate != AAUDIO_UNSPECIFIED && (b->rate < 8000 || b->rate > 192000)) return AAUDIO_ERROR_INVALID_RATE;
  if (b->ch < 0 || b->ch > 8) return AAUDIO_ERROR_OUT_OF_RANGE;
  AAudioStream *s = calloc(1, sizeof *s);
  if (!s) return AAUDIO_ERROR_NO_MEMORY;
  s->b = *b;
  if (!s->b.rate) s->b.rate = device_rate();
  if (!s->b.ch) s->b.ch = b->dir == AAUDIO_DIRECTION_INPUT ? 1 : 2;
  if (!s->b.format) s->b.format = b->dir == AAUDIO_DIRECTION_INPUT ? AAUDIO_FORMAT_PCM_I16 : AAUDIO_FORMAT_PCM_FLOAT;
  s->b.sharing = AAUDIO_SHARING_MODE_SHARED;   /* (no exclusive streams in a browser) */
  s->b.device = 1;
  s->fmt = fmt_of(s->b.format);
  s->burst = s->b.perf == AAUDIO_PERFORMANCE_MODE_LOW_LATENCY ? device_burst() : device_burst() * 2;
  int cap = b->capacity > 0 ? b->capacity : s->burst * 8;
  if (cap < s->burst * 2) cap = s->burst * 2;
  s->b.capacity = cap;
  int r = b->dir == AAUDIO_DIRECTION_OUTPUT ? out_open(&s->out, s->b.rate, s->b.ch, cap, s->b.usage, s->b.content)
      : in_open(&s->in, s->b.rate, s->b.ch, cap, s->b.preset == AAUDIO_INPUT_PRESET_CAMCORDER ? 5 : s->b.preset == AAUDIO_INPUT_PRESET_VOICE_RECOGNITION ? 6
          : s->b.preset == AAUDIO_INPUT_PRESET_VOICE_COMMUNICATION ? 7 : s->b.preset == AAUDIO_INPUT_PRESET_UNPROCESSED ? 9 : 1);
  if (r) { free(s); return b->dir == AAUDIO_DIRECTION_INPUT ? AAUDIO_ERROR_UNAVAILABLE : AAUDIO_ERROR_INVALID_FORMAT; }
  if (b->dir == AAUDIO_DIRECTION_OUTPUT) {
    s->bufsize = aop(s->out.track, 10, s->burst * 2, 0);
    if (s->bufsize <= 0) s->bufsize = s->burst * 2;
  } else s->bufsize = cap;
  s->state = AAUDIO_STREAM_STATE_OPEN;
  if (s->b.dcb) s->thread_on = pthread_create(&s->thread, 0, b->dir == AAUDIO_DIRECTION_OUTPUT ? aaudio_out_thread : aaudio_in_thread, s) == 0;
  *out = s;
  return AAUDIO_OK;
}

// ---- stream control
static aaudio_result_t release_stream(AAudioStream *s) {
  if (!s) return AAUDIO_ERROR_NULL;
  alock();
  if (s->state == AAUDIO_STREAM_STATE_CLOSED) { aunlock(); return AAUDIO_OK; }
  s->quit = 1; s->state = AAUDIO_STREAM_STATE_CLOSING;
  achanged();
  aunlock();
  if (s->thread_on && s->thread != pthread_self()) { pthread_join(s->thread, 0); s->thread_on = 0; }
  out_close(&s->out);
  in_close(&s->in);
  set_state(s, AAUDIO_STREAM_STATE_CLOSED);
  return AAUDIO_OK;
}
EXPORT aaudio_result_t AAudioStream_release(AAudioStream *s) { return release_stream(s); }
EXPORT aaudio_result_t AAudioStream_close(AAudioStream *s) {
  aaudio_result_t r = release_stream(s);
  if (r == AAUDIO_OK && !s->thread_on) { free(s->pcm); free(s->cb); free(s); }
  return r;
}
EXPORT aaudio_result_t AAudioStream_requestStart(AAudioStream *s) {
  if (!s) return AAUDIO_ERROR_NULL;
  if (s->state == AAUDIO_STREAM_STATE_CLOSED || s->state == AAUDIO_STREAM_STATE_CLOSING) return AAUDIO_ERROR_INVALID_STATE;
  if (s->b.dir == AAUDIO_DIRECTION_OUTPUT) aop(s->out.track, 1, 0, 0);
  else if (aop(s->in.rec, 21, 0, 0) < 0) return AAUDIO_ERROR_UNAVAILABLE;
  set_state(s, AAUDIO_STREAM_STATE_STARTED);
  return AAUDIO_OK;
}
EXPORT aaudio_result_t AAudioStream_requestPause(AAudioStream *s) {
  if (!s) return AAUDIO_ERROR_NULL;
  if (s->b.dir == AAUDIO_DIRECTION_INPUT) return AAUDIO_ERROR_UNIMPLEMENTED;
  if (s->state != AAUDIO_STREAM_STATE_STARTED && s->state != AAUDIO_STREAM_STATE_STARTING && s->state != AAUDIO_STREAM_STATE_PAUSED) return AAUDIO_ERROR_INVALID_STATE;
  aop(s->out.track, 2, 0, 0);
  set_state(s, AAUDIO_STREAM_STATE_PAUSED);
  return AAUDIO_OK;
}
EXPORT aaudio_result_t AAudioStream_requestFlush(AAudioStream *s) {
  if (!s) return AAUDIO_ERROR_NULL;
  if (s->b.dir == AAUDIO_DIRECTION_INPUT) return AAUDIO_ERROR_UNIMPLEMENTED;
  if (s->state != AAUDIO_STREAM_STATE_PAUSED && s->state != AAUDIO_STREAM_STATE_OPEN && s->state != AAUDIO_STREAM_STATE_STOPPED
      && s->state != AAUDIO_STREAM_STATE_FLUSHED) return AAUDIO_ERROR_INVALID_STATE;
  aop(s->out.track, 4, 0, 0);
  alock();
  s->out.base = out_head(&s->out);
  s->state = AAUDIO_STREAM_STATE_FLUSHED;
  achanged();
  aunlock();
  return AAUDIO_OK;
}
EXPORT aaudio_result_t AAudioStream_requestStop(AAudioStream *s) {
  if (!s) return AAUDIO_ERROR_NULL;
  if (s->state == AAUDIO_STREAM_STATE_CLOSED || s->state == AAUDIO_STREAM_STATE_CLOSING) return AAUDIO_ERROR_INVALID_STATE;
  if (s->b.dir == AAUDIO_DIRECTION_OUTPUT) aop(s->out.track, 12, 0, 0); else aop(s->in.rec, 22, 0, 0);
  set_state(s, AAUDIO_STREAM_STATE_STOPPED);
  return AAUDIO_OK;
}
EXPORT aaudio_stream_state_t AAudioStream_getState(AAudioStream *s) { return s ? s->state : AAUDIO_STREAM_STATE_UNKNOWN; }
EXPORT aaudio_result_t AAudioStream_waitForStateChange(AAudioStream *s, aaudio_stream_state_t from, aaudio_stream_state_t *next, int64_t timeout) {
  if (!s) return AAUDIO_ERROR_NULL;
  int64_t end = now_ns() + (timeout > 0 ? timeout : 0);
  alock();
  while (s->state == from && now_ns() < end) await_ns(end - now_ns());
  aaudio_stream_state_t st = s->state;
  aunlock();
  if (next) *next = st;
  return st == from ? AAUDIO_ERROR_TIMEOUT : AAUDIO_OK;
}
EXPORT aaudio_result_t AAudioStream_write(AAudioStream *s, const void *buf, int32_t frames, int64_t timeout) {
  if (!s || !buf) return AAUDIO_ERROR_NULL;
  if (s->b.dir != AAUDIO_DIRECTION_OUTPUT || s->b.dcb) return AAUDIO_ERROR_UNAVAILABLE;
  if (s->state == AAUDIO_STREAM_STATE_CLOSED || s->state == AAUDIO_STREAM_STATE_CLOSING) return AAUDIO_ERROR_INVALID_STATE;
  if (frames < 0) return AAUDIO_ERROR_ILLEGAL_ARGUMENT;
  int bs = pcm_bytes(s->fmt) * s->b.ch, done = 0;
  while (done < frames) {
    int n = frames - done > CHUNK ? CHUNK : frames - done;
    int16_t *pcm = pcm_buf(s, n);
    if (!pcm) return AAUDIO_ERROR_NO_MEMORY;
    pcm_to16((const uint8_t *)buf + (size_t)done * bs, s->fmt, 0, s->b.ch, n, pcm);
    int w = out_write16(&s->out, pcm, n, timeout != 0);
    if (w < 0) return done ? done : AAUDIO_ERROR_INTERNAL;
    done += w;
    if (w < n) break;   /* the buffer is full (a write that doesn't wait) */
  }
  alock();
  s->written += done;
  aunlock();
  return done;
}
EXPORT aaudio_result_t AAudioStream_read(AAudioStream *s, void *buf, int32_t frames, int64_t timeout) {
  if (!s || !buf) return AAUDIO_ERROR_NULL;
  if (s->b.dir != AAUDIO_DIRECTION_INPUT || s->b.dcb) return AAUDIO_ERROR_UNAVAILABLE;
  if (s->state == AAUDIO_STREAM_STATE_CLOSED || s->state == AAUDIO_STREAM_STATE_CLOSING) return AAUDIO_ERROR_INVALID_STATE;
  if (frames < 0) return AAUDIO_ERROR_ILLEGAL_ARGUMENT;
  int bs = pcm_bytes(s->fmt) * s->b.ch, done = 0;
  int64_t end = now_ns() + (timeout > 0 ? timeout : 0);
  while (done < frames) {
    int n = frames - done > CHUNK ? CHUNK : frames - done;
    int16_t *pcm = pcm_buf(s, n);
    if (!pcm) return AAUDIO_ERROR_NO_MEMORY;
    int k = in_read16(&s->in, pcm, n);
    if (k > 0) { pcm_from16(pcm, s->in.ch, k, (uint8_t *)buf + (size_t)done * bs, s->fmt, s->b.ch); done += k; continue; }
    if (now_ns() >= end || s->state != AAUDIO_STREAM_STATE_STARTED) break;
    sleep_ms(5);
  }
  alock();
  s->read += done;
  aunlock();
  return done;
}

// ---- properties
EXPORT aaudio_result_t AAudioStream_setBufferSizeInFrames(AAudioStream *s, int32_t n) {
  if (!s) return AAUDIO_ERROR_NULL;
  if (s->b.dir != AAUDIO_DIRECTION_OUTPUT) return s->bufsize;
  if (n < s->burst) n = s->burst;
  if (n > s->b.capacity) n = s->b.capacity;
  int r = aop(s->out.track, 10, n, 0);
  s->bufsize = r > 0 ? r : n;
  return s->bufsize;
}
EXPORT int32_t AAudioStream_getBufferSizeInFrames(AAudioStream *s) { return s ? s->bufsize : AAUDIO_ERROR_NULL; }
EXPORT int32_t AAudioStream_getFramesPerBurst(AAudioStream *s) { return s ? s->burst : AAUDIO_ERROR_NULL; }
EXPORT int32_t AAudioStream_getBufferCapacityInFrames(AAudioStream *s) { return s ? s->b.capacity : AAUDIO_ERROR_NULL; }
EXPORT int32_t AAudioStream_getFramesPerDataCallback(AAudioStream *s) { return s ? (s->b.cbframes > 0 ? s->b.cbframes : AAUDIO_UNSPECIFIED) : AAUDIO_ERROR_NULL; }
EXPORT int32_t AAudioStream_getXRunCount(AAudioStream *s) { if (!s) return AAUDIO_ERROR_NULL; int r = s->out.track ? aop(s->out.track, 8, 0, 0) : 0; return r > 0 ? r : 0; }
EXPORT int32_t AAudioStream_getSampleRate(AAudioStream *s) { return s ? s->b.rate : AAUDIO_ERROR_NULL; }
EXPORT int32_t AAudioStream_getHardwareSampleRate(AAudioStream *s) { return s ? device_rate() : AAUDIO_ERROR_NULL; }
EXPORT int32_t AAudioStream_getChannelCount(AAudioStream *s) { return s ? s->b.ch : AAUDIO_ERROR_NULL; }
EXPORT int32_t AAudioStream_getHardwareChannelCount(AAudioStream *s) { return s ? (s->b.dir == AAUDIO_DIRECTION_OUTPUT ? s->out.ch : s->in.ch) : AAUDIO_ERROR_NULL; }
EXPORT int32_t AAudioStream_getSamplesPerFrame(AAudioStream *s) { return s ? s->b.ch : AAUDIO_ERROR_NULL; }
EXPORT int32_t AAudioStream_getDeviceId(AAudioStream *s) { return s ? s->b.device : AAUDIO_ERROR_NULL; }
EXPORT aaudio_format_t AAudioStream_getFormat(AAudioStream *s) { return s ? s->b.format : AAUDIO_FORMAT_INVALID; }
EXPORT aaudio_format_t AAudioStream_getHardwareFormat(AAudioStream *s) { return s ? AAUDIO_FORMAT_PCM_I16 : AAUDIO_FORMAT_INVALID; }
EXPORT aaudio_sharing_mode_t AAudioStream_getSharingMode(AAudioStream *s) { return s ? s->b.sharing : AAUDIO_ERROR_NULL; }
EXPORT aaudio_performance_mode_t AAudioStream_getPerformanceMode(AAudioStream *s) { return s ? s->b.perf : AAUDIO_ERROR_NULL; }
EXPORT aaudio_direction_t AAudioStream_getDirection(AAudioStream *s) { return s ? s->b.dir : AAUDIO_ERROR_NULL; }
EXPORT int64_t AAudioStream_getFramesWritten(AAudioStream *s) {
  if (!s) return AAUDIO_ERROR_NULL;
  if (s->b.dir == AAUDIO_DIRECTION_OUTPUT) return s->written;
  return s->read;   /* (what the device has captured and handed over) */
}
EXPORT int64_t AAudioStream_getFramesRead(AAudioStream *s) {
  if (!s) return AAUDIO_ERROR_NULL;
  if (s->b.dir == AAUDIO_DIRECTION_INPUT) return s->read;
  int64_t h = out_head(&s->out) - s->out.base;
  return h < 0 ? 0 : h > s->written ? s->written : h;
}
EXPORT aaudio_session_id_t AAudioStream_getSessionId(AAudioStream *s) { return s ? s->b.session : AAUDIO_SESSION_ID_NONE; }
EXPORT aaudio_result_t AAudioStream_getTimestamp(AAudioStream *s, clockid_t clock, int64_t *pos, int64_t *ns) {
  if (!s || !pos || !ns) return AAUDIO_ERROR_NULL;
  if (s->state != AAUDIO_STREAM_STATE_STARTED) return AAUDIO_ERROR_INVALID_STATE;
  int64_t p = AAudioStream_getFramesRead(s);
  if (p <= 0) return AAUDIO_ERROR_INVALID_STATE;
  *pos = p;
  struct timespec t;
  clock_gettime(clock, &t);
  *ns = (int64_t)t.tv_sec * 1000000000LL + t.tv_nsec;
  return AAUDIO_OK;
}
EXPORT aaudio_usage_t AAudioStream_getUsage(AAudioStream *s) { return s ? s->b.usage : AAUDIO_ERROR_NULL; }
EXPORT aaudio_content_type_t AAudioStream_getContentType(AAudioStream *s) { return s ? s->b.content : AAUDIO_ERROR_NULL; }
EXPORT aaudio_spatialization_behavior_t AAudioStream_getSpatializationBehavior(AAudioStream *s) { return s ? s->b.spat : AAUDIO_ERROR_NULL; }
EXPORT bool AAudioStream_isContentSpatialized(AAudioStream *s) { return s && s->b.spatialized; }
EXPORT aaudio_input_preset_t AAudioStream_getInputPreset(AAudioStream *s) { return s ? s->b.preset : AAUDIO_ERROR_NULL; }
EXPORT aaudio_allowed_capture_policy_t AAudioStream_getAllowedCapturePolicy(AAudioStream *s) { return s ? s->b.policy : AAUDIO_ERROR_NULL; }
EXPORT bool AAudioStream_isPrivacySensitive(AAudioStream *s) { return s && s->b.privacy; }
EXPORT aaudio_channel_mask_t AAudioStream_getChannelMask(AAudioStream *s) {
  if (!s) return AAUDIO_CHANNEL_INVALID;
  if (s->b.mask) return s->b.mask;
  return s->b.ch == 1 ? AAUDIO_CHANNEL_MONO : s->b.ch == 2 ? AAUDIO_CHANNEL_STEREO : AAUDIO_CHANNEL_INVALID;
}
