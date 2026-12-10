// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/text/method/CharacterPickerDialog.java (Apache License 2.0); annotations removed.
/*
 * Copyright (C) 2008 The Android Open Source Project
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

package android.text.method;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.Selection;
import android.view.LayoutInflater;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemClickListener;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.GridView;


/**
 * Dialog for choosing accented characters related to a base character.
 */
public class CharacterPickerDialog extends Dialog
        implements OnItemClickListener, OnClickListener {
    private View mView;
    private Editable mText;
    private String mOptions;
    private boolean mInsert;
    private LayoutInflater mInflater;
    private Button mCancelButton;

    /**
     * Creates a new CharacterPickerDialog that presents the specified
     * <code>options</code> for insertion or replacement (depending on
     * the sense of <code>insert</code>) into <code>text</code>.
     */
    public CharacterPickerDialog(Context context, View view,
                                 Editable text, String options,
                                 boolean insert) {
        super(context, com.android.internal.R.style.Theme_Panel);

        mView = view;
        mText = text;
        mOptions = options;
        mInsert = insert;
        mInflater = LayoutInflater.from(context);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowManager.LayoutParams params = getWindow().getAttributes();
        params.token = mView.getApplicationWindowToken();
        params.type = params.TYPE_APPLICATION_ATTACHED_DIALOG;
        params.flags = params.flags | Window.FEATURE_NO_TITLE;

        // (character_picker.xml, built here: a four-column grid of the characters and a cancel button)
        Context c = getContext();
        float dp = c.getResources().getDisplayMetrics().density;
        android.widget.LinearLayout root = new android.widget.LinearLayout(c);
        root.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        root.setLayoutParams(new ViewGroup.LayoutParams((int) (304 * dp), ViewGroup.LayoutParams.MATCH_PARENT));
        GridView grid = new GridView(c);
        grid.setId(android.R.id.list);
        int pad = (int) (4 * dp);
        grid.setPadding(pad, pad, pad, pad);
        grid.setVerticalSpacing((int) (8 * dp));
        grid.setHorizontalSpacing((int) (8 * dp));
        grid.setNumColumns(4);
        grid.setColumnWidth((int) (48 * dp));
        grid.setDrawSelectorOnTop(false);
        android.widget.LinearLayout.LayoutParams glp = new android.widget.LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        glp.gravity = android.view.Gravity.CENTER_VERTICAL;
        root.addView(grid, glp);
        mCancelButton = new Button(c);
        mCancelButton.setId(android.R.id.button2);
        mCancelButton.setText(android.R.string.cancel);
        android.widget.LinearLayout.LayoutParams blp = new android.widget.LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = android.view.Gravity.CENTER_VERTICAL;
        blp.setMarginStart((int) (12 * dp));
        blp.setMarginEnd((int) (12 * dp));
        root.addView(mCancelButton, blp);
        setContentView(root);

        grid.setAdapter(new OptionsAdapter(getContext()));
        grid.setOnItemClickListener(this);
        mCancelButton.setOnClickListener(this);
    }

    /**
     * Handles clicks on the character buttons.
     */
    public void onItemClick(AdapterView parent, View view, int position, long id) {
        String result = String.valueOf(mOptions.charAt(position));
        replaceCharacterAndClose(result);
    }

    private void replaceCharacterAndClose(CharSequence replace) {
        int selEnd = Selection.getSelectionEnd(mText);
        if (mInsert || selEnd == 0) {
            mText.insert(selEnd, replace);
        } else {
            mText.replace(selEnd - 1, selEnd, replace);
        }

        dismiss();
    }

    /**
     * Handles clicks on the Cancel button.
     */
    public void onClick(View v) {
        if (v == mCancelButton) {
            dismiss();
        } else if (v instanceof Button) {
            CharSequence result = ((Button) v).getText();
            replaceCharacterAndClose(result);
        }
    }

    private class OptionsAdapter extends BaseAdapter {

        public OptionsAdapter(Context context) {
            super();
        }

        public View getView(int position, View convertView, ViewGroup parent) {
            // (character_picker_button.xml)
            Button b = new Button(getContext());
            b.setClickable(true);
            b.setFocusable(false);
            b.setTextAppearance(android.R.style.TextAppearance_Large);
            b.setText(String.valueOf(mOptions.charAt(position)));
            b.setOnClickListener(CharacterPickerDialog.this);
            return b;
        }

        public final int getCount() {
            return mOptions.length();
        }

        public final Object getItem(int position) {
            return String.valueOf(mOptions.charAt(position));
        }

        public final long getItemId(int position) {
            return position;
        }
    }
}
