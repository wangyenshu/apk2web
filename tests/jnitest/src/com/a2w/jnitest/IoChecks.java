package com.a2w.jnitest;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.LineNumberReader;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PipedReader;
import java.io.PipedWriter;
import java.io.SequenceInputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;

/**
 * java.io and java.lang pieces TeaVM lacks: LineNumberReader, character pipes between threads, SequenceInputStream,
 * a FileOutputStream that truncates, has a descriptor and a channel, sized byte pipes, new String(ascii, hibyte), and
 * an exception without a stack trace (Exception's four-argument constructor).
 */
final class IoChecks {
  private IoChecks() {}

  /** an exception that asks for no stack trace, as coroutine libraries do */
  static final class Quiet extends RuntimeException {
    Quiet(String m) { super(m, null, false, false); }
  }

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        LineNumberReader lr = new LineNumberReader(new StringReader("one\r\ntwo\rthree\nfour"));
        StringBuilder lines = new StringBuilder();
        for (String l; (l = lr.readLine()) != null; ) lines.append(l).append(lr.getLineNumber()).append(' ');
        boolean lineNumbers = lines.toString().equals("one1 two2 three3 four4 ");
        b.append(" lines=").append(lineNumbers).append(lineNumbers ? "" : "(" + lines + ")");

        final PipedReader pr = new PipedReader(8);
        final PipedWriter pw = new PipedWriter(pr);
        Thread writer = new Thread(() -> {
          try {
            for (int i = 0; i < 20; i++) pw.write("row " + i + "\n");
            pw.close();
          } catch (IOException e) {
            android.util.Log.e("JNITEST", "pipe writer", e);
          }
        });
        writer.start();
        BufferedReader br = new BufferedReader(pr);
        int rows = 0;
        String last = null;
        for (String l; (l = br.readLine()) != null; ) {
          rows++;
          last = l;
        }
        boolean pipe = rows == 20 && "row 19".equals(last);
        b.append(" pipe=").append(pipe);

        SequenceInputStream sq = new SequenceInputStream(new ByteArrayInputStream("ab".getBytes()), new ByteArrayInputStream("cd".getBytes()));
        StringBuilder seq = new StringBuilder();
        for (int c; (c = sq.read()) != -1; ) seq.append((char) c);
        boolean sequence = seq.toString().equals("abcd");
        b.append(" sequence=").append(sequence);

        File f = new File(t.getFilesDir(), "io-check.txt");
        FileOutputStream out = new FileOutputStream(f);
        out.write("a long first version".getBytes());
        out.close();
        out = new FileOutputStream(f);
        out.write("short".getBytes());
        boolean fd = out.getFD() != null && out.getFD().valid();
        FileChannel ch = out.getChannel();
        long pos = ch.position();
        ch.write(ByteBuffer.wrap("+chan".getBytes()));
        out.write("!".getBytes());
        out.close();
        String content = read(new FileInputStream(f));
        boolean file = content.equals("short+chan!") && pos == 5 && fd;
        b.append(" file=").append(file).append(file ? "" : "(" + content + "," + pos + "," + fd + ")");
        FileOutputStream app = new FileOutputStream(f, true);
        app.write("?".getBytes());
        app.close();
        boolean append = read(new FileInputStream(f)).equals("short+chan!?");
        b.append(" append=").append(append);

        PipedInputStream pin = new PipedInputStream(4096);
        PipedOutputStream pout = new PipedOutputStream(pin);
        byte[] big = new byte[3000];
        for (int i = 0; i < big.length; i++) big[i] = (byte) i;
        pout.write(big);   // more than TeaVM's 1024-byte pipe, without a reader yet
        boolean sized = pin.available() == 3000;
        b.append(" pipedSize=").append(sized);

        @SuppressWarnings("deprecation") String hi = new String(new byte[] {0x41, 0x42}, 1);
        boolean hibyte = hi.length() == 2 && hi.charAt(0) == 0x141 && hi.charAt(1) == 0x142;
        b.append(" hibyte=").append(hibyte);

        Quiet q = new Quiet("quiet");
        boolean quiet = q.getStackTrace().length == 0 && "quiet".equals(q.getMessage());
        b.append(" quiet=").append(quiet);
        InterruptedException ie = new InterruptedException("stop");
        boolean interrupted = "stop".equals(ie.getMessage());
        b.append(" interrupted=").append(interrupted);
        boolean console = System.console() == null;
        b.append(" console=").append(console);

        ok = lineNumbers && pipe && sequence && file && append && sized && hibyte && quiet && interrupted && console;
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "io", e);
        b.append(" ").append(e);
        ok = false;
      }
      final boolean result = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(
          "java.io: LineNumberReader, pipes, SequenceInputStream, FileOutputStream truncation, descriptor and channel, String(ascii, hibyte), stackless exceptions", result, b.toString()));
    }).start();
  }

  static String read(InputStream in) throws IOException {
    StringBuilder sb = new StringBuilder();
    for (int c; (c = in.read()) != -1; ) sb.append((char) c);
    in.close();
    return sb.toString();
  }
}
