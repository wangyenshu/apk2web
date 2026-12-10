package com.a2w.jnitest;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

/** The autofill checks' login form: a username and a password with autofill hints. */
public class AutofillActivity extends Activity {
  static volatile AutofillActivity instance;
  EditText username, password;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    username = new EditText(this);
    username.setAutofillHints(View.AUTOFILL_HINT_USERNAME);
    username.setHint("Username");
    password = new EditText(this);
    password.setAutofillHints(View.AUTOFILL_HINT_PASSWORD);
    password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    password.setHint("Password");
    Button login = new Button(this);
    login.setText("Log in");
    l.addView(username);
    l.addView(password);
    l.addView(login);
    setContentView(l);
    instance = this;
  }
}
