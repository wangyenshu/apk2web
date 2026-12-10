package android.app;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** A reply field of a notification action; results travel in the intent's clip data, as on the platform. */
public final class RemoteInput implements Parcelable {
  public static final String RESULTS_CLIP_LABEL = "android.remoteinput.results", EXTRA_RESULTS_DATA = "android.remoteinput.resultsData";
  private static final String EXTRA_DATA_TYPE_RESULTS_DATA = "android.remoteinput.dataTypeResultsData", EXTRA_RESULTS_SOURCE = "android.remoteinput.resultsSource";
  public static final int SOURCE_FREE_FORM_INPUT = 0, SOURCE_CHOICE = 1;
  public static final int EDIT_CHOICES_BEFORE_SENDING_AUTO = 0, EDIT_CHOICES_BEFORE_SENDING_DISABLED = 1, EDIT_CHOICES_BEFORE_SENDING_ENABLED = 2;
  private final String mResultKey;
  private final CharSequence mLabel;
  private final CharSequence[] mChoices;
  private final boolean mAllowFreeFormTextInput;
  private final int mEditChoicesBeforeSending;
  private final Bundle mExtras;
  private final TreeSet<String> mAllowedDataTypes;

  private RemoteInput(String resultKey, CharSequence label, CharSequence[] choices, boolean allowFreeForm, int editChoices, Bundle extras,
      TreeSet<String> allowedDataTypes) {
    mResultKey = resultKey; mLabel = label; mChoices = choices; mAllowFreeFormTextInput = allowFreeForm;
    mEditChoicesBeforeSending = editChoices; mExtras = extras; mAllowedDataTypes = allowedDataTypes;
  }
  public String getResultKey() { return mResultKey; }
  public CharSequence getLabel() { return mLabel; }
  public CharSequence[] getChoices() { return mChoices; }
  public Set<String> getAllowedDataTypes() { return mAllowedDataTypes; }
  /** data types only: no free-form text and no choices */
  public boolean isDataOnly() { return !mAllowFreeFormTextInput && (mChoices == null || mChoices.length == 0) && !mAllowedDataTypes.isEmpty(); }
  public boolean getAllowFreeFormInput() { return mAllowFreeFormTextInput; }
  public int getEditChoicesBeforeSending() { return mEditChoicesBeforeSending; }
  public Bundle getExtras() { return mExtras; }

