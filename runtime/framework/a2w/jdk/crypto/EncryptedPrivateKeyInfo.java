package a2w.jdk.crypto;

import a2w.crypto.Der;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.InvalidKeySpecException;
import a2w.jdk.security.AlgorithmParameters;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import a2w.jdk.security.spec.PKCS8EncodedKeySpec;
import java.io.IOException;
import java.util.List;

/** javax.crypto.EncryptedPrivateKeyInfo (PKCS #8): an encryption algorithm, its parameters and the encrypted key. */
public class EncryptedPrivateKeyInfo {
  private final String algName, algOid;
  private final AlgorithmParameters algParams;
  private final byte[] encryptedData;
  private byte[] encoded;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EncryptedPrivateKeyInfo(a2w.Hidden hidden) { algName = algOid = null; algParams = null; encryptedData = null; }

  public EncryptedPrivateKeyInfo(byte[] encoded) throws IOException {
    if (encoded == null) throw new NullPointerException("the encoded parameter must be non-null");
    this.encoded = encoded.clone();
    Der.Value v = Der.read(this.encoded);
    v.expect(Der.SEQUENCE);
    List<Der.Value> c = v.children();
    if (c.size() != 2) throw new IOException("overrun, bytes = " + encoded.length);
    Der.Value alg = c.get(0);
    algOid = alg.child(0).oid();
    String name = a2w.crypto.jca.PbeImpl.nameOf(algOid);
    String pbes = name != null ? name : algOid;
    AlgorithmParameters params = null;
    if (alg.children().size() > 1 && alg.child(1).tag != Der.NULL) {
      try {
        params = AlgorithmParameters.getInstance(algOid);
        params.init(alg.child(1).encoded());
      } catch (NoSuchAlgorithmException e) {
        params = null;
      }
    }
    algParams = params;
    // PBES2: the scheme its parameters name (PBEWithHmacSHA256AndAES_256), as the JDK's AlgorithmId names it
    if ("PBES2".equals(pbes) && params != null) pbes = params.toString();
    algName = pbes;
    encryptedData = c.get(1).octets();
    if (encryptedData.length == 0) throw new IOException("empty data");
  }

  public EncryptedPrivateKeyInfo(String algName, byte[] encryptedData) throws NoSuchAlgorithmException {
    if (algName == null) throw new NullPointerException("the algName parameter must be non-null");
    String oid = a2w.crypto.jca.PbeImpl.oidOf(algName);
    if (oid == null) {
      if (algName.isEmpty() || !Character.isDigit(algName.charAt(0))) throw new NoSuchAlgorithmException("Unsupported algorithm: " + algName);
      oid = algName;
    }
    this.algOid = oid;
    String name = a2w.crypto.jca.PbeImpl.nameOf(oid);
    this.algName = name != null ? name : algName;
    this.algParams = null;
    if (encryptedData == null) throw new NullPointerException("the encryptedData parameter must be non-null");
    if (encryptedData.length == 0) throw new IllegalArgumentException("the encryptedData parameter must not be empty");
    this.encryptedData = encryptedData.clone();
  }

  public EncryptedPrivateKeyInfo(AlgorithmParameters algParams, byte[] encryptedData) throws NoSuchAlgorithmException {
    if (algParams == null) throw new NullPointerException("algParams must be non-null");
    String oid = a2w.crypto.jca.PbeImpl.oidOf(algParams.getAlgorithm());
    if (oid == null) throw new NoSuchAlgorithmException("Unsupported algorithm: " + algParams.getAlgorithm());
    this.algOid = oid;
    String name = a2w.crypto.jca.PbeImpl.nameOf(oid);
    this.algName = name != null ? name : algParams.getAlgorithm();
    this.algParams = algParams;
    if (encryptedData == null) throw new NullPointerException("the encryptedData parameter must be non-null");
    if (encryptedData.length == 0) throw new IllegalArgumentException("the encryptedData parameter must not be empty");
    this.encryptedData = encryptedData.clone();
  }

