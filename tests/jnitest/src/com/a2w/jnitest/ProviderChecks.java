package com.a2w.jnitest;

import android.content.ContentResolver;
import android.content.res.Resources;
import android.database.Cursor;
import android.net.Uri;
import android.provider.BlockedNumberContract;
import android.provider.Browser;
import android.provider.CalendarContract;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Email;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredPostal;
import android.provider.Telephony;
import android.provider.UserDictionary;
import android.provider.VoicemailContract;

/**
 * The provider contracts (AOSP's): their content URIs, the data kinds' type labels (the platform's strings), and the
 * helpers that query providers the page does not have.
 */
final class ProviderChecks {
  private ProviderChecks() {}

  static void run(final MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      boolean uris = ContactsContract.Contacts.CONTENT_URI.toString().equals("content://com.android.contacts/contacts")
          && Phone.CONTENT_URI.toString().equals("content://com.android.contacts/data/phones")
          && CalendarContract.Events.CONTENT_URI.toString().equals("content://com.android.calendar/events")
          && CallLog.Calls.CONTENT_URI.toString().equals("content://call_log/calls")
          && Telephony.Sms.CONTENT_URI.toString().equals("content://sms")
          && UserDictionary.Words.CONTENT_URI.toString().equals("content://user_dictionary/words")
          && BlockedNumberContract.BlockedNumbers.CONTENT_URI.toString().equals("content://com.android.blockednumber/blocked")
          && VoicemailContract.Voicemails.buildSourceUri("com.x").toString().equals("content://com.android.voicemail/voicemail?source_package=com.x");
      b.append(" uris=").append(uris);

      Resources res = t.getResources();
      CharSequence home = Phone.getTypeLabel(res, Phone.TYPE_HOME, null), custom = Phone.getTypeLabel(res, Phone.TYPE_CUSTOM, "Cabin");
      String work = res.getString(Email.getTypeLabelResource(Email.TYPE_WORK));
      String postal = res.getString(StructuredPostal.getTypeLabelResource(StructuredPostal.TYPE_OTHER));
      boolean labels = "Home".contentEquals(home) && "Cabin".contentEquals(custom) && "Work".equals(work) && "Other".equals(postal)
          && "Mobile".contentEquals(Phone.getTypeLabel(res, Phone.TYPE_MOBILE, null));
      b.append(" labels=").append(labels).append(labels ? "" : "(" + home + "," + custom + "," + work + "," + postal + ")");

      boolean helpers = ContactsContract.isProfileId(ContactsContract.Profile.MIN_ID) && !ContactsContract.isProfileId(5)
          && ContactsContract.Contacts.getLookupUri(7, "abc").toString().equals("content://com.android.contacts/contacts/lookup/abc/7")
          && Telephony.Sms.getDefaultSmsPackage(t) == null;
      b.append(" helpers=").append(helpers);

      ContentResolver cr = t.getContentResolver();
      boolean browser = Browser.EXTRA_APPLICATION_ID.equals("com.android.browser.application_id");
      boolean blocked = !BlockedNumberContract.canCurrentUserBlockNumbers(t);
      String lastCall = CallLog.Calls.getLastOutgoingCall(t);
      Cursor instances = CalendarContract.Instances.query(cr, new String[] {CalendarContract.Instances.BEGIN}, 0, 1000);
      boolean noProviders = browser && blocked && "".equals(lastCall) && instances == null;
      b.append(" noProviders=").append(noProviders).append(noProviders ? "" : "(" + browser + "," + blocked + "," + lastCall + "," + instances + ")");
      Uri word = null;
      try {
        UserDictionary.Words.addWord(t, "apk2web", 200, null, java.util.Locale.US);
      } catch (RuntimeException e) {
        word = Uri.EMPTY;
      }
      b.append(" addWord=").append(word == null ? "quiet" : "threw");
      ok = uris && labels && helpers && noProviders;
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "providers", e);
      b.append(" ").append(e);
      ok = false;
    }
    t.check("provider contracts: content URIs, type labels, helpers without the providers", ok, b.toString());
  }
}
