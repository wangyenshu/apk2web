package com.google.android.gms.common.security;

import android.content.Context;

/**
 * Google Play services' security provider installer, which ProviderInstaller loads by name from Google Play services'
 * package context (a2w.gms; microG's play-services-conscrypt-provider-core does the same): the page's TLS is the
 * browser's, so the provider the platform has is already the newest. Apps never carry this class: it lives in
 * Google Play services only.
 */
public final class ProviderInstallerImpl {
  private ProviderInstallerImpl() {}
  public static void insertProvider(Context context) {
    android.util.Log.d("ProviderInstallerImpl", "insertProvider: the platform's provider is current");
  }
  public static void reportRequestStats(Context context, long start, long end) {}
  public static void reportRequestStats2(Context context, long start, long end) {}
}
