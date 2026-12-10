// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IAppWidgetService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py. Without bindRemoteViewsService (the runtime's
// remote adapters bind their services themselves).
package com.android.internal.appwidget;

import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.ApplicationInfo;
import android.content.pm.ParceledListSlice;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.widget.RemoteViews;
import com.android.internal.appwidget.IAppWidgetHost;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IAppWidgetService extends android.os.IInterface {
  ParceledListSlice startListening(IAppWidgetHost host, String callingPackage, int hostId, int[] appWidgetIds) throws RemoteException;
  void stopListening(String callingPackage, int hostId) throws RemoteException;
  int allocateAppWidgetId(String callingPackage, int hostId) throws RemoteException;
  void deleteAppWidgetId(String callingPackage, int appWidgetId) throws RemoteException;
  void deleteHost(String packageName, int hostId) throws RemoteException;
  void deleteAllHosts() throws RemoteException;
  RemoteViews getAppWidgetViews(String callingPackage, int appWidgetId) throws RemoteException;
  int[] getAppWidgetIdsForHost(String callingPackage, int hostId) throws RemoteException;
  void setAppWidgetHidden(String callingPackage, int hostId) throws RemoteException;
  IntentSender createAppWidgetConfigIntentSender(String callingPackage, int appWidgetId, int intentFlags) throws RemoteException;
  void updateAppWidgetIds(String callingPackage, int[] appWidgetIds, RemoteViews views) throws RemoteException;
  void updateAppWidgetOptions(String callingPackage, int appWidgetId, Bundle extras) throws RemoteException;
  Bundle getAppWidgetOptions(String callingPackage, int appWidgetId) throws RemoteException;
  void partiallyUpdateAppWidgetIds(String callingPackage, int[] appWidgetIds, RemoteViews views) throws RemoteException;
  void updateAppWidgetProvider(ComponentName provider, RemoteViews views) throws RemoteException;
  void updateAppWidgetProviderInfo(ComponentName provider, String metadataKey) throws RemoteException;
  void notifyAppWidgetViewDataChanged(String packageName, int[] appWidgetIds, int viewId) throws RemoteException;
  ParceledListSlice getInstalledProvidersForProfile(int categoryFilter, int profileId, String packageName) throws RemoteException;
  AppWidgetProviderInfo getAppWidgetInfo(String callingPackage, int appWidgetId) throws RemoteException;
  boolean hasBindAppWidgetPermission(String packageName, int userId) throws RemoteException;
  void setBindAppWidgetPermission(String packageName, int userId, boolean permission) throws RemoteException;
  boolean bindAppWidgetId(String callingPackage, int appWidgetId, int providerProfileId, ComponentName providerComponent, Bundle options) throws RemoteException;
  void notifyProviderInheritance(ComponentName[] componentNames) throws RemoteException;
  int[] getAppWidgetIds(ComponentName providerComponent) throws RemoteException;
  boolean isBoundWidgetPackage(String packageName, int userId) throws RemoteException;
  boolean requestPinAppWidget(String packageName, ComponentName providerComponent, Bundle extras, IntentSender resultIntent) throws RemoteException;
  boolean isRequestPinAppWidgetSupported() throws RemoteException;
  void noteAppWidgetTapped(String callingPackage, int appWidgetId) throws RemoteException;
  boolean setWidgetPreview(ComponentName providerComponent, int widgetCategories, RemoteViews preview) throws RemoteException;
  RemoteViews getWidgetPreview(String callingPackage, ComponentName providerComponent, int profileId, int widgetCategory) throws RemoteException;
  void removeWidgetPreview(ComponentName providerComponent, int widgetCategories) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IAppWidgetService {
    public static final String DESCRIPTOR = "com.android.internal.appwidget.IAppWidgetService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IAppWidgetService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IAppWidgetService ? (IAppWidgetService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
