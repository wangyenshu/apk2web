// The platform's media route dialogs (com.android.internal.app.MediaRouteDialogPresenter with its chooser and
// controller dialogs), as alert dialogs: a list of the routes to choose from, or the selected route with a way back
// to the default one.
package com.android.internal.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DialogFragment;
import android.app.FragmentManager;
import android.content.Context;
import android.media.MediaRouter;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import java.util.ArrayList;

public abstract class MediaRouteDialogPresenter {
    private static final String TAG = "MediaRouter";
    private static final String CHOOSER_FRAGMENT_TAG = "android.app.MediaRouteButton:MediaRouteChooserDialogFragment";
    private static final String CONTROLLER_FRAGMENT_TAG = "android.app.MediaRouteButton:MediaRouteControllerDialogFragment";

    /** the chooser when the default route (or one of other types) is selected, else the controller */
    public static DialogFragment showDialogFragment(Activity activity, int routeTypes, View.OnClickListener extendedSettingsClickListener) {
        final MediaRouter router = (MediaRouter) activity.getSystemService(Context.MEDIA_ROUTER_SERVICE);
        final FragmentManager fm = activity.getFragmentManager();
        MediaRouter.RouteInfo route = router.getSelectedRoute();
        if (route.isDefault() || !route.matchesTypes(routeTypes)) {
            if (fm.findFragmentByTag(CHOOSER_FRAGMENT_TAG) != null) {
                Log.w(TAG, "showDialog(): Route chooser dialog already showing!");
                return null;
            }
            ChooserFragment f = new ChooserFragment();
            f.mRouteTypes = routeTypes;
            f.mExtendedSettingsClickListener = extendedSettingsClickListener;
            f.show(fm, CHOOSER_FRAGMENT_TAG);
            return f;
        }
        if (fm.findFragmentByTag(CONTROLLER_FRAGMENT_TAG) != null) {
            Log.w(TAG, "showDialog(): Route controller dialog already showing!");
            return null;
        }
        ControllerFragment f = new ControllerFragment();
        f.show(fm, CONTROLLER_FRAGMENT_TAG);
        return f;
    }

    /** the dialog itself (without a fragment) */
    public static Dialog createDialog(Context context, int routeTypes, View.OnClickListener extendedSettingsClickListener) {
        final MediaRouter router = (MediaRouter) context.getSystemService(Context.MEDIA_ROUTER_SERVICE);
        MediaRouter.RouteInfo route = router.getSelectedRoute();
        if (route.isDefault() || !route.matchesTypes(routeTypes)) return chooser(context, router, routeTypes, extendedSettingsClickListener);
        return controller(context, router, route);
    }

    static Dialog chooser(Context context, final MediaRouter router, final int routeTypes, final View.OnClickListener settings) {
        final ArrayList<MediaRouter.RouteInfo> routes = new ArrayList<>();
        for (int i = 0; i < router.getRouteCount(); i++) {
            MediaRouter.RouteInfo r = router.getRouteAt(i);
            if (r instanceof MediaRouter.RouteGroup) {
                for (int j = 0; j < ((MediaRouter.RouteGroup) r).getRouteCount(); j++) {
                    MediaRouter.RouteInfo c = ((MediaRouter.RouteGroup) r).getRouteAt(j);
                    if (c.isEnabled() && c.matchesTypes(routeTypes)) routes.add(c);
                }
            } else if (r.isEnabled() && r.matchesTypes(routeTypes)) {
                routes.add(r);
            }
        }
        CharSequence[] names = new CharSequence[routes.size()];
        for (int i = 0; i < names.length; i++) {
            MediaRouter.RouteInfo r = routes.get(i);
            CharSequence d = r.getDescription();
            names[i] = d == null || d.length() == 0 ? r.getName(context) : r.getName(context) + "\n" + d;
        }
        AlertDialog.Builder b = new AlertDialog.Builder(context)
                .setTitle(routeTypes == MediaRouter.ROUTE_TYPE_REMOTE_DISPLAY ? "Cast screen to device" : "Connect to device")
                .setItems(names, (d, which) -> routes.get(which).select())
                .setNegativeButton("Cancel", null);
        if (settings != null) b.setNeutralButton("Settings", (d, w) -> settings.onClick(null));
        return b.create();
    }

    static Dialog controller(Context context, final MediaRouter router, final MediaRouter.RouteInfo route) {
        CharSequence status = route.getStatus();
        return new AlertDialog.Builder(context)
                .setTitle(route.getName(context))
                .setMessage(status == null || status.length() == 0 ? route.getDescription() : status)
                .setPositiveButton("Disconnect", (d, w) -> {
                    if (route.isSelected()) router.getFallbackRoute().select();
                })
                .setNegativeButton("Done", null)
                .create();
    }

    public static final class ChooserFragment extends DialogFragment {
        int mRouteTypes;
        View.OnClickListener mExtendedSettingsClickListener;
        @Override public Dialog onCreateDialog(Bundle savedInstanceState) {
            Context c = getActivity();
            return chooser(c, (MediaRouter) c.getSystemService(Context.MEDIA_ROUTER_SERVICE), mRouteTypes, mExtendedSettingsClickListener);
        }
    }

    public static final class ControllerFragment extends DialogFragment {
        @Override public Dialog onCreateDialog(Bundle savedInstanceState) {
            Context c = getActivity();
            MediaRouter router = (MediaRouter) c.getSystemService(Context.MEDIA_ROUTER_SERVICE);
            return controller(c, router, router.getSelectedRoute());
        }
    }
}
