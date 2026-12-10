package com.a2w.jnitest;

import android.media.AudioFormat;
import android.media.AudioTrack;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.BassBoost;
import android.media.audiofx.DynamicsProcessing;
import android.media.audiofx.EnvironmentalReverb;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.media.audiofx.PresetReverb;
import android.media.audiofx.Virtualizer;
import android.media.audiofx.Visualizer;

/** android.media.audiofx: the effects, their parameters and control, auxiliary sends, the visualizer. */
final class EffectChecks {
  private EffectChecks() {}

  static void run(final MainActivity t) {
    try {
      final StringBuilder b = new StringBuilder();
      StringBuilder names = new StringBuilder();
      for (AudioEffect.Descriptor d : AudioEffect.queryEffects()) names.append(d.name).append('|');
      boolean query = names.indexOf("Equalizer|") >= 0 && names.indexOf("Auxiliary Preset Reverb|") >= 0
          && names.indexOf("Dynamics Processing|") >= 0 && names.indexOf("Visualizer|") >= 0;
      java.util.UUID id = java.util.UUID.fromString("0bed4300-ddd6-11db-8f34-0002a5d5c51b");
      query &= id.toString().equals("0bed4300-ddd6-11db-8f34-0002a5d5c51b") && id.version() == 1 && id.node() == 0x0002a5d5c51bL
          && AudioEffect.EFFECT_TYPE_EQUALIZER.equals(id);
      b.append(query ? "query " : "query? " + names + ' ' + id + ' ');

      final AudioTrack track = new AudioTrack.Builder()
          .setAudioFormat(new AudioFormat.Builder().setSampleRate(44100).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
          .setBufferSizeInBytes(8192).build();
      final int session = track.getAudioSessionId();

      // the equalizer: bands, presets, quantized levels, control between handles (change events carry the value as set)
      final Equalizer eq = new Equalizer(0, session);
      final Equalizer eq2 = new Equalizer(-1, session);
      final int[] heard = {0, 0};
      eq2.setParameterListener((effect, status, param1, param2, value) -> {
        if (param1 == Equalizer.PARAM_BAND_LEVEL && param2 == 2) heard[0] = value;
      });
      eq.setControlStatusListener((effect, control) -> { if (!control) heard[1] = 1; });
      eq.setBandLevel((short) 2, (short) 640);
      short[] range = eq.getBandLevelRange();
      boolean denied = false;
      try { eq2.setBandLevel((short) 0, (short) 100); } catch (UnsupportedOperationException e) { denied = true; }
      boolean eqOk = eq.getNumberOfBands() == 5 && range[0] == -1500 && range[1] == 1500 && eq.getCenterFreq((short) 0) == 60000
          && eq.getBand(1000000) == 2 && eq.getBandFreqRange((short) 4)[1] == 20000000 && eq.getNumberOfPresets() == 10
          && "Heavy Metal".equals(eq.getPresetName((short) 5)) && eq.getBandLevel((short) 2) == 600 && eq.getCurrentPreset() == -1
          && eq.hasControl() && !eq2.hasControl() && denied && eq2.getBandLevel((short) 2) == 600;
      eq.usePreset((short) 1);
      Equalizer.Settings es = eq.getProperties();
      eqOk &= es.curPreset == 1 && es.bandLevels[0] == 500 && es.bandLevels[2] == -200;
      b.append(eqOk ? "eq " : "eq? " + eq.getBandLevel((short) 2) + "," + eq.getCurrentPreset() + "," + es + ' ');

      eq.setEnabled(true);
      final Equalizer eq3 = new Equalizer(5, session);   // a higher priority takes control
      boolean takeover = eq3.hasControl() && !eq.hasControl() && eq3.getEnabled();

      // the bass boost, virtualizer, loudness enhancer
      BassBoost bass = new BassBoost(0, session);
      bass.setStrength((short) 500);
      Virtualizer virt = new Virtualizer(0, session);
      boolean binaural = virt.canVirtualize(AudioFormat.CHANNEL_OUT_STEREO, Virtualizer.VIRTUALIZATION_MODE_BINAURAL);
      boolean transaural = virt.canVirtualize(AudioFormat.CHANNEL_OUT_STEREO, Virtualizer.VIRTUALIZATION_MODE_TRANSAURAL);
      virt.setEnabled(true);
      int modeAuto = virt.getVirtualizationMode();
      boolean forced = virt.forceVirtualizationMode(Virtualizer.VIRTUALIZATION_MODE_BINAURAL);
      int modeForced = virt.getVirtualizationMode();
      LoudnessEnhancer loud = new LoudnessEnhancer(session);
      loud.setTargetGain(300);
      boolean others = bass.getStrengthSupported() && bass.getRoundedStrength() == 500 && binaural && !transaural
          && modeAuto == Virtualizer.VIRTUALIZATION_MODE_OFF && forced && modeForced == Virtualizer.VIRTUALIZATION_MODE_BINAURAL
          && loud.getTargetGain() == 300f;
      b.append(others && takeover ? "fx " : "fx? " + takeover + bass.getRoundedStrength() + binaural + transaural + modeAuto + forced
          + modeForced + loud.getTargetGain() + ' ');

      // reverbs: environmental defaults, an auxiliary preset reverb the track sends to
      EnvironmentalReverb env = new EnvironmentalReverb(0, session);
      PresetReverb reverb = new PresetReverb(0, 0);
      reverb.setPreset(PresetReverb.PRESET_LARGEHALL);
      int attach = track.attachAuxEffect(reverb.getId());
      int send = track.setAuxEffectSendLevel(0.5f);
      int attachInsert = track.attachAuxEffect(eq.getId());
      int attachNone = track.attachAuxEffect(424242);
      boolean reverbs = env.getDecayTime() == 1490 && env.getDensity() == 1000 && env.getRoomLevel() == -6000
          && reverb.getPreset() == PresetReverb.PRESET_LARGEHALL
          && AudioEffect.EFFECT_AUXILIARY.equals(reverb.getDescriptor().connectMode) && attach == AudioTrack.SUCCESS
          && send == AudioTrack.SUCCESS && attachInsert == AudioTrack.ERROR_BAD_VALUE && attachNone == AudioTrack.ERROR_BAD_VALUE;
      env.setDecayTime(9000);
      reverbs &= env.getDecayTime() == 7000;
      b.append(reverbs ? "reverb " : "reverb? " + env.getDecayTime() + "," + attach + "," + attachInsert + "," + attachNone + ' ');

      // dynamics processing: the engine's architecture and channels
      DynamicsProcessing.Config cfg = new DynamicsProcessing.Config.Builder(DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
          2, true, 3, true, 2, false, 0, true).build();
      DynamicsProcessing dp = new DynamicsProcessing(0, session, cfg);
      dp.setInputGainAllChannelsTo(-3f);
      DynamicsProcessing.EqBand band = new DynamicsProcessing.EqBand(true, 1000f, 6f);
      dp.setPreEqBandAllChannelsTo(1, band);
      DynamicsProcessing.Limiter lim = dp.getLimiterByChannelIndex(1);
      boolean dyn = dp.getChannelCount() == 2 && dp.getInputGainByChannelIndex(1) == -3f
          && dp.getPreEqBandByChannelIndex(0, 1).getGain() == 6f && dp.getPreEqByChannelIndex(1).getBandCount() == 3
          && dp.getMbcByChannelIndex(0).getBandCount() == 2 && lim.isInUse() && dp.getConfig().getPreferredFrameDuration() > 0;
      b.append(dyn ? "dp " : "dp? " + dp.getInputGainByChannelIndex(1) + "," + dp.getPreEqBandByChannelIndex(0, 1) + ' ');

      // the visualizer
      final Visualizer vis = new Visualizer(session);
      int sizeRes = vis.setCaptureSize(256);
      vis.setMeasurementMode(Visualizer.MEASUREMENT_MODE_PEAK_RMS);
      final int[] captures = {0};
      vis.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
        @Override public void onWaveFormDataCapture(Visualizer v, byte[] waveform, int samplingRate) { captures[0]++; }
        @Override public void onFftDataCapture(Visualizer v, byte[] fft, int samplingRate) {}
      }, Visualizer.getMaxCaptureRate(), true, true);
      vis.setEnabled(true);
      byte[] wave = new byte[256];
      int waveRes = vis.getWaveForm(wave);
      int[] sizes = Visualizer.getCaptureSizeRange();
      boolean sizeLocked = false;
      try { vis.setCaptureSize(512); } catch (IllegalStateException e) { sizeLocked = true; }
      boolean visOk = sizeRes == Visualizer.SUCCESS && vis.getCaptureSize() == 256 && vis.getSamplingRate() >= 8000000 && waveRes == Visualizer.SUCCESS
          && sizes[0] == 128 && sizes[1] == 1024 && sizeLocked;
      b.append(visOk ? "vis" : "vis? " + sizeRes + "," + vis.getSamplingRate() + "," + waveRes);

      final boolean ok = query && eqOk && others && takeover && reverbs && dyn && visOk;
      final AudioEffect[] all = {eq, eq2, eq3, bass, virt, loud, env, reverb, dp};
      new android.os.Handler().postDelayed(() -> {
        Visualizer.MeasurementPeakRms m = new Visualizer.MeasurementPeakRms();
        int measured = vis.getMeasurementPeakRms(m);
        boolean events = heard[0] == 640 && heard[1] == 1 && captures[0] > 0 && measured == Visualizer.SUCCESS && m.mPeak <= 0;
        for (AudioEffect e : all) e.release();
        vis.release();
        track.release();
        t.check("audio effects: queryEffects, Equalizer (bands, presets, control, change events), BassBoost, Virtualizer, LoudnessEnhancer, "
            + "reverbs and auxiliary sends, DynamicsProcessing, Visualizer (capture, measurement)", ok && events,
            b + " events " + heard[0] + "," + heard[1] + "," + captures[0] + "," + measured + "," + m.mPeak);
      }, 600);
    } catch (Throwable e) { t.check("audio effects", false, String.valueOf(e)); android.util.Log.e("JNITEST", "effects", e); }
  }
}
