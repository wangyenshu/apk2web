package a2w;

import android.app.slice.Slice;
import android.app.slice.SliceItem;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.inputmethodservice.InputMethodService;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.service.autofill.InlinePresentation;
import android.text.TextUtils;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.SurfaceControlViewHost;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionInfo;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.inline.InlinePresentationSpec;
import com.android.internal.view.inline.IInlineContentCallback;
import com.android.internal.view.inline.IInlineContentProvider;
import java.util.ArrayList;
import java.util.List;

/**
 * Inline suggestions: the system's side of an app input method showing autofill datasets in its own window. The
 * autofill session asks the input method serving the field for its request (onCreateInlineSuggestionsRequest), the
 * datasets with inline presentations become InlineSuggestions sent to it (onInlineSuggestionsResponse), and each
 * suggestion's content is rendered on request (as ExtServices' InlineSuggestionRenderService renders the
 * presentation's slice, here a chip of its icons, title and subtitle) into a SurfaceControlViewHost whose package the
 * input method's InlineContentView shows. A click on the content fills the dataset and tells the input method.
 */
public final class InlineSuggestions {
  private InlineSuggestions() {}
  private static final String TAG = "InlineSuggestions";
  /** the inline UI versions the renderer supports (androidx.autofill's UiVersions keys) */
  private static final String VERSIONS_KEY = "androidx.autofill.inline.ui.version:key";
  private static final String VERSION_V1 = "androidx.autofill.inline.ui.version:v1";

  /** the bound app input method's service (inline suggestions need one) */
  public static InputMethodService inputMethod() {
    return Imes.boundInputMethodService();
  }

  /** the request of the input method serving the field, or null if none takes inline suggestions */
  public static InlineSuggestionsRequest request(View field) {
    InputMethodService ime = inputMethod();
    if (ime == null) return null;
    Bundle uiExtras = new Bundle();
    ArrayList<String> versions = new ArrayList<>();
    versions.add(VERSION_V1);
    uiExtras.putStringArrayList(VERSIONS_KEY, versions);
    try {
      InlineSuggestionsRequest r = ime.onCreateInlineSuggestionsRequest(uiExtras);
      if (r == null) return null;
      r.setHostInputToken(field.getWindowToken());
      r.setHostDisplayId(field.getDisplay() != null ? field.getDisplay().getDisplayId() : android.view.Display.DEFAULT_DISPLAY);
      r.filterContentTypes();
      return r;
    } catch (Throwable t) {
      Host.uncaught(t);
      return null;
    }
  }

  /** one suggestion to send: its presentation, and what a click on it does */
  public static final class Item {
    final InlinePresentation presentation;
    final Runnable onClick;
    public Item(InlinePresentation presentation, Runnable onClick) { this.presentation = presentation; this.onClick = onClick; }
  }

  /**
   * Sends the suggestions (at most the request's count, each with the request's spec for its place) to the input
   * method; true when it takes them (it shows them, so the dropdown is not needed). An empty list clears them.
   */
  public static boolean send(Context context, InlineSuggestionsRequest request, List<Item> items) {
    InputMethodService ime = inputMethod();
    if (ime == null || request == null) return false;
    if (!ime.a2w$inputViewStarted()) {
      // (as AOSP's InlineSuggestionSessionController) the response waits for the input view to start
      pending = new Object[] {context, request, new ArrayList<>(items)};
      return !items.isEmpty();
    }
    pending = null;
    List<InlinePresentationSpec> specs = request.getInlinePresentationSpecs();
    ArrayList<InlineSuggestion> list = new ArrayList<>();
    int max = request.getMaxSuggestionCount();
    for (int i = 0; i < items.size() && (max < 0 || list.size() < max); i++) {
      Item it = items.get(i);
      InlinePresentationSpec spec = specs.isEmpty() ? it.presentation.getInlinePresentationSpec() : specs.get(Math.min(i, specs.size() - 1));
      InlineSuggestionInfo info = InlineSuggestionInfo.newInlineSuggestionInfo(spec, InlineSuggestionInfo.SOURCE_AUTOFILL,
          it.presentation.getAutofillHints(), it.presentation.isPinned() ? InlineSuggestionInfo.TYPE_ACTION : InlineSuggestionInfo.TYPE_SUGGESTION,
          it.presentation.isPinned());
      list.add(new InlineSuggestion(info, new Content(context, it.presentation, it.onClick)));
    }
    try {
      return ime.onInlineSuggestionsResponse(new InlineSuggestionsResponse(list)) && !list.isEmpty();
    } catch (Throwable t) {
      Host.uncaught(t);
      return false;
    }
  }

  private static Object[] pending;

  /** (InputMethodService) its input view started: a response waiting for it goes to it */
  @SuppressWarnings("unchecked")
  public static void inputViewStarted(InputMethodService ime) {
    Object[] p = pending;
    if (p == null || ime != inputMethod()) return;
    pending = null;
    final Context c = (Context) p[0];
    final InlineSuggestionsRequest r = (InlineSuggestionsRequest) p[1];
    final List<Item> items = (List<Item>) p[2];
    ViewRoot.mainHandler().post(() -> send(c, r, items));
  }

