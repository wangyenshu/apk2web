package android.renderscript;

/** (deprecated) How a script samples an allocation: filtering and wrapping (kept for scripts; intrinsics do not sample). */
@Deprecated
public class Sampler extends BaseObj {
  public enum Value {
    NEAREST(0), LINEAR(1), LINEAR_MIP_LINEAR(2), LINEAR_MIP_NEAREST(5), WRAP(3), CLAMP(4), MIRRORED_REPEAT(6);
    int mID;
    Value(int id) { mID = id; }
  }
  Value mMin, mMag, mWrapS, mWrapT, mWrapR;
  float mAniso;
  Sampler(RenderScript rs) { super(rs); }
  public Value getMinification() { return mMin; }
  public Value getMagnification() { return mMag; }
  public Value getWrapS() { return mWrapS; }
  public Value getWrapT() { return mWrapT; }
  public float getAnisotropy() { return mAniso; }

  private static Sampler preset(RenderScript rs, String key, Value min, Value mag, Value wrap) {
    rs.validate();
    Sampler s = rs.mSamplers.get(key);
    if (s == null) {
      Builder b = new Builder(rs);
      b.setMinification(min);
      b.setMagnification(mag);
      b.setWrapS(wrap);
      b.setWrapT(wrap);
      s = b.create();
      rs.mSamplers.put(key, s);
    }
    return s;
  }
  public static Sampler CLAMP_NEAREST(RenderScript rs) { return preset(rs, "CN", Value.NEAREST, Value.NEAREST, Value.CLAMP); }
  public static Sampler CLAMP_LINEAR(RenderScript rs) { return preset(rs, "CL", Value.LINEAR, Value.LINEAR, Value.CLAMP); }
  public static Sampler CLAMP_LINEAR_MIP_LINEAR(RenderScript rs) { return preset(rs, "CLM", Value.LINEAR_MIP_LINEAR, Value.LINEAR, Value.CLAMP); }
  public static Sampler WRAP_NEAREST(RenderScript rs) { return preset(rs, "WN", Value.NEAREST, Value.NEAREST, Value.WRAP); }
  public static Sampler WRAP_LINEAR(RenderScript rs) { return preset(rs, "WL", Value.LINEAR, Value.LINEAR, Value.WRAP); }
  public static Sampler WRAP_LINEAR_MIP_LINEAR(RenderScript rs) { return preset(rs, "WLM", Value.LINEAR_MIP_LINEAR, Value.LINEAR, Value.WRAP); }
  public static Sampler MIRRORED_REPEAT_NEAREST(RenderScript rs) { return preset(rs, "MN", Value.NEAREST, Value.NEAREST, Value.MIRRORED_REPEAT); }
  public static Sampler MIRRORED_REPEAT_LINEAR(RenderScript rs) { return preset(rs, "ML", Value.LINEAR, Value.LINEAR, Value.MIRRORED_REPEAT); }
  public static Sampler MIRRORED_REPEAT_LINEAR_MIP_LINEAR(RenderScript rs) {
    return preset(rs, "MLM", Value.LINEAR_MIP_LINEAR, Value.LINEAR, Value.MIRRORED_REPEAT);
  }

  public static class Builder {
    RenderScript mRS;
    Value mMin = Value.NEAREST, mMag = Value.NEAREST, mWrapS = Value.WRAP, mWrapT = Value.WRAP, mWrapR = Value.WRAP;
    float mAniso = 1.0f;
    public Builder(RenderScript rs) { mRS = rs; }
    public void setMinification(Value v) {
      if (v == Value.NEAREST || v == Value.LINEAR || v == Value.LINEAR_MIP_LINEAR || v == Value.LINEAR_MIP_NEAREST) mMin = v;
      else throw new IllegalArgumentException("Invalid value");
    }
    public void setMagnification(Value v) {
      if (v == Value.NEAREST || v == Value.LINEAR) mMag = v;
      else throw new IllegalArgumentException("Invalid value");
    }
    public void setWrapS(Value v) {
      if (v == Value.WRAP || v == Value.CLAMP || v == Value.MIRRORED_REPEAT) mWrapS = v;
      else throw new IllegalArgumentException("Invalid value");
    }
    public void setWrapT(Value v) {
      if (v == Value.WRAP || v == Value.CLAMP || v == Value.MIRRORED_REPEAT) mWrapT = v;
      else throw new IllegalArgumentException("Invalid value");
    }
    public void setAnisotropy(float v) {
      if (v >= 0.0f) mAniso = v;
      else throw new IllegalArgumentException("Invalid value");
    }
    public Sampler create() {
      mRS.validate();
      Sampler s = new Sampler(mRS);
      s.mMin = mMin; s.mMag = mMag; s.mWrapS = mWrapS; s.mWrapT = mWrapT; s.mWrapR = mWrapR; s.mAniso = mAniso;
      return s;
    }
  }
}
