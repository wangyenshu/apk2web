package android.os;

public final class Message implements Parcelable {
  public int what, arg1, arg2;
  public Object obj;
  public Messenger replyTo;
  /** the uid that sent the message (-1 when not sent across a messenger) */
  public int sendingUid = -1;
  long when;
  Handler target;
  Runnable callback;
  Message next;
  Bundle data;
  boolean async;
  public boolean isAsynchronous() { return async; }
  public void setAsynchronous(boolean a) { async = a; }

  public Message() {}
  public static Message obtain() { return new Message(); }
  public static Message obtain(Handler h) { Message m = new Message(); m.target = h; return m; }
  public static Message obtain(Handler h, int what) { Message m = obtain(h); m.what = what; return m; }
  public static Message obtain(Handler h, int what, Object obj) { Message m = obtain(h, what); m.obj = obj; return m; }
  public static Message obtain(Handler h, int what, int a1, int a2) { Message m = obtain(h, what); m.arg1 = a1; m.arg2 = a2; return m; }
  public static Message obtain(Handler h, int what, int a1, int a2, Object obj) { Message m = obtain(h, what, a1, a2); m.obj = obj; return m; }
  public static Message obtain(Handler h, Runnable r) { Message m = obtain(h); m.callback = r; return m; }
  public static Message obtain(Message o) { Message m = new Message(); m.what = o.what; m.arg1 = o.arg1; m.arg2 = o.arg2; m.obj = o.obj; m.target = o.target; m.callback = o.callback; m.data = o.data; return m; }
  public void recycle() {}
  /** this message takes on another's contents (not its target or callback) */
  public void copyFrom(Message o) {
    async = o.async;
    what = o.what;
    arg1 = o.arg1;
    arg2 = o.arg2;
    obj = o.obj;
    replyTo = o.replyTo;
    sendingUid = o.sendingUid;
    data = o.data != null ? (Bundle) o.data.clone() : null;
  }
  public int describeContents() { return 0; }
  public void writeToParcel(Parcel dest, int flags) {
    if (callback != null) throw new RuntimeException("Can't marshal callbacks across processes.");
    dest.writeInt(what);
    dest.writeInt(arg1);
    dest.writeInt(arg2);
    if (obj != null) {
      if (!(obj instanceof Parcelable)) throw new RuntimeException("Can't marshal non-Parcelable objects across processes.");
      dest.writeInt(1);
      dest.writeParcelable((Parcelable) obj, flags);
    } else dest.writeInt(0);
    dest.writeLong(when);
    dest.writeBundle(data);
    Messenger.writeMessengerOrNullToParcel(replyTo, dest);
    dest.writeInt(sendingUid);
  }
  public static final Parcelable.Creator<Message> CREATOR = new Parcelable.Creator<Message>() {
    public Message createFromParcel(Parcel source) {
      Message m = Message.obtain();
      m.what = source.readInt();
      m.arg1 = source.readInt();
      m.arg2 = source.readInt();
      if (source.readInt() != 0) m.obj = source.readParcelable(Message.class.getClassLoader());
      m.when = source.readLong();
      m.data = source.readBundle();
      m.replyTo = Messenger.readMessengerOrNullFromParcel(source);
      m.sendingUid = source.readInt();
      return m;
    }
    public Message[] newArray(int size) { return new Message[size]; }
  };
  public Handler getTarget() { return target; }
  public void setTarget(Handler h) { target = h; }
  public Runnable getCallback() { return callback; }
  public long getWhen() { return when; }
  public Bundle getData() { if (data == null) data = new Bundle(); return data; }
  public Bundle peekData() { return data; }
  public void setData(Bundle b) { data = b; }
  public void sendToTarget() { target.sendMessage(this); }
  /** as Looper.dump shows it: when relative to now */
  String toString(long now) {
    StringBuilder b = new StringBuilder("{ when=");
    long d = when - now;   // TimeUtils.formatDuration: +1s234ms, -15ms, 0
    if (d == 0) b.append('0');
    else {
      b.append(d > 0 ? '+' : '-');
      d = Math.abs(d);
      if (d >= 1000) b.append(d / 1000).append('s');
      b.append(d % 1000).append("ms");
    }
    if (target != null) {
      if (callback != null) b.append(" callback=").append(callback.getClass().getName());
      else b.append(" what=").append(what);
      if (arg1 != 0) b.append(" arg1=").append(arg1);
      if (arg2 != 0) b.append(" arg2=").append(arg2);
      if (obj != null) b.append(" obj=").append(obj);
      b.append(" target=").append(target.getClass().getName());
    } else {
      b.append(" barrier=").append(arg1);
    }
    return b.append(" }").toString();
  }
  public String toString() { return "Message{what=" + what + " obj=" + obj + (target != null ? " target=" + target.getClass().getName() : "") + (callback != null ? " callback=" + callback.getClass().getName() : "") + "}"; }
}
