// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.util;

public interface Dumpable {
  void dump(java.io.PrintWriter p0, java.lang.String[] p1);
  default java.lang.String getDumpableName() { return getClass().getName(); }
}
