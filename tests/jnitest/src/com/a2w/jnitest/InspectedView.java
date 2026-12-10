package com.a2w.jnitest;

import android.content.Context;
import android.view.View;
import android.view.inspector.InspectionCompanion;
import android.view.inspector.PropertyMapper;
import android.view.inspector.PropertyReader;

/** A view with the inspection companion the view inspector's annotation processor would generate for it. */
public class InspectedView extends View {
  int level = 7;
  public InspectedView(Context c) { super(c); }

  /** what the processor writes: the properties mapped, then read */
  public static final class InspectionCompanion implements android.view.inspector.InspectionCompanion<InspectedView> {
    private boolean mMapped;
    private int mLevelId;
    public InspectionCompanion() {}
    @Override public void mapProperties(PropertyMapper mapper) {
      mLevelId = mapper.mapInt("level", 0);
      mMapped = true;
    }
    @Override public void readProperties(InspectedView v, PropertyReader reader) {
      if (!mMapped) throw new UninitializedPropertyMapException();
      reader.readInt(mLevelId, v.level);
    }
  }
}
