// Ported from AOSP platform/packages/providers/MediaProvider@1dd3a03eae6d pdf/framework/java/android/graphics/pdf/PdfDocumentProxy.java (Apache License 2.0); annotations removed; the natives (pdfclient) are a2w.pdf.Document.
/*
 * Copyright (C) 2024 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package android.graphics.pdf;

import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.pdf.content.PdfPageGotoLinkContent;
import android.graphics.pdf.models.FormWidgetInfo;
import android.graphics.pdf.models.jni.LinkRects;
import android.graphics.pdf.models.jni.LoadPdfResult;
import android.graphics.pdf.models.jni.MatchRects;
import android.graphics.pdf.models.jni.PageSelection;
import android.graphics.pdf.models.jni.SelectionBoundary;
import android.graphics.pdf.utils.StrictModeUtils;
import android.os.ParcelFileDescriptor;

import java.util.List;

/**
 * This class accesses the PdfClient tools to manipulate and render a PDF document. One instance of
 * this class corresponds to one PDF document, loads it within PdfClient and keeps an internal
 * reference to the resulting object, to be re-used in subsequent calls.
 *
 * <p>This class is mostly a JNI gateway to PdfClient.
 *
 * @hide
 */
public class PdfDocumentProxy {
    private static final String TAG = "PdfDocument";

    private static final String LIB_NAME = "pdfclient";

    /** Internal reference to a native pointer to a Document object. */
    private final long mPdfDocPtr;

    private final int mNumPages;

    /** Constructs a PdfDocument. Do not call directly from java, use {@link #createFromFd}. */
    protected PdfDocumentProxy(long pdfDocPtr, int numPages) {
        this.mPdfDocPtr = pdfDocPtr;
        this.mNumPages = numPages;
    }

    /**
     * Tries to load a PdfDocument from native file descriptor.
     *
     * @return a LoadPdfResult of status LOADED containing the PdfDocument,
     * or, an empty LoadPdfResult of a different status indicating failure.
     */
    public static LoadPdfResult createFromFd(int fd, String password) {
        byte[] data;
        try {
            data = readFd(fd);
        } catch (java.io.IOException e) {
            return new LoadPdfResult(android.graphics.pdf.models.jni.PdfStatus.FILE_ERROR.getNumber(), null, 0);
        }
        float kb = data.length / 1024f;
        try {
            a2w.pdf.Document doc = new a2w.pdf.Document(data, password);
            long id;
            synchronized (DOCS) {
                id = sNextId++;
                DOCS.put(id, doc);
            }
            return new LoadPdfResult(android.graphics.pdf.models.jni.PdfStatus.LOADED.getNumber(), new PdfDocumentProxy(id, doc.pages.size()), kb);
        } catch (a2w.pdf.PdfFile.PasswordException e) {
            return new LoadPdfResult(android.graphics.pdf.models.jni.PdfStatus.REQUIRES_PASSWORD.getNumber(), null, kb);
        } catch (a2w.pdf.PdfFile.PdfException | RuntimeException e) {
            android.util.Log.w(TAG, "Unable to load the document: " + e);
            return new LoadPdfResult(android.graphics.pdf.models.jni.PdfStatus.PDF_ERROR.getNumber(), null, kb);
        }
    }

