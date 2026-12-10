package android.app.people;

import android.content.Context;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.os.Parcel;
import android.text.TextUtils;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The conversations' statuses (PeopleService's DataManager): a conversation is one of the app's long-lived shortcuts,
 * and its statuses, by ID, are kept with the system's data of the user (/data/system_ce/0/people, kept by the page);
 * statuses past their end time are pruned.
 */
public final class PeopleManager {
  private final Context mContext;

  /** @hide the system service object (SystemServices) */
  public PeopleManager(Context context) {
    mContext = context;
  }

  private static final Object sLock = new Object();
  private static Map<String, LinkedHashMap<String, ConversationStatus>> sStatuses;

  private static File file() { return new File("/data/system_ce/0/people/statuses"); }

  private static Map<String, LinkedHashMap<String, ConversationStatus>> statuses() {
    if (sStatuses != null) return sStatuses;
    sStatuses = new LinkedHashMap<>();
    File f = file();
    if (f.length() > 0) {
      Parcel p = Parcel.obtain();
      try (FileInputStream in = new FileInputStream(f)) {
        byte[] b = new byte[(int) f.length()];
        int n = 0;
        while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; }
        p.unmarshall(b, 0, n);
        p.setDataPosition(0);
        int conversations = p.readInt();
        for (int i = 0; i < conversations; i++) {
          String id = p.readString();
          ArrayList<ConversationStatus> list = p.createTypedArrayList(ConversationStatus.CREATOR);
          LinkedHashMap<String, ConversationStatus> m = new LinkedHashMap<>();
          for (ConversationStatus s : list) m.put(s.getId(), s);
          sStatuses.put(id, m);
        }
      } catch (Exception e) {
        android.util.Log.w("PeopleManager", "statuses unreadable: " + e);
      } finally {
        p.recycle();
      }
    }
    return sStatuses;
  }

  private static void save() {
    Parcel p = Parcel.obtain();
    try {
      p.writeInt(sStatuses.size());
      for (Map.Entry<String, LinkedHashMap<String, ConversationStatus>> e : sStatuses.entrySet()) {
        p.writeString(e.getKey());
        p.writeTypedList(new ArrayList<>(e.getValue().values()));
      }
      File f = file();
      f.getParentFile().mkdirs();
      try (FileOutputStream out = new FileOutputStream(f)) { out.write(p.marshall()); }
    } catch (Exception e) {
      android.util.Log.w("PeopleManager", "statuses not saved: " + e);
    } finally {
      p.recycle();
    }
  }

  /** DataManager.getConversationInfoOrThrow: the app's long-lived shortcut with the ID */
  private void conversation(String conversationId) {
    ShortcutManager sm = mContext.getSystemService(ShortcutManager.class);
    if (sm != null) {
      for (ShortcutInfo s : sm.getShortcuts(ShortcutManager.FLAG_MATCH_DYNAMIC | ShortcutManager.FLAG_MATCH_PINNED
          | ShortcutManager.FLAG_MATCH_CACHED | ShortcutManager.FLAG_MATCH_MANIFEST)) {
        if (s.getId().equals(conversationId) && s.isLongLived()) return;
      }
    }
    throw new IllegalArgumentException("Conversation does not exist");
  }

  /** statuses past their end time go (DataManager.pruneExpiredConversationStatuses) */
  private static void prune(LinkedHashMap<String, ConversationStatus> m) {
    long now = System.currentTimeMillis();
    m.values().removeIf(s -> s.getEndTimeMillis() >= 0 && now >= s.getEndTimeMillis());
  }

  /**
   * Sets or updates a {@link ConversationStatus} for a conversation (statuses are matched by ID).
   *
   * @param conversationId the {@link ShortcutInfo#getId() id} of the shortcut backing the conversation
   * @param status the current status for the given conversation
   */
  public void addOrUpdateStatus(String conversationId, ConversationStatus status) {
    if (TextUtils.isEmpty(conversationId)) throw new IllegalArgumentException();
    Objects.requireNonNull(status);
    conversation(conversationId);
    synchronized (sLock) {
      LinkedHashMap<String, ConversationStatus> m = statuses().computeIfAbsent(conversationId, k -> new LinkedHashMap<>());
      m.put(status.getId(), status);
      prune(m);
      save();
    }
  }

  /** Unpublishes a given status from the given conversation. */
  public void clearStatus(String conversationId, String statusId) {
    if (TextUtils.isEmpty(conversationId)) throw new IllegalArgumentException();
    if (TextUtils.isEmpty(statusId)) throw new IllegalArgumentException();
    conversation(conversationId);
    synchronized (sLock) {
      LinkedHashMap<String, ConversationStatus> m = statuses().get(conversationId);
      if (m != null && m.remove(statusId) != null) save();
    }
  }

  /** Removes all published statuses for the given conversation. */
  public void clearStatuses(String conversationId) {
    if (TextUtils.isEmpty(conversationId)) throw new IllegalArgumentException();
    conversation(conversationId);
    synchronized (sLock) {
      if (statuses().remove(conversationId) != null) save();
    }
  }

  /** Returns all of the currently published statuses for a given conversation. */
  public List<ConversationStatus> getStatuses(String conversationId) {
    if (TextUtils.isEmpty(conversationId)) throw new IllegalArgumentException();
    conversation(conversationId);
    synchronized (sLock) {
      LinkedHashMap<String, ConversationStatus> m = statuses().get(conversationId);
      if (m == null) return new ArrayList<>();
      prune(m);
      return new ArrayList<>(m.values());
    }
  }
}
