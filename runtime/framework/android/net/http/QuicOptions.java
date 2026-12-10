package android.net.http;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Configuration options for QUIC in an HttpEngine (the browser speaks QUIC on its own: kept as given). */
public class QuicOptions {
  private final Set<String> mQuicHostAllowlist;
  private final Integer mInMemoryServerConfigsCacheSize;
  private final String mHandshakeUserAgent;
  private final Duration mIdleConnectionTimeout;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public QuicOptions(a2w.Hidden hidden) { this(new Builder()); }

  QuicOptions(Builder builder) {
    mQuicHostAllowlist = Collections.unmodifiableSet(new LinkedHashSet<>(builder.mQuicHostAllowlist));
    mInMemoryServerConfigsCacheSize = builder.mInMemoryServerConfigsCacheSize;
    mHandshakeUserAgent = builder.mHandshakeUserAgent;
    mIdleConnectionTimeout = builder.mIdleConnectionTimeout;
  }

  public Set<String> getAllowedQuicHosts() { return mQuicHostAllowlist; }

  public boolean hasInMemoryServerConfigsCacheSize() { return mInMemoryServerConfigsCacheSize != null; }

  public int getInMemoryServerConfigsCacheSize() {
    if (!hasInMemoryServerConfigsCacheSize()) throw new IllegalStateException("InMemoryServerConfigsCacheSize is not set");
    return mInMemoryServerConfigsCacheSize;
  }

  public String getHandshakeUserAgent() { return mHandshakeUserAgent; }

  public Duration getIdleConnectionTimeout() { return mIdleConnectionTimeout; }

  /** Builder for QuicOptions. */
  public static final class Builder {
    private final Set<String> mQuicHostAllowlist = new LinkedHashSet<>();
    private Integer mInMemoryServerConfigsCacheSize;
    private String mHandshakeUserAgent;
    private Duration mIdleConnectionTimeout;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }

    public Builder() { }

    public Builder addAllowedQuicHost(String quicHost) {
      mQuicHostAllowlist.add(quicHost);
      return this;
    }

    public Builder setInMemoryServerConfigsCacheSize(int inMemoryServerConfigsCacheSize) {
      mInMemoryServerConfigsCacheSize = inMemoryServerConfigsCacheSize;
      return this;
    }

    public Builder setHandshakeUserAgent(String handshakeUserAgent) {
      mHandshakeUserAgent = handshakeUserAgent;
      return this;
    }

    public Builder setIdleConnectionTimeout(Duration idleConnectionTimeout) {
      mIdleConnectionTimeout = idleConnectionTimeout;
      return this;
    }

    public QuicOptions build() { return new QuicOptions(this); }
  }
}
