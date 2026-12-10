package com.a2w.jnitest;

import android.util.Log;
import java.io.StringReader;
import java.lang.invoke.CallSite;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.SignedObject;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SealedObject;
import javax.crypto.SecretKey;
import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.namespace.QName;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.sax.SAXSource;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.SchemaFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.AttributeList;
import org.xml.sax.HandlerBase;
import org.xml.sax.InputSource;
import org.xml.sax.ext.Attributes2Impl;

/**
 * JDK odds and ends (in classes2.dex: java.lang.runtime is Java 16 and 21 API): XPath, SAX 1 parsing, SAXSource,
 * Attributes2, schema factories, SignedObject and SealedObject, BigInteger and BigDecimal additions, JSONObject.append,
 * TimerTask.scheduledExecutionTime, records' ObjectMethods and SwitchBootstraps.
 */
public final class OddsChecks {
  private OddsChecks() {}

  /** a record's shape (javac's records need java.lang.Record, which d8 rewrites) */
  static final class Point {
    final int x;
    final String label;
    Point(int x, String label) { this.x = x; this.label = label; }
  }

  /** Unicode character names: Character.getName/codePointOf and UCharacter's names, aliases and iterators */
  public static void names(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      String nul = Character.getName(0), a = Character.getName('A'), han = Character.getName(0x4E00), hangul = Character.getName(0xAC01);
      String pua = Character.getName(0xE000), none = Character.getName(0x378);
      boolean character = "<control-0000>".equals(nul) && "LATIN CAPITAL LETTER A".equals(a) && "CJK UNIFIED IDEOGRAPH-4E00".equals(han)
          && "HANGUL SYLLABLE GAG".equals(hangul) && "PRIVATE USE AREA E000".equals(pua) && none == null
          && Character.codePointOf(" latin small letter sharp s ") == 0xDF && Character.codePointOf("PRIVATE USE AREA E000") == 0xE000;
      b.append(" character=").append(character).append(character ? "" : "(" + nul + "," + han + "," + hangul + "," + pua + ")");
      android.icu.util.ValueIterator it = android.icu.lang.UCharacter.getNameIterator();
      it.setRange(0x3A3, 0x3A6);
      android.icu.util.ValueIterator.Element e = new android.icu.util.ValueIterator.Element();
      StringBuilder seen = new StringBuilder();
      while (it.next(e)) seen.append(Integer.toHexString(e.integer)).append(' ');
      boolean icu = "GREEK CAPITAL LETTER SIGMA".equals(android.icu.lang.UCharacter.getName(0x3A3))
          && "SNOWMAN|COMET".equals(android.icu.lang.UCharacter.getName("\u2603\u2604", "|"))
          && "<noncharacter-FFFF>".equals(android.icu.lang.UCharacter.getExtendedName(0xFFFF))
          && android.icu.lang.UCharacter.getCharFromName("Snowman") == 0x2603
          && android.icu.lang.UCharacter.getCharFromExtendedName("<control-0007>") == 7
          && "LATIN CAPITAL LETTER GHA".equals(android.icu.lang.UCharacter.getNameAlias(0x1A2))
          && android.icu.lang.UCharacter.getCharFromNameAlias("LATIN SMALL LETTER GHA") == 0x1A3
          && android.icu.lang.UCharacter.getHanNumericValue(0x5343) == 1000
          && "Letter, Uppercase".equals(android.icu.lang.UCharacterCategory.toString(android.icu.lang.UCharacterCategory.UPPERCASE_LETTER))
          && "Right-to-Left Arabic".equals(android.icu.lang.UCharacterDirection.toString(android.icu.lang.UCharacterDirection.RIGHT_TO_LEFT_ARABIC))
          && "3a3 3a4 3a5 ".equals(seen.toString());
      b.append(" icu=").append(icu).append(icu ? "" : "(" + seen + ")");
      ok = character && icu;
    } catch (Throwable x) {
      Log.e("JNITEST", "names", x);
      ok = false;
      b.append(" ").append(x);
    }
    t.check("Unicode names: Character.getName/codePointOf, UCharacter names, aliases, iterators, Han numerals", ok, b.toString().trim());
  }

  /** a subclass reaching ExecutionException's protected constructors */
  static final class Failed extends java.util.concurrent.ExecutionException {
    Failed(String m) { super(m); }
    Failed() { super(); }
  }

  /** what Java 9 to 17 added to java.util.concurrent, java.time and others */
  public static void later(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        // SubmissionPublisher through a subscriber that asks for two at a time, and consume()
        final java.util.concurrent.SubmissionPublisher<Integer> pub = new java.util.concurrent.SubmissionPublisher<>();
        final List<Integer> got = java.util.Collections.synchronizedList(new ArrayList<>());
        final CountDownLatch done = new CountDownLatch(1);
        pub.subscribe(new java.util.concurrent.Flow.Subscriber<Integer>() {
          java.util.concurrent.Flow.Subscription sub;
          @Override public void onSubscribe(java.util.concurrent.Flow.Subscription s) { sub = s; s.request(2); }
          @Override public void onNext(Integer i) { got.add(i); if (got.size() % 2 == 0) sub.request(2); }
          @Override public void onError(Throwable e) { got.add(-1); done.countDown(); }
          @Override public void onComplete() { got.add(0); done.countDown(); }
        });
        final int[] sum = new int[1];
        java.util.concurrent.CompletableFuture<Void> consumed = pub.consume(i -> { synchronized (sum) { sum[0] += i; } });
        for (int i = 1; i <= 10; i++) pub.submit(i);
        pub.close();
        boolean flowed = done.await(5, TimeUnit.SECONDS);
        consumed.get(5, TimeUnit.SECONDS);
        boolean publisher = flowed && "[1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 0]".equals(got.toString()) && sum[0] == 55 && pub.isClosed()
            && pub.getMaxBufferCapacity() == java.util.concurrent.Flow.defaultBufferSize() && !pub.hasSubscribers();
        b.append(" publisher=").append(publisher).append(publisher ? "" : "(" + got + "," + sum[0] + ")");

        // executors, blockers, ExecutionException
        Object privileged = java.util.concurrent.Executors.callable((java.security.PrivilegedAction<String>) () -> "ran").call();
        java.util.concurrent.locks.LockSupport.setCurrentBlocker("waiting on x");
        Object blocker = java.util.concurrent.locks.LockSupport.getBlocker(Thread.currentThread());
        java.util.concurrent.locks.LockSupport.setCurrentBlocker(null);
        boolean concurrent = "ran".equals(privileged) && "waiting on x".equals(blocker)
            && java.util.concurrent.locks.LockSupport.getBlocker(Thread.currentThread()) == null
            && "m".equals(new Failed("m").getMessage()) && new Failed().getCause() == null;
        b.append(" concurrent=").append(concurrent);

        // java.time
        java.time.LocalDate jan = java.time.LocalDate.of(2024, 1, 31);
        String months = jan.datesUntil(java.time.LocalDate.of(2024, 5, 1), java.time.Period.ofMonths(1))
            .map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
        long days = jan.datesUntil(java.time.LocalDate.of(2024, 3, 1)).count();
        java.time.Instant at = java.time.Instant.parse("2024-03-10T23:30:00Z");
        java.time.InstantSource fixed = java.time.InstantSource.fixed(at);
        boolean time = "2024-01-31,2024-02-29,2024-03-31,2024-04-30".equals(months) && days == 30
            && java.time.LocalDate.ofInstant(at, java.time.ZoneId.of("Asia/Tokyo")).toString().equals("2024-03-11")
            && jan.toEpochSecond(java.time.LocalTime.NOON, java.time.ZoneOffset.UTC) == 1706702400L
            && fixed.millis() == at.toEpochMilli() && fixed.withZone(java.time.ZoneOffset.UTC).instant().equals(at)
            && java.time.chrono.IsoChronology.INSTANCE.epochSecond(1970, 1, 2, 0, 0, 0, java.time.ZoneOffset.UTC) == 86400
            && java.time.LocalDateTime.of(2024, 1, 15, 8, 0).with(java.time.temporal.TemporalAdjusters.ofDateAdjuster(x -> x.plusDays(3)))
                .equals(java.time.LocalDateTime.of(2024, 1, 18, 8, 0));
        b.append(" time=").append(time).append(time ? "" : "(" + months + "," + days + ")");

        // System.setIn, LogManager listeners, JarEntry
        java.io.InputStream saved = System.in;
        System.setIn(new java.io.ByteArrayInputStream("typed\n".getBytes("UTF-8")));
        String line = new java.io.BufferedReader(new java.io.InputStreamReader(System.in, "UTF-8")).readLine();
        System.setIn(saved);
        int fired = LogListenerProbe.fired();
        boolean misc = "typed".equals(line) && fired == 1 && "a/b.txt".equals(new java.util.jar.JarEntry("a/b.txt").getRealName());
        b.append(" misc=").append(misc).append(misc ? "" : "(" + line + "," + fired + ")");
        ok = publisher && concurrent && time && misc;
      } catch (Throwable e) {
        Log.e("JNITEST", "later", e);
        ok = false;
        b.append(" ").append(e);
      }
      final boolean fok = ok;
      final String detail = b.toString().trim();
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(
          "Java 9-17 additions: SubmissionPublisher, privileged callables, blockers, datesUntil, InstantSource, System.setIn", fok, detail));
    }).start();
  }

  public static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        // XPath over the DOM
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        Document d = f.newDocumentBuilder().parse(new InputSource(new StringReader(
            "<r xmlns:p='urn:p'><p:a n='1'>x</p:a><a n='2'>y</a><p:a n='3'>z<![CDATA[!]]></p:a><!--c--></r>")));
        XPath xp = XPathFactory.newInstance().newXPath();
        xp.setNamespaceContext(new NamespaceContext() {
          public String getNamespaceURI(String p) { return "q".equals(p) ? "urn:p" : XMLConstants.NULL_NS_URI; }
          public String getPrefix(String u) { return null; }
          public Iterator<String> getPrefixes(String u) { return null; }
        });
        xp.setXPathVariableResolver(q -> "v".equals(q.getLocalPart()) ? 5.0 : null);
        xp.setXPathFunctionResolver((q, arity) -> "urn:p".equals(q.getNamespaceURI()) && arity == 1
            ? args -> String.valueOf(args.get(0)).toUpperCase() : null);
        NodeList l = (NodeList) xp.evaluate("//q:a[@n > 1]", d, XPathConstants.NODESET);
        double sum = (Double) xp.evaluate("sum(//@n) + $v", d, XPathConstants.NUMBER);
        String s = xp.evaluate("concat(name(/*/*[2]), '|', string(//q:a[last()]), '|', count(//comment()), '|', "
            + "substring-after('a-b', '-'), '|', 10 div 4, '|', q:up(local-name(/*)))", d);
        String fromSource = xp.evaluate("count(/x/y)", new InputSource(new StringReader("<x><y/><y/></x>")));
        String bad;
        try {
          xp.compile("//q:a[");
          bad = "compiled";
        } catch (XPathExpressionException e) {
          bad = "rejected";
        }
        boolean xpath = l.getLength() == 1 && "z!".equals(l.item(0).getTextContent()) && sum == 11 && "a|z!|1|b|2.5|R".equals(s)
            && "2".equals(fromSource) && "rejected".equals(bad);
        b.append(" xpath=").append(xpath).append(xpath ? "" : "(" + l.getLength() + "," + sum + "," + s + "," + fromSource + "," + bad + ")");

        // SAX 1 through a HandlerBase, SAXSource, Attributes2
        SAXParser sp = SAXParserFactory.newInstance().newSAXParser();
        final StringBuilder events = new StringBuilder();
        sp.parse(new InputSource(new StringReader("<a><b x='1'/>t</a>")), new HandlerBase() {
          @Override public void startElement(String name, AttributeList atts) {
            events.append('<').append(name);
            for (int i = 0; i < atts.getLength(); i++) events.append(' ').append(atts.getName(i)).append('=').append(atts.getValue(i));
            events.append('>');
          }
          @Override public void characters(char[] ch, int start, int len) { events.append(ch, start, len); }
          @Override public void endElement(String name) { events.append("</").append(name).append('>'); }
        });
        InputSource is = SAXSource.sourceToInputSource(new StreamSource(new StringReader("<a/>")));
        Attributes2Impl a2 = new Attributes2Impl();
        a2.addAttribute("", "k", "k", "CDATA", "v");
        a2.setDeclared(0, true);
        boolean sax = "<a><b x=1></b>t</a>".equals(events.toString()) && sp.getParser() != null && is != null && is.getCharacterStream() != null
            && a2.isDeclared(0) && a2.isSpecified(0) && new SAXSource(sp.getXMLReader(), is).getXMLReader() == sp.getXMLReader();
        b.append(" sax1=").append(sax).append(sax ? "" : "(" + events + ")");

        // no schema language on the platform, as on Android
        String schema;
        try {
          SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
          schema = "made";
        } catch (IllegalArgumentException e) {
          schema = "none";
        }
        boolean validation = "none".equals(schema) && new org.w3c.dom.ls.LSException((short) 81, "m").code == 81;
        b.append(" validation=").append(validation);

        // SignedObject and SealedObject
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("EC");
        kpg.initialize(256);
        KeyPair kp = kpg.generateKeyPair();
        SignedObject so = new SignedObject("signed text", kp.getPrivate(), Signature.getInstance("SHA256withECDSA"));
        boolean verified = so.verify(kp.getPublic(), Signature.getInstance("SHA256withECDSA"));
        so.getSignature()[0] ^= 1;   // a copy
        boolean stillVerified = so.verify(kp.getPublic(), Signature.getInstance("SHA256withECDSA"));
        KeyGenerator kg = KeyGenerator.getInstance("AES");
        kg.init(128);
        SecretKey key = kg.generateKey();
        Cipher c = Cipher.getInstance("AES/CBC/PKCS5Padding");
        c.init(Cipher.ENCRYPT_MODE, key);
        ArrayList<String> list = new ArrayList<>();
        list.add("one");
        list.add("two");
        SealedObject sealed = new SealedObject(list, c);
        Object opened = sealed.getObject(key);
        boolean objects = verified && stillVerified && "signed text".equals(so.getObject()) && "SHA256withECDSA".equals(so.getAlgorithm())
            && list.equals(opened) && "AES/CBC/PKCS5Padding".equals(sealed.getAlgorithm());
        b.append(" sealed=").append(objects).append(objects ? "" : "(" + verified + "," + stillVerified + "," + opened + ")");

        // java.math
        BigInteger[] sr = BigInteger.valueOf(30).sqrtAndRemainder();
        String root2 = new BigDecimal(2).sqrt(new MathContext(10)).toString();
        String root4 = new BigDecimal("4.00").sqrt(MathContext.DECIMAL64).toString();
        String rootExact = new BigDecimal("0.0121").sqrt(MathContext.UNLIMITED).toString();
        boolean math = new BigInteger(new byte[] {9, (byte) 0xff, 1}, 1, 2).intValue() == -255
            && new BigInteger(1, new byte[] {9, (byte) 0xff, 1}, 1, 2).intValue() == 65281
            && sr[0].intValue() == 5 && sr[1].intValue() == 5 && "1.414213562".equals(root2) && "2.0".equals(root4) && "0.11".equals(rootExact);
        b.append(" math=").append(math).append(math ? "" : "(" + root2 + "," + root4 + "," + rootExact + ")");

        // org.json
        JSONObject o = new JSONObject();
        o.append("k", 1).append("k", "two");
        JSONException je = new JSONException("wrapped", new IllegalStateException("inner"));
        boolean json = "{\"k\":[1,\"two\"]}".equals(o.toString()) && je.getCause() instanceof IllegalStateException
            && "wrapped".equals(je.getMessage());
        b.append(" json=").append(json).append(json ? "" : "(" + o + ")");

        // TimerTask.scheduledExecutionTime at a fixed rate
        final CountDownLatch runs = new CountDownLatch(3);
        final List<Long> scheduled = new ArrayList<>();
        Timer timer = new Timer("odds");
        long start = System.currentTimeMillis() + 20;
        TimerTask task = new TimerTask() {
          @Override public void run() {
            synchronized (scheduled) { scheduled.add(scheduledExecutionTime()); }
            runs.countDown();
          }
        };
        timer.scheduleAtFixedRate(task, new java.util.Date(start), 30);
        boolean ran = runs.await(5, TimeUnit.SECONDS);
        boolean cancelled = task.cancel();
        timer.cancel();
        String late;
        try {
          timer.schedule(new TimerTask() { @Override public void run() {} }, 1);
          late = "scheduled";
        } catch (IllegalStateException e) {
          late = e.getMessage();
        }
        boolean timing;
        synchronized (scheduled) {
          timing = ran && cancelled && scheduled.size() >= 3 && scheduled.get(0) == start && scheduled.get(1) == start + 30
              && scheduled.get(2) == start + 60 && "Timer already cancelled.".equals(late);
        }
        b.append(" timer=").append(timing).append(timing ? "" : "(" + scheduled + "," + late + ")");

        // records' methods through ObjectMethods, pattern switches through SwitchBootstraps
        MethodHandles.Lookup lookup = MethodHandles.lookup();
        MethodHandle gx = lookup.findGetter(Point.class, "x", int.class), gl = lookup.findGetter(Point.class, "label", String.class);
        CallSite ts = (CallSite) java.lang.runtime.ObjectMethods.bootstrap(lookup, "toString", MethodType.methodType(String.class, Point.class),
            Point.class, "x;label", gx, gl);
        MethodHandle eq = (MethodHandle) java.lang.runtime.ObjectMethods.bootstrap(lookup, "equals", Point.class, Point.class, "x;label", gx, gl);
        Point p1 = new Point(1, "a"), p2 = new Point(1, "a"), p3 = new Point(2, "a");
        String text = (String) ts.getTarget().invokeWithArguments(p1);
        boolean same = (Boolean) eq.invokeWithArguments(p1, p2), differ = (Boolean) eq.invokeWithArguments(p1, p3);
        CallSite sw = java.lang.runtime.SwitchBootstraps.typeSwitch(lookup, "typeSwitch", MethodType.methodType(int.class, Object.class, int.class),
            String.class, Integer.class, "x");
        int k1 = (Integer) sw.getTarget().invokeWithArguments("s", 0), k2 = (Integer) sw.getTarget().invokeWithArguments(7, 0),
            k3 = (Integer) sw.getTarget().invokeWithArguments(2.5, 0), k4 = (Integer) sw.getTarget().invokeWithArguments((Object) null, 0);
        boolean runtime = "Point[x=1, label=a]".equals(text) && same && !differ && k1 == 0 && k2 == 1 && k3 == 3 && k4 == -1;
        b.append(" records=").append(runtime).append(runtime ? "" : "(" + text + "," + same + "," + differ + "," + k1 + k2 + k3 + k4 + ")");

        ok = xpath && sax && validation && objects && math && json && timing && runtime;
      } catch (Throwable e) {
        Log.e("JNITEST", "odds", e);
        ok = false;
        b.append(" ").append(e);
      }
      final boolean fok = ok;
      final String detail = b.toString().trim();
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(
          "JDK odds and ends: XPath, SAX 1, SignedObject/SealedObject, BigDecimal.sqrt, JSONObject.append, TimerTask, ObjectMethods", fok, detail));
    }).start();
  }
}
