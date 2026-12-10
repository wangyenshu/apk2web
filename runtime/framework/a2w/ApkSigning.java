package a2w;

import a2w.jdk.security.KeyFactory;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.Signature;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.CertificateFactory;
import a2w.jdk.security.cert.X509Certificate;
import a2w.jdk.security.spec.MGF1ParameterSpec;
import a2w.jdk.security.spec.PSSParameterSpec;
import a2w.jdk.security.spec.X509EncodedKeySpec;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import a2w.jdk.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import a2w.jdk.util.zip.ZipFile;

/**
 * An APK's signers, as ApkSignatureVerifier finds them: the APK Signature Scheme v3 or v2 block (each signer's
 * signature over its signed data checked with its public key, the certificate's key matching it, and the chunked
 * SHA-256 / SHA-512 digest of the archive's contents checked against the signed one), else the JAR signature's
 * certificates (META-INF/*.RSA, .DSA, .EC; their PKCS #7 signatures are not checked).
 */
public final class ApkSigning {
  private ApkSigning() {}

  public static final class Result {
    /** SigningInfo's scheme version (0 when unsigned) */
    public int scheme;
    /** each signer's certificate, DER; null when unsigned or the signature does not verify */
    public byte[][] signers;
    /** why there are no signers */
    public String error;
  }

  private static final int V2 = 0x7109871a, V3 = 0xf05368c0;
  private static final int CHUNK = 1 << 20;

  /** {algorithm id, JCA signature, key algorithm, content digest (1: chunked SHA-256, 2: chunked SHA-512)}, strongest first */
  private static final Object[][] ALGORITHMS = {
      {0x0104, "SHA512withRSA", "RSA", 2}, {0x0102, "SHA512withRSA/PSS", "RSA", 2}, {0x0202, "SHA512withECDSA", "EC", 2},
      {0x0103, "SHA256withRSA", "RSA", 1}, {0x0101, "SHA256withRSA/PSS", "RSA", 1}, {0x0201, "SHA256withECDSA", "EC", 1},
      {0x0301, "SHA256withDSA", "DSA", 1},
  };

  private static ByteBuffer prefixed(ByteBuffer b) throws IOException {
    if (b.remaining() < 4) throw new IOException("truncated length");
    int len = b.getInt();
    if (len < 0 || len > b.remaining()) throw new IOException("bad length " + len);
    ByteBuffer r = b.slice().order(ByteOrder.LITTLE_ENDIAN);
    r.limit(len);
    b.position(b.position() + len);
    return r;
  }

  private static byte[] bytes(ByteBuffer b) {
    byte[] r = new byte[b.remaining()];
    b.duplicate().get(r);
    return r;
  }

  private static byte[] read(RandomAccessFile f, long pos, int len) throws IOException {
    byte[] r = new byte[len];
    f.seek(pos);
    f.readFully(r);
    return r;
  }

