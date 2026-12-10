package com.a2w.jnitest;

import android.app.assist.AssistStructure;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.service.autofill.AutofillService;
import android.service.autofill.Dataset;
import android.service.autofill.FillCallback;
import android.service.autofill.FillContext;
import android.service.autofill.FillRequest;
import android.service.autofill.FillResponse;
import android.service.autofill.SaveCallback;
import android.service.autofill.SaveInfo;
import android.service.autofill.SaveRequest;
import android.view.autofill.AutofillId;
import android.view.autofill.AutofillValue;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.List;

/** The autofill checks' service: one dataset for a username and password form, and saving both. */
public class TestAutofillService extends AutofillService {
  static volatile TestAutofillService instance;
  static volatile FillRequest lastFill;
  static volatile SaveRequest lastSave;
  static volatile int fills;
  static final List<String> log = new ArrayList<>();
  static void note(String s) { synchronized (log) { log.add(s); log.notifyAll(); } }

  @Override public void onConnected() { instance = this; note("connected"); }
  @Override public void onDisconnected() { note("disconnected"); }

  static AssistStructure.ViewNode find(AssistStructure.ViewNode n, String hint) {
    if (n == null) return null;
    String[] h = n.getAutofillHints();
    if (h != null) for (String x : h) if (hint.equals(x)) return n;
    for (int i = 0; i < n.getChildCount(); i++) {
      AssistStructure.ViewNode f = find(n.getChildAt(i), hint);
      if (f != null) return f;
    }
    return null;
  }
  static AssistStructure.ViewNode find(AssistStructure s, String hint) {
    for (int i = 0; i < s.getWindowNodeCount(); i++) {
      AssistStructure.ViewNode f = find(s.getWindowNodeAt(i).getRootViewNode(), hint);
      if (f != null) return f;
    }
    return null;
  }
  RemoteViews item(String text) {
    RemoteViews p = new RemoteViews(getPackageName(), R.layout.autofill_item);
    p.setTextViewText(R.id.autofill_item, text);
    return p;
  }

  @Override public void onFillRequest(FillRequest request, CancellationSignal cancellationSignal, FillCallback callback) {
    lastFill = request;
    fills++;
    note("fill " + request.getFlags());
    List<FillContext> contexts = request.getFillContexts();
    AssistStructure s = contexts.get(contexts.size() - 1).getStructure();
    AssistStructure.ViewNode user = find(s, "username"), pass = find(s, "password");
    if (user == null || pass == null) { callback.onSuccess(null); return; }
    AutofillId u = user.getAutofillId(), p = pass.getAutofillId();
    Dataset.Builder db = new Dataset.Builder();
    android.view.inputmethod.InlineSuggestionsRequest inline = request.getInlineSuggestionsRequest();
    if (inline != null) {
      // an inline presentation (androidx.autofill's v1 content: a title) in the input method's first spec
      note("inline request " + inline.getMaxSuggestionCount());
      android.app.slice.Slice slice = new android.app.slice.Slice.Builder(android.net.Uri.parse("inline.slice"),
          new android.app.slice.SliceSpec("androidx.autofill.inline.ui.version:v1", 1))
          .addText("user1 inline", null, java.util.Collections.singletonList("inline_title")).build();
      android.service.autofill.InlinePresentation ip = new android.service.autofill.InlinePresentation(slice,
          inline.getInlinePresentationSpecs().get(0), false);
      db.setValue(u, AutofillValue.forText("user1"), item("user1 dataset"), ip);
    } else {
      db.setValue(u, AutofillValue.forText("user1"), item("user1 dataset"));
    }
    Dataset ds = db
        .setValue(p, AutofillValue.forText("pw1"), item("user1 password"))
        .setId("ds1").build();
    Bundle state = new Bundle();
    state.putString("k", "v");
    FillResponse r = new FillResponse.Builder()
        .addDataset(ds)
        .setSaveInfo(new SaveInfo.Builder(SaveInfo.SAVE_DATA_TYPE_PASSWORD, new AutofillId[] {u, p}).setDescription("Test save").build())
        .setClientState(state)
        .build();
    callback.onSuccess(r);
  }

  @Override public void onSaveRequest(SaveRequest request, SaveCallback callback) {
    lastSave = request;
    note("save");
    callback.onSuccess();
  }
}
