package android.view;

import android.content.Context;

/** A view group's overlay: drawables, and views drawn over the group without taking part in its layout. */
public class ViewGroupOverlay extends ViewOverlay {
  ViewGroupOverlay(Context context, View hostView) { super(context, hostView); }
  /** moves the view (out of its parent, keeping its place on the screen) into the overlay */
  public void add(View view) { mOverlayViewGroup.add(view); }
  public void remove(View view) { mOverlayViewGroup.remove(view); }
}
