// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/** The commands a session allows a controller. */
public final class Session2CommandGroup implements Parcelable {
  public static final Parcelable.Creator<Session2CommandGroup> CREATOR = new Parcelable.Creator<Session2CommandGroup>() {
    @Override public Session2CommandGroup createFromParcel(Parcel in) { return new Session2CommandGroup(in); }
    @Override public Session2CommandGroup[] newArray(int size) { return new Session2CommandGroup[size]; }
  };

  private final Set<Session2Command> mCommands = new HashSet<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Session2CommandGroup(a2w.Hidden hidden) { }
  Session2CommandGroup(Collection<Session2Command> commands) {
    if (commands != null) mCommands.addAll(commands);
  }
  Session2CommandGroup(Parcel in) {
    int n = in.readInt();
    for (int i = 0; i < n; i++) mCommands.add(Session2Command.CREATOR.createFromParcel(in));
  }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    if (dest == null) throw new IllegalArgumentException("parcel shouldn't be null");
    dest.writeInt(mCommands.size());
    for (Session2Command c : mCommands) c.writeToParcel(dest, flags);
  }
  public Set<Session2Command> getCommands() { return new HashSet<>(mCommands); }
  public boolean hasCommand(Session2Command command) {
    if (command == null) throw new IllegalArgumentException("command shouldn't be null");
    return mCommands.contains(command);
  }
  public boolean hasCommand(int commandCode) {
    if (commandCode == Session2Command.COMMAND_CODE_CUSTOM) throw new IllegalArgumentException("Use hasCommand(Command) for custom command");
    for (Session2Command c : mCommands) if (c.getCommandCode() == commandCode) return true;
    return false;
  }
  @Override public boolean equals(Object obj) { return obj instanceof Session2CommandGroup && mCommands.equals(((Session2CommandGroup) obj).mCommands); }
  @Override public int hashCode() { return mCommands.hashCode(); }

  /** Builds a group of commands. */
  public static final class Builder {
    private final Set<Session2Command> mCommands;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { mCommands = new HashSet<>(); }
    public Builder() { mCommands = new HashSet<>(); }
    public Builder(Session2CommandGroup commandGroup) {
      if (commandGroup == null) throw new IllegalArgumentException("command group shouldn't be null");
      mCommands = commandGroup.getCommands();
    }
    public Builder addCommand(Session2Command command) {
      if (command == null) throw new IllegalArgumentException("command shouldn't be null");
      mCommands.add(command);
      return this;
    }
    public Builder removeCommand(Session2Command command) {
      if (command == null) throw new IllegalArgumentException("command shouldn't be null");
      mCommands.remove(command);
      return this;
    }
    public Session2CommandGroup build() { return new Session2CommandGroup(mCommands); }
  }
}