  /** a suggestion's content, rendered on request into an embedded window */
  static final class Content extends IInlineContentProvider.Stub {
    private final Context mContext;
    private final InlinePresentation mPresentation;
    private final Runnable mOnClick;
    private SurfaceControlViewHost mHost;
    private IInlineContentCallback mCallback;
    private int mWidth, mHeight;

    Content(Context context, InlinePresentation p, Runnable onClick) {
      mContext = context;
      mPresentation = p;
      mOnClick = onClick;
    }

    @Override public void provideContent(int width, int height, IInlineContentCallback callback) {
      ViewRoot.mainHandler().post(() -> {
        mCallback = callback;
        View v = render(mContext, mPresentation, () -> {
          if (mOnClick != null) mOnClick.run();
          try { callback.onClick(); } catch (RemoteException e) { /* gone */ }
        }, () -> {
          try { callback.onLongClick(); } catch (RemoteException e) { /* gone */ }
        });
        // wrap_content: the rendered view's own size
        int ws = width >= 0 ? View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY) : View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        int hs = height >= 0 ? View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY) : View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        v.measure(ws, hs);
        mWidth = width >= 0 ? width : v.getMeasuredWidth();
        mHeight = height >= 0 ? height : v.getMeasuredHeight();
        if (mHost != null) mHost.release();
        mHost = new SurfaceControlViewHost(mContext, mContext.getDisplay(), (IBinder) null);
        mHost.setView(v, mWidth, mHeight);
        deliver();
      });
    }

    @Override public void requestSurfacePackage() {
      ViewRoot.mainHandler().post(this::deliver);
    }

    @Override public void onSurfacePackageReleased() { }

    private void deliver() {
      if (mHost == null || mCallback == null) return;
      try { mCallback.onContent(mHost.getSurfacePackage(), mWidth, mHeight); } catch (RemoteException e) { Log.w(TAG, "content not delivered", e); }
    }
  }

  // ---------------------------------------------------------------- rendering a presentation

  /** the presentation's slice as a chip: start icon, title over subtitle, end icon (androidx's v1 content's hints) */
  static View render(Context c, InlinePresentation p, Runnable click, Runnable longClick) {
    Slice slice = p.getSlice();
    CharSequence title = null, subtitle = null, description = null;
    Icon start = null, end = null;
    ArrayList<CharSequence> texts = new ArrayList<>();
    for (SliceItem item : slice.getItems()) {
      List<String> hints = item.getHints();
      if (SliceItem.FORMAT_TEXT.equals(item.getFormat())) {
        if (has(hints, "subtitle")) subtitle = item.getText();
        else if (has(hints, "title")) title = item.getText();
        else if (has(hints, "content_description")) description = item.getText();
        else texts.add(item.getText());
      } else if (SliceItem.FORMAT_IMAGE.equals(item.getFormat())) {
        if (has(hints, "end_icon")) end = item.getIcon();
        else if (start == null) start = item.getIcon();
      }
    }
    if (title == null && !texts.isEmpty()) title = texts.remove(0);
    if (subtitle == null && !texts.isEmpty()) subtitle = texts.remove(0);
    float dp = c.getResources().getDisplayMetrics().density;
    LinearLayout chip = new LinearLayout(c);
    chip.setOrientation(LinearLayout.HORIZONTAL);
    chip.setGravity(Gravity.CENTER_VERTICAL);
    int pad = (int) (8 * dp);
    chip.setPadding(pad, (int) (4 * dp), pad, (int) (4 * dp));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0xffe8eaed);
    bg.setCornerRadius(16 * dp);
    chip.setBackground(bg);
    if (start != null) chip.addView(icon(c, start, dp), new LinearLayout.LayoutParams((int) (20 * dp), (int) (20 * dp)));
    LinearLayout texts2 = new LinearLayout(c);
    texts2.setOrientation(LinearLayout.VERTICAL);
    texts2.setPadding(start != null ? (int) (6 * dp) : 0, 0, end != null ? (int) (6 * dp) : 0, 0);
    if (title != null) texts2.addView(text(c, title, 14, Color.BLACK));
    if (subtitle != null) texts2.addView(text(c, subtitle, 12, 0xff5f6368));
    if (title != null || subtitle != null) chip.addView(texts2);
    if (end != null) chip.addView(icon(c, end, dp), new LinearLayout.LayoutParams((int) (20 * dp), (int) (20 * dp)));
    chip.setContentDescription(description != null ? description : title);
    chip.setClickable(true);
    chip.setOnClickListener(v -> click.run());
    chip.setOnLongClickListener(v -> { longClick.run(); return true; });
    chip.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    return chip;
  }

  private static boolean has(List<String> hints, String part) {
    if (hints == null) return false;
    for (String h : hints) if (h != null && h.contains(part)) return true;
    return false;
  }

  private static TextView text(Context c, CharSequence s, int sp, int color) {
    TextView t = new TextView(c);
    t.setText(s);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    t.setTextColor(color);
    t.setSingleLine(true);
    t.setEllipsize(TextUtils.TruncateAt.END);
    return t;
  }

  private static ImageView icon(Context c, Icon icon, float dp) {
    ImageView v = new ImageView(c);
    v.setScaleType(ImageView.ScaleType.FIT_CENTER);
    try { v.setImageIcon(icon); } catch (RuntimeException e) { /* an icon that can't be loaded: left out */ }
    return v;
  }
}