    // web: the documents, by the "pointer" the Java side keeps (pdfclient in Java: a2w.pdf.Document)
    private static final java.util.HashMap<Long, a2w.pdf.Document> DOCS = new java.util.HashMap<>();
    private static long sNextId = 1;
    private a2w.pdf.Document doc() {
        synchronized (DOCS) {
            a2w.pdf.Document d = DOCS.get(mPdfDocPtr);
            if (d == null) throw new IllegalStateException("Document already closed!");
            return d;
        }
    }
    /** the file the descriptor (a detached number, which this closes) holds */
    private static byte[] readFd(int fd) throws java.io.IOException {
        a2w.jdk.FileDescriptor d = android.system.Os.fdOf(fd);
        if (d == null) throw new java.io.IOException("bad file descriptor " + fd);
        try {
            long size = android.system.Os.fstat(d).st_size;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream((int) Math.max(0, size));
            byte[] buf = new byte[65536];
            long at = 0;
            while (true) {
                int n = android.system.Os.pread(d, buf, 0, buf.length, at);
                if (n <= 0) break;
                out.write(buf, 0, n);
                at += n;
            }
            return out.toByteArray();
        } catch (android.system.ErrnoException e) {
            throw new java.io.IOException(e.getMessage());
        } finally {
            try { android.system.Os.close(d); } catch (android.system.ErrnoException e) { /* closed */ }
        }
    }
    /** bytes written to a detached descriptor (closed after) */
    private static boolean writeFd(int fd, byte[] data) {
        a2w.jdk.FileDescriptor d = android.system.Os.fdOf(fd);
        if (d == null) return false;
        try {
            android.system.Os.ftruncate(d, 0);
            android.system.Os.lseek(d, 0, android.system.OsConstants.SEEK_SET);
            int off = 0;
            while (off < data.length) off += android.system.Os.write(d, data, off, data.length - off);
            return true;
        } catch (android.system.ErrnoException e) {
            return false;
        } finally {
            try { android.system.Os.close(d); } catch (android.system.ErrnoException e) { /* closed */ }
        }
    }

    /**
     * Loads the PdfClient binary library used to render PDF documents. The library will only be
     * loaded once so subsequent calls after the first will have no effect. This may be used to
     * preload the library before use.
     */
    public static void loadLibPdf() {
        // TODO(b/324549320): Cleanup if bypassing is not required
        // web: the library is a2w.pdf, in the page
    }

    public long getPdfDocPtr() {
        return mPdfDocPtr;
    }

    public int getNumPages() {
        return mNumPages;
    }

    /** Destroys the PDF document and release resources held by PdfClient. */
    public void destroy() {
        synchronized (DOCS) { DOCS.remove(mPdfDocPtr); }
    }

    /**
     * Tries to save this PdfDocument to the given native file descriptor, which must be open for
     * write or append.
     *
     * @return true on success
     */
    public boolean saveToFd(int fd) { return writeFd(fd, doc().save()); }

    /**
     * Saves the current state of this {@link PdfDocument} to the given, writable, file descriptor.
     * The given file descriptor is closed by this function.
     *
     * @param destination the file descriptor to write to
     * @return true on success
     */
    public boolean saveAs(ParcelFileDescriptor destination) {
        return saveToFd(destination.detachFd());
    }

    /**
     * Returns the width of the given page of the PDF. This is measured in points, but we
     * zoom-to-fit, so it doesn't matter.
     */
    public int getPageWidth(int pageNum) { return doc().width(pageNum); }

    /**
     * Returns the height of the given page of the PDF. This is measured in points, but we
     * zoom-to-fit, so it doesn't matter.
     */
    public int getPageHeight(int pageNum) { return doc().height(pageNum); }

    /**
     * Renders a page to a bitmap.
     *
     * @param pageNum the page number of the page to be rendered
     * @param clipLeft the left coordinate of the clipping boundary in bitmap coordinates
     * @param clipTop the top coordinate of the clipping boundary in bitmap coordinates
     * @param clipRight the right coordinate of the clipping boundary in bitmap coordinates
     * @param clipBottom the bottom coordinate of the clipping boundary in bitmap coordinates
     * @param transform an affine transform matrix in the form of an array.
     * @see android.graphics.Matrix#getValues(float[])
     * @param renderMode the render mode
     * @param showAnnotTypes Bitmask of renderFlags to indicate the types of annotations to
     *                       be rendered
     * @param renderFormFields true to included PDF form content in the output
     * @return true if the page was rendered into the destination bitmap
     */
    public boolean render(
            int pageNum,
            Bitmap bitmap,
            int clipLeft,
            int clipTop,
            int clipRight,
            int clipBottom,
            float[] transform,
            int renderMode,
            int showAnnotTypes,
            boolean renderFormFields) {
        return doc().render(pageNum, bitmap, clipLeft, clipTop, clipRight, clipBottom, transform, renderMode, showAnnotTypes,
                renderFormFields);
    }