  private static Intent getClipDataIntentFromIntent(Intent intent) {
    ClipData clipData = intent.getClipData();
    if (clipData == null) return null;
    ClipDescription d = clipData.getDescription();
    if (!d.hasMimeType(ClipDescription.MIMETYPE_TEXT_INTENT) || !d.getLabel().toString().equals(RESULTS_CLIP_LABEL)) return null;
    return clipData.getItemAt(0).getIntent();
  }
  public static Map<String, Uri> getDataResultsFromIntent(Intent intent, String remoteInputResultKey) {
    Intent clipDataIntent = getClipDataIntentFromIntent(intent);
    if (clipDataIntent == null) return null;
    Map<String, Uri> results = new HashMap<>();
    Bundle extras = clipDataIntent.getExtras();
    if (extras == null) return null;
    for (String key : extras.keySet()) {
      if (!key.startsWith(EXTRA_DATA_TYPE_RESULTS_DATA)) continue;
      String mimeType = key.substring(EXTRA_DATA_TYPE_RESULTS_DATA.length());
      if (mimeType.isEmpty()) continue;
      Bundle b = clipDataIntent.getBundleExtra(key);
      String uriStr = b == null ? null : b.getString(remoteInputResultKey);
      if (uriStr == null || uriStr.isEmpty()) continue;
      results.put(mimeType, Uri.parse(uriStr));
    }
    return results.isEmpty() ? null : results;
  }
  public static Bundle getResultsFromIntent(Intent intent) {
    Intent clipDataIntent = getClipDataIntentFromIntent(intent);
    return clipDataIntent == null ? null : clipDataIntent.getExtras().getParcelable(EXTRA_RESULTS_DATA);
  }
  public static void addResultsToIntent(RemoteInput[] remoteInputs, Intent intent, Bundle results) {
    Intent clipDataIntent = getClipDataIntentFromIntent(intent);
    if (clipDataIntent == null) clipDataIntent = new Intent();
    Bundle resultsBundle = clipDataIntent.getBundleExtra(EXTRA_RESULTS_DATA);
    if (resultsBundle == null) resultsBundle = new Bundle();
    for (RemoteInput r : remoteInputs) {
      Object result = results.get(r.getResultKey());
      if (result instanceof CharSequence) resultsBundle.putCharSequence(r.getResultKey(), (CharSequence) result);
    }
    clipDataIntent.putExtra(EXTRA_RESULTS_DATA, resultsBundle);
    intent.setClipData(ClipData.newIntent(RESULTS_CLIP_LABEL, clipDataIntent));
  }
  public static void addDataResultToIntent(RemoteInput remoteInput, Intent intent, Map<String, Uri> results) {
    Intent clipDataIntent = getClipDataIntentFromIntent(intent);
    if (clipDataIntent == null) clipDataIntent = new Intent();
    for (Map.Entry<String, Uri> e : results.entrySet()) {
      String key = EXTRA_DATA_TYPE_RESULTS_DATA + e.getKey();
      Bundle b = clipDataIntent.getBundleExtra(key);
      if (b == null) b = new Bundle();
      b.putString(remoteInput.getResultKey(), e.getValue().toString());
      clipDataIntent.putExtra(key, b);
    }
    intent.setClipData(ClipData.newIntent(RESULTS_CLIP_LABEL, clipDataIntent));
  }
  public static void setResultsSource(Intent intent, int source) {
    Intent clipDataIntent = getClipDataIntentFromIntent(intent);
    if (clipDataIntent == null) clipDataIntent = new Intent();
    clipDataIntent.putExtra(EXTRA_RESULTS_SOURCE, source);
    intent.setClipData(ClipData.newIntent(RESULTS_CLIP_LABEL, clipDataIntent));
  }
  public static int getResultsSource(Intent intent) {
    Intent clipDataIntent = getClipDataIntentFromIntent(intent);
    return clipDataIntent == null ? SOURCE_FREE_FORM_INPUT : clipDataIntent.getExtras().getInt(EXTRA_RESULTS_SOURCE, SOURCE_FREE_FORM_INPUT);
  }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel out, int flags) {
    out.writeString(mResultKey);
    android.text.TextUtils.writeToParcel(mLabel, out, 0);
    out.writeInt(mChoices == null ? -1 : mChoices.length);
    if (mChoices != null) for (CharSequence c : mChoices) android.text.TextUtils.writeToParcel(c, out, 0);
    out.writeInt(mAllowFreeFormTextInput ? 1 : 0);
    out.writeInt(mEditChoicesBeforeSending);
    out.writeBundle(mExtras);
    out.writeStringArray(mAllowedDataTypes.toArray(new String[0]));
  }
  public static final Parcelable.Creator<RemoteInput> CREATOR = new Parcelable.Creator<RemoteInput>() {
    @Override public RemoteInput createFromParcel(Parcel in) {
      String key = in.readString();
      CharSequence label = android.text.TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
      int n = in.readInt();
      CharSequence[] choices = n < 0 ? null : new CharSequence[n];
      for (int i = 0; i < n; i++) choices[i] = android.text.TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
      boolean free = in.readInt() != 0;
      int edit = in.readInt();
      Bundle extras = in.readBundle(RemoteInput.class.getClassLoader());
      TreeSet<String> types = new TreeSet<>();
      String[] t = in.createStringArray();
      if (t != null) for (String s : t) types.add(s);
      return new RemoteInput(key, label, choices, free, edit, extras, types);
    }
    @Override public RemoteInput[] newArray(int size) { return new RemoteInput[size]; }
  };

  public static final class Builder {
    private final String mResultKey;
    private final TreeSet<String> mAllowedDataTypes = new TreeSet<>();
    private final Bundle mExtras = new Bundle();
    private CharSequence mLabel;
    private CharSequence[] mChoices;
    private boolean mAllowFreeFormTextInput = true;
    private int mEditChoicesBeforeSending = EDIT_CHOICES_BEFORE_SENDING_AUTO;
    public Builder(String resultKey) {
      if (resultKey == null) throw new IllegalArgumentException("Result key can't be null");
      mResultKey = resultKey;
    }
    public Builder setLabel(CharSequence label) { mLabel = label; return this; }
    public Builder setChoices(CharSequence[] choices) { mChoices = choices == null ? null : choices.clone(); return this; }
    public Builder setAllowDataType(String mimeType, boolean doAllow) {
      if (doAllow) mAllowedDataTypes.add(mimeType);
      else mAllowedDataTypes.remove(mimeType);
      return this;
    }
    public Builder setAllowFreeFormInput(boolean allowFreeFormTextInput) { mAllowFreeFormTextInput = allowFreeFormTextInput; return this; }
    public Builder setEditChoicesBeforeSending(int editChoicesBeforeSending) { mEditChoicesBeforeSending = editChoicesBeforeSending; return this; }
    public Builder addExtras(Bundle extras) { if (extras != null) mExtras.putAll(extras); return this; }
    public Bundle getExtras() { return mExtras; }
    public RemoteInput build() {
      if (mEditChoicesBeforeSending == EDIT_CHOICES_BEFORE_SENDING_ENABLED && !mAllowFreeFormTextInput) {
        throw new IllegalArgumentException("setEditChoicesBeforeSending requires setAllowFreeFormInput");
      }
      return new RemoteInput(mResultKey, mLabel, mChoices, mAllowFreeFormTextInput, mEditChoicesBeforeSending, mExtras, mAllowedDataTypes);
    }
  }
}
