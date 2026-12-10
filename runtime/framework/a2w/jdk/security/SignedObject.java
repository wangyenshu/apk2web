package a2w.jdk.security;

import a2w.jdk.sec.InvalidKeyException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** java.security.SignedObject: a Serializable object's serialized form and its signature */
public final class SignedObject implements java.io.Serializable {
  private static final long serialVersionUID = 720502720485447167L;
  private byte[] content;
  private byte[] signature;
  private String thealgorithm;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SignedObject(a2w.Hidden hidden) { }

  public SignedObject(java.io.Serializable object, PrivateKey signingKey, Signature signingEngine) throws IOException, InvalidKeyException, SignatureException {
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    a2w.jdk.io.ObjectOutputStream out = new a2w.jdk.io.ObjectOutputStream(b);
    out.writeObject(object);
    out.flush();
    out.close();
    content = b.toByteArray();
    signingEngine.initSign(signingKey);
    thealgorithm = signingEngine.getAlgorithm();
    signingEngine.update(content);
    signature = signingEngine.sign();
  }

  public Object getObject() throws IOException, ClassNotFoundException {
    a2w.jdk.io.ObjectInputStream in = new a2w.jdk.io.ObjectInputStream(new ByteArrayInputStream(content));
    try {
      return in.readObject();
    } finally {
      in.close();
    }
  }

  public byte[] getSignature() { return signature.clone(); }

  public String getAlgorithm() { return thealgorithm; }

  public boolean verify(PublicKey verificationKey, Signature verificationEngine) throws InvalidKeyException, SignatureException {
    verificationEngine.initVerify(verificationKey);
    verificationEngine.update(content);
    return verificationEngine.verify(signature);
  }
}
