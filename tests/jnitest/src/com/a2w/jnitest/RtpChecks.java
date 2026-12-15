package com.a2w.jnitest;

import android.net.rtp.AudioCodec;
import android.net.rtp.AudioGroup;
import android.net.rtp.AudioStream;
import android.net.rtp.RtpStream;
import android.os.SystemClock;
import android.util.Log;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;

/** android.net.rtp on the loopback interface: codecs, streams, a group sending RTP audio and RFC 2833 DTMF. */
final class RtpChecks {
  static final String TITLE = "RTP audio: codecs, streams, groups sending audio and DTMF over the loopback";

  static void run(MainActivity t) { new Thread(() -> checks(t)).start(); }

  static void checks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    DatagramSocket peer = null;
    try {
      AudioCodec pcmu = AudioCodec.getCodec(0, "PCMU/8000", null);
      boolean codecs = AudioCodec.getCodecs().length == 5 && pcmu != null && pcmu.type == 0 && "PCMU/8000".equals(pcmu.rtpmap)
          && AudioCodec.getCodec(97, "AMR/8000", "crc=1") == null && AudioCodec.getCodec(18, null, null) == null
          && AudioCodec.getCodec(200, "PCMU/8000", null) == null && AudioCodec.getCodec(8, null, null).rtpmap.equals("PCMA/8000");
      b.append(codecs ? " codecs" : " codecs?");

      InetAddress lo = InetAddress.getByName("127.0.0.1");
      peer = new DatagramSocket(0, lo);
      peer.setSoTimeout(3000);
      AudioStream s = new AudioStream(lo);
      s.associate(lo, peer.getLocalPort());
      s.setCodec(AudioCodec.PCMU);
      s.setDtmfType(100);
      boolean badDtmf = false, badPort = false, busy = false;
      try { s.setDtmfType(50); } catch (IllegalArgumentException e) { badDtmf = true; }
      try { s.associate(lo, 70000); } catch (IllegalArgumentException e) { badPort = true; }
      AudioGroup g = new AudioGroup(t);
      g.setMode(AudioGroup.MODE_NORMAL);
      s.join(g);
      try { s.setMode(RtpStream.MODE_SEND_ONLY); } catch (IllegalStateException e) { busy = "Busy".equals(e.getMessage()); }
      boolean streams = s.getLocalPort() % 2 == 0 && s.getLocalPort() > 0 && lo.equals(s.getLocalAddress()) && s.isBusy()
          && s.getGroup() == g && g.getStreams().length == 1 && badDtmf && badPort && busy;
      b.append(streams ? " streams" : " streams?" + s.getLocalPort() + badDtmf + badPort + busy);

      // the group's audio: RTP packets of PCMU (12-byte header, 160 samples), with one SSRC and increasing sequences
      byte[] buf = new byte[1500];
      int audio = 0, lastSeq = -1;
      boolean ordered = true;
      long end = SystemClock.uptimeMillis() + 2000;
      while (audio < 5 && SystemClock.uptimeMillis() < end) {
        DatagramPacket p = new DatagramPacket(buf, buf.length);
        peer.receive(p);
        if (p.getLength() == 172 && (buf[0] & 0xC0) == 0x80 && (buf[1] & 0x7F) == 0) {
          int seq = (buf[2] & 0xFF) << 8 | (buf[3] & 0xFF);
          if (lastSeq >= 0 && seq != ((lastSeq + 1) & 0xFFFF)) ordered = false;
          lastSeq = seq;
          audio++;
        }
      }
      // packets to the stream (silence: mu-law 0xFF) are received and played
      for (int i = 0; i < 5; i++) {
        byte[] pkt = new byte[172];
        pkt[0] = (byte) 0x80;
        pkt[1] = 0;
        pkt[3] = (byte) i;
        pkt[7] = (byte) (i * 160);
        java.util.Arrays.fill(pkt, 12, 172, (byte) 0xFF);
        peer.send(new DatagramPacket(pkt, pkt.length, lo, s.getLocalPort()));
      }
      // DTMF: RFC 2833 events (payload type 100, the digit, the marker on the first, then the end flag)
      g.sendDtmf(5);
      int events = 0, ends = 0;
      boolean marker = false;
      end = SystemClock.uptimeMillis() + 3000;
      while (ends == 0 && SystemClock.uptimeMillis() < end) {
        DatagramPacket p = new DatagramPacket(buf, buf.length);
        peer.receive(p);
        if ((buf[1] & 0x7F) == 100 && p.getLength() == 16 && buf[12] == 5) {
          events++;
          if ((buf[1] & 0x80) != 0) marker = true;
          if ((buf[13] & 0x80) != 0) ends++;
        }
      }
      boolean sending = audio >= 5 && ordered && events >= 5 && marker && ends > 0;
      b.append(sending ? " sending" : " sending?" + audio + ordered + events + marker + ends);

      g.clear();
      boolean cleared = !s.isBusy() && g.getStreams().length == 0 && s.getGroup() == null;
      AudioStream amr = new AudioStream(lo);
      amr.associate(lo, peer.getLocalPort());
      amr.setCodec(AudioCodec.AMR);
      boolean noAmr = false;
      try { amr.join(g); } catch (IllegalStateException e) { noAmr = true; }
      s.release();
      amr.release();
      boolean invalid = false;
      try { g.sendDtmf(16); } catch (IllegalArgumentException e) { invalid = true; }
      boolean done = cleared && noAmr && invalid;
      b.append(done ? " cleared" : " cleared?" + cleared + noAmr + invalid);
      t.check(TITLE, codecs && streams && sending && done, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "rtp", e);
      t.check(TITLE, false, b + " " + e);
    } finally {
      if (peer != null) peer.close();
    }
  }
}
