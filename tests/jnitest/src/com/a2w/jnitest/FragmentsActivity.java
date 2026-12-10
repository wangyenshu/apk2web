package com.a2w.jnitest;

import android.app.Activity;
import android.app.DialogFragment;
import android.app.Fragment;
import android.app.FragmentBreadCrumbs;
import android.app.FragmentController;
import android.app.FragmentHostCallback;
import android.app.FragmentManager;
import android.app.ListFragment;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcelable;
import android.transition.Fade;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Fragment transactions with custom animators (the leaving view stays drawn) and with fragment transitions; then the
 * fragments' state across Activity.recreate (a retained fragment kept), a FragmentController on a host of its own,
 * DialogFragment, ListFragment and FragmentBreadCrumbs.
 */
public class FragmentsActivity extends Activity {
  static MainActivity sMain;
  static final int BOX = 0x00f1a9e0, HOSTED = 0x00f1a9e1;
  /** 0: first instance; 1: recreated */
  static int sPhase;
  static Retained sRetained;
  static Fragment sBefore;
  static boolean sSavedFlag;
  static final StringBuilder sLog = new StringBuilder();
  FrameLayout box;

  public static class Label extends Fragment {
    public Label() {}
    @Override public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle b) {
      TextView v = new TextView(getActivity());
      v.setText(getArguments() == null ? "?" : getArguments().getString("text"));
      return v;
    }
    static Label of(String text) {
      Label l = new Label();
      Bundle b = new Bundle();
      b.putString("text", text);
      l.setArguments(b);
      return l;
    }
  }

  /** a retained fragment without a view: the same instance after recreate */
  public static class Retained extends Fragment {
    public Retained() { setRetainInstance(true); }
    int count;
    @Override public void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putInt("count", count); }
  }

  public static class Dialog extends DialogFragment {
    public Dialog() {}
    @Override public android.app.Dialog onCreateDialog(Bundle b) {
      return new android.app.AlertDialog.Builder(getActivity()).setMessage("dialog fragment").create();
    }
  }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    box = new FrameLayout(this);
    box.setId(BOX);
    setContentView(box);
    if (b == null) getFragmentManager().beginTransaction().add(BOX, Label.of("one")).commitNow();
  }

  @Override protected void onSaveInstanceState(Bundle out) {
    super.onSaveInstanceState(out);
    sSavedFlag = getFragmentManager().isStateSaved();
  }

  @Override protected void onResume() {
    super.onResume();
    if (sMain == null) return;
    final Handler h = new Handler();
    if (sPhase == 1) {
      sPhase = 2;
      h.postDelayed(this::afterRecreate, 100);
      return;
    }
    if (sPhase != 0) return;
    final FragmentManager fm = getFragmentManager();
    h.postDelayed(() -> {
      try {
        final Fragment one = fm.findFragmentById(box.getId());
        final View oneView = one.getView();
        final Label two = Label.of("two");
        fm.beginTransaction().setCustomAnimations(R.animator.test_in, R.animator.test_out).replace(box.getId(), two).commitNow();
        final View twoView = two.getView();
        sLog.append("leaving:").append(oneView.getParent() == box && box.indexOfChild(oneView) < 0).append(' ');
        h.postDelayed(() -> sLog.append("in:").append(twoView.getAlpha() > 0 && twoView.getAlpha() < 1).append(' '), 120);
        h.postDelayed(() -> {
          sLog.append("gone:").append(oneView.getParent() == null && !oneView.isAttachedToWindow() && twoView.getAlpha() == 1).append(' ');
          final Label three = Label.of("three");
          three.setEnterTransition(new Fade().setDuration(300));
          two.setExitTransition(new Fade().setDuration(300));
          fm.beginTransaction().replace(box.getId(), three).commitNow();
          final View threeView = three.getView();
          h.postDelayed(() -> sLog.append("fading:").append(twoView.getParent() != null && twoView.getParent() != box
              && threeView.getTransitionAlpha() > 0 && threeView.getTransitionAlpha() < 1).append(' '), 120);
          h.postDelayed(() -> {
            sLog.append("faded:").append(twoView.getParent() == null && threeView.getTransitionAlpha() == 1 && threeView.getParent() == box);
            String l = sLog.toString();
            sMain.check("fragments: custom animators and fragment transitions", !l.contains("false"), l);
            sLog.setLength(0);
            // the state across recreate: the shown fragment is made again from its state, the retained one is kept
            sRetained = new Retained();
            sRetained.count = 7;
            fm.beginTransaction().add(sRetained, "retained").commitNow();
            sBefore = fm.findFragmentById(BOX);
            sPhase = 1;
            recreate();
          }, 700);
        }, 500);
      } catch (Throwable e) { sMain.check("fragments", false, String.valueOf(e)); android.util.Log.e("JNITEST", "fragments", e); }
    }, 200);
  }

  /** the recreated instance: its fragments, then a controller on a host of its own and the other fragment classes */
  private void afterRecreate() {
    try {
      FragmentManager fm = getFragmentManager();
      Fragment shown = fm.findFragmentById(BOX);
      Fragment retained = fm.findFragmentByTag("retained");
      boolean restored = shown instanceof Label && shown != sBefore && "three".equals(shown.getArguments().getString("text"))
          && shown.getView() != null && shown.getView().getParent() == box && ((TextView) shown.getView()).getText().toString().equals("three")
          && retained == sRetained && sRetained.count == 7 && sSavedFlag && !fm.isStateSaved() && shown.isResumed();
      sLog.append("restored:").append(restored).append(' ');
      // a controller on a host of its own
      final FrameLayout hostRoot = new FrameLayout(this);
      FrameLayout hosted = new FrameLayout(this);
      hosted.setId(HOSTED);
      hostRoot.addView(hosted);
      class Host extends FragmentHostCallback<String> {
        Host() { super(FragmentsActivity.this, new Handler(), 0); }
        @Override public String onGetHost() { return "the host"; }
        @SuppressWarnings("unchecked") @Override public <T extends View> T onFindViewById(int id) { return (T) hostRoot.findViewById(id); }
        @Override public boolean onHasView() { return true; }
      }
      FragmentController fc = FragmentController.createController(new Host());
      fc.attachHost(null);
      fc.dispatchCreate();
      fc.dispatchActivityCreated();
      fc.dispatchStart();
      fc.dispatchResume();
      Label inHost = Label.of("hosted");
      fc.getFragmentManager().beginTransaction().add(HOSTED, inHost, "h").commitNow();
      boolean controller = "the host".equals(inHost.getHost()) && inHost.isResumed() && inHost.getView().getParent() == hosted
;
      fc.dispatchPause();
      fc.dispatchStop();
      Parcelable state = fc.saveAllState();
      fc.dispatchDestroy();
      controller &= inHost.isDetached() || !inHost.isAdded();
      hosted.removeAllViews();
      FragmentController fc2 = FragmentController.createController(new Host());
      fc2.attachHost(null);
      fc2.restoreAllState(state, (android.app.FragmentManagerNonConfig) null);
      fc2.dispatchCreate();
      fc2.dispatchActivityCreated();
      fc2.dispatchStart();
      fc2.dispatchResume();
      Fragment again = fc2.getFragmentManager().findFragmentByTag("h");
      controller &= again instanceof Label && again != inHost && again.getView() != null && again.getView().getParent() == hosted;
      fc2.dispatchPause();
      fc2.dispatchStop();
      fc2.dispatchDestroy();
      sLog.append("controller:").append(controller).append(' ');
      // a list fragment: its own layout, the progress container while it has no list
      ListFragment list = new ListFragment();
      fm.beginTransaction().replace(BOX, list).commitNow();
      list.setListShown(false);
      boolean listOk = list.getListView() != null && list.getView().findViewById(android.R.id.list) == list.getListView();
      list.setListAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new String[] {"a", "b"}));
      listOk &= list.getListView().getAdapter().getCount() == 2 && list.getListAdapter() != null;
      sLog.append("list:").append(listOk).append(' ');
      // bread crumbs of the back stack
      FragmentBreadCrumbs crumbs = new FragmentBreadCrumbs(this);
      crumbs.setActivity(this);
      crumbs.setTitle("Root", null);
      fm.beginTransaction().replace(BOX, Label.of("crumb")).setBreadCrumbTitle("Crumb").addToBackStack(null).commit();
      fm.executePendingTransactions();
      final int crumbCount = ((ViewGroup) crumbs.getChildAt(0)).getChildCount();
      // a dialog fragment
      final Dialog dialog = new Dialog();
      dialog.show(fm, "dialog");
      fm.executePendingTransactions();
      final boolean showing = dialog.getDialog() != null && dialog.getDialog().isShowing() && dialog.isAdded();
      new Handler().postDelayed(() -> {
        dialog.dismiss();
        fm.executePendingTransactions();
        boolean dialogOk = showing && !dialog.isAdded() && fm.findFragmentByTag("dialog") == null;
        sLog.append("crumbs:").append(crumbCount).append(" dialog:").append(dialogOk);
        String l = sLog.toString();
        sMain.check("fragments: state across recreate, retained fragments, FragmentController on its own host, ListFragment, "
            + "FragmentBreadCrumbs, DialogFragment", !l.contains("false") && crumbCount == 2, l);
        finish();
      }, 150);
    } catch (Throwable e) { sMain.check("fragments: state", false, String.valueOf(e)); android.util.Log.e("JNITEST", "fragments state", e); finish(); }
  }
}