  public static Result verify(File apk) {
    Result r = new Result();
    try (RandomAccessFile f = new RandomAccessFile(apk, "r")) {
      long len = f.length();
      // the end of central directory record
      int tail = (int) Math.min(len, 65535 + 22);
      byte[] t = read(f, len - tail, tail);
      ByteBuffer tb = ByteBuffer.wrap(t).order(ByteOrder.LITTLE_ENDIAN);
      int eocd = -1;
      for (int i = tail - 22; i >= 0; i--) {
        if (tb.getInt(i) == 0x06054b50 && i + 22 + (tb.getShort(i + 20) & 0xffff) == tail) { eocd = i; break; }
      }
      if (eocd < 0) throw new IOException("Not a ZIP archive");
      long eocdPos = len - tail + eocd;
      long cdOffset = tb.getInt(eocd + 16) & 0xffffffffL, cdSize = tb.getInt(eocd + 12) & 0xffffffffL;
      ByteBuffer block = null;
      long blockStart = cdOffset;
      if (cdOffset >= 32 && cdOffset + cdSize == eocdPos) {
        ByteBuffer footer = ByteBuffer.wrap(read(f, cdOffset - 24, 24)).order(ByteOrder.LITTLE_ENDIAN);
        long size = footer.getLong(0);
        if (footer.getLong(8) == 0x20676953204b5041L && footer.getLong(16) == 0x3234206b636f6c42L && size >= 24 && size < Integer.MAX_VALUE - 8
            && cdOffset - size - 8 >= 0) {
          blockStart = cdOffset - size - 8;
          block = ByteBuffer.wrap(read(f, blockStart, (int) (size + 8))).order(ByteOrder.LITTLE_ENDIAN);
          if (block.getLong(0) != size) block = null;
        }
      }
      ByteBuffer v2 = null, v3 = null;
      if (block != null) {
        block.position(8);
        block.limit(block.capacity() - 24);
        while (block.remaining() >= 12) {
          long l = block.getLong();
          if (l < 4 || l > block.remaining()) break;
          int id = block.getInt();
          ByteBuffer v = block.slice().order(ByteOrder.LITTLE_ENDIAN);
          v.limit((int) l - 4);
          block.position(block.position() + (int) l - 4);
          if (id == V2) v2 = v;
          else if (id == V3) v3 = v;
        }
      }
      if (v3 != null || v2 != null) {
        List<byte[]> certs = new ArrayList<>();
        byte[][] expected = new byte[3][];
        boolean useV3 = v3 != null;
        if (useV3) {
          signers(v3, true, certs, expected);
          // (no v3 signer for this platform version: as on devices before Android 9, the v2 block)
          if (certs.isEmpty() && v2 != null) {
            useV3 = false;
            expected = new byte[3][];
          }
        }
        if (!useV3) signers(v2, false, certs, expected);
        if (certs.isEmpty()) throw new IOException("No signers");
        for (int kind = 1; kind <= 2; kind++) {
          if (expected[kind] == null) continue;
          byte[] actual = contentDigest(f, kind == 1 ? "SHA-256" : "SHA-512", blockStart, cdOffset, cdSize, eocdPos, len);
          if (!Arrays.equals(actual, expected[kind])) throw new IOException("APK contents digest mismatch");
        }
        r.scheme = useV3 ? 3 : 2;
        r.signers = certs.toArray(new byte[0][]);
        return r;
      }
    } catch (IOException | RuntimeException | java.security.GeneralSecurityException e) {
      r.error = e.getMessage() == null ? e.toString() : e.getMessage();
      return r;
    }
    return jar(apk, r);
  }

