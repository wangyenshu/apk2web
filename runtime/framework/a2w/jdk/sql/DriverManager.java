package a2w.jdk.sql;

import java.io.PrintStream;
import java.io.PrintWriter;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Properties;
import java.util.Vector;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * java.sql.DriverManager: the JDBC drivers the app registers (Android bundles none), asked in turn for a connection.
 */
public class DriverManager {
  private static final CopyOnWriteArrayList<Driver> drivers = new CopyOnWriteArrayList<>();
  private static volatile int loginTimeout;
  private static volatile PrintWriter logWriter;
  private static volatile PrintStream logStream;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DriverManager(a2w.Hidden hidden) { }
  private DriverManager() { }

  public static PrintWriter getLogWriter() { return logWriter; }
  public static void setLogWriter(PrintWriter out) {
    logStream = null;
    logWriter = out;
  }

  public static Connection getConnection(String url, Properties info) throws SQLException { return connect(url, info); }
  public static Connection getConnection(String url, String user, String password) throws SQLException {
    Properties info = new Properties();
    if (user != null) info.put("user", user);
    if (password != null) info.put("password", password);
    return connect(url, info);
  }
  public static Connection getConnection(String url) throws SQLException { return connect(url, new Properties()); }

  private static Connection connect(String url, Properties info) throws SQLException {
    if (url == null) throw new SQLException("The url cannot be null", "08001");
    println("DriverManager.getConnection(\"" + url + "\")");
    SQLException reason = null;
    for (Driver d : drivers) {
      try {
        println("    trying " + d.getClass().getName());
        Connection con = d.connect(url, info);
        if (con != null) {
          println("getConnection returning " + d.getClass().getName());
          return con;
        }
      } catch (SQLException ex) {
        if (reason == null) reason = ex;
      }
    }
    if (reason != null) {
      println("getConnection failed: " + reason);
      throw reason;
    }
    println("getConnection: no suitable driver found for " + url);
    throw new SQLException("No suitable driver found for " + url, "08001");
  }

  public static Driver getDriver(String url) throws SQLException {
    println("DriverManager.getDriver(\"" + url + "\")");
    for (Driver d : drivers) {
      try {
        if (d.acceptsURL(url)) {
          println("getDriver returning " + d.getClass().getName());
          return d;
        }
      } catch (SQLException e) {
        // the next one
      }
    }
    println("getDriver: no suitable driver");
    throw new SQLException("No suitable driver", "08001");
  }

  public static void registerDriver(Driver driver) throws SQLException {
    if (driver == null) throw new NullPointerException();
    drivers.addIfAbsent(driver);
    println("registerDriver: " + driver);
  }

  public static void deregisterDriver(Driver driver) throws SQLException {
    if (driver == null) return;
    println("DriverManager.deregisterDriver: " + driver);
    if (!drivers.remove(driver)) println("    couldn't find driver to unload");
  }

  public static Enumeration<Driver> getDrivers() {
    Vector<Driver> result = new Vector<>(drivers);
    return result.elements();
  }

  public static void setLoginTimeout(int seconds) { loginTimeout = seconds; }
  public static int getLoginTimeout() { return loginTimeout; }

  @Deprecated public static void setLogStream(PrintStream out) {
    logStream = out;
    logWriter = out == null ? null : new PrintWriter(out);
  }
  @Deprecated public static PrintStream getLogStream() { return logStream; }

  public static void println(String message) {
    PrintWriter w = logWriter;
    if (w != null) {
      w.println(message);
      w.flush();
    }
  }
}
