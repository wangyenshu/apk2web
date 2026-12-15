// android.adservices.ondevicepersonalization.IsolatedService: the base of an app's on-device personalization service.
// The platform's personalization service binds it and passes a RequestToken with each request; the page has no such
// service (OnDevicePersonalizationManager reports personalization disabled), so requests never arrive. The accessors
// answer for a token as AOSP's do, from what the token carries.
package android.adservices.ondevicepersonalization;

import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import java.util.Objects;

public abstract class IsolatedService extends android.app.Service {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public IsolatedService(a2w.Hidden hidden) { super(); }
  public IsolatedService() { this((a2w.Hidden) null); }

  @Override public void onCreate() { super.onCreate(); }
  public abstract IsolatedWorker onRequest(RequestToken requestToken);

  /** the remote data the service downloaded for the app: none without the platform's service */
  public final KeyValueStore getRemoteData(RequestToken requestToken) {
    Objects.requireNonNull(requestToken);
    return new KeyValueStore() {
      @Override public byte[] get(String key) { Objects.requireNonNull(key); return null; }
      @Override public java.util.Set<String> keySet() { return java.util.Collections.emptySet(); }
    };
  }
  /** the service's local data for the request (kept for the request's life) */
  public final MutableKeyValueStore getLocalData(RequestToken requestToken) {
    Objects.requireNonNull(requestToken);
    java.util.Map<String, byte[]> data = new java.util.HashMap<>();
    return new MutableKeyValueStore() {
      @Override public byte[] get(String key) { Objects.requireNonNull(key); byte[] v = data.get(key); return v == null ? null : v.clone(); }
      @Override public java.util.Set<String> keySet() { return java.util.Collections.unmodifiableSet(new java.util.HashSet<>(data.keySet())); }
      @Override public byte[] put(String key, byte[] value) {
        Objects.requireNonNull(key);
        Objects.requireNonNull(value);
        byte[] old = data.put(key, value.clone());
        return old;
      }
      @Override public byte[] remove(String key) { Objects.requireNonNull(key); return data.remove(key); }
    };
  }
  public final UserData getUserData(RequestToken requestToken) {
    Objects.requireNonNull(requestToken);
    return requestToken.getUserData();
  }
  public final FederatedComputeScheduler getFederatedComputeScheduler(RequestToken requestToken) {
    Objects.requireNonNull(requestToken);
    return new FederatedComputeScheduler((a2w.Hidden) null);
  }
  public final LogReader getLogReader(RequestToken requestToken) {
    Objects.requireNonNull(requestToken);
    return new LogReader((a2w.Hidden) null);
  }
  public final EventUrlProvider getEventUrlProvider(RequestToken requestToken) {
    Objects.requireNonNull(requestToken);
    return new EventUrlProvider((a2w.Hidden) null);
  }
  public final ModelManager getModelManager(RequestToken requestToken) {
    Objects.requireNonNull(requestToken);
    return new ModelManager((a2w.Hidden) null);
  }
  /** the binder the platform's service would call (it never does here) */
  @Override public IBinder onBind(Intent intent) { return new Binder(); }
}