    /**
     * Clones the currently loaded document using the provided file descriptor.
     * <p>You are required to detach the file descriptor as the native code will close it.
     *
     * @param destination native fd pointer
     * @return true if the cloning was successful
     */
    private boolean cloneWithoutSecurity(int destination) { return writeFd(destination, doc().cloneWithoutSecurity()); }

    /**
     * Clones the currently loaded document using the provided file descriptor.
     * <p>You are required to detach the file descriptor as the native code will close it.
     *
     * @param destination {@link ParcelFileDescriptor} to which the document needs to be written to.
     * @return true if the cloning was successful
     */
    public boolean cloneWithoutSecurity(ParcelFileDescriptor destination) {
        return cloneWithoutSecurity(destination.detachFd());
    }

    /**
     * Gets the text of the entire page as a string, in the order the text is
     * found in the PDF stream.
     */
    public String getPageText(int pageNum) { return doc().pageText(pageNum); }

    /**
     * Gets all pieces of alt-text found for the page, in the order the alt-text is found in the
     * PDF stream.
     */
    public List<String> getPageAltText(int pageNum) { return doc().altTexts(pageNum); }

    /**
     * Searches for the given string on the page and returns the bounds of all of the matches.
     * The number of matches is {@link MatchRects#size()}.
     */
    public MatchRects searchPageText(int pageNum, String query) {
        Object[] r = doc().search(pageNum, query);
        return new MatchRects((List<Rect>) r[0], (List<Integer>) r[1], (List<Integer>) r[2]);
    }

    /**
     * Get the text selection that spans between the two boundaries (inclusive of start and
     * exclusive of stop), both of which can be either exactly defined with text indexes, or
     * approximately defined with points on the page. The resulting selection will also be exactly
     * defined with both indexes and points. If the start and stop boundary are both the same point,
     * selects the word at that point.
     */
    public PageSelection selectPageText(int pageNum, SelectionBoundary start,
            SelectionBoundary stop) {
        Object[] r = doc().select(pageNum, start.getIndex(), start.getX(), start.getY(), stop.getIndex(), stop.getX(), stop.getY());
        if (r == null) return null;
        int[] p0 = (int[]) r[2], p1 = (int[]) r[3];
        return new PageSelection(pageNum, new SelectionBoundary((Integer) r[0], p0[0], p0[1], start.isRtl()),
                new SelectionBoundary((Integer) r[1], p1[0], p1[1], stop.isRtl()), (List<Rect>) r[5], (String) r[4]);
    }

    /** Get the bounds and URLs of all the links on the given page. */
    public LinkRects getPageLinks(int pageNum) {
        Object[] r = doc().links(pageNum);
        return new LinkRects((List<Rect>) r[0], (List<Integer>) r[1], (List<String>) r[2]);
    }

    /** Returns bookmarks and other goto links (within the current document) on a page */
    public List<PdfPageGotoLinkContent> getPageGotoLinks(int pageNum) {
        java.util.ArrayList<PdfPageGotoLinkContent> out = new java.util.ArrayList<>();
        for (Object[] l : doc().gotoLinks(pageNum)) {
            out.add(new PdfPageGotoLinkContent(java.util.Collections.singletonList((android.graphics.RectF) l[0]),
                    new PdfPageGotoLinkContent.Destination((Integer) l[1], (Float) l[2], (Float) l[3], (Float) l[4])));
        }
        return out;
    }

    /** Loads a page object and retains it in memory when a page becomes visible. */
    public void retainPage(int pageNum) {}

