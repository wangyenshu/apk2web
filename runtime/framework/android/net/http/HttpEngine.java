package android.net.http;

import android.content.Context;
import java.io.File;
import java.net.URLStreamHandlerFactory;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * An engine to process requests (Cronet's API). The page's engine, {@link PageHttpEngine}, sends requests through the
 * browser (XMLHttpRequest): HTTP/2 and QUIC are the browser's business, the cache is the browser's and the app's
 * ResponseCache, and public key pins and QUIC hints are kept but have nothing to enforce.
 */
public abstract class HttpEngine {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public HttpEngine(a2w.Hidden hidden) { }
  HttpEngine() { }

  /** the Cronet version this API stands for */
  public static String getVersionString() { return "HttpEngine/" + PageHttpEngine.VERSION; }

  public abstract void shutdown();
  public abstract java.net.URLConnection openConnection(java.net.URL url) throws java.io.IOException;
  public abstract URLStreamHandlerFactory createUrlStreamHandlerFactory();
  public abstract UrlRequest.Builder newUrlRequestBuilder(String url, Executor executor, UrlRequest.Callback callback);
  public abstract BidirectionalStream.Builder newBidirectionalStreamBuilder(String url, Executor executor, BidirectionalStream.Callback callback);

  /** binds the engine's requests to a network (null: the default one); the page has one network */
  public void bindToNetwork(android.net.Network network) {}

  /** a builder for HttpEngines, as Cronet's */
  public static class Builder {
    public static final int HTTP_CACHE_DISABLED = 0;
    public static final int HTTP_CACHE_IN_MEMORY = 1;
    public static final int HTTP_CACHE_DISK_NO_HTTP = 2;
    public static final int HTTP_CACHE_DISK = 3;

    final Context mContext;
    String mUserAgent, mStoragePath;
    boolean mQuic = true, mHttp2 = true, mBrotli, mPinningBypass = true;
    int mCacheMode = HTTP_CACHE_DISABLED;
    long mCacheMaxSize;
    final List<String[]> mQuicHints = new ArrayList<>();
    final List<Object[]> mPins = new ArrayList<>();
    QuicOptions mQuicOptions;
    DnsOptions mDnsOptions;
    ConnectionMigrationOptions mMigrationOptions;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { mContext = null; }

    public Builder(Context context) {
      mContext = context.getApplicationContext() != null ? context.getApplicationContext() : context;
    }

    /** Cronet's: the package, its version and the device, then the engine's version */
    public String getDefaultUserAgent() {
      String pkg = mContext == null ? "" : mContext.getPackageName(), version = "";
      try {
        version = mContext.getPackageManager().getPackageInfo(pkg, 0).versionName;
      } catch (Exception e) {
        // no version
      }
      StringBuilder sb = new StringBuilder(pkg).append('/').append(version == null ? "" : version);
      sb.append(" (Linux; U; Android ").append(android.os.Build.VERSION.RELEASE).append("; ").append(Locale.getDefault().toString());
      String model = android.os.Build.MODEL;
      if (model != null && !model.isEmpty()) sb.append("; ").append(model);
      String id = android.os.Build.ID;
      if (id != null && !id.isEmpty()) sb.append("; Build/").append(id);
      sb.append("; Cronet/").append(PageHttpEngine.VERSION).append(')');
      return sb.toString();
    }

    public Builder setUserAgent(String userAgent) {
      mUserAgent = userAgent;
      return this;
    }

    public Builder setStoragePath(String value) {
      if (!new File(value).isDirectory()) throw new IllegalArgumentException("Storage path must be set to existing directory");
      mStoragePath = value;
      return this;
    }

    public Builder setEnableQuic(boolean value) {
      mQuic = value;
      return this;
    }

    public Builder setEnableHttp2(boolean value) {
      mHttp2 = value;
      return this;
    }

    public Builder setEnableBrotli(boolean value) {
      mBrotli = value;
      return this;
    }

    public Builder setEnableHttpCache(int cacheMode, long maxSize) {
      if ((cacheMode == HTTP_CACHE_DISK || cacheMode == HTTP_CACHE_DISK_NO_HTTP) && mStoragePath == null) {
        throw new IllegalArgumentException("Storage path must be set");
      }
      if (cacheMode < HTTP_CACHE_DISABLED || cacheMode > HTTP_CACHE_DISK) throw new IllegalArgumentException("Unknown cache mode");
      mCacheMode = cacheMode;
      mCacheMaxSize = maxSize;
      return this;
    }

    public Builder addQuicHint(String host, int port, int alternatePort) {
      if (host.contains("/")) throw new IllegalArgumentException("Illegal QUIC Hint Host: " + host);
      mQuicHints.add(new String[] {host, Integer.toString(port), Integer.toString(alternatePort)});
      return this;
    }

    public Builder addPublicKeyPins(String hostName, Set<byte[]> pinsSha256, boolean includeSubdomains, Instant expirationInstant) {
      if (hostName == null) throw new NullPointerException("The hostname cannot be null");
      if (pinsSha256 == null) throw new NullPointerException("The set of SHA256 pins cannot be null");
      if (expirationInstant == null) throw new NullPointerException("The pin expiration date cannot be null");
      String ascii;
      try {
        ascii = java.net.IDN.toASCII(hostName, java.net.IDN.USE_STD3_ASCII_RULES);
      } catch (IllegalArgumentException e) {
        throw new IllegalArgumentException("Hostname " + hostName + " is illegal.");
      }
      if (ascii.isEmpty() || ascii.length() > 255 || !ascii.contains(".") && !ascii.equals("localhost")) {
        throw new IllegalArgumentException("Hostname " + hostName + " is illegal. A hostname should not consist of digits and/or dots only.");
      }
      List<byte[]> pins = new ArrayList<>();
      for (byte[] pin : pinsSha256) {
        if (pin == null || pin.length != 32) throw new IllegalArgumentException("Public key pin is invalid");
        pins.add(pin.clone());
      }
      mPins.add(new Object[] {ascii, pins, includeSubdomains, Date.from(expirationInstant)});
      return this;
    }

    public Builder setEnablePublicKeyPinningBypassForLocalTrustAnchors(boolean value) {
      mPinningBypass = value;
      return this;
    }

    public Builder setQuicOptions(QuicOptions quicOptions) {
      mQuicOptions = quicOptions;
      return this;
    }

    public Builder setDnsOptions(DnsOptions dnsOptions) {
      mDnsOptions = dnsOptions;
      return this;
    }

    public Builder setConnectionMigrationOptions(ConnectionMigrationOptions connectionMigrationOptions) {
      mMigrationOptions = connectionMigrationOptions;
      return this;
    }

    public HttpEngine build() {
      return new PageHttpEngine(mUserAgent != null ? mUserAgent : getDefaultUserAgent(), mCacheMode == HTTP_CACHE_DISABLED || mCacheMode == HTTP_CACHE_DISK_NO_HTTP);
    }
  }
}
