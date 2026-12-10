package a2w;

import org.teavm.jso.JSBody;
import org.teavm.jso.typedarrays.Int8Array;

/** The page's side of PrintManager: a document printed through the browser's print dialog. */
public final class Printing {
  private Printing() {}

  /** the PDF in a hidden frame, printed once loaded; the last job is kept in window.a2wLastPrint (name, bytes) */
  public static void printPdf(String name, byte[] pdf) { print(name, Host.js(pdf)); }

  @JSBody(params = {"name", "b"}, script = "if (typeof document === 'undefined') return;"
      + " const bytes = new Uint8Array(b.buffer, b.byteOffset, b.byteLength).slice();"
      + " window.a2wLastPrint = { name: name, bytes: bytes.length };"
      + " const url = URL.createObjectURL(new Blob([bytes], { type: 'application/pdf' }));"
      + " const f = document.createElement('iframe');"
      + " f.style.cssText = 'position:fixed;width:0;height:0;border:0;right:0;bottom:0;visibility:hidden';"
      + " f.title = name;"
      + " f.onload = () => { try { f.contentWindow.focus(); f.contentWindow.print(); } catch (e) { window.open(url, '_blank'); }"
      + "   setTimeout(() => { f.remove(); URL.revokeObjectURL(url); }, 60000); };"
      + " f.src = url;"
      + " document.body.appendChild(f);")
  private static native void print(String name, Int8Array b);
}
