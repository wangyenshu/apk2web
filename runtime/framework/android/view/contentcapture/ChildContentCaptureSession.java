// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/view/contentcapture/ChildContentCaptureSession.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2018 The Android Open Source Project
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
package android.view.contentcapture;

import android.content.ComponentName;
import android.graphics.Insets;
import android.graphics.Rect;
import android.os.IBinder;
import android.util.SparseArray;
import android.view.autofill.AutofillId;
import android.view.contentcapture.ViewNode.ViewStructureImpl;

import java.util.ArrayList;

/**
 * A session that is explicitly created by the app (and hence is a descendant of
 * {@link MainContentCaptureSession}).
 *
 * @hide
 */
final class ChildContentCaptureSession extends ContentCaptureSession {

    private final ContentCaptureSession mParent;

    /** @hide */
    protected ChildContentCaptureSession(ContentCaptureSession parent,
            ContentCaptureContext clientContext) {
        super(clientContext);
        mParent = parent;
    }

    @Override
    ContentCaptureSession getMainCaptureSession() {
        return mParent.getMainCaptureSession();
    }

    @Override
    void start(IBinder token, IBinder shareableActivityToken,
            ComponentName component, int flags) {
        getMainCaptureSession().start(token, shareableActivityToken, component, flags);
    }

    @Override
    boolean isDisabled() {
        return getMainCaptureSession().isDisabled();
    }

    @Override
    boolean setDisabled(boolean disabled) {
        return getMainCaptureSession().setDisabled(disabled);
    }

    @Override
    ContentCaptureSession newChild(ContentCaptureContext clientContext) {
        final ContentCaptureSession child = new ChildContentCaptureSession(this, clientContext);
        internalNotifyChildSessionStarted(mId, child.mId, clientContext);
        return child;
    }

    @Override
    void flush(int reason) {
        mParent.flush(reason);
    }

    @Override
    public void updateContentCaptureContext(ContentCaptureContext context) {
        internalNotifyContextUpdated(mId, context);
    }

    @Override
    void onDestroy() {
        internalNotifyChildSessionFinished(mParent.mId, mId);
    }

    @Override
    void internalNotifyChildSessionStarted(int parentSessionId, int childSessionId,
            ContentCaptureContext clientContext) {
        getMainCaptureSession()
                .internalNotifyChildSessionStarted(parentSessionId, childSessionId, clientContext);
    }

    @Override
    void internalNotifyChildSessionFinished(int parentSessionId, int childSessionId) {
        getMainCaptureSession().internalNotifyChildSessionFinished(parentSessionId, childSessionId);
    }

    @Override
    void internalNotifyContextUpdated(int sessionId, ContentCaptureContext context) {
        getMainCaptureSession().internalNotifyContextUpdated(sessionId, context);
    }

    @Override
    void internalNotifyViewAppeared(int sessionId, ViewStructureImpl node) {
        getMainCaptureSession().internalNotifyViewAppeared(sessionId, node);
    }

    @Override
    void internalNotifyViewDisappeared(int sessionId, AutofillId id) {
        getMainCaptureSession().internalNotifyViewDisappeared(sessionId, id);
    }

    @Override
    void internalNotifyViewTextChanged(
            int sessionId, AutofillId id, CharSequence text) {
        getMainCaptureSession().internalNotifyViewTextChanged(sessionId, id, text);
    }

    @Override
    void internalNotifyViewInsetsChanged(int sessionId, Insets viewInsets) {
        getMainCaptureSession().internalNotifyViewInsetsChanged(mId, viewInsets);
    }

    @Override
    public void internalNotifyViewTreeEvent(int sessionId, boolean started) {
        getMainCaptureSession().internalNotifyViewTreeEvent(sessionId, started);
    }

    @Override
    void internalNotifySessionResumed() {
        getMainCaptureSession().internalNotifySessionResumed();
    }

    @Override
    void internalNotifySessionPaused() {
        getMainCaptureSession().internalNotifySessionPaused();
    }

    @Override
    boolean isContentCaptureEnabled() {
        return getMainCaptureSession().isContentCaptureEnabled();
    }

    @Override
    public void notifyWindowBoundsChanged(int sessionId, Rect bounds) {
        getMainCaptureSession().notifyWindowBoundsChanged(sessionId, bounds);
    }

    @Override
    public void notifyContentCaptureEvents(
            SparseArray<ArrayList<Object>> contentCaptureEvents) {
        getMainCaptureSession().notifyContentCaptureEvents(contentCaptureEvents);
    }
}