  public String getAlgName() { return algName; }
  public AlgorithmParameters getAlgParameters() { return algParams; }
  public byte[] getEncryptedData() { return encryptedData.clone(); }

  /** the name a Cipher is asked for: PBES2's parameters name the actual scheme */
  private String cipherName() { return algName; }

  private static PKCS8EncodedKeySpec checked(byte[] decrypted) throws InvalidKeySpecException {
    try {
      Der.Value v = Der.read(decrypted);
      v.expect(Der.SEQUENCE);
      v.child(0).integer();
      v.child(1).expect(Der.SEQUENCE);
      v.child(2).octets();
    } catch (IOException | RuntimeException e) {
      throw new InvalidKeySpecException("Cannot retrieve the PKCS8EncodedKeySpec", e);
    }
    return new PKCS8EncodedKeySpec(decrypted);
  }

  public PKCS8EncodedKeySpec getKeySpec(Cipher cipher) throws InvalidKeySpecException {
    if (cipher == null) throw new NullPointerException("cipher == null");
    byte[] decrypted;
    try {
      decrypted = cipher.doFinal(encryptedData);
    } catch (IllegalStateException | IllegalBlockSizeException | BadPaddingException e) {
      throw new InvalidKeySpecException("Cannot retrieve the PKCS8EncodedKeySpec", e);
    }
    return checked(decrypted);
  }

  private PKCS8EncodedKeySpec getKeySpecImpl(Key decryptKey, Object provider) throws NoSuchAlgorithmException, InvalidKeyException {
    Cipher c;
    try {
      if (provider == null) c = Cipher.getInstance(cipherName());
      else if (provider instanceof Provider) c = Cipher.getInstance(cipherName(), (Provider) provider);
      else c = Cipher.getInstance(cipherName(), (String) provider);
      c.init(Cipher.DECRYPT_MODE, decryptKey, algParams);
      return checked(c.doFinal(encryptedData));
    } catch (NoSuchAlgorithmException e) {
      throw e;
    } catch (NoSuchPaddingException e) {
      throw new NoSuchAlgorithmException(e.getMessage(), e);
    } catch (NoSuchProviderException e) {
      throw new NoSuchAlgorithmException(e.getMessage(), e);
    } catch (Exception e) {
      throw new InvalidKeyException("Cannot decrypt the private key", e);
    }
  }

  public PKCS8EncodedKeySpec getKeySpec(Key decryptKey) throws NoSuchAlgorithmException, InvalidKeyException {
    if (decryptKey == null) throw new NullPointerException("decryptKey is null");
    return getKeySpecImpl(decryptKey, null);
  }
  public PKCS8EncodedKeySpec getKeySpec(Key decryptKey, String providerName) throws NoSuchProviderException, NoSuchAlgorithmException, InvalidKeyException {
    if (decryptKey == null) throw new NullPointerException("decryptKey is null");
    if (providerName == null) throw new NullPointerException("provider is null");
    if (a2w.jdk.security.Security.getProvider(providerName) == null) throw new NoSuchProviderException("provider " + providerName + " not found");
    return getKeySpecImpl(decryptKey, providerName);
  }
  public PKCS8EncodedKeySpec getKeySpec(Key decryptKey, Provider provider) throws NoSuchAlgorithmException, InvalidKeyException {
    if (decryptKey == null) throw new NullPointerException("decryptKey is null");
    if (provider == null) throw new NullPointerException("provider is null");
    return getKeySpecImpl(decryptKey, provider);
  }

  public byte[] getEncoded() throws IOException {
    if (encoded == null) {
      byte[] params = algParams != null ? algParams.getEncoded() : Der.nul();
      encoded = Der.seq(Der.seq(Der.oid(algOid), params), Der.octets(encryptedData));
    }
    return encoded.clone();
  }
}
