package android.os;

/** android.os.StatFs: the virtual file system as a 4 GiB device in 4 KiB blocks, half of it free. */
public class StatFs {
  public StatFs(String path) {}
  public void restat(String path) {}
  public int getBlockSize() { return 4096; }
  public int getBlockCount() { return 1 << 20; }
  public int getFreeBlocks() { return 1 << 19; }
  public int getAvailableBlocks() { return 1 << 19; }
  public long getBlockSizeLong() { return getBlockSize(); }
  public long getBlockCountLong() { return getBlockCount(); }
  public long getFreeBlocksLong() { return getFreeBlocks(); }
  public long getAvailableBlocksLong() { return getAvailableBlocks(); }
  public long getFreeBytes() { return getFreeBlocksLong() * getBlockSizeLong(); }
  public long getAvailableBytes() { return getAvailableBlocksLong() * getBlockSizeLong(); }
  public long getTotalBytes() { return getBlockCountLong() * getBlockSizeLong(); }
}
