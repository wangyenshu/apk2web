// A geoid map tile (AOSP's nano proto S2TileProto, from geoid_map's s2_tile.proto), decoded by hand: 1 tile_key,
// 2 byte_buffer, 3 byte_jpeg, 4 byte_png.
package com.android.internal.location.altitude.nano;

public final class S2TileProto {
  public String tileKey = "";
  public byte[] byteBuffer = new byte[0];
  public byte[] byteJpeg = new byte[0];
  public byte[] bytePng = new byte[0];

  public static S2TileProto parseFrom(byte[] data) throws java.io.IOException {
    S2TileProto t = new S2TileProto();
    ProtoReader r = new ProtoReader(data);
    while (r.more()) {
      int tag = r.varint32();
      switch (tag) {
        case (1 << 3) | 2: t.tileKey = new String(r.bytes(), java.nio.charset.StandardCharsets.UTF_8); break;
        case (2 << 3) | 2: t.byteBuffer = r.bytes(); break;
        case (3 << 3) | 2: t.byteJpeg = r.bytes(); break;
        case (4 << 3) | 2: t.bytePng = r.bytes(); break;
        default: r.skip(tag);
      }
    }
    return t;
  }
}
