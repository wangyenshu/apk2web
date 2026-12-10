// Generated from AOSP platform/frameworks/base@cc8bb19595c6 core/proto/android/service/notification.proto (Apache License
// 2.0) as protoc's javastream plugin writes it: ConditionProto's field ids (type, count and number) and enum values.
package android.service.notification;

/** @hide */
public final class ConditionProto {
  private ConditionProto() {}
  public static final long ID = 0x0000010900000001L;       // optional string id = 1
  public static final long SUMMARY = 0x0000010900000002L;  // optional string summary = 2
  public static final long LINE_1 = 0x0000010900000003L;   // optional string line_1 = 3
  public static final long LINE_2 = 0x0000010900000004L;   // optional string line_2 = 4
  public static final long ICON = 0x0000010500000005L;     // optional int32 icon = 5
  public static final long STATE = 0x0000010e00000006L;    // optional State state = 6
  public static final long FLAGS = 0x0000010500000007L;    // optional int32 flags = 7
  public static final int STATE_FALSE = 0;
  public static final int STATE_TRUE = 1;
  public static final int STATE_UNKNOWN = 2;
  public static final int STATE_ERROR = 3;
}
