package a2w.jdk.javax.net.ssl;

import a2w.jdk.net.IDN;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

/** javax.net.ssl.SNIHostName: a host name in its ASCII (IDNA) form. */
public final class SNIHostName extends SNIServerName {
  private final String hostname;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SNIHostName(a2w.Hidden hidden) { super(hidden); hostname = ""; }

  public SNIHostName(String hostname) {
    super(StandardConstants.SNI_HOST_NAME, encode(hostname = IDN.toASCII(requireNonNull(hostname), IDN.USE_STD3_ASCII_RULES)));
    this.hostname = hostname;
    checkHostName();
  }

  public SNIHostName(byte[] encoded) {
    super(StandardConstants.SNI_HOST_NAME, encoded);
    try {
      String decoded = new String(encoded, StandardCharsets.UTF_8);
      this.hostname = IDN.toASCII(decoded, IDN.USE_STD3_ASCII_RULES);
    } catch (RuntimeException e) {
      throw new IllegalArgumentException("The encoded server name value is invalid", e);
    }
    checkHostName();
  }

  private static String requireNonNull(String s) {
    if (s == null) throw new NullPointerException("Server name value of host_name cannot be null");
    return s;
  }
  private static byte[] encode(String ascii) { return ascii.getBytes(StandardCharsets.US_ASCII); }

  private void checkHostName() {
    if (hostname.isEmpty()) throw new IllegalArgumentException("Server name value of host_name cannot be empty");
    if (hostname.endsWith(".")) throw new IllegalArgumentException("Server name value of host_name cannot have the trailing dot");
  }

  public String getAsciiName() { return hostname; }

  @Override public boolean equals(Object other) {
    if (this == other) return true;
    return other instanceof SNIHostName && hostname.equalsIgnoreCase(((SNIHostName) other).hostname);
  }
  @Override public int hashCode() { return 31 * 17 + hostname.toUpperCase(Locale.ENGLISH).hashCode(); }
  @Override public String toString() { return "type=host_name (0), value=" + hostname; }

  public static SNIMatcher createSNIMatcher(String regex) {
    if (regex == null) throw new NullPointerException("The regular expression cannot be null");
    return new Matcher(regex);
  }

  private static final class Matcher extends SNIMatcher {
    private final Pattern pattern;
    Matcher(String regex) {
      super(StandardConstants.SNI_HOST_NAME);
      pattern = Pattern.compile(regex, Pattern.CASE_INSENSITIVE);
    }
    @Override public boolean matches(SNIServerName serverName) {
      if (serverName == null) throw new NullPointerException("The SNIServerName argument cannot be null");
      SNIHostName host;
      if (!(serverName instanceof SNIHostName)) {
        if (serverName.getType() != StandardConstants.SNI_HOST_NAME) throw new IllegalArgumentException("The server name type is not host_name");
        try {
          host = new SNIHostName(serverName.getEncoded());
        } catch (NullPointerException | IllegalArgumentException e) {
          return false;
        }
      } else {
        host = (SNIHostName) serverName;
      }
      String ascii = host.getAsciiName();
      if (pattern.matcher(ascii).matches()) return true;
      return pattern.matcher(IDN.toUnicode(ascii)).matches();
    }
  }
}
