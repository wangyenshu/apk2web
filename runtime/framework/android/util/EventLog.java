package android.util;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.nio.ByteOrder;
import java.nio.ByteBuffer;
import java.nio.BufferUnderflowException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Objects;

/**
 * android.util.EventLog: binary events kept in the page's own log buffer (the last 1,000), which readEvents reads back.
 * No event-log-tags file is installed, so tags have no names. Event is AOSP's (frameworks/base
 * core/java/android/util/EventLog.java, Apache License 2.0; annotations removed), with the logger's entries made here.
 */
public class EventLog {
  private static final String TAG = "EventLog";
  private static final int LIMIT = 1000;
  private static final ArrayList<Event> LOG = new ArrayList<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EventLog(a2w.Hidden hidden) { }
  /** (the class is all static) */
  public EventLog() { }

  private static int write(int tag, Object data, int bytes) {
    Event e = new Event(Event.make(tag, android.os.Process.myPid(), android.os.Process.myTid(), android.os.Process.myUid(),
        System.currentTimeMillis() * 1_000_000L + System.nanoTime() % 1_000_000L, data));
    synchronized (LOG) {
      if (LOG.size() == LIMIT) LOG.remove(0);
      LOG.add(e);
    }
    return bytes;
  }

  /** (runtime) a logger entry of this process now, for the other logs' events (SecurityLog's) */
  public static byte[] a2w$entry(int tag, Object value) {
    return Event.make(tag, android.os.Process.myPid(), android.os.Process.myTid(), android.os.Process.myUid(),
        System.currentTimeMillis() * 1_000_000L + System.nanoTime() % 1_000_000L, value);
  }
  /** (runtime) a list item as the logger writes it */
  public static Object a2w$item(Object o) { return item(o); }

  private static Object item(Object o) {
    if (o == null) return "NULL";
    if (o instanceof Integer || o instanceof Long || o instanceof Float || o instanceof String) return o;
    return o.toString();
  }

  public static int writeEvent(int tag, int value) { return write(tag, value, 4 + 1 + 4); }

  public static int writeEvent(int tag, long value) { return write(tag, value, 4 + 1 + 8); }

  public static int writeEvent(int tag, float value) { return write(tag, value, 4 + 1 + 4); }

  public static int writeEvent(int tag, String str) {
    String s = str == null ? "NULL" : str;
    return write(tag, s, 4 + 1 + 4 + s.length());
  }

  public static int writeEvent(int tag, Object... list) {
    if (list == null) return writeEvent(tag, (String) null);
    Object[] l = new Object[list.length];
    int bytes = 4 + 2;
    for (int i = 0; i < list.length; i++) {
      l[i] = item(list[i]);
      bytes += 1 + (l[i] instanceof Long ? 8 : l[i] instanceof String ? 4 + ((String) l[i]).length() : 4);
    }
    return write(tag, l, bytes);
  }

  /** the events in the log with these tags, oldest first */
  public static void readEvents(int[] tags, Collection<Event> output) throws IOException {
    synchronized (LOG) {
      for (Event e : LOG) for (int t : tags) if (e.getTag() == t) { output.add(e); break; }
    }
  }

  public static String getTagName(int tag) { return null; }

  public static int getTagCode(String name) { return -1; }

  /** an event (AOSP's, below): the logger's entry with its header, tag and encoded value */
  public static final class Event {
      private final ByteBuffer mBuffer;
      private Exception mLastWtf;

      // Layout of event log entry received from Android logger.
      //  see system/logging/liblog/include/log/log_read.h
      private static final int LENGTH_OFFSET = 0;
      private static final int HEADER_SIZE_OFFSET = 2;
      private static final int PROCESS_OFFSET = 4;
      private static final int THREAD_OFFSET = 8;
      private static final int SECONDS_OFFSET = 12;
      private static final int NANOSECONDS_OFFSET = 16;
      private static final int UID_OFFSET = 24;

      // Layout for event log v1 format, v2 and v3 use HEADER_SIZE_OFFSET
      private static final int V1_PAYLOAD_START = 20;
      private static final int TAG_LENGTH = 4;

      // Value types
      private static final byte INT_TYPE    = 0;
      private static final byte LONG_TYPE   = 1;
      private static final byte STRING_TYPE = 2;
      private static final byte LIST_TYPE   = 3;
      private static final byte FLOAT_TYPE = 4;

      /** @param data containing event, read from the system */

