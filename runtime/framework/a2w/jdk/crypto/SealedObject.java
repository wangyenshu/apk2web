package a2w.jdk.crypto;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.security.AlgorithmParameters;
import a2w.jdk.security.NoSuchProviderException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * javax.crypto.SealedObject: a Serializable object's serialized form, encrypted, with the cipher's algorithm and
 * parameters so that the key alone opens it.
 */
public class SealedObject implements java.io.Serializable {
  private static final long serialVersionUID = 4482838265551344752L;
  private byte[] encryptedContent;
  private String sealAlg;
  private String paramsAlg;
  protected byte[] encodedParams;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SealedObject(a2w.Hidden hidden) { }

  public SealedObject(java.io.Serializable object, Cipher c) throws IOException, IllegalBlockSizeException {
    if (c == null) throw new NullPointerException("Cipher object must not be null");
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    a2w.jdk.io.ObjectOutputStream out = new a2w.jdk.io.ObjectOutputStream(b);
    try {
      out.writeObject(object);
      out.flush();
    } finally {
      out.close();
    }
    try {
      encryptedContent = c.doFinal(b.toByteArray());
    } catch (BadPaddingException e) {
      // not thrown when encrypting
    }
    AlgorithmParameters p = c.getParameters();
    if (p != null) {
      encodedParams = p.getEncoded();
      paramsAlg = p.getAlgorithm();
    }
    sealAlg = c.getAlgorithm();
  }

  protected SealedObject(SealedObject so) {
    encryptedContent = so.encryptedContent == null ? null : so.encryptedContent.clone();
    sealAlg = so.sealAlg;
    paramsAlg = so.paramsAlg;
    encodedParams = so.encodedParams == null ? null : so.encodedParams.clone();
  }

  public final String getAlgorithm() { return sealAlg; }

  public final Object getObject(Key key) throws IOException, ClassNotFoundException, NoSuchAlgorithmException, InvalidKeyException {
    if (key == null) throw new NullPointerException("key is null");
    Cipher c;
    try {
      c = Cipher.getInstance(sealAlg);
    } catch (NoSuchPaddingException e) {
      throw new NoSuchAlgorithmException("Padding that was used in sealing operation not available");
    }
    return unseal(c, key);
  }

  public final Object getObject(Key key, String provider)
      throws IOException, ClassNotFoundException, NoSuchAlgorithmException, NoSuchProviderException, InvalidKeyException {
    if (key == null) throw new NullPointerException("key is null");
    if (provider == null || provider.isEmpty()) throw new IllegalArgumentException("missing provider");
    Cipher c;
    try {
      c = Cipher.getInstance(sealAlg, provider);
    } catch (NoSuchPaddingException e) {
      throw new NoSuchAlgorithmException("Padding that was used in sealing operation not available");
    }
    return unseal(c, key);
  }

  public final Object getObject(Cipher c) throws IOException, ClassNotFoundException, IllegalBlockSizeException, BadPaddingException {
    return read(c.doFinal(encryptedContent));
  }

  private Object unseal(Cipher c, Key key) throws IOException, ClassNotFoundException, NoSuchAlgorithmException, InvalidKeyException {
    try {
      if (encodedParams == null) {
        c.init(Cipher.DECRYPT_MODE, key);
      } else {
        AlgorithmParameters p = AlgorithmParameters.getInstance(paramsAlg);
        p.init(encodedParams);
        c.init(Cipher.DECRYPT_MODE, key, p);
      }
      return read(c.doFinal(encryptedContent));
    } catch (InvalidAlgorithmParameterException e) {
      throw new RuntimeException(e.getMessage());
    } catch (IllegalBlockSizeException | BadPaddingException e) {
      throw new InvalidKeyException(e.getMessage());
    }
  }

  private static Object read(byte[] content) throws IOException, ClassNotFoundException {
    a2w.jdk.io.ObjectInputStream in = new a2w.jdk.io.ObjectInputStream(new ByteArrayInputStream(content));
    try {
      return in.readObject();
    } finally {
      in.close();
    }
  }
}
