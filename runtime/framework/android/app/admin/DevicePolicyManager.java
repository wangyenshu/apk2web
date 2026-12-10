// From the Android SDK's declaration (tools/genapi.sh), moved here so the runtime can create it as a system service.
package android.app.admin;

public class DevicePolicyManager {
  public static final java.lang.String ACTION_ADD_DEVICE_ADMIN = "android.app.action.ADD_DEVICE_ADMIN";
  public static final java.lang.String ACTION_ADMIN_POLICY_COMPLIANCE = "android.app.action.ADMIN_POLICY_COMPLIANCE";
  public static final java.lang.String ACTION_APPLICATION_DELEGATION_SCOPES_CHANGED = "android.app.action.APPLICATION_DELEGATION_SCOPES_CHANGED";
  public static final java.lang.String ACTION_CHECK_POLICY_COMPLIANCE = "android.app.action.CHECK_POLICY_COMPLIANCE";
  public static final java.lang.String ACTION_DEVICE_ADMIN_SERVICE = "android.app.action.DEVICE_ADMIN_SERVICE";
  public static final java.lang.String ACTION_DEVICE_FINANCING_STATE_CHANGED = "android.app.admin.action.DEVICE_FINANCING_STATE_CHANGED";
  public static final java.lang.String ACTION_DEVICE_OWNER_CHANGED = "android.app.action.DEVICE_OWNER_CHANGED";
  public static final java.lang.String ACTION_DEVICE_POLICY_RESOURCE_UPDATED = "android.app.action.DEVICE_POLICY_RESOURCE_UPDATED";
  public static final java.lang.String ACTION_GET_PROVISIONING_MODE = "android.app.action.GET_PROVISIONING_MODE";
  public static final java.lang.String ACTION_MANAGED_PROFILE_PROVISIONED = "android.app.action.MANAGED_PROFILE_PROVISIONED";
  public static final java.lang.String ACTION_PROFILE_OWNER_CHANGED = "android.app.action.PROFILE_OWNER_CHANGED";
  public static final java.lang.String ACTION_PROVISIONING_SUCCESSFUL = "android.app.action.PROVISIONING_SUCCESSFUL";
  public static final java.lang.String ACTION_PROVISION_MANAGED_DEVICE = "android.app.action.PROVISION_MANAGED_DEVICE";
  public static final java.lang.String ACTION_PROVISION_MANAGED_PROFILE = "android.app.action.PROVISION_MANAGED_PROFILE";
  public static final java.lang.String ACTION_SET_NEW_PARENT_PROFILE_PASSWORD = "android.app.action.SET_NEW_PARENT_PROFILE_PASSWORD";
  public static final java.lang.String ACTION_SET_NEW_PASSWORD = "android.app.action.SET_NEW_PASSWORD";
  public static final java.lang.String ACTION_START_ENCRYPTION = "android.app.action.START_ENCRYPTION";
  public static final java.lang.String ACTION_SYSTEM_UPDATE_POLICY_CHANGED = "android.app.action.SYSTEM_UPDATE_POLICY_CHANGED";
  public static final int CONTENT_PROTECTION_DISABLED = 1;
  public static final int CONTENT_PROTECTION_ENABLED = 2;
  public static final int CONTENT_PROTECTION_NOT_CONTROLLED_BY_POLICY = 0;
  public static final java.lang.String DELEGATION_APP_RESTRICTIONS = "delegation-app-restrictions";
  public static final java.lang.String DELEGATION_BLOCK_UNINSTALL = "delegation-block-uninstall";
  public static final java.lang.String DELEGATION_CERT_INSTALL = "delegation-cert-install";
  public static final java.lang.String DELEGATION_CERT_SELECTION = "delegation-cert-selection";
  public static final java.lang.String DELEGATION_ENABLE_SYSTEM_APP = "delegation-enable-system-app";
  public static final java.lang.String DELEGATION_INSTALL_EXISTING_PACKAGE = "delegation-install-existing-package";
  public static final java.lang.String DELEGATION_KEEP_UNINSTALLED_PACKAGES = "delegation-keep-uninstalled-packages";
  public static final java.lang.String DELEGATION_NETWORK_LOGGING = "delegation-network-logging";
  public static final java.lang.String DELEGATION_PACKAGE_ACCESS = "delegation-package-access";
  public static final java.lang.String DELEGATION_PERMISSION_GRANT = "delegation-permission-grant";
  public static final java.lang.String DELEGATION_SECURITY_LOGGING = "delegation-security-logging";
  public static final int ENCRYPTION_STATUS_ACTIVATING = 2;
  public static final int ENCRYPTION_STATUS_ACTIVE = 3;
  public static final int ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY = 4;
  public static final int ENCRYPTION_STATUS_ACTIVE_PER_USER = 5;
  public static final int ENCRYPTION_STATUS_INACTIVE = 1;
  public static final int ENCRYPTION_STATUS_UNSUPPORTED = 0;
  public static final java.lang.String EXTRA_ADD_EXPLANATION = "android.app.extra.ADD_EXPLANATION";
  public static final java.lang.String EXTRA_DELEGATION_SCOPES = "android.app.extra.DELEGATION_SCOPES";
  public static final java.lang.String EXTRA_DEVICE_ADMIN = "android.app.extra.DEVICE_ADMIN";
  public static final java.lang.String EXTRA_DEVICE_PASSWORD_REQUIREMENT_ONLY = "android.app.extra.DEVICE_PASSWORD_REQUIREMENT_ONLY";
  public static final java.lang.String EXTRA_PASSWORD_COMPLEXITY = "android.app.extra.PASSWORD_COMPLEXITY";
  public static final java.lang.String EXTRA_PROVISIONING_ACCOUNT_TO_MIGRATE = "android.app.extra.PROVISIONING_ACCOUNT_TO_MIGRATE";
  public static final java.lang.String EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE = "android.app.extra.PROVISIONING_ADMIN_EXTRAS_BUNDLE";
  public static final java.lang.String EXTRA_PROVISIONING_ALLOWED_PROVISIONING_MODES = "android.app.extra.PROVISIONING_ALLOWED_PROVISIONING_MODES";
  public static final java.lang.String EXTRA_PROVISIONING_ALLOW_OFFLINE = "android.app.extra.PROVISIONING_ALLOW_OFFLINE";
  public static final java.lang.String EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME = "android.app.extra.PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME";
  public static final java.lang.String EXTRA_PROVISIONING_DEVICE_ADMIN_MINIMUM_VERSION_CODE = "android.app.extra.PROVISIONING_DEVICE_ADMIN_MINIMUM_VERSION_CODE";
  public static final java.lang.String EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_CHECKSUM = "android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_CHECKSUM";
  public static final java.lang.String EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_DOWNLOAD_COOKIE_HEADER = "android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_DOWNLOAD_COOKIE_HEADER";
  public static final java.lang.String EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_DOWNLOAD_LOCATION = "android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_DOWNLOAD_LOCATION";
  public static final java.lang.String EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_NAME = "android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_NAME";
  public static final java.lang.String EXTRA_PROVISIONING_DEVICE_ADMIN_SIGNATURE_CHECKSUM = "android.app.extra.PROVISIONING_DEVICE_ADMIN_SIGNATURE_CHECKSUM";
  public static final java.lang.String EXTRA_PROVISIONING_DISCLAIMERS = "android.app.extra.PROVISIONING_DISCLAIMERS";
  public static final java.lang.String EXTRA_PROVISIONING_DISCLAIMER_CONTENT = "android.app.extra.PROVISIONING_DISCLAIMER_CONTENT";
  public static final java.lang.String EXTRA_PROVISIONING_DISCLAIMER_HEADER = "android.app.extra.PROVISIONING_DISCLAIMER_HEADER";
  public static final java.lang.String EXTRA_PROVISIONING_EMAIL_ADDRESS = "android.app.extra.PROVISIONING_EMAIL_ADDRESS";
  public static final java.lang.String EXTRA_PROVISIONING_IMEI = "android.app.extra.PROVISIONING_IMEI";
  public static final java.lang.String EXTRA_PROVISIONING_KEEP_ACCOUNT_ON_MIGRATION = "android.app.extra.PROVISIONING_KEEP_ACCOUNT_ON_MIGRATION";
  public static final java.lang.String EXTRA_PROVISIONING_KEEP_SCREEN_ON = "android.app.extra.PROVISIONING_KEEP_SCREEN_ON";
  public static final java.lang.String EXTRA_PROVISIONING_LEAVE_ALL_SYSTEM_APPS_ENABLED = "android.app.extra.PROVISIONING_LEAVE_ALL_SYSTEM_APPS_ENABLED";
  public static final java.lang.String EXTRA_PROVISIONING_LOCALE = "android.app.extra.PROVISIONING_LOCALE";
  public static final java.lang.String EXTRA_PROVISIONING_LOCAL_TIME = "android.app.extra.PROVISIONING_LOCAL_TIME";
  public static final java.lang.String EXTRA_PROVISIONING_LOGO_URI = "android.app.extra.PROVISIONING_LOGO_URI";
  public static final java.lang.String EXTRA_PROVISIONING_MAIN_COLOR = "android.app.extra.PROVISIONING_MAIN_COLOR";
  public static final java.lang.String EXTRA_PROVISIONING_MODE = "android.app.extra.PROVISIONING_MODE";
  public static final java.lang.String EXTRA_PROVISIONING_SENSORS_PERMISSION_GRANT_OPT_OUT = "android.app.extra.PROVISIONING_SENSORS_PERMISSION_GRANT_OPT_OUT";
  public static final java.lang.String EXTRA_PROVISIONING_SERIAL_NUMBER = "android.app.extra.PROVISIONING_SERIAL_NUMBER";
  public static final java.lang.String EXTRA_PROVISIONING_SHOULD_LAUNCH_RESULT_INTENT = "android.app.extra.PROVISIONING_SHOULD_LAUNCH_RESULT_INTENT";
  public static final java.lang.String EXTRA_PROVISIONING_SKIP_EDUCATION_SCREENS = "android.app.extra.PROVISIONING_SKIP_EDUCATION_SCREENS";
  public static final java.lang.String EXTRA_PROVISIONING_SKIP_ENCRYPTION = "android.app.extra.PROVISIONING_SKIP_ENCRYPTION";
  public static final java.lang.String EXTRA_PROVISIONING_SKIP_USER_CONSENT = "android.app.extra.PROVISIONING_SKIP_USER_CONSENT";
  public static final java.lang.String EXTRA_PROVISIONING_TIME_ZONE = "android.app.extra.PROVISIONING_TIME_ZONE";
  public static final java.lang.String EXTRA_PROVISIONING_USE_MOBILE_DATA = "android.app.extra.PROVISIONING_USE_MOBILE_DATA";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_ANONYMOUS_IDENTITY = "android.app.extra.PROVISIONING_WIFI_ANONYMOUS_IDENTITY";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_CA_CERTIFICATE = "android.app.extra.PROVISIONING_WIFI_CA_CERTIFICATE";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_DOMAIN = "android.app.extra.PROVISIONING_WIFI_DOMAIN";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_EAP_METHOD = "android.app.extra.PROVISIONING_WIFI_EAP_METHOD";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_HIDDEN = "android.app.extra.PROVISIONING_WIFI_HIDDEN";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_IDENTITY = "android.app.extra.PROVISIONING_WIFI_IDENTITY";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_PAC_URL = "android.app.extra.PROVISIONING_WIFI_PAC_URL";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_PASSWORD = "android.app.extra.PROVISIONING_WIFI_PASSWORD";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_PHASE2_AUTH = "android.app.extra.PROVISIONING_WIFI_PHASE2_AUTH";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_PROXY_BYPASS = "android.app.extra.PROVISIONING_WIFI_PROXY_BYPASS";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_PROXY_HOST = "android.app.extra.PROVISIONING_WIFI_PROXY_HOST";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_PROXY_PORT = "android.app.extra.PROVISIONING_WIFI_PROXY_PORT";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_SECURITY_TYPE = "android.app.extra.PROVISIONING_WIFI_SECURITY_TYPE";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_SSID = "android.app.extra.PROVISIONING_WIFI_SSID";
  public static final java.lang.String EXTRA_PROVISIONING_WIFI_USER_CERTIFICATE = "android.app.extra.PROVISIONING_WIFI_USER_CERTIFICATE";
  public static final java.lang.String EXTRA_RESOURCE_IDS = "android.app.extra.RESOURCE_IDS";
  public static final java.lang.String EXTRA_RESOURCE_TYPE = "android.app.extra.RESOURCE_TYPE";
  public static final int EXTRA_RESOURCE_TYPE_DRAWABLE = 1;
  public static final int EXTRA_RESOURCE_TYPE_STRING = 2;
  public static final java.lang.String EXTRA_RESULT_LAUNCH_INTENT = "android.app.extra.RESULT_LAUNCH_INTENT";
  public static final int FLAG_EVICT_CREDENTIAL_ENCRYPTION_KEY = 1;
  public static final int FLAG_MANAGED_CAN_ACCESS_PARENT = 2;
  public static final int FLAG_PARENT_CAN_ACCESS_MANAGED = 1;
  public static final int ID_TYPE_BASE_INFO = 1;
  public static final int ID_TYPE_IMEI = 4;
  public static final int ID_TYPE_INDIVIDUAL_ATTESTATION = 16;
  public static final int ID_TYPE_MEID = 8;
  public static final int ID_TYPE_SERIAL = 2;
  public static final int INSTALLKEY_REQUEST_CREDENTIALS_ACCESS = 1;
  public static final int INSTALLKEY_SET_USER_SELECTABLE = 2;
  public static final int KEYGUARD_DISABLE_BIOMETRICS = 416;
  public static final int KEYGUARD_DISABLE_FACE = 128;
  public static final int KEYGUARD_DISABLE_FEATURES_ALL = 2147483647;
  public static final int KEYGUARD_DISABLE_FEATURES_NONE = 0;
  public static final int KEYGUARD_DISABLE_FINGERPRINT = 32;
  public static final int KEYGUARD_DISABLE_IRIS = 256;
  public static final int KEYGUARD_DISABLE_REMOTE_INPUT = 64;
  public static final int KEYGUARD_DISABLE_SECURE_CAMERA = 2;
  public static final int KEYGUARD_DISABLE_SECURE_NOTIFICATIONS = 4;
  public static final int KEYGUARD_DISABLE_SHORTCUTS_ALL = 512;
  public static final int KEYGUARD_DISABLE_TRUST_AGENTS = 16;
  public static final int KEYGUARD_DISABLE_UNREDACTED_NOTIFICATIONS = 8;
  public static final int KEYGUARD_DISABLE_WIDGETS_ALL = 1;
  public static final int LEAVE_ALL_SYSTEM_APPS_ENABLED = 16;
  public static final int LOCK_TASK_FEATURE_BLOCK_ACTIVITY_START_IN_TASK = 64;
  public static final int LOCK_TASK_FEATURE_GLOBAL_ACTIONS = 16;
  public static final int LOCK_TASK_FEATURE_HOME = 4;
  public static final int LOCK_TASK_FEATURE_KEYGUARD = 32;
  public static final int LOCK_TASK_FEATURE_NONE = 0;
  public static final int LOCK_TASK_FEATURE_NOTIFICATIONS = 2;
  public static final int LOCK_TASK_FEATURE_OVERVIEW = 8;
  public static final int LOCK_TASK_FEATURE_SYSTEM_INFO = 1;
  public static final int MAKE_USER_EPHEMERAL = 2;
  public static final java.lang.String MIME_TYPE_PROVISIONING_NFC = "application/com.android.managedprovisioning";
  public static final int MTE_DISABLED = 2;
  public static final int MTE_ENABLED = 1;
  public static final int MTE_NOT_CONTROLLED_BY_POLICY = 0;
  public static final int NEARBY_STREAMING_DISABLED = 1;
  public static final int NEARBY_STREAMING_ENABLED = 2;
  public static final int NEARBY_STREAMING_NOT_CONTROLLED_BY_POLICY = 0;
  public static final int NEARBY_STREAMING_SAME_MANAGED_ACCOUNT_ONLY = 3;
  public static final int OPERATION_SAFETY_REASON_DRIVING_DISTRACTION = 1;
  public static final int PASSWORD_COMPLEXITY_HIGH = 327680;
  public static final int PASSWORD_COMPLEXITY_LOW = 65536;
  public static final int PASSWORD_COMPLEXITY_MEDIUM = 196608;
  public static final int PASSWORD_COMPLEXITY_NONE = 0;
  public static final int PASSWORD_QUALITY_ALPHABETIC = 262144;
  public static final int PASSWORD_QUALITY_ALPHANUMERIC = 327680;
  public static final int PASSWORD_QUALITY_BIOMETRIC_WEAK = 32768;
  public static final int PASSWORD_QUALITY_COMPLEX = 393216;
  public static final int PASSWORD_QUALITY_NUMERIC = 131072;
  public static final int PASSWORD_QUALITY_NUMERIC_COMPLEX = 196608;
  public static final int PASSWORD_QUALITY_SOMETHING = 65536;
  public static final int PASSWORD_QUALITY_UNSPECIFIED = 0;
  public static final int PERMISSION_GRANT_STATE_DEFAULT = 0;
  public static final int PERMISSION_GRANT_STATE_DENIED = 2;
  public static final int PERMISSION_GRANT_STATE_GRANTED = 1;
  public static final int PERMISSION_POLICY_AUTO_DENY = 2;
  public static final int PERMISSION_POLICY_AUTO_GRANT = 1;
  public static final int PERMISSION_POLICY_PROMPT = 0;
  public static final int PERSONAL_APPS_NOT_SUSPENDED = 0;
  public static final int PERSONAL_APPS_SUSPENDED_EXPLICITLY = 1;
  public static final int PERSONAL_APPS_SUSPENDED_PROFILE_TIMEOUT = 2;
  public static final java.lang.String POLICY_DISABLE_CAMERA = "policy_disable_camera";
  public static final java.lang.String POLICY_DISABLE_SCREEN_CAPTURE = "policy_disable_screen_capture";
  public static final int PRIVATE_DNS_MODE_OFF = 1;
  public static final int PRIVATE_DNS_MODE_OPPORTUNISTIC = 2;
  public static final int PRIVATE_DNS_MODE_PROVIDER_HOSTNAME = 3;
  public static final int PRIVATE_DNS_MODE_UNKNOWN = 0;
  public static final int PRIVATE_DNS_SET_ERROR_FAILURE_SETTING = 2;
  public static final int PRIVATE_DNS_SET_ERROR_HOST_NOT_SERVING = 1;
  public static final int PRIVATE_DNS_SET_NO_ERROR = 0;
  public static final int PROVISIONING_MODE_FULLY_MANAGED_DEVICE = 1;
  public static final int PROVISIONING_MODE_MANAGED_PROFILE = 2;
  public static final int PROVISIONING_MODE_MANAGED_PROFILE_ON_PERSONAL_DEVICE = 3;
  public static final int RESET_PASSWORD_DO_NOT_ASK_CREDENTIALS_ON_BOOT = 2;
  public static final int RESET_PASSWORD_REQUIRE_ENTRY = 1;
  public static final int SKIP_SETUP_WIZARD = 1;
  public static final int WIFI_SECURITY_ENTERPRISE_192 = 3;
  public static final int WIFI_SECURITY_ENTERPRISE_EAP = 2;
  public static final int WIFI_SECURITY_OPEN = 0;
  public static final int WIFI_SECURITY_PERSONAL = 1;
  public static final int WIPE_EUICC = 4;
  public static final int WIPE_EXTERNAL_STORAGE = 1;
  public static final int WIPE_RESET_PROTECTION_DATA = 2;
  public static final int WIPE_SILENTLY = 8;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DevicePolicyManager(a2w.Hidden hidden) { }
  // a converted app is never a device admin, device owner or profile owner: policies keep their defaults, and calls
  // that need an admin throw SecurityException, as DevicePolicyManagerService answers such an app
  private static SecurityException notAdmin(android.content.ComponentName admin) { return new SecurityException("No active admin " + admin); }
  private static SecurityException noAdmin() {
    return new SecurityException("No active admin owned by uid " + android.os.Process.myUid());
  }
  private static SecurityException notOwner() {
    return new SecurityException("Calling identity is not authorized: uid " + android.os.Process.myUid() + " is not a device or profile owner");
  }
  public void acknowledgeDeviceCompliant() { throw notOwner(); }
  public void addCrossProfileIntentFilter(android.content.ComponentName admin, android.content.IntentFilter filter, int flags) { throw notAdmin(admin); }
  public boolean addCrossProfileWidgetProvider(android.content.ComponentName admin, java.lang.String packageName) { throw notAdmin(admin); }
  public int addOverrideApn(android.content.ComponentName admin, android.telephony.data.ApnSetting apnSetting) { throw notAdmin(admin); }
  public void addPersistentPreferredActivity(android.content.ComponentName admin, android.content.IntentFilter filter, android.content.ComponentName activity) { throw notAdmin(admin); }
  public void addUserRestriction(android.content.ComponentName admin, java.lang.String key) { throw notAdmin(admin); }
  public void addUserRestrictionGlobally(java.lang.String key) { throw notOwner(); }
  public boolean bindDeviceAdminServiceAsUser(android.content.ComponentName admin, android.content.Intent serviceIntent, android.content.ServiceConnection conn, int flags, android.os.UserHandle targetUser) { throw notAdmin(admin); }
  public boolean bindDeviceAdminServiceAsUser(android.content.ComponentName admin, android.content.Intent serviceIntent, android.content.ServiceConnection conn, android.content.Context.BindServiceFlags flags, android.os.UserHandle targetUser) { throw notAdmin(admin); }
  public boolean canAdminGrantSensorsPermissions() { return false; }
  public boolean canUsbDataSignalingBeDisabled() { return false; }
  public void clearApplicationUserData(android.content.ComponentName admin, java.lang.String packageName, java.util.concurrent.Executor executor, android.app.admin.DevicePolicyManager.OnClearApplicationUserDataListener listener) { throw notAdmin(admin); }
  public void clearCrossProfileIntentFilters(android.content.ComponentName admin) { throw notAdmin(admin); }
  public void clearDeviceOwnerApp(java.lang.String packageName) { throw new SecurityException("clearDeviceOwner can only be called by the device owner"); }
  public void clearPackagePersistentPreferredActivities(android.content.ComponentName admin, java.lang.String packageName) { throw notAdmin(admin); }
  public void clearProfileOwner(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean clearResetPasswordToken(android.content.ComponentName admin) { throw notAdmin(admin); }
  public void clearUserRestriction(android.content.ComponentName admin, java.lang.String key) { throw notAdmin(admin); }
  public android.content.Intent createAdminSupportIntent(java.lang.String restriction) { return null; }
  public android.os.UserHandle createAndInitializeUser(android.content.ComponentName p0, java.lang.String p1, java.lang.String p2, android.content.ComponentName p3, android.os.Bundle p4) { throw notAdmin(p0); }
  public android.os.UserHandle createAndManageUser(android.content.ComponentName admin, java.lang.String name, android.content.ComponentName profileOwner, android.os.PersistableBundle adminExtras, int flags) { throw notAdmin(admin); }
  public android.os.UserHandle createUser(android.content.ComponentName p0, java.lang.String p1) { throw notAdmin(p0); }
  public int enableSystemApp(android.content.ComponentName admin, android.content.Intent intent) { throw notAdmin(admin); }
  public void enableSystemApp(android.content.ComponentName admin, java.lang.String packageName) { throw notAdmin(admin); }
  public android.security.AttestedKeyPair generateKeyPair(android.content.ComponentName admin, java.lang.String algorithm, android.security.keystore.KeyGenParameterSpec keySpec, int idAttestationFlags) { throw notAdmin(admin); }
  public java.lang.String[] getAccountTypesWithManagementDisabled() { return new String[0]; }
  public java.util.List<android.content.ComponentName> getActiveAdmins() { return null; }
  public java.util.Set<java.lang.String> getAffiliationIds(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.Set<java.lang.String> getAlwaysOnVpnLockdownWhitelist(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.lang.String getAlwaysOnVpnPackage(android.content.ComponentName admin) { throw notAdmin(admin); }
  public android.os.Bundle getApplicationRestrictions(android.content.ComponentName admin, java.lang.String packageName) { throw notAdmin(admin); }
  public java.lang.String getApplicationRestrictionsManagingPackage(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean getAutoTimeEnabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean getAutoTimeRequired() { return false; }
  public boolean getAutoTimeZoneEnabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<android.os.UserHandle> getBindDeviceAdminTargetUsers(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean getBluetoothContactSharingDisabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean getCameraDisabled(android.content.ComponentName admin) { return false; }
  public java.lang.String getCertInstallerPackage(android.content.ComponentName admin) throws java.lang.SecurityException { throw notAdmin(admin); }
  public int getContentProtectionPolicy(android.content.ComponentName admin) { throw notAdmin(admin); }
  public android.app.admin.PackagePolicy getCredentialManagerPolicy() { return null; }
  public java.util.Set<java.lang.String> getCrossProfileCalendarPackages(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean getCrossProfileCallerIdDisabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean getCrossProfileContactsSearchDisabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.Set<java.lang.String> getCrossProfilePackages(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<java.lang.String> getCrossProfileWidgetProviders(android.content.ComponentName admin) { throw notAdmin(admin); }
  public int getCurrentFailedPasswordAttempts() { throw noAdmin(); }
  public java.util.List<java.lang.String> getDelegatePackages(android.content.ComponentName admin, java.lang.String delegationScope) { throw notAdmin(admin); }
  public java.util.List<java.lang.String> getDelegatedScopes(android.content.ComponentName admin, java.lang.String delegatedPackage) {
    if (admin == null && android.app.ActivityThread.currentPackageName().equals(delegatedPackage)) return new java.util.ArrayList<>();   // no scopes delegated
    throw notAdmin(admin);
  }
  public java.lang.CharSequence getDeviceOwnerLockScreenInfo() { return null; }
  public java.lang.String getDevicePolicyManagementRoleHolderPackage() { return null; }
  public java.lang.CharSequence getEndUserSessionMessage(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.lang.String getEnrollmentSpecificId() { throw notOwner(); }
  public android.app.admin.FactoryResetProtectionPolicy getFactoryResetProtectionPolicy(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.lang.String getGlobalPrivateDnsHost(android.content.ComponentName admin) { throw notAdmin(admin); }
  public int getGlobalPrivateDnsMode(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<byte[]> getInstalledCaCerts(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<java.lang.String> getKeepUninstalledPackages(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.Map<java.lang.Integer, java.util.Set<java.lang.String>> getKeyPairGrants(java.lang.String alias) { throw notOwner(); }
  public int getKeyguardDisabledFeatures(android.content.ComponentName admin) { return KEYGUARD_DISABLE_FEATURES_NONE; }
  public int getLockTaskFeatures(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.lang.String[] getLockTaskPackages(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.lang.CharSequence getLongSupportMessage(android.content.ComponentName admin) { throw notAdmin(admin); }
  public android.app.admin.PackagePolicy getManagedProfileCallerIdAccessPolicy() { return null; }
  public android.app.admin.PackagePolicy getManagedProfileContactsAccessPolicy() { return null; }
  public long getManagedProfileMaximumTimeOff(android.content.ComponentName admin) { throw notAdmin(admin); }
  public android.app.admin.ManagedSubscriptionsPolicy getManagedSubscriptionsPolicy() { return new android.app.admin.ManagedSubscriptionsPolicy(android.app.admin.ManagedSubscriptionsPolicy.TYPE_ALL_PERSONAL_SUBSCRIPTIONS); }
  public int getMaximumFailedPasswordsForWipe(android.content.ComponentName admin) { return 0; }
  public long getMaximumTimeToLock(android.content.ComponentName admin) { return 0; }
  public java.util.List<java.lang.String> getMeteredDataDisabledPackages(android.content.ComponentName admin) { throw notAdmin(admin); }
  public int getMinimumRequiredWifiSecurityLevel() { return WIFI_SECURITY_OPEN; }
  public int getMtePolicy() { throw notOwner(); }
  public int getNearbyAppStreamingPolicy() { throw notOwner(); }
  public int getNearbyNotificationStreamingPolicy() { throw notOwner(); }
  public int getOrganizationColor(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.lang.CharSequence getOrganizationName(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<android.telephony.data.ApnSetting> getOverrideApns(android.content.ComponentName admin) { throw notAdmin(admin); }
  public android.app.admin.DevicePolicyManager getParentProfileInstance(android.content.ComponentName admin) { throw notAdmin(admin); }
  public int getPasswordComplexity() { return PASSWORD_COMPLEXITY_NONE; }
  public long getPasswordExpiration(android.content.ComponentName admin) { return 0; }
  public long getPasswordExpirationTimeout(android.content.ComponentName admin) { return 0; }
  public int getPasswordHistoryLength(android.content.ComponentName admin) { return 0; }
  public int getPasswordMaximumLength(int quality) { return 0; }   // no secure lock screen on the page
  public int getPasswordMinimumLength(android.content.ComponentName admin) { return 0; }
  public int getPasswordMinimumLetters(android.content.ComponentName admin) { return 0; }
  public int getPasswordMinimumLowerCase(android.content.ComponentName admin) { return 0; }
  public int getPasswordMinimumNonLetter(android.content.ComponentName admin) { return 0; }
  public int getPasswordMinimumNumeric(android.content.ComponentName admin) { return 0; }
  public int getPasswordMinimumSymbols(android.content.ComponentName admin) { return 0; }
  public int getPasswordMinimumUpperCase(android.content.ComponentName admin) { return 0; }
  public int getPasswordQuality(android.content.ComponentName admin) { return PASSWORD_QUALITY_UNSPECIFIED; }
  public android.app.admin.SystemUpdateInfo getPendingSystemUpdate(android.content.ComponentName admin) { throw notAdmin(admin); }
  public int getPermissionGrantState(android.content.ComponentName admin, java.lang.String packageName, java.lang.String permission) { throw notAdmin(admin); }
  public int getPermissionPolicy(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<java.lang.String> getPermittedAccessibilityServices(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<java.lang.String> getPermittedCrossProfileNotificationListeners(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<java.lang.String> getPermittedInputMethods(android.content.ComponentName admin) { throw notAdmin(admin); }
  public int getPersonalAppsSuspendedReasons(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<android.app.admin.PreferentialNetworkServiceConfig> getPreferentialNetworkServiceConfigs() { throw notOwner(); }
  public int getRequiredPasswordComplexity() { throw noAdmin(); }
  public long getRequiredStrongAuthTimeout(android.content.ComponentName admin) { return 72L * 60 * 60 * 1000; }   // the platform default: 72 hours
  public android.app.admin.DevicePolicyResourcesManager getResources() {
    synchronized (this) {
      if (mResources == null) mResources = new DevicePolicyResourcesManager(a2w.ActivityThread.baseContext(), a2w.DevicePolicyResourceStore.get());
      return mResources;
    }
  }
  private DevicePolicyResourcesManager mResources;
  /** @hide (AOSP's) */
  public static final boolean PREFERENTIAL_NETWORK_SERVICE_ENABLED_DEFAULT = false;
  /** @hide (AOSP's) whether a reason is one of the operation safety reasons */
  public static boolean isValidOperationSafetyReason(int reason) { return reason == OPERATION_SAFETY_REASON_DRIVING_DISTRACTION; }
  /** @hide (AOSP's, as DebugUtils.constantToString names the OPERATION_SAFETY_REASON_ constants) */
  public static String operationSafetyReasonToString(int reason) {
    return reason == OPERATION_SAFETY_REASON_DRIVING_DISTRACTION ? "DRIVING_DISTRACTION" : "OPERATION_SAFETY_REASON_" + reason;
  }
  public boolean getScreenCaptureDisabled(android.content.ComponentName admin) { return false; }
  public java.util.List<android.os.UserHandle> getSecondaryUsers(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.lang.CharSequence getShortSupportMessage(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.lang.CharSequence getStartUserSessionMessage(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean getStorageEncryption(android.content.ComponentName admin) { return false; }
  public int getStorageEncryptionStatus() { return ENCRYPTION_STATUS_UNSUPPORTED; }
  public java.util.Set<java.lang.Integer> getSubscriptionIds() { throw notOwner(); }
  public android.app.admin.SystemUpdatePolicy getSystemUpdatePolicy() { return null; }
  public android.os.PersistableBundle getTransferOwnershipBundle() { throw notOwner(); }
  public java.util.List<android.os.PersistableBundle> getTrustAgentConfiguration(android.content.ComponentName admin, android.content.ComponentName agent) { return null; }
  public java.util.List<java.lang.String> getUserControlDisabledPackages(android.content.ComponentName admin) { throw notAdmin(admin); }
  public android.os.Bundle getUserRestrictions(android.content.ComponentName admin) { throw notAdmin(admin); }
  public android.os.Bundle getUserRestrictionsGlobally() { throw notOwner(); }
  public java.lang.String getWifiMacAddress(android.content.ComponentName admin) { throw notAdmin(admin); }
  public android.app.admin.WifiSsidPolicy getWifiSsidPolicy() { throw notOwner(); }
  public boolean grantKeyPairToApp(android.content.ComponentName admin, java.lang.String alias, java.lang.String packageName) { throw notAdmin(admin); }
  public boolean grantKeyPairToWifiAuth(java.lang.String alias) { throw notOwner(); }
  public boolean hasCaCertInstalled(android.content.ComponentName admin, byte[] certBuffer) { throw notAdmin(admin); }
  public boolean hasGrantedPolicy(android.content.ComponentName admin, int usesPolicy) { throw new SecurityException("No active admin " + admin); }
  public boolean hasKeyPair(java.lang.String alias) { throw notOwner(); }
  public boolean hasLockdownAdminConfiguredNetworks(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean installCaCert(android.content.ComponentName admin, byte[] certBuffer) { throw notAdmin(admin); }
  public boolean installExistingPackage(android.content.ComponentName admin, java.lang.String packageName) { throw notAdmin(admin); }
  public boolean installKeyPair(android.content.ComponentName admin, a2w.jdk.security.PrivateKey privKey, a2w.jdk.security.cert.Certificate cert, java.lang.String alias) { throw notAdmin(admin); }
  public boolean installKeyPair(android.content.ComponentName admin, a2w.jdk.security.PrivateKey privKey, a2w.jdk.security.cert.Certificate[] certs, java.lang.String alias, int flags) { throw notAdmin(admin); }
  public boolean installKeyPair(android.content.ComponentName admin, a2w.jdk.security.PrivateKey privKey, a2w.jdk.security.cert.Certificate[] certs, java.lang.String alias, boolean requestAccess) { throw notAdmin(admin); }
  public void installSystemUpdate(android.content.ComponentName admin, android.net.Uri updateFilePath, java.util.concurrent.Executor executor, android.app.admin.DevicePolicyManager.InstallSystemUpdateCallback callback) { throw notAdmin(admin); }
  public boolean isActivePasswordSufficient() { throw noAdmin(); }
  public boolean isActivePasswordSufficientForDeviceRequirement() { throw noAdmin(); }
  public boolean isAdminActive(android.content.ComponentName admin) { return false; }
  public boolean isAffiliatedUser() { return false; }
  public boolean isAlwaysOnVpnLockdownEnabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean isApplicationHidden(android.content.ComponentName admin, java.lang.String packageName) { throw notAdmin(admin); }
  public boolean isBackupServiceEnabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean isCallerApplicationRestrictionsManagingPackage() { return false; }
  public boolean isCommonCriteriaModeEnabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean isComplianceAcknowledgementRequired() { return false; }
  public boolean isDeviceFinanced() { return false; }
  public boolean isDeviceIdAttestationSupported() { return false; }
  public boolean isDeviceOwnerApp(java.lang.String packageName) { return false; }
  public boolean isEphemeralUser(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean isKeyPairGrantedToWifiAuth(java.lang.String alias) { throw notOwner(); }
  public boolean isLockTaskPermitted(java.lang.String pkg) { return false; }
  public boolean isLogoutEnabled() { return false; }
  public boolean isManagedProfile(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean isMasterVolumeMuted(android.content.ComponentName admin) { throw notAdmin(admin); }
  public static boolean isMtePolicyEnforced() { return false; }
  public boolean isNetworkLoggingEnabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean isOrganizationOwnedDeviceWithManagedProfile() { return false; }
  public boolean isOverrideApnEnabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean isPackageSuspended(android.content.ComponentName admin, java.lang.String packageName) throws android.content.pm.PackageManager.NameNotFoundException { throw notAdmin(admin); }
  public boolean isPreferentialNetworkServiceEnabled() { throw notOwner(); }
  public boolean isProfileOwnerApp(java.lang.String packageName) { return false; }
  public boolean isProvisioningAllowed(java.lang.String action) { return false; }
  public boolean isResetPasswordTokenActive(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean isSafeOperation(int reason) { return true; }
  public boolean isSecurityLoggingEnabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean isStatusBarDisabled() { throw notOwner(); }
  public boolean isUninstallBlocked(android.content.ComponentName admin, java.lang.String packageName) { return false; }
  public boolean isUniqueDeviceAttestationSupported() { return false; }
  public boolean isUsbDataSignalingEnabled() { return true; }
  public boolean isUsingUnifiedPassword(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<android.os.UserHandle> listForegroundAffiliatedUsers() { throw notOwner(); }
  public void lockNow() { throw noAdmin(); }
  public void lockNow(int flags) { throw noAdmin(); }
  public int logoutUser(android.content.ComponentName admin) { throw notAdmin(admin); }
  public void reboot(android.content.ComponentName admin) { throw notAdmin(admin); }
  public void removeActiveAdmin(android.content.ComponentName admin) {  }
  public boolean removeCrossProfileWidgetProvider(android.content.ComponentName admin, java.lang.String packageName) { throw notAdmin(admin); }
  public boolean removeKeyPair(android.content.ComponentName admin, java.lang.String alias) { throw notAdmin(admin); }
  public boolean removeOverrideApn(android.content.ComponentName admin, int apnId) { throw notAdmin(admin); }
  public boolean removeUser(android.content.ComponentName admin, android.os.UserHandle userHandle) { throw notAdmin(admin); }
  public boolean requestBugreport(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean resetPassword(java.lang.String password, int flags) { throw noAdmin(); }
  public boolean resetPasswordWithToken(android.content.ComponentName admin, java.lang.String password, byte[] token, int flags) { throw notAdmin(admin); }
  public java.util.List<android.app.admin.NetworkEvent> retrieveNetworkLogs(android.content.ComponentName admin, long batchToken) { throw notAdmin(admin); }
  public java.util.List<android.app.admin.SecurityLog.SecurityEvent> retrievePreRebootSecurityLogs(android.content.ComponentName admin) { throw notAdmin(admin); }
  public java.util.List<android.app.admin.SecurityLog.SecurityEvent> retrieveSecurityLogs(android.content.ComponentName admin) { throw notAdmin(admin); }
  public boolean revokeKeyPairFromApp(android.content.ComponentName admin, java.lang.String alias, java.lang.String packageName) { throw notAdmin(admin); }
  public boolean revokeKeyPairFromWifiAuth(java.lang.String alias) { throw notOwner(); }
  public void setAccountManagementDisabled(android.content.ComponentName admin, java.lang.String accountType, boolean disabled) { throw notAdmin(admin); }
  public void setAffiliationIds(android.content.ComponentName admin, java.util.Set<java.lang.String> ids) { throw notAdmin(admin); }
  public void setAlwaysOnVpnPackage(android.content.ComponentName admin, java.lang.String vpnPackage, boolean lockdownEnabled) throws android.content.pm.PackageManager.NameNotFoundException { throw notAdmin(admin); }
  public void setAlwaysOnVpnPackage(android.content.ComponentName admin, java.lang.String vpnPackage, boolean lockdownEnabled, java.util.Set<java.lang.String> lockdownAllowlist) throws android.content.pm.PackageManager.NameNotFoundException { throw notAdmin(admin); }
  public boolean setApplicationHidden(android.content.ComponentName admin, java.lang.String packageName, boolean p2) { throw notAdmin(admin); }
  public void setApplicationRestrictions(android.content.ComponentName admin, java.lang.String packageName, android.os.Bundle settings) { throw notAdmin(admin); }
  public void setApplicationRestrictionsManagingPackage(android.content.ComponentName admin, java.lang.String packageName) throws android.content.pm.PackageManager.NameNotFoundException { throw notAdmin(admin); }
  public void setAutoTimeEnabled(android.content.ComponentName admin, boolean enabled) { throw notAdmin(admin); }
  public void setAutoTimeRequired(android.content.ComponentName admin, boolean required) { throw notAdmin(admin); }
  public void setAutoTimeZoneEnabled(android.content.ComponentName admin, boolean enabled) { throw notAdmin(admin); }
  public void setBackupServiceEnabled(android.content.ComponentName admin, boolean enabled) { throw notAdmin(admin); }
  public void setBluetoothContactSharingDisabled(android.content.ComponentName admin, boolean disabled) { throw notAdmin(admin); }
  public void setCameraDisabled(android.content.ComponentName admin, boolean disabled) { throw notAdmin(admin); }
  public void setCertInstallerPackage(android.content.ComponentName admin, java.lang.String installerPackage) throws java.lang.SecurityException { throw notAdmin(admin); }
  public void setCommonCriteriaModeEnabled(android.content.ComponentName admin, boolean enabled) { throw notAdmin(admin); }
  public void setConfiguredNetworksLockdownState(android.content.ComponentName admin, boolean lockdown) { throw notAdmin(admin); }
  public void setContentProtectionPolicy(android.content.ComponentName admin, int policy) { throw notAdmin(admin); }
  public void setCredentialManagerPolicy(android.app.admin.PackagePolicy policy) { throw notOwner(); }
  public void setCrossProfileCalendarPackages(android.content.ComponentName admin, java.util.Set<java.lang.String> packageNames) { throw notAdmin(admin); }
  public void setCrossProfileCallerIdDisabled(android.content.ComponentName admin, boolean disabled) { throw notAdmin(admin); }
  public void setCrossProfileContactsSearchDisabled(android.content.ComponentName admin, boolean disabled) { throw notAdmin(admin); }
  public void setCrossProfilePackages(android.content.ComponentName admin, java.util.Set<java.lang.String> packageNames) { throw notAdmin(admin); }
  public void setDefaultDialerApplication(java.lang.String packageName) { throw notOwner(); }
  public void setDefaultSmsApplication(android.content.ComponentName admin, java.lang.String packageName) { throw notAdmin(admin); }
  public void setDelegatedScopes(android.content.ComponentName admin, java.lang.String delegatePackage, java.util.List<java.lang.String> scopes) { throw notAdmin(admin); }
  public void setDeviceOwnerLockScreenInfo(android.content.ComponentName admin, java.lang.CharSequence info) { throw notAdmin(admin); }
  public void setEndUserSessionMessage(android.content.ComponentName admin, java.lang.CharSequence endUserSessionMessage) { throw notAdmin(admin); }
  public void setFactoryResetProtectionPolicy(android.content.ComponentName admin, android.app.admin.FactoryResetProtectionPolicy policy) { throw notAdmin(admin); }
  public int setGlobalPrivateDnsModeOpportunistic(android.content.ComponentName admin) { throw notAdmin(admin); }
  public int setGlobalPrivateDnsModeSpecifiedHost(android.content.ComponentName admin, java.lang.String privateDnsHost) { throw notAdmin(admin); }
  public void setGlobalSetting(android.content.ComponentName admin, java.lang.String setting, java.lang.String value) { throw notAdmin(admin); }
  public void setKeepUninstalledPackages(android.content.ComponentName admin, java.util.List<java.lang.String> packageNames) { throw notAdmin(admin); }
  public boolean setKeyPairCertificate(android.content.ComponentName admin, java.lang.String alias, java.util.List<a2w.jdk.security.cert.Certificate> certs, boolean isUserSelectable) { throw notAdmin(admin); }
  public boolean setKeyguardDisabled(android.content.ComponentName admin, boolean disabled) { throw notAdmin(admin); }
  public void setKeyguardDisabledFeatures(android.content.ComponentName admin, int which) { throw notAdmin(admin); }
  public void setLocationEnabled(android.content.ComponentName admin, boolean locationEnabled) { throw notAdmin(admin); }
  public void setLockTaskFeatures(android.content.ComponentName admin, int flags) { throw notAdmin(admin); }
  public void setLockTaskPackages(android.content.ComponentName admin, java.lang.String[] packages) throws java.lang.SecurityException { throw notAdmin(admin); }
  public void setLogoutEnabled(android.content.ComponentName admin, boolean enabled) { throw notAdmin(admin); }
  public void setLongSupportMessage(android.content.ComponentName admin, java.lang.CharSequence message) { throw notAdmin(admin); }
  public void setManagedProfileCallerIdAccessPolicy(android.app.admin.PackagePolicy policy) { throw notOwner(); }
  public void setManagedProfileContactsAccessPolicy(android.app.admin.PackagePolicy policy) { throw notOwner(); }
  public void setManagedProfileMaximumTimeOff(android.content.ComponentName admin, long timeoutMillis) { throw notAdmin(admin); }
  public void setManagedSubscriptionsPolicy(android.app.admin.ManagedSubscriptionsPolicy policy) { throw notOwner(); }
  public void setMasterVolumeMuted(android.content.ComponentName admin, boolean on) { throw notAdmin(admin); }
  public void setMaximumFailedPasswordsForWipe(android.content.ComponentName admin, int num) { throw notAdmin(admin); }
  public void setMaximumTimeToLock(android.content.ComponentName admin, long timeMs) { throw notAdmin(admin); }
  public java.util.List<java.lang.String> setMeteredDataDisabledPackages(android.content.ComponentName admin, java.util.List<java.lang.String> packageNames) { throw notAdmin(admin); }
  public void setMinimumRequiredWifiSecurityLevel(int level) { throw notOwner(); }
  public void setMtePolicy(int policy) { throw notOwner(); }
  public void setNearbyAppStreamingPolicy(int policy) { throw notOwner(); }
  public void setNearbyNotificationStreamingPolicy(int policy) { throw notOwner(); }
  public void setNetworkLoggingEnabled(android.content.ComponentName admin, boolean enabled) { throw notAdmin(admin); }
  public void setOrganizationColor(android.content.ComponentName admin, int color) { throw notAdmin(admin); }
  public void setOrganizationId(java.lang.String enterpriseId) { throw notOwner(); }
  public void setOrganizationName(android.content.ComponentName admin, java.lang.CharSequence title) { throw notAdmin(admin); }
  public void setOverrideApnsEnabled(android.content.ComponentName admin, boolean enabled) { throw notAdmin(admin); }
  public java.lang.String[] setPackagesSuspended(android.content.ComponentName admin, java.lang.String[] packageNames, boolean suspended) { throw notAdmin(admin); }
  public void setPasswordExpirationTimeout(android.content.ComponentName admin, long timeout) { throw notAdmin(admin); }
  public void setPasswordHistoryLength(android.content.ComponentName admin, int length) { throw notAdmin(admin); }
  public void setPasswordMinimumLength(android.content.ComponentName admin, int length) { throw notAdmin(admin); }
  public void setPasswordMinimumLetters(android.content.ComponentName admin, int length) { throw notAdmin(admin); }
  public void setPasswordMinimumLowerCase(android.content.ComponentName admin, int length) { throw notAdmin(admin); }
  public void setPasswordMinimumNonLetter(android.content.ComponentName admin, int length) { throw notAdmin(admin); }
  public void setPasswordMinimumNumeric(android.content.ComponentName admin, int length) { throw notAdmin(admin); }
  public void setPasswordMinimumSymbols(android.content.ComponentName admin, int length) { throw notAdmin(admin); }
  public void setPasswordMinimumUpperCase(android.content.ComponentName admin, int length) { throw notAdmin(admin); }
  public void setPasswordQuality(android.content.ComponentName admin, int quality) { throw notAdmin(admin); }
  public boolean setPermissionGrantState(android.content.ComponentName admin, java.lang.String packageName, java.lang.String permission, int grantState) { throw notAdmin(admin); }
  public void setPermissionPolicy(android.content.ComponentName admin, int policy) { throw notAdmin(admin); }
  public boolean setPermittedAccessibilityServices(android.content.ComponentName admin, java.util.List<java.lang.String> packageNames) { throw notAdmin(admin); }
  public boolean setPermittedCrossProfileNotificationListeners(android.content.ComponentName admin, java.util.List<java.lang.String> packageList) { throw notAdmin(admin); }
  public boolean setPermittedInputMethods(android.content.ComponentName admin, java.util.List<java.lang.String> packageNames) { throw notAdmin(admin); }
  public void setPersonalAppsSuspended(android.content.ComponentName admin, boolean suspended) { throw notAdmin(admin); }
  public void setPreferentialNetworkServiceConfigs(java.util.List<android.app.admin.PreferentialNetworkServiceConfig> preferentialNetworkServiceConfigs) { throw notOwner(); }
  public void setPreferentialNetworkServiceEnabled(boolean enabled) { throw notOwner(); }
  public void setProfileEnabled(android.content.ComponentName admin) { throw notAdmin(admin); }
  public void setProfileName(android.content.ComponentName admin, java.lang.String profileName) { throw notAdmin(admin); }
  public void setRecommendedGlobalProxy(android.content.ComponentName admin, android.net.ProxyInfo proxyInfo) { throw notAdmin(admin); }
  public void setRequiredPasswordComplexity(int passwordComplexity) { throw noAdmin(); }
  public void setRequiredStrongAuthTimeout(android.content.ComponentName admin, long timeoutMs) { throw notAdmin(admin); }
  public boolean setResetPasswordToken(android.content.ComponentName admin, byte[] token) { throw notAdmin(admin); }
  public void setRestrictionsProvider(android.content.ComponentName admin, android.content.ComponentName provider) { throw notAdmin(admin); }
  public void setScreenCaptureDisabled(android.content.ComponentName admin, boolean disabled) { throw notAdmin(admin); }
  public void setSecureSetting(android.content.ComponentName admin, java.lang.String setting, java.lang.String value) { throw notAdmin(admin); }
  public void setSecurityLoggingEnabled(android.content.ComponentName admin, boolean enabled) { throw notAdmin(admin); }
  public void setShortSupportMessage(android.content.ComponentName admin, java.lang.CharSequence message) { throw notAdmin(admin); }
  public void setStartUserSessionMessage(android.content.ComponentName admin, java.lang.CharSequence startUserSessionMessage) { throw notAdmin(admin); }
  public boolean setStatusBarDisabled(android.content.ComponentName admin, boolean disabled) { throw notAdmin(admin); }
  public int setStorageEncryption(android.content.ComponentName admin, boolean encrypt) { throw notAdmin(admin); }
  public void setSystemSetting(android.content.ComponentName admin, java.lang.String setting, java.lang.String value) { throw notAdmin(admin); }
  public void setSystemUpdatePolicy(android.content.ComponentName admin, android.app.admin.SystemUpdatePolicy policy) { throw notAdmin(admin); }
  public boolean setTime(android.content.ComponentName admin, long millis) { throw notAdmin(admin); }
  public boolean setTimeZone(android.content.ComponentName admin, java.lang.String timeZone) { throw notAdmin(admin); }
  public void setTrustAgentConfiguration(android.content.ComponentName admin, android.content.ComponentName target, android.os.PersistableBundle configuration) { throw notAdmin(admin); }
  public void setUninstallBlocked(android.content.ComponentName admin, java.lang.String packageName, boolean uninstallBlocked) { throw notAdmin(admin); }
  public void setUsbDataSignalingEnabled(boolean enabled) { throw notOwner(); }
  public void setUserControlDisabledPackages(android.content.ComponentName admin, java.util.List<java.lang.String> packages) { throw notAdmin(admin); }
  public void setUserIcon(android.content.ComponentName admin, android.graphics.Bitmap icon) { throw notAdmin(admin); }
  public void setWifiSsidPolicy(android.app.admin.WifiSsidPolicy policy) { throw notOwner(); }
  public int startUserInBackground(android.content.ComponentName admin, android.os.UserHandle userHandle) { throw notAdmin(admin); }
  public int stopUser(android.content.ComponentName admin, android.os.UserHandle userHandle) { throw notAdmin(admin); }
  public boolean switchUser(android.content.ComponentName admin, android.os.UserHandle userHandle) { throw notAdmin(admin); }
  public void transferOwnership(android.content.ComponentName admin, android.content.ComponentName target, android.os.PersistableBundle bundle) { throw notAdmin(admin); }
  public void uninstallAllUserCaCerts(android.content.ComponentName admin) { throw notAdmin(admin); }
  public void uninstallCaCert(android.content.ComponentName admin, byte[] certBuffer) { throw notAdmin(admin); }
  public boolean updateOverrideApn(android.content.ComponentName admin, int apnId, android.telephony.data.ApnSetting apnSetting) { throw notAdmin(admin); }
  public void wipeData(int flags) { throw noAdmin(); }
  public void wipeData(int flags, java.lang.CharSequence reason) { throw noAdmin(); }
  public void wipeDevice(int flags) { throw noAdmin(); }

    public static abstract class InstallSystemUpdateCallback {
    public static final int UPDATE_ERROR_BATTERY_LOW = 5;
    public static final int UPDATE_ERROR_FILE_NOT_FOUND = 4;
    public static final int UPDATE_ERROR_INCORRECT_OS_VERSION = 2;
    public static final int UPDATE_ERROR_UNKNOWN = 1;
    public static final int UPDATE_ERROR_UPDATE_FILE_INVALID = 3;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public InstallSystemUpdateCallback(a2w.Hidden hidden) { }
    public InstallSystemUpdateCallback() { this((a2w.Hidden) null); }
    public void onInstallUpdateError(int errorCode, java.lang.String errorMessage) { }
  }

    public interface OnClearApplicationUserDataListener {
    void onApplicationUserDataCleared(java.lang.String p0, boolean p1);
  }
}
