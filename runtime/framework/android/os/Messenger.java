package android.os;

/** A handler reference that crosses parcels within the app: its binder leads back to the handler. */
public final class Messenger implements Parcelable {
  private final Handler target;
  private final MessengerBinder mBinder;
  /** the binder of a messenger: it keeps the handler */
  private static final class MessengerBinder extends Binder {
    final Handler target;
    MessengerBinder(Handler h) { super("android.os.IMessenger"); target = h; }
  }
  public Messenger(Handler h) { target = h; mBinder = new MessengerBinder(h); }
  public Messenger(IBinder b) {
    mBinder = b instanceof MessengerBinder ? (MessengerBinder) b : null;
    target = mBinder != null ? mBinder.target : null;
  }
  public void send(Message m) throws RemoteException {
    if (target == null) throw new DeadObjectException();
    target.sendMessage(m);
  }
  public IBinder getBinder() { return mBinder != null ? mBinder : new Binder(); }
  public int describeContents() { return 0; }
  public void writeToParcel(Parcel p, int f) { p.writeStrongBinder(getBinder()); }
  public static void writeMessengerOrNullToParcel(Messenger messenger, Parcel out) { out.writeStrongBinder(messenger != null ? messenger.getBinder() : null); }
  public static Messenger readMessengerOrNullFromParcel(Parcel in) { IBinder b = in.readStrongBinder(); return b != null ? new Messenger(b) : null; }
  public static final Parcelable.Creator<Messenger> CREATOR = new Parcelable.Creator<Messenger>() {
    public Messenger createFromParcel(Parcel in) { IBinder b = in.readStrongBinder(); return b != null ? new Messenger(b) : null; }
    public Messenger[] newArray(int size) { return new Messenger[size]; }
  };
  @Override public boolean equals(Object o) { return o instanceof Messenger && ((Messenger) o).getBinder() == getBinder() && mBinder != null; }
  @Override public int hashCode() { return mBinder != null ? mBinder.hashCode() : 0; }
}
