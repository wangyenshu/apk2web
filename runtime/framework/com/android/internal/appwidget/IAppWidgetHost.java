// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IAppWidgetHost.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package com.android.internal.appwidget;

import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.pm.ApplicationInfo;
import android.os.IBinder;
import android.os.RemoteException;
import android.widget.RemoteViews;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IAppWidgetHost extends android.os.IInterface {
  void updateAppWidgetDeferred(int appWidgetId) throws RemoteException;
  void updateAppWidget(int appWidgetId, RemoteViews views) throws RemoteException;
  void providerChanged(int appWidgetId, AppWidgetProviderInfo info) throws RemoteException;
  void providersChanged() throws RemoteException;
  void viewDataChanged(int appWidgetId, int viewId) throws RemoteException;
  void appWidgetRemoved(int appWidgetId) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IAppWidgetHost {
    public static final String DESCRIPTOR = "com.android.internal.appwidget.IAppWidgetHost";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IAppWidgetHost asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IAppWidgetHost ? (IAppWidgetHost) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