      /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
      public Event(a2w.Hidden hidden) { this(make(0, 0, 0, 0, 0, null)); }

      /** (runtime) an event as the logger delivers it: a v4 header (28 bytes), the tag and the encoded value */
      static byte[] make(int tag, int pid, int tid, int uid, long timeNanos, Object value) {
          byte[] payload = encodeObject(value);
          ByteBuffer b = ByteBuffer.allocate(HEADER_V4 + TAG_LENGTH + payload.length).order(ByteOrder.nativeOrder());
          b.putShort(LENGTH_OFFSET, (short) (TAG_LENGTH + payload.length));
          b.putShort(HEADER_SIZE_OFFSET, (short) HEADER_V4);
          b.putInt(PROCESS_OFFSET, pid);
          b.putInt(THREAD_OFFSET, tid);
          b.putInt(SECONDS_OFFSET, (int) Math.floorDiv(timeNanos, 1_000_000_000L));
          b.putInt(NANOSECONDS_OFFSET, (int) Math.floorMod(timeNanos, 1_000_000_000L));
          b.putInt(UID_OFFSET, uid);
          b.putInt(HEADER_V4, tag);
          System.arraycopy(payload, 0, b.array(), HEADER_V4 + TAG_LENGTH, payload.length);
          return b.array();
      }
      private static final int HEADER_V4 = 28;

      /*package*/ Event(byte[] data) {
          mBuffer = ByteBuffer.wrap(data);
          mBuffer.order(ByteOrder.nativeOrder());
      }

      /** @return the process ID which wrote the log entry */
      public int getProcessId() {
          return mBuffer.getInt(PROCESS_OFFSET);
      }

      /**
       * @return the UID which wrote the log entry
       * @hide
       */

      public int getUid() {
          try {
              return mBuffer.getInt(UID_OFFSET);
          } catch (IndexOutOfBoundsException e) {
              // buffer won't contain the UID if the caller doesn't have permission.
              return -1;
          }
      }

      /** @return the thread ID which wrote the log entry */
      public int getThreadId() {
          return mBuffer.getInt(THREAD_OFFSET);
      }

      /** @return the wall clock time when the entry was written */
      public long getTimeNanos() {
          return mBuffer.getInt(SECONDS_OFFSET) * 1000000000l
                  + mBuffer.getInt(NANOSECONDS_OFFSET);
      }

      /** @return the type tag code of the entry */
      public int getTag() {
          return mBuffer.getInt(getHeaderSize());
      }

      private int getHeaderSize() {
          int length = mBuffer.getShort(HEADER_SIZE_OFFSET);
          if (length != 0) {
              return length;
          }
          return V1_PAYLOAD_START;
      }
      /** @return one of Integer, Long, Float, String, null, or Object[] of same. */
      public synchronized Object getData() {
          try {
              int offset = getHeaderSize();
              mBuffer.limit(offset + mBuffer.getShort(LENGTH_OFFSET));
              if ((offset + TAG_LENGTH) >= mBuffer.limit()) {
                  // no payload
                  return null;
              }
              mBuffer.position(offset + TAG_LENGTH); // Just after the tag.
              return decodeObject();
          } catch (IllegalArgumentException e) {
              Log.wtf(TAG, "Illegal entry payload: tag=" + getTag(), e);
              mLastWtf = e;
              return null;
          } catch (BufferUnderflowException e) {
              Log.wtf(TAG, "Truncated entry payload: tag=" + getTag(), e);
              mLastWtf = e;
              return null;
          }
      }

      /**
       * Construct a new EventLog object from the current object, copying all log metadata
       * but replacing the actual payload with the content provided.
       * @hide
       */
      public Event withNewData(Object object) {
          byte[] payload = encodeObject(object);
          if (payload.length > 65535 - TAG_LENGTH) {
              throw new IllegalArgumentException("Payload too long");
          }
          int headerLength = getHeaderSize();
          byte[] newBytes = new byte[headerLength + TAG_LENGTH + payload.length];
          // Copy header (including the 4 bytes of tag integer at the beginning of payload)
          System.arraycopy(mBuffer.array(), 0, newBytes, 0, headerLength + TAG_LENGTH);
          // Fill in encoded objects
          System.arraycopy(payload, 0, newBytes, headerLength + TAG_LENGTH, payload.length);
          Event result = new Event(newBytes);
          // Patch payload length in header
          result.mBuffer.putShort(LENGTH_OFFSET, (short) (payload.length + TAG_LENGTH));
          return result;
      }

