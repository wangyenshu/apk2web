package a2w.jdk.sql;

/** java.sql.DataTruncation: a value cut short on reading (a warning, SQLState 01004) or writing (22001). */
public class DataTruncation extends SQLWarning {
  private static final long serialVersionUID = 6464298989504059473L;
  private int index;
  private boolean parameter, read;
  private int dataSize, transferSize;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DataTruncation(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  public DataTruncation(int index, boolean parameter, boolean read, int dataSize, int transferSize) {
    super("Data truncation", read ? "01004" : "22001");
    this.index = index;
    this.parameter = parameter;
    this.read = read;
    this.dataSize = dataSize;
    this.transferSize = transferSize;
  }
  public DataTruncation(int index, boolean parameter, boolean read, int dataSize, int transferSize, Throwable cause) {
    super("Data truncation", read ? "01004" : "22001", cause);
    this.index = index;
    this.parameter = parameter;
    this.read = read;
    this.dataSize = dataSize;
    this.transferSize = transferSize;
  }

  public int getIndex() { return index; }
  public boolean getParameter() { return parameter; }
  public boolean getRead() { return read; }
  public int getDataSize() { return dataSize; }
  public int getTransferSize() { return transferSize; }
}
