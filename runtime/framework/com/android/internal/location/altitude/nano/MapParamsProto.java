// The geoid map parameters (AOSP's nano proto MapParamsProto, from geoid_map's map_params.proto), decoded by hand:
// 1 map_s2_level, 2 cache_tile_s2_level, 3 disk_tile_s2_level, 4 model_a_meters, 5 model_b_meters,
// 6 model_rmse_meters.
package com.android.internal.location.altitude.nano;

public final class MapParamsProto {
  public int mapS2Level;
  public int cacheTileS2Level;
  public int diskTileS2Level;
  public double modelAMeters;
  public double modelBMeters;
  public double modelRmseMeters;

  public static MapParamsProto parseFrom(byte[] data) throws java.io.IOException {
    MapParamsProto m = new MapParamsProto();
    ProtoReader r = new ProtoReader(data);
    while (r.more()) {
      int tag = r.varint32();
      switch (tag) {
        case (1 << 3): m.mapS2Level = r.varint32(); break;
        case (2 << 3): m.cacheTileS2Level = r.varint32(); break;
        case (3 << 3): m.diskTileS2Level = r.varint32(); break;
        case (4 << 3) | 1: m.modelAMeters = r.fixedDouble(); break;
        case (5 << 3) | 1: m.modelBMeters = r.fixedDouble(); break;
        case (6 << 3) | 1: m.modelRmseMeters = r.fixedDouble(); break;
        default: r.skip(tag);
      }
    }
    return m;
  }
}
