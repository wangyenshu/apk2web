// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in (AOSP's parser).
package android.util;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** (deprecated) Event log tag names, from an event-log-tags file: "number name (description)" lines. */
@Deprecated
public class EventLogTags {
  private static final String TAG = "EventLogTags";
  private static final String TAGS_FILE = "/system/etc/event-log-tags";
  private static final Pattern COMMENT_PATTERN = Pattern.compile("^\\s*(#.*)?$");
  private static final Pattern TAG_PATTERN = Pattern.compile("^\\s*(\\d+)\\s+(\\w+)\\s*(\\(.*\\))?\\s*$");
  private final HashMap<String, Description> mNameMap = new HashMap<>();
  private final HashMap<Integer, Description> mTagMap = new HashMap<>();

  public static class Description {
    public final int mTag;
    public final String mName;
    Description(int tag, String name) { mTag = tag; mName = name; }
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Description(a2w.Hidden hidden) { this(0, null); }
  }

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EventLogTags(a2w.Hidden hidden) { }
  /** the system's tags file (the page has none: FileNotFoundException) */
  public EventLogTags() throws IOException { this(new BufferedReader(new FileReader(TAGS_FILE), 256)); }
  public EventLogTags(BufferedReader input) throws IOException {
    String line;
    while ((line = input.readLine()) != null) {
      Matcher m = COMMENT_PATTERN.matcher(line);
      if (m.matches()) continue;
      m = TAG_PATTERN.matcher(line);
      if (!m.matches()) { Log.wtf(TAG, "Bad entry: " + line); continue; }
      try {
        int tag = Integer.parseInt(m.group(1));
        Description d = new Description(tag, m.group(2));
        mNameMap.put(d.mName, d);
        mTagMap.put(d.mTag, d);
      } catch (NumberFormatException e) {
        Log.wtf(TAG, "Error in " + TAGS_FILE + ": " + line, e);
      }
    }
  }
  public Description get(String name) { return mNameMap.get(name); }
  public Description get(int tag) { return mTagMap.get(tag); }
}
