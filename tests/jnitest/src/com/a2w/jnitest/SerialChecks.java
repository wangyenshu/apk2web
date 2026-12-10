package com.a2w.jnitest;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.NotSerializableException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.ObjectStreamClass;
import java.io.WriteAbortedException;
import java.util.List;

/**
 * Java serialization: the app's classes (fields, a cycle, writeObject/readObject, Externalizable, enums, readResolve,
 * a subclass of ArrayList, a non-serializable superclass's constructor, the default serialVersionUID) and the JDK's
 * (collections, dates, numbers, locales, files) written byte for byte as the JDK writes them, the JDK's bytes read
 * back, an exception's round trip, and the errors.
 */
final class SerialChecks {
  private SerialChecks() {}

  /** what the JDK's ObjectOutputStream writes for SerialModel.sample() */
  static final String EXPECTED = ""
      + "aced0005737200136a6176612e7574696c2e41727261794c6973747881d21d99c7619d03000149000473697a65787000000016770400000016737200"
      + "22636f6d2e6132772e6a6e69746573742e53657269616c4d6f64656c24506572736f6e000000000000000102000a5a00066163746976654900036167"
      + "65430007696e697469616c44000573636f72654c0006636f756e747374000f4c6a6176612f7574696c2f4d61703b4c00086661766f72697465740023"
      + "4c636f6d2f6132772f6a6e69746573742f53657269616c4d6f64656c24436f6c6f723b4c0006667269656e647400244c636f6d2f6132772f6a6e6974"
      + "6573742f53657269616c4d6f64656c24506572736f6e3b4c00046e616d657400124c6a6176612f6c616e672f537472696e673b5b00067374616d7073"
      + "7400025b4a4c0004746167737400104c6a6176612f7574696c2f4c6973743b7870010000001e0041401e000000000000737200176a6176612e757469"
      + "6c2e4c696e6b6564486173684d617034c04e5c106cc0fb0200015a000b6163636573734f72646572787200116a6176612e7574696c2e486173684d61"
      + "700507dac1c31660d103000246000a6c6f6164466163746f724900097468726573686f6c6478703f4000000000000c77080000001000000002740001"
      + "61737200116a6176612e6c616e672e496e746567657212e2a0a4f781873802000149000576616c7565787200106a6176612e6c616e672e4e756d6265"
      + "7286ac951d0b94e08b020000787000000001740001627371007e000e0000000278007e720021636f6d2e6132772e6a6e69746573742e53657269616c"
      + "4d6f64656c24436f6c6f7200000000000000001200007872000e6a6176612e6c616e672e456e756d0000000000000000120000787074000547524545"
      + "4e7371007e0002000000001f0042401f0000000000007371007e000a3f4000000000000077080000001000000000780071007e001571007e00097400"
      + "03426f62757200025b4a782004b512b17593020000787000000002000000000000000100000000000000027371007e00000000000077040000000078"
      + "740003416e6e7571007e001a00000002000000000000000100000000000000027371007e000000000002770400000002740002743174000274327873"
      + "720021636f6d2e6132772e6a6e69746573742e53657269616c4d6f64656c24506f696e746c740ef41baf02d902000249000178490001797870000000"
      + "030000000473720022636f6d2e6132772e6a6e69746573742e53657269616c4d6f64656c24437573746f6d00000000000000020300014c0001617100"
      + "7e00067870740005616c706861770800000007000273337372000e6a6176612e7574696c2e44617465686a81014b5974190300007870770800000000"
      + "000003e878787372001f636f6d2e6132772e6a6e69746573742e53657269616c4d6f64656c2445787462bd8e1dc7da821f0c00007870770900036578"
      + "74000000047871007e00157e71007e001374000352454473720022636f6d2e6132772e6a6e69746573742e53657269616c4d6f64656c2453696e676c"
      + "650000000000000003020000787073720020636f6d2e6132772e6a6e69746573742e53657269616c4d6f64656c245461677300000000000000040200"
      + "0149000565787472617871007e00000000000177040000000174000178780000000573720023636f6d2e6132772e6a6e69746573742e53657269616c"
      + "4d6f64656c244465726976656400000000000000050200014c00056c6162656c71007e00067870740001647371007e002777080000011f71fb04cb78"
      + "737200146a6176612e6d6174682e426967496e74656765728cfc9f1fa93bfb1d030006490008626974436f756e744900096269744c656e6774684900"
      + "1366697273744e6f6e7a65726f427974654e756d49000c6c6f776573745365744269744900067369676e756d5b00096d61676e69747564657400025b"
      + "427871007e000ffffffffffffffffffffffffefffffffeffffffff757200025b42acf317f8060854e002000078700000000d018ee90ff6c373e0ee4e"
      + "3f0ad278737200146a6176612e6d6174682e426967446563696d616c54c71557f981284f0300024900057363616c654c0006696e7456616c7400164c"
      + "6a6176612f6d6174682f426967496e74656765723b7871007e000f000000027371007e0036fffffffffffffffffffffffefffffffe00000001757100"
      + "7e003900000001fa78787371007e000e000000077372000e6a6176612e6c616e672e4c6f6e673b8be490cc8f23df0200014a000576616c7565787100"
      + "7e000f0000000000000008740003737472757200025b494dba602676eab2a5020000787000000003000000010000000200000003757200135b4c6a61"
      + "76612e6c616e672e537472696e673badd256e7e91d7b4702000078700000000271007e000d71007e0011737200116a6176612e7574696c2e54726565"
      + "4d61700cc1f63e2d256ae60300014c000a636f6d70617261746f727400164c6a6176612f7574696c2f436f6d70617261746f723b7870707704000000"
      + "017400016b71007e001078737200106a6176612e7574696c2e4c6f63616c657ef811609c30f9ec03000649000868617368636f64654c0007636f756e"
      + "74727971007e00064c000a657874656e73696f6e7371007e00064c00086c616e677561676571007e00064c000673637269707471007e00064c000776"
      + "617269616e7471007e00067870ffffffff7400025553740000740002656e71007e004f71007e004f787372000c6a6176612e696f2e46696c65042da4"
      + "450e0de4ff0300014c00047061746871007e000678707400042f782f797702002f78737200146a6176612e7574696c2e4c696e6b65644c6973740c29"
      + "535d4a608822030000787077040000000271007e001071007e00127871007e000978";
  static final String DESCRIBED = "Ann307.5trueA[1, 2][t1, t2]{a=1, b=2}Bobtruegreen0|7|alphas37|ext4|truetruetrue|[x]5|d42|1234567890123,-123456789012345678901234567890,2.50,7,8,str,[1, 2, 3][a, b]{k=1}en_US/x/y[1, 2]true";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        ByteArrayOutputStream bout = new ByteArrayOutputStream();
        ObjectOutputStream out = new ObjectOutputStream(bout);
        out.writeObject(SerialModel.sample());
        out.close();
        String hex = hex(bout.toByteArray());
        boolean bytes = hex.equals(EXPECTED);
        b.append(" bytes=").append(bytes);
        if (!bytes) {
          int i = 0;
          while (i < hex.length() && i < EXPECTED.length() && hex.charAt(i) == EXPECTED.charAt(i)) i++;
          b.append("(at ").append(i / 2).append(": ").append(hex.substring(Math.max(0, i - 16), Math.min(hex.length(), i + 40))).append(" want ")
              .append(EXPECTED.substring(Math.max(0, i - 16), Math.min(EXPECTED.length(), i + 40))).append(")");
        }
        List<?> back = (List<?>) new ObjectInputStream(new ByteArrayInputStream(unhex(EXPECTED))).readObject();
        String described = SerialModel.describe(back);
        boolean read = described.equals(DESCRIBED);
        b.append(" readJdk=").append(read).append(read ? "" : "(" + described + ")");
        List<?> mine = (List<?>) new ObjectInputStream(new ByteArrayInputStream(bout.toByteArray())).readObject();
        boolean roundTrip = SerialModel.describe(mine).equals(DESCRIBED);
        b.append(" roundTrip=").append(roundTrip);

