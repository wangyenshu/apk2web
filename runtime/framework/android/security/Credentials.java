package android.security;

/**
 * The credential store's names (AOSP's hidden android.security.Credentials, the part apps reach through KeyChain).
 *
 * @hide
 */
public class Credentials {
  public static final String INSTALL_ACTION = "android.credentials.INSTALL";
  public static final String INSTALL_AS_USER_ACTION = "android.credentials.INSTALL_AS_USER";
  /** the action Settings' RequestManageCredentials answers */
  public static final String ACTION_MANAGE_CREDENTIALS = "android.security.MANAGE_CREDENTIALS";
  public static final String CA_CERTIFICATE = "CACERT_";
  public static final String USER_CERTIFICATE = "USRCERT_";
  public static final String USER_PRIVATE_KEY = "USRPKEY_";
  public static final String USER_SECRET_KEY = "USRSKEY_";
  public static final String EXTRA_PUBLIC_KEY = "KEY";
  public static final String EXTRA_PRIVATE_KEY = "PKEY";

  /** PEM ("CERTIFICATE" blocks, base64 in 64-character lines, as Bouncy Castle's PemWriter writes them) of certificates */
  public static byte[] convertToPem(a2w.jdk.security.cert.Certificate... objects) throws java.io.IOException, a2w.jdk.security.cert.CertificateEncodingException {
    StringBuilder sb = new StringBuilder();
    for (a2w.jdk.security.cert.Certificate o : objects) {
      String b64 = android.util.Base64.encodeToString(o.getEncoded(), android.util.Base64.NO_WRAP);
      sb.append("-----BEGIN CERTIFICATE-----\n");
      for (int i = 0; i < b64.length(); i += 64) sb.append(b64, i, Math.min(b64.length(), i + 64)).append('\n');
      sb.append("-----END CERTIFICATE-----\n");
    }
    return sb.toString().getBytes(java.nio.charset.StandardCharsets.US_ASCII);
  }
  /** the certificates of PEM: only CERTIFICATE blocks */
  public static java.util.List<a2w.jdk.security.cert.X509Certificate> convertFromPem(byte[] bytes)
      throws java.io.IOException, a2w.jdk.security.cert.CertificateException {
    java.util.ArrayList<a2w.jdk.security.cert.X509Certificate> out = new java.util.ArrayList<>();
    a2w.jdk.security.cert.CertificateFactory cf = a2w.jdk.security.cert.CertificateFactory.getInstance("X509");
    String text = new String(bytes, java.nio.charset.StandardCharsets.US_ASCII);
    int pos = 0;
    while (true) {
      int begin = text.indexOf("-----BEGIN ", pos);
      if (begin < 0) break;
      int typeEnd = text.indexOf("-----", begin + 11);
      if (typeEnd < 0) throw new java.io.IOException("malformed PEM");
      String type = text.substring(begin + 11, typeEnd);
      String endMarker = "-----END " + type + "-----";
      int end = text.indexOf(endMarker, typeEnd + 5);
      if (end < 0) throw new java.io.IOException(endMarker + " not found");
      if (!type.equals("CERTIFICATE")) throw new IllegalArgumentException("Unknown type " + type);
      byte[] der = android.util.Base64.decode(text.substring(typeEnd + 5, end).replaceAll("\\s", ""), android.util.Base64.DEFAULT);
      out.add((a2w.jdk.security.cert.X509Certificate) cf.generateCertificate(new java.io.ByteArrayInputStream(der)));
      pos = end + endMarker.length();
    }
    return out;
  }
}