  private static void signers(ByteBuffer value, boolean v3, List<byte[]> certs, byte[][] expected)
      throws IOException, java.security.GeneralSecurityException {
    ByteBuffer list = prefixed(value);
    while (list.hasRemaining()) {
      ByteBuffer signer = prefixed(list);
      ByteBuffer signedData = prefixed(signer);
      if (v3) {
        int min = signer.getInt(), max = signer.getInt();
        if (android.os.Build.VERSION.SDK_INT < min || android.os.Build.VERSION.SDK_INT > max) continue;
      }
      ByteBuffer sigs = prefixed(signer);
      byte[] publicKey = bytes(prefixed(signer));
      Object[] best = null;
      byte[] bestSig = null;
      while (sigs.hasRemaining()) {
        ByteBuffer s = prefixed(sigs);
        int alg = s.getInt();
        byte[] sig = bytes(prefixed(s));
        for (Object[] a : ALGORITHMS) {
          if ((Integer) a[0] != alg) continue;
          if (best == null || indexOf(a) < indexOf(best)) { best = a; bestSig = sig; }
        }
      }
      if (best == null) throw new IOException("No supported signatures");
      PublicKey key = KeyFactory.getInstance((String) best[2]).generatePublic(new X509EncodedKeySpec(publicKey));
      Signature verifier = Signature.getInstance((String) best[1]);
      if (((String) best[1]).endsWith("/PSS")) {
        boolean sha512 = (Integer) best[3] == 2;
        verifier.setParameter(new PSSParameterSpec(sha512 ? "SHA-512" : "SHA-256", "MGF1",
            sha512 ? MGF1ParameterSpec.SHA512 : MGF1ParameterSpec.SHA256, sha512 ? 64 : 32, 1));
      }
      verifier.initVerify(key);
      verifier.update(bytes(signedData));
      if (!verifier.verify(bestSig)) throw new IOException("Signature over signed-data did not verify");
      ByteBuffer digests = prefixed(signedData);
      byte[] digest = null;
      while (digests.hasRemaining()) {
        ByteBuffer d = prefixed(digests);
        int alg = d.getInt();
        byte[] value2 = bytes(prefixed(d));
        if (alg == (Integer) best[0]) digest = value2;
      }
      if (digest == null) throw new IOException("Signature algorithms don't match between digests and signatures records");
      int kind = (Integer) best[3];
      if (expected[kind] != null && !Arrays.equals(expected[kind], digest)) throw new IOException("Signers disagree on the content digest");
      expected[kind] = digest;
      ByteBuffer certList = prefixed(signedData);
      if (!certList.hasRemaining()) throw new IOException("No certificates listed");
      byte[] cert = bytes(prefixed(certList));
      X509Certificate x = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(cert));
      if (!Arrays.equals(x.getPublicKey().getEncoded(), publicKey)) throw new IOException("Public key mismatch between certificate and signature record");
      certs.add(cert);
    }
  }

  private static int indexOf(Object[] a) {
    for (int i = 0; i < ALGORITHMS.length; i++) if (ALGORITHMS[i] == a) return i;
    return ALGORITHMS.length;
  }

  /** the scheme's chunked digest: 1 MiB chunks of the entries, the central directory and the end record (pointing at the signing block) */
  private static byte[] contentDigest(RandomAccessFile f, String alg, long blockStart, long cdOffset, long cdSize, long eocdPos, long len)
      throws IOException, java.security.GeneralSecurityException {
    a2w.jdk.MessageDigest md = a2w.jdk.MessageDigest.getInstance(alg);
    byte[] eocd = read(f, eocdPos, (int) (len - eocdPos));
    ByteBuffer.wrap(eocd).order(ByteOrder.LITTLE_ENDIAN).putInt(16, (int) blockStart);
    long[][] sections = {{0, blockStart}, {cdOffset, cdSize}};
    long chunks = 0;
    for (long[] s : sections) chunks += (s[1] + CHUNK - 1) / CHUNK;
    chunks += (eocd.length + CHUNK - 1) / CHUNK;
    java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
    all.write(0x5a);
    writeLe(all, (int) chunks);
    for (long[] s : sections) {
      long pos = s[0], left = s[1];
      while (left > 0) {
        int n = (int) Math.min(CHUNK, left);
        all.write(chunkDigest(md, read(f, pos, n), 0, n));
        pos += n;
        left -= n;
      }
    }
    for (int off = 0; off < eocd.length; off += CHUNK) {
      int n = Math.min(CHUNK, eocd.length - off);
      all.write(chunkDigest(md, eocd, off, n));
    }
    md.reset();
    return md.digest(all.toByteArray());
  }

  private static byte[] chunkDigest(a2w.jdk.MessageDigest md, byte[] b, int off, int n) {
    md.reset();
    md.update((byte) 0xa5);
    md.update(new byte[] {(byte) n, (byte) (n >> 8), (byte) (n >> 16), (byte) (n >> 24)});
    md.update(b, off, n);
    return md.digest();
  }

  private static void writeLe(java.io.ByteArrayOutputStream o, int v) {
    o.write(v);
    o.write(v >> 8);
    o.write(v >> 16);
    o.write(v >> 24);
  }

  /** JAR signing: the certificates of the signature block files */
  private static Result jar(File apk, Result r) {
    try (ZipFile z = new ZipFile(apk)) {
      List<byte[]> certs = new ArrayList<>();
      for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements(); ) {
        ZipEntry entry = e.nextElement();
        String n = entry.getName().toUpperCase(java.util.Locale.ROOT);
        if (!n.startsWith("META-INF/") || n.indexOf('/', 9) >= 0) continue;
        if (!(n.endsWith(".RSA") || n.endsWith(".DSA") || n.endsWith(".EC"))) continue;
        byte[] pkcs7 = ApkArchive.readAll(z.getInputStream(entry));
        Collection<? extends Certificate> cs = CertificateFactory.getInstance("X.509").generateCertificates(new ByteArrayInputStream(pkcs7));
        if (!cs.isEmpty()) certs.add(cs.iterator().next().getEncoded());
      }
      if (certs.isEmpty()) {
        r.error = "Package has no certificates";
        return r;
      }
      r.scheme = 1;
      r.signers = certs.toArray(new byte[0][]);
    } catch (IOException | RuntimeException | java.security.GeneralSecurityException e) {
      r.error = e.getMessage() == null ? e.toString() : e.getMessage();
    }
    return r;
  }
}