    /** Cleans up objects in memory related to a page after it is no longer visible. */
    public void releasePage(int pageNum) {}

    /** Returns true if the PDF is linearized. (May give false negatives for <1KB PDFs). */
    public boolean isPdfLinearized() { return doc().file.linearized; }

    /** Returns true if the document prefers to be scaled for printing. */
    public boolean scaleForPrinting() {
        a2w.pdf.PdfFile f = doc().file;
        a2w.pdf.Obj.Dict prefs = f.dict(f.catalog().get("ViewerPreferences"));
        return prefs == null || !"None".equals(a2w.pdf.Obj.name(f.resolve(prefs.get("PrintScaling"))));
    }

    /**
     * Returns an int representing the form type contained in the PDF, e.g. Acro vs XFA (if any).
     */
    public int getFormType() { return doc().formType(); }

    /** Obtains information about the widget at point ({@code x}, {@code y}), if any. */
    public FormWidgetInfo getFormWidgetInfo(int pageNum, int x, int y) {
        Object[] w = doc().widgetAt(pageNum, x, y);
        return w == null ? null : info(pageNum, w);
    }
    private FormWidgetInfo info(int pageNum, Object[] w) {
        Object[] i = doc().widgetInfo(pageNum, w);
        java.util.ArrayList<android.graphics.pdf.models.ListItem> items = new java.util.ArrayList<>();
        for (String[] it : (List<String[]>) i[11]) items.add(new android.graphics.pdf.models.ListItem(it[0], "1".equals(it[1])));
        return new FormWidgetInfo((Integer) i[0], (Integer) i[1], (Rect) i[2], (Boolean) i[3], (String) i[4], (String) i[5],
                (Boolean) i[6], (Boolean) i[7], (Boolean) i[8], (Integer) i[9], (Float) i[10], items);
    }

    /**
     * Obtains information about the widget with ({@code annotationIndex} on page {@code pageNum}),
     * if any.
     */
    public FormWidgetInfo getFormWidgetInfo(int pageNum, int annotationIndex) {
        Object[] w = doc().widgetByIndex(pageNum, annotationIndex);
        return w == null ? null : info(pageNum, w);
    }

    /**
     * Obtains information about all form widgets on page ({@code pageNum}, if any.
     *
     * <p>Optionally restricts by {@code typeIds}. If {@code typeIds} is empty, all form widgets on
     * the page will be returned.
     */
    public List<FormWidgetInfo> getFormWidgetInfos(int pageNum, int[] typeIds) {
        java.util.ArrayList<FormWidgetInfo> out = new java.util.ArrayList<>();
        for (Object[] w : doc().widgets(pageNum)) {
            FormWidgetInfo i = info(pageNum, w);
            boolean keep = typeIds == null || typeIds.length == 0;
            if (!keep) for (int t : typeIds) keep |= t == i.getWidgetType();
            if (keep) out.add(i);
        }
        return out;
    }

    /**
     * Executes an interactive click on the page at the given point ({@code x}, {@code y}).
     *
     * @return rectangular areas of the page bitmap that have been invalidated by this action
     */
    public List<Rect> clickOnPage(int pageNum, int x, int y) { return doc().click(pageNum, x, y); }

    /**
     * Sets the text of the widget at {@code annotationIndex}, if applicable.
     *
     * @return rectangular areas of the page bitmap that have been invalidated by this action
     */
    public List<Rect> setFormFieldText(int pageNum, int annotIndex, String text) { return doc().setText(pageNum, annotIndex, text); }

    /**
     * Selects the {@code selectedIndices} and unselects all others for the widget at {@code
     * annotationIndex}, if applicable.
     *
     * @return Rectangular areas of the page bitmap that have been invalidated by this action
     */
    public List<Rect> setFormFieldSelectedIndices(
            int pageNum, int annotIndex, int[] selectedIndices) { return doc().setSelection(pageNum, annotIndex, selectedIndices); }
}