      /** @return the loggable item at the current position in mBuffer. */
      private Object decodeObject() {
          byte type = mBuffer.get();
          switch (type) {
          case INT_TYPE:
              return mBuffer.getInt();

          case LONG_TYPE:
              return mBuffer.getLong();

          case FLOAT_TYPE:
              return mBuffer.getFloat();

          case STRING_TYPE:
              try {
                  int length = mBuffer.getInt();
                  int start = mBuffer.position();
                  mBuffer.position(start + length);
                  return new String(mBuffer.array(), start, length, "UTF-8");
              } catch (UnsupportedEncodingException e) {
                  Log.wtf(TAG, "UTF-8 is not supported", e);
                  mLastWtf = e;
                  return null;
              }

          case LIST_TYPE:
              int length = mBuffer.get();
              if (length < 0) length += 256;  // treat as signed byte
              Object[] array = new Object[length];
              for (int i = 0; i < length; ++i) array[i] = decodeObject();
              return array;

          default:
              throw new IllegalArgumentException("Unknown entry type: " + type);
          }
      }

      private static byte[] encodeObject(Object object) {
          if (object == null) {
              return new byte[0];
          }
          if (object instanceof Integer) {
              return ByteBuffer.allocate(1 + 4)
                      .order(ByteOrder.nativeOrder())
                      .put(INT_TYPE)
                      .putInt((Integer) object)
                      .array();
          } else if (object instanceof Long) {
              return ByteBuffer.allocate(1 + 8)
                      .order(ByteOrder.nativeOrder())
                      .put(LONG_TYPE)
                      .putLong((Long) object)
                      .array();
          } else if (object instanceof Float) {
              return ByteBuffer.allocate(1 + 4)
                      .order(ByteOrder.nativeOrder())
                      .put(FLOAT_TYPE)
                      .putFloat((Float) object)
                      .array();
          } else if (object instanceof String) {
              String string = (String) object;
              byte[] bytes;
              try {
                  bytes = string.getBytes("UTF-8");
              } catch (UnsupportedEncodingException e) {
                  bytes = new byte[0];
              }
              return ByteBuffer.allocate(1 + 4 + bytes.length)
                       .order(ByteOrder.nativeOrder())
                       .put(STRING_TYPE)
                       .putInt(bytes.length)
                       .put(bytes)
                       .array();
          } else if (object instanceof Object[]) {
              Object[] objects = (Object[]) object;
              if (objects.length > 255) {
                  throw new IllegalArgumentException("Object array too long");
              }
              byte[][] bytes = new byte[objects.length][];
              int totalLength = 0;
              for (int i = 0; i < objects.length; i++) {
                  bytes[i] = encodeObject(objects[i]);
                  totalLength += bytes[i].length;
              }
              ByteBuffer buffer = ByteBuffer.allocate(1 + 1 + totalLength)
                      .order(ByteOrder.nativeOrder())
                      .put(LIST_TYPE)
                      .put((byte) objects.length);
              for (int i = 0; i < objects.length; i++) {
                  buffer.put(bytes[i]);
              }
              return buffer.array();
          } else {
              throw new IllegalArgumentException("Unknown object type " + object);
          }
      }

      /** @hide */
      public static Event fromBytes(byte[] data) {
          return new Event(data);
      }

      /** @hide */
      public byte[] getBytes() {
          byte[] bytes = mBuffer.array();
          return Arrays.copyOf(bytes, bytes.length);
      }

      /**
       * Retreive the last WTF error generated by this object.
       * @hide
       */
      //VisibleForTesting
      public Exception getLastError() {
          return mLastWtf;
      }

      /**
       * Clear the error state for this object.
       * @hide
       */
      //VisibleForTesting
      public void clearError() {
          mLastWtf = null;
      }

      /**
       * @hide
       */
      @Override
      public boolean equals(Object o) {
          // Not using ByteBuffer.equals since it takes buffer position into account and we
          // always use absolute positions here.
          if (this == o) return true;
          if (o == null || getClass() != o.getClass()) return false;
          Event other = (Event) o;
          return Arrays.equals(mBuffer.array(), other.mBuffer.array());
      }

      /**
       * @hide
       */
      @Override
      public int hashCode() {
          // Not using ByteBuffer.hashCode since it takes buffer position into account and we
          // always use absolute positions here.
          return Arrays.hashCode(mBuffer.array());
      }
  }
}