        SerialModel.Failure f = new SerialModel.Failure("bad", 9);
        f.initCause(new IllegalStateException("inner"));
        bout = new ByteArrayOutputStream();
        out = new ObjectOutputStream(bout);
        out.writeObject(f);
        out.close();
        SerialModel.Failure g = (SerialModel.Failure) new ObjectInputStream(new ByteArrayInputStream(bout.toByteArray())).readObject();
        boolean exception = "bad".equals(g.getMessage()) && g.code == 9 && g.getCause() instanceof IllegalStateException && "inner".equals(g.getCause().getMessage())
            && g.getStackTrace().length == f.getStackTrace().length;
        b.append(" exception=").append(exception).append(exception ? "" : "(" + g + "," + g.code + "," + g.getCause() + ")");

        boolean notSerializable = false, aborted = false;
        bout = new ByteArrayOutputStream();
        out = new ObjectOutputStream(bout);
        try {
          out.writeObject(new Object());
        } catch (NotSerializableException e) {
          notSerializable = "java.lang.Object".equals(e.getMessage());
        }
        out.close();
        try {
          new ObjectInputStream(new ByteArrayInputStream(bout.toByteArray())).readObject();
        } catch (WriteAbortedException e) {
          aborted = e.detail instanceof NotSerializableException;
        }
        b.append(" notSerializable=").append(notSerializable).append(" aborted=").append(aborted);
        long suid = ObjectStreamClass.lookup(SerialModel.Point.class).getSerialVersionUID();
        boolean defaultSuid = suid == 7814887694993916633L;
        b.append(" defaultSuid=").append(defaultSuid).append(defaultSuid ? "" : "(" + suid + ")");
        ok = bytes && read && roundTrip && exception && notSerializable && aborted && defaultSuid;
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "serialization", e);
        b.append(" ").append(e);
        ok = false;
      }
      final boolean result = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(
          "Java serialization: the app's classes and the JDK's, byte for byte as the JDK writes them, read back, exceptions, errors", result, b.toString()));
    }).start();
  }

  static String hex(byte[] a) {
    StringBuilder sb = new StringBuilder();
    for (byte x : a) sb.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
    return sb.toString();
  }
  static byte[] unhex(String s) {
    byte[] a = new byte[s.length() / 2];
    for (int i = 0; i < a.length; i++) a[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
    return a;
  }
}
