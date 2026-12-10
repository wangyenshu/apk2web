# android.provider

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## AlarmClock — framework; API 9+ (1 +, 0 *, 0 ~, 0 -)

```
+ AlarmClock()  [API 9+]
```

## BaseColumns — framework; API 1+ (0 +, 0 *, 0 ~, 0 -)

## BlockedNumberContract — framework; API 24+ (3 +, 0 *, 0 ~, 0 -)

```
+ AUTHORITY_URI [field]  [API 24+]
+ canCurrentUserBlockNumbers(Context): boolean [static]  [API 24+]
+ isBlocked(Context, String): boolean [static]  [API 24+]
+ unblock(Context, String): int [static]  [API 24+]
```

## BlockedNumberContract.BlockedNumbers — framework; API 24+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 24+]
```

## Browser — framework; API 1+ (4 +, 0 *, 10 ~, 0 -)

```
+ Browser()  [API 1+]
~ addSearchUrl(ContentResolver, String): void  [API 1-22, removed in 23]
~ canClearHistory(ContentResolver): boolean  [API 1-22, removed in 23]
~ clearHistory(ContentResolver): void  [API 1-22, removed in 23]
~ clearSearches(ContentResolver): void  [API 1-22, removed in 23]
~ deleteFromHistory(ContentResolver, String): void  [API 1-22, removed in 23]
~ deleteHistoryTimeFrame(ContentResolver, long, long): void  [API 1-22, removed in 23]
+ getAllBookmarks(ContentResolver): Cursor  [API 1-22, removed in 23]
+ getAllVisitedUrls(ContentResolver): Cursor  [API 1-22, removed in 23]
~ requestAllIcons(ContentResolver, String, WebIconDatabase.IconListener): void  [API 1-22, removed in 23]
~ saveBookmark(Context, String, String): void  [API 1-22, removed in 23]
+ sendString(Context, String): void [static]  [API 1+]
~ truncateHistory(ContentResolver): void  [API 1-22, removed in 23]
~ updateVisitedHistory(ContentResolver, String, boolean): void  [API 1-22, removed in 23]
```

## Browser.BookmarkColumns — framework; API 1-22, removed in 23 (1 +, 0 *, 0 ~, 0 -)

```
+ BookmarkColumns()  [API 1-22, removed in 23]
```

## Browser.SearchColumns — framework; API 1-22, removed in 23 (1 +, 0 *, 0 ~, 0 -)

```
+ SearchColumns()  [API 1-22, removed in 23]
```

## CalendarContract — framework; API 14+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ startViewCalendarEventInManagedProfile(Context, long, long, long, boolean, int): boolean [static]  [API 29+]
```

## CalendarContract.Attendees — framework; API 14+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ query(ContentResolver, long, String[]): Cursor [static]  [API 14+]
```

## CalendarContract.AttendeesColumns — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.CalendarAlerts — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ CONTENT_URI_BY_INSTANCE [field]  [API 14+]
```

## CalendarContract.CalendarAlertsColumns — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.CalendarCache — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

```
+ URI [field]  [API 14+]
```

## CalendarContract.CalendarCacheColumns — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.CalendarColumns — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.CalendarEntity — framework; API 14+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ newEntityIterator(Cursor): EntityIterator [static]  [API 14+]
```

## CalendarContract.CalendarSyncColumns — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.Calendars — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ ENTERPRISE_CONTENT_URI [field]  [API 29+]
```

## CalendarContract.Colors — framework; API 15+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 15+]
```

## CalendarContract.ColorsColumns — framework; API 15+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.EventDays — framework; API 14+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ query(ContentResolver, int, int, String[]): Cursor [static]  [API 14+]
```

## CalendarContract.EventDaysColumns — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.Events — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_EXCEPTION_URI [field]  [API 14+]
+ CONTENT_URI [field]  [API 14+]
+ ENTERPRISE_CONTENT_URI [field]  [API 29+]
```

## CalendarContract.EventsColumns — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.EventsEntity — framework; API 14+ (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ newEntityIterator(Cursor, ContentProviderClient): EntityIterator [static]  [API 14+]
+ newEntityIterator(Cursor, ContentResolver): EntityIterator [static]  [API 14+]
```

## CalendarContract.ExtendedProperties — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
```

## CalendarContract.ExtendedPropertiesColumns — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.Instances — framework; API 14+ (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_BY_DAY_URI [field]  [API 14+]
+ CONTENT_SEARCH_BY_DAY_URI [field]  [API 14+]
+ CONTENT_SEARCH_URI [field]  [API 14+]
+ CONTENT_URI [field]  [API 14+]
+ ENTERPRISE_CONTENT_BY_DAY_URI [field]  [API 29+]
+ ENTERPRISE_CONTENT_SEARCH_BY_DAY_URI [field]  [API 29+]
+ ENTERPRISE_CONTENT_SEARCH_URI [field]  [API 29+]
+ ENTERPRISE_CONTENT_URI [field]  [API 29+]
+ query(ContentResolver, String[], long, long): Cursor [static]  [API 14+]
+ query(ContentResolver, String[], long, long, String): Cursor [static]  [API 14+]
```

## CalendarContract.Reminders — framework; API 14+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ query(ContentResolver, long, String[]): Cursor [static]  [API 14+]
```

## CalendarContract.RemindersColumns — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.SyncColumns — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## CalendarContract.SyncState — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
```

## CallLog — framework; API 1+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 1+]
+ CallLog()  [API 1+]
```

## CallLog.Calls — framework; API 1+ (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_FILTER_URI [field]  [API 1+]
+ CONTENT_URI [field]  [API 1+]
+ CONTENT_URI_WITH_VOICEMAIL [field]  [API 21+]
+ Calls()  [API 1+]
+ getLastOutgoingCall(Context): String [static]  [API 8+]
```

## CallLog.Locations — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 31+]
```

## CloudMediaProvider — framework; API 33+ (15 +, 0 *, 7 ~, 0 -)

```
+ CloudMediaProvider()  [API 33+]
+ attachInfo(Context, ProviderInfo): void  [API 33+]
+ call(String, String, Bundle): Bundle  [API 33+]
~ canonicalize(Uri): Uri  [API 33+]
~ delete(Uri, String, String[]): int  [API 33+]
~ getType(Uri): String  [API 33+]
~ insert(Uri, ContentValues): Uri  [API 33+]
+ onCreateCloudMediaSurfaceController(Bundle, CloudMediaProvider.CloudMediaSurfaceStateChangedCallback): CloudMediaProvider.CloudMediaSurfaceController  [API 33+]
+ onGetMediaCollectionInfo(Bundle): Bundle  [API 33+]
+ onOpenMedia(String, Bundle, CancellationSignal): ParcelFileDescriptor  [API 33+]
+ onOpenPreview(String, Point, Bundle, CancellationSignal): AssetFileDescriptor  [API 33+]
+ onQueryAlbums(Bundle): Cursor  [API 33+]
+ onQueryDeletedMedia(Bundle): Cursor  [API 33+]
+ onQueryMedia(Bundle): Cursor  [API 33+]
+ openFile(Uri, String): ParcelFileDescriptor  [API 33+]
+ openFile(Uri, String, CancellationSignal): ParcelFileDescriptor  [API 33+]
+ openTypedAssetFile(Uri, String, Bundle): AssetFileDescriptor  [API 33+]
+ openTypedAssetFile(Uri, String, Bundle, CancellationSignal): AssetFileDescriptor  [API 33+]
+ query(Uri, String[], Bundle, CancellationSignal): Cursor  [API 33+]
~ query(Uri, String[], String, String[], String): Cursor  [API 33+]
~ query(Uri, String[], String, String[], String, CancellationSignal): Cursor  [API 33+]
~ update(Uri, ContentValues, String, String[]): int  [API 33+]
```

## CloudMediaProvider.CloudMediaSurfaceController — framework; API 33+ (11 +, 0 *, 0 ~, 0 -)

```
+ CloudMediaSurfaceController()  [API 33+]
+ onConfigChange(Bundle): void  [API 33+]
+ onDestroy(): void  [API 33+]
+ onMediaPause(int): void  [API 33+]
+ onMediaPlay(int): void  [API 33+]
+ onMediaSeekTo(int, long): void  [API 33+]
+ onPlayerCreate(): void  [API 33+]
+ onPlayerRelease(): void  [API 33+]
+ onSurfaceChanged(int, int, int, int): void  [API 33+]
+ onSurfaceCreated(int, Surface, String): void  [API 33+]
+ onSurfaceDestroyed(int): void  [API 33+]
```

## CloudMediaProvider.CloudMediaSurfaceStateChangedCallback — framework; API 33+ (1 +, 0 *, 0 ~, 0 -)

```
+ setPlaybackState(int, int, Bundle): void  [API 33+]
```

## CloudMediaProviderContract — framework; API 33+ (0 +, 0 *, 0 ~, 0 -)

## CloudMediaProviderContract.AlbumColumns — framework; API 33+ (0 +, 0 *, 0 ~, 0 -)

## CloudMediaProviderContract.MediaCollectionInfo — framework; API 33+ (0 +, 0 *, 0 ~, 0 -)

## CloudMediaProviderContract.MediaColumns — framework; API 33+ (0 +, 0 *, 0 ~, 0 -)

## Contacts — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 1+, deprecated in 15]
```

## Contacts.ContactMethods — framework; API 1+, deprecated in 5 (5 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_EMAIL_URI [field]  [API 1+, deprecated in 15]
+ CONTENT_URI [field]  [API 1+, deprecated in 15]
+ addPostalLocation(Context, long, double, double): void  [API 1+, deprecated in 15]
+ decodeImProtocol(String): Object [static]  [API 1+, deprecated in 15]
+ encodeCustomImProtocol(String): String [static]  [API 1+, deprecated in 15]
+ encodePredefinedImProtocol(int): String [static]  [API 1+, deprecated in 15]
+ getDisplayLabel(Context, int, int, CharSequence): CharSequence [static]  [API 1+, deprecated in 15]
```

## Contacts.ContactMethodsColumns — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.Extensions — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 1+, deprecated in 15]
```

## Contacts.ExtensionsColumns — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.GroupMembership — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 1+, deprecated in 15]
+ RAW_CONTENT_URI [field]  [API 1+, deprecated in 15]
```

## Contacts.Groups — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 1+, deprecated in 15]
+ DELETED_CONTENT_URI [field]  [API 1+, deprecated in 15]
```

## Contacts.GroupsColumns — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.Intents — framework; API 1+, deprecated in 5 (1 +, 0 *, 0 ~, 0 -)

```
+ Intents()  [API 1+, deprecated in 15]
```

## Contacts.Intents.Insert — framework; API 1+, deprecated in 5 (1 +, 0 *, 0 ~, 0 -)

```
+ Insert()  [API 1+, deprecated in 15]
```

## Contacts.Intents.UI — framework; API 1+, deprecated in 5 (1 +, 0 *, 0 ~, 0 -)

```
+ UI()  [API 1+, deprecated in 15]
```

## Contacts.OrganizationColumns — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.Organizations — framework; API 1+, deprecated in 5 (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 1+, deprecated in 15]
+ getDisplayLabel(Context, int, CharSequence): CharSequence [static]  [API 1+, deprecated in 15]
```

## Contacts.People — framework; API 1+, deprecated in 5 (8 +, 0 *, 1 ~, 0 -)

```
+ CONTENT_FILTER_URI [field]  [API 1+, deprecated in 15]
+ CONTENT_URI [field]  [API 1+, deprecated in 15]
+ DELETED_CONTENT_URI [field]  [API 1+, deprecated in 15]
+ addToGroup(ContentResolver, long, String): Uri [static]  [API 1+, deprecated in 15]
+ addToGroup(ContentResolver, long, long): Uri [static]  [API 1+, deprecated in 15]
+ addToMyContactsGroup(ContentResolver, long): Uri [static]  [API 1+, deprecated in 15]
+ createPersonInMyContactsGroup(ContentResolver, ContentValues): Uri [static]  [API 1+, deprecated in 15]
+ loadContactPhoto(Context, Uri, int, BitmapFactory.Options): Bitmap [static]  [API 1+, deprecated in 15]
~ markAsContacted(ContentResolver, long): void [static]  [API 1+, deprecated in 15]
+ openContactPhotoInputStream(ContentResolver, Uri): InputStream [static]  [API 1+, deprecated in 15]
+ queryGroups(ContentResolver, long): Cursor [static]  [API 1+, deprecated in 15]
+ setPhotoData(ContentResolver, Uri, byte[]): void [static]  [API 1+, deprecated in 15]
```

## Contacts.People.ContactMethods — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.People.Extensions — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.People.Phones — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.PeopleColumns — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.Phones — framework; API 1+, deprecated in 5 (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_FILTER_URL [field]  [API 1+, deprecated in 15]
+ CONTENT_URI [field]  [API 1+, deprecated in 15]
+ getDisplayLabel(Context, int, CharSequence): CharSequence [static]  [API 1+, deprecated in 15]
+ getDisplayLabel(Context, int, CharSequence, CharSequence[]): CharSequence [static]  [API 1+, deprecated in 15]
```

## Contacts.PhonesColumns — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.Photos — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 1+, deprecated in 15]
```

## Contacts.PhotosColumns — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.PresenceColumns — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## Contacts.Settings — framework; API 1+, deprecated in 5 (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 1+, deprecated in 15]
+ getSetting(ContentResolver, String, String): String [static]  [API 1+, deprecated in 15]
+ setSetting(ContentResolver, String, String, String): void [static]  [API 1+, deprecated in 15]
```

## Contacts.SettingsColumns — framework; API 1+, deprecated in 5 (0 +, 0 *, 0 ~, 0 -)

## ContactsContract — framework; API 5+ (2 +, 0 *, 0 ~, 0 -)

```
+ AUTHORITY_URI [field]  [API 5+]
+ ContactsContract()  [API 5+]
+ isProfileId(long): boolean [static]  [API 14+]
```

## ContactsContract.AggregationExceptions — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 5+]
```

## ContactsContract.BaseSyncColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.CommonDataKinds — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.CommonDataKinds.BaseTypes — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.CommonDataKinds.Callable — framework; API 21+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_FILTER_URI [field]  [API 21+]
+ CONTENT_URI [field]  [API 21+]
+ Callable()  [API 21+]
+ ENTERPRISE_CONTENT_FILTER_URI [field]  [API 24+]
```

## ContactsContract.CommonDataKinds.CommonColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.CommonDataKinds.Contactables — framework; API 18+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_FILTER_URI [field]  [API 18+]
+ CONTENT_URI [field]  [API 18+]
+ Contactables()  [API 18+]
```

## ContactsContract.CommonDataKinds.Email — framework; API 5+ (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_FILTER_URI [field]  [API 5+]
+ CONTENT_LOOKUP_URI [field]  [API 5+]
+ CONTENT_URI [field]  [API 5+]
+ ENTERPRISE_CONTENT_FILTER_URI [field]  [API 24+]
+ ENTERPRISE_CONTENT_LOOKUP_URI [field]  [API 23+]
+ getTypeLabel(Resources, int, CharSequence): CharSequence [static]  [API 5+]
+ getTypeLabelResource(int): int [static]  [API 5+]
```

## ContactsContract.CommonDataKinds.Event — framework; API 5+ (2 +, 0 *, 0 ~, 0 -)

```
+ getTypeLabel(Resources, int, CharSequence): CharSequence [static]  [API 21+]
+ getTypeResource(Integer): int [static]  [API 5+]
```

## ContactsContract.CommonDataKinds.GroupMembership — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.CommonDataKinds.Identity — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.CommonDataKinds.Im — framework; API 5+, deprecated in 35 (4 +, 0 *, 0 ~, 0 -)

```
+ getProtocolLabel(Resources, int, CharSequence): CharSequence [static]  [API 5+, deprecated in 35]
+ getProtocolLabelResource(int): int [static]  [API 5+, deprecated in 35]
+ getTypeLabel(Resources, int, CharSequence): CharSequence [static]  [API 5+, deprecated in 35]
+ getTypeLabelResource(int): int [static]  [API 5+, deprecated in 35]
```

## ContactsContract.CommonDataKinds.Nickname — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.CommonDataKinds.Note — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.CommonDataKinds.Organization — framework; API 5+ (2 +, 0 *, 0 ~, 0 -)

```
+ getTypeLabel(Resources, int, CharSequence): CharSequence [static]  [API 5+]
+ getTypeLabelResource(int): int [static]  [API 5+]
```

## ContactsContract.CommonDataKinds.Phone — framework; API 5+ (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_FILTER_URI [field]  [API 5+]
+ CONTENT_URI [field]  [API 5+]
+ ENTERPRISE_CONTENT_FILTER_URI [field]  [API 24+]
+ ENTERPRISE_CONTENT_URI [field]  [API 34+]
+ getTypeLabel(Resources, int, CharSequence): CharSequence [static]  [API 5+]
+ getTypeLabelResource(int): int [static]  [API 5+]
```

## ContactsContract.CommonDataKinds.Photo — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.CommonDataKinds.Relation — framework; API 5+ (2 +, 0 *, 0 ~, 0 -)

```
+ getTypeLabel(Resources, int, CharSequence): CharSequence [static]  [API 11+]
+ getTypeLabelResource(int): int [static]  [API 11+]
```

## ContactsContract.CommonDataKinds.SipAddress — framework; API 9+, deprecated in 35 (2 +, 0 *, 0 ~, 0 -)

```
+ getTypeLabel(Resources, int, CharSequence): CharSequence [static]  [API 9+, deprecated in 35]
+ getTypeLabelResource(int): int [static]  [API 9+, deprecated in 35]
```

## ContactsContract.CommonDataKinds.StructuredName — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.CommonDataKinds.StructuredPostal — framework; API 5+ (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 5+]
+ getTypeLabel(Resources, int, CharSequence): CharSequence [static]  [API 5+]
+ getTypeLabelResource(int): int [static]  [API 5+]
```

## ContactsContract.CommonDataKinds.Website — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.ContactNameColumns — framework; API 11+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.ContactOptionsColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.ContactStatusColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.Contacts — framework; API 5+ (6 +, 0 *, 1 ~, 0 -)

```
+ CONTENT_FILTER_URI [field]  [API 5+]
+ CONTENT_FREQUENT_URI [field]  [API 21+, deprecated in 29]
+ CONTENT_GROUP_URI [field]  [API 5+]
+ CONTENT_LOOKUP_URI [field]  [API 5+]
+ CONTENT_MULTI_VCARD_URI [field]  [API 21+]
+ CONTENT_STREQUENT_FILTER_URI [field]  [API 5+]
+ CONTENT_STREQUENT_URI [field]  [API 5+]
+ CONTENT_URI [field]  [API 5+]
+ CONTENT_VCARD_URI [field]  [API 5+]
+ ENTERPRISE_CONTENT_FILTER_URI [field]  [API 24+]
+ ENTERPRISE_CONTENT_URI [field]  [API 34+]
+ getLookupUri(ContentResolver, Uri): Uri [static]  [API 5+]
+ getLookupUri(long, String): Uri [static]  [API 5+]
+ isEnterpriseContactId(long): boolean [static]  [API 21+]
+ lookupContact(ContentResolver, Uri): Uri [static]  [API 5+]
~ markAsContacted(ContentResolver, long): void [static]  [API 5+, deprecated in 16]
+ openContactPhotoInputStream(ContentResolver, Uri): InputStream [static]  [API 5+]
+ openContactPhotoInputStream(ContentResolver, Uri, boolean): InputStream [static]  [API 14+]
```

## ContactsContract.Contacts.AggregationSuggestions — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.Contacts.AggregationSuggestions.Builder — framework; API 23+ (5 +, 0 *, 0 ~, 0 -)

```
+ Builder()  [API 23+]
+ addNameParameter(String): ContactsContract.Contacts.AggregationSuggestions.Builder  [API 23+]
+ build(): Uri  [API 23+]
+ setContactId(long): ContactsContract.Contacts.AggregationSuggestions.Builder  [API 23+]
+ setLimit(int): ContactsContract.Contacts.AggregationSuggestions.Builder  [API 23+]
```

## ContactsContract.Contacts.Data — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.Contacts.Entity — framework; API 11+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.Contacts.Photo — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.Contacts.StreamItems — framework; API 15-22, removed in 23, deprecated in 21 (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.ContactsColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.Data — framework; API 5+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 5+]
+ getContactLookupUri(ContentResolver, Uri): Uri [static]  [API 5+]
```

## ContactsContract.DataColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.DataColumnsWithJoins — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.DataUsageFeedback — framework; API 14+, deprecated in 29 (1 +, 0 *, 0 ~, 0 -)

```
+ DELETE_USAGE_URI [field]  [API 16+, deprecated in 29]
+ DataUsageFeedback()  [API 14+, deprecated in 29]
+ FEEDBACK_URI [field]  [API 14+, deprecated in 29]
```

## ContactsContract.DataUsageStatColumns — framework; API 18+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.DeletedContacts — framework; API 18+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 18+]
```

## ContactsContract.DeletedContactsColumns — framework; API 18+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.Directory — framework; API 11+ (3 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 11+]
+ ENTERPRISE_CONTENT_URI [field]  [API 24+]
+ isEnterpriseDirectoryId(long): boolean [static]  [API 24+]
+ isRemoteDirectoryId(long): boolean [static]  [API 24+]
+ notifyDirectoryChange(ContentResolver): void [static]  [API 11+]
```

## ContactsContract.DisplayNameSources — framework; API 11+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.DisplayPhoto — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_MAX_DIMENSIONS_URI [field]  [API 14+]
+ CONTENT_URI [field]  [API 14+]
```

## ContactsContract.FullNameStyle — framework; API 11+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.Groups — framework; API 5+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_SUMMARY_URI [field]  [API 5+]
+ CONTENT_URI [field]  [API 5+]
+ newEntityIterator(Cursor): EntityIterator [static]  [API 8+]
```

## ContactsContract.GroupsColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.Intents — framework; API 5+ (1 +, 0 *, 0 ~, 0 -)

```
+ Intents()  [API 5+]
```

## ContactsContract.Intents.Insert — framework; API 5+ (1 +, 0 *, 0 ~, 0 -)

```
+ Insert()  [API 5+]
```

## ContactsContract.PhoneLookup — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_FILTER_URI [field]  [API 5+]
+ ENTERPRISE_CONTENT_FILTER_URI [field]  [API 21+]
```

## ContactsContract.PhoneLookupColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.PhoneticNameStyle — framework; API 11+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.PinnedPositions — framework; API 21+ (3 +, 0 *, 0 ~, 0 -)

```
+ PinnedPositions()  [API 21+]
+ pin(ContentResolver, long, int): void [static]  [API 21+]
+ undemote(ContentResolver, long): void [static]  [API 21+]
```

## ContactsContract.Presence — framework; API 5+, deprecated in 5 (1 +, 0 *, 0 ~, 0 -)

```
+ Presence()  [API 5+, deprecated in 29]
```

## ContactsContract.PresenceColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.Profile — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_RAW_CONTACTS_URI [field]  [API 14+]
+ CONTENT_URI [field]  [API 14+]
+ CONTENT_VCARD_URI [field]  [API 14+]
```

## ContactsContract.ProfileSyncState — framework; API 14+ (4 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ get(ContentProviderClient, Account): byte[] [static]  [API 14+]
+ getWithUri(ContentProviderClient, Account): Pair [static]  [API 14+]
+ newSetOperation(Account, byte[]): ContentProviderOperation [static]  [API 14+]
+ set(ContentProviderClient, Account, byte[]): void [static]  [API 14+]
```

## ContactsContract.ProviderStatus — framework; API 23+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 23+]
```

## ContactsContract.QuickContact — framework; API 5+ (5 +, 0 *, 0 ~, 0 -)

```
+ QuickContact()  [API 5+]
+ showQuickContact(Context, Rect, Uri, String[], String): void [static]  [API 23+]
+ showQuickContact(Context, Rect, Uri, int, String[]): void [static]  [API 5+]
+ showQuickContact(Context, View, Uri, String[], String): void [static]  [API 23+]
+ showQuickContact(Context, View, Uri, int, String[]): void [static]  [API 5+]
```

## ContactsContract.RawContacts — framework; API 5+ (4 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 5+]
+ getContactLookupUri(ContentResolver, Uri): Uri [static]  [API 5+]
+ getLocalAccountName(Context): String [static]  [API 30+]
+ getLocalAccountType(Context): String [static]  [API 30+]
+ newEntityIterator(Cursor): EntityIterator [static]  [API 8+]
```

## ContactsContract.RawContacts.Data — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.RawContacts.DisplayPhoto — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.RawContacts.Entity — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.RawContacts.StreamItems — framework; API 15-22, removed in 23, deprecated in 21 (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.RawContactsColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.RawContactsEntity — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 5+]
+ PROFILE_CONTENT_URI [field]  [API 14+]
```

## ContactsContract.SearchSnippets — framework; API 21+ (1 +, 0 *, 0 ~, 0 -)

```
+ SearchSnippets()  [API 21+]
```

## ContactsContract.Settings — framework; API 5+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 5+]
+ getDefaultAccount(ContentResolver): Account [static]  [API 33+]
```

## ContactsContract.SettingsColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.SimAccount — framework; API 31+ (7 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 31+]
~ describeContents(): int  [API 31+]
+ equals(Object): boolean  [API 31+]
+ getAccountName(): String  [API 31+]
+ getAccountType(): String  [API 31+]
+ getEfType(): int  [API 31+]
+ getSimSlotIndex(): int  [API 31+]
+ hashCode(): int  [API 31+]
+ writeToParcel(Parcel, int): void  [API 31+]
```

## ContactsContract.SimContacts — framework; API 31+ (1 +, 0 *, 0 ~, 0 -)

```
+ getSimAccounts(ContentResolver): List [static]  [API 31+]
```

## ContactsContract.StatusColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.StatusUpdates — framework; API 5+ (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 5+]
+ PROFILE_CONTENT_URI [field]  [API 14+]
+ getPresenceIconResourceId(int): int [static]  [API 5+]
+ getPresencePrecedence(int): int [static]  [API 5+]
```

## ContactsContract.StreamItemPhotos — framework; API 15-22, removed in 23, deprecated in 21 (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.StreamItemPhotosColumns — framework; API 15-22, removed in 23, deprecated in 21 (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.StreamItems — framework; API 15-22, removed in 23, deprecated in 21 (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.StreamItems.StreamItemPhotos — framework; API 15-22, removed in 23, deprecated in 21 (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.StreamItemsColumns — framework; API 15-22, removed in 23, deprecated in 21 (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.SyncColumns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## ContactsContract.SyncState — framework; API 5+ (4 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 5+]
+ get(ContentProviderClient, Account): byte[] [static]  [API 5+]
+ getWithUri(ContentProviderClient, Account): Pair [static]  [API 5+]
+ newSetOperation(Account, byte[]): ContentProviderOperation [static]  [API 5+]
+ set(ContentProviderClient, Account, byte[]): void [static]  [API 5+]
```

## DocumentsContract — framework; API 19+ (29 +, 0 *, 0 ~, 0 -)

```
+ buildChildDocumentsUri(String, String): Uri [static]  [API 19+]
+ buildChildDocumentsUriUsingTree(Uri, String): Uri [static]  [API 21+]
+ buildDocumentUri(String, String): Uri [static]  [API 19+]
+ buildDocumentUriUsingTree(Uri, String): Uri [static]  [API 21+]
+ buildRecentDocumentsUri(String, String): Uri [static]  [API 19+]
+ buildRootUri(String, String): Uri [static]  [API 19+]
+ buildRootsUri(String): Uri [static]  [API 19+]
+ buildSearchDocumentsUri(String, String, String): Uri [static]  [API 19+]
+ buildTreeDocumentUri(String, String): Uri [static]  [API 21+]
+ copyDocument(ContentResolver, Uri, Uri): Uri [static]  [API 24+]
+ createDocument(ContentResolver, Uri, String, String): Uri [static]  [API 21+]
+ createWebLinkIntent(ContentResolver, Uri, Bundle): IntentSender [static]  [API 26+]
+ deleteDocument(ContentResolver, Uri): boolean [static]  [API 19+]
+ ejectRoot(ContentResolver, Uri): void [static]  [API 26+]
+ findDocumentPath(ContentResolver, Uri): DocumentsContract.Path [static]  [API 26+]
+ getDocumentId(Uri): String [static]  [API 19+]
+ getDocumentMetadata(ContentResolver, Uri): Bundle [static]  [API 29+]
+ getDocumentThumbnail(ContentResolver, Uri, Point, CancellationSignal): Bitmap [static]  [API 19+]
+ getRootId(Uri): String [static]  [API 19+]
+ getSearchDocumentsQuery(Uri): String [static]  [API 19+]
+ getTreeDocumentId(Uri): String [static]  [API 21+]
+ isChildDocument(ContentResolver, Uri, Uri): boolean [static]  [API 29+]
+ isDocumentUri(Context, Uri): boolean [static]  [API 19+]
+ isRootUri(Context, Uri): boolean [static]  [API 29+]
+ isRootsUri(Context, Uri): boolean [static]  [API 29+]
+ isTreeUri(Uri): boolean [static]  [API 24+]
+ moveDocument(ContentResolver, Uri, Uri, Uri): Uri [static]  [API 24+]
+ removeDocument(ContentResolver, Uri, Uri): boolean [static]  [API 24+]
+ renameDocument(ContentResolver, Uri, String): Uri [static]  [API 21+]
```

## DocumentsContract.Document — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

## DocumentsContract.Path — framework; API 26+ (7 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 26+]
+ Path(String, List)  [API 26+]
~ describeContents(): int  [API 26+]
+ equals(Object): boolean  [API 26+]
+ getPath(): List  [API 26+]
+ getRootId(): String  [API 26+]
+ hashCode(): int  [API 26+]
+ toString(): String  [API 26+]
+ writeToParcel(Parcel, int): void  [API 26+]
```

## DocumentsContract.Root — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

## DocumentsProvider — framework; API 19+ (24 +, 0 *, 20 ~, 0 -)

```
+ DocumentsProvider()  [API 19+]
+ attachInfo(Context, ProviderInfo): void  [API 19+]
+ call(String, String, Bundle): Bundle  [API 19+]
+ canonicalize(Uri): Uri  [API 19+]
~ copyDocument(String, String): String  [API 24+]
~ createDocument(String, String, String): String  [API 19+]
~ createWebLinkIntent(String, Bundle): IntentSender  [API 26+]
~ delete(Uri, String, String[]): int  [API 19+]
~ deleteDocument(String): void  [API 19+]
~ ejectRoot(String): void  [API 26+]
~ findDocumentPath(String, String): DocumentsContract.Path  [API 26+]
~ getDocumentMetadata(String): Bundle  [API 29+]
+ getDocumentStreamTypes(String, String): String[]  [API 24+]
+ getDocumentType(String): String  [API 19+]
+ getStreamTypes(Uri, String): String[]  [API 19+]
+ getType(Uri): String  [API 19+]
+ getTypeAnonymous(Uri): String  [API 19+]
~ insert(Uri, ContentValues): Uri  [API 19+]
~ isChildDocument(String, String): boolean  [API 21+]
~ moveDocument(String, String, String): String  [API 24+]
+ openAssetFile(Uri, String): AssetFileDescriptor  [API 19+]
+ openAssetFile(Uri, String, CancellationSignal): AssetFileDescriptor  [API 19+]
+ openDocument(String, String, CancellationSignal): ParcelFileDescriptor  [API 19+]
~ openDocumentThumbnail(String, Point, CancellationSignal): AssetFileDescriptor  [API 19+]
+ openFile(Uri, String): ParcelFileDescriptor  [API 19+]
+ openFile(Uri, String, CancellationSignal): ParcelFileDescriptor  [API 19+]
+ openTypedAssetFile(Uri, String, Bundle): AssetFileDescriptor  [API 19+]
+ openTypedAssetFile(Uri, String, Bundle, CancellationSignal): AssetFileDescriptor  [API 19+]
~ openTypedDocument(String, String, Bundle, CancellationSignal): AssetFileDescriptor  [API 24+]
+ query(Uri, String[], Bundle, CancellationSignal): Cursor  [API 19+]
~ query(Uri, String[], String, String[], String): Cursor  [API 19+]
~ query(Uri, String[], String, String[], String, CancellationSignal): Cursor  [API 19+]
+ queryChildDocuments(String, String[], Bundle): Cursor  [API 26+]
+ queryChildDocuments(String, String[], String): Cursor  [API 19+]
+ queryDocument(String, String[]): Cursor  [API 19+]
~ queryRecentDocuments(String, String[]): Cursor  [API 19+]
+ queryRecentDocuments(String, String[], Bundle, CancellationSignal): Cursor  [API 29+]
+ queryRoots(String[]): Cursor  [API 19+]
~ querySearchDocuments(String, String, String[]): Cursor  [API 19+]
+ querySearchDocuments(String, String[], Bundle): Cursor  [API 29+]
~ removeDocument(String, String): void  [API 24+]
~ renameDocument(String, String): String  [API 21+]
+ revokeDocumentPermission(String): void  [API 21+]
~ update(Uri, ContentValues, String, String[]): int  [API 19+]
```

## E2eeContactKeysManager — framework; API 35+ (13 +, 0 *, 1 ~, 0 -)

```
+ getAllE2eeContactKeys(String): List  [API 35+]
+ getAllE2eeSelfKeys(): List  [API 35+]
+ getE2eeContactKey(String, String, String): E2eeContactKeysManager.E2eeContactKey  [API 35+]
+ getE2eeSelfKey(String, String): E2eeContactKeysManager.E2eeSelfKey  [API 35+]
~ getMaxKeySizeBytes(): int [static]  [API 35+]
+ getOwnerE2eeContactKeys(String): List  [API 35+]
+ getOwnerE2eeSelfKeys(): List  [API 35+]
+ removeE2eeContactKey(String, String, String): boolean  [API 35+]
+ removeE2eeSelfKey(String, String): boolean  [API 35+]
+ updateE2eeContactKeyLocalVerificationState(String, String, String, int): boolean  [API 35+]
+ updateE2eeContactKeyRemoteVerificationState(String, String, String, int): boolean  [API 35+]
+ updateE2eeSelfKeyRemoteVerificationState(String, String, int): boolean  [API 35+]
+ updateOrInsertE2eeContactKey(String, String, String, byte[]): void  [API 35+]
+ updateOrInsertE2eeSelfKey(String, String, byte[]): boolean  [API 35+]
```

## E2eeContactKeysManager.E2eeContactKey — framework; API 35+ (13 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 35+]
~ describeContents(): int  [API 35+]
+ equals(Object): boolean  [API 35+]
+ getAccountId(): String  [API 35+]
+ getDeviceId(): String  [API 35+]
+ getDisplayName(): String  [API 35+]
+ getEmailAddress(): String  [API 35+]
+ getKeyValue(): byte[]  [API 35+]
+ getLocalVerificationState(): int  [API 35+]
+ getOwnerPackageName(): String  [API 35+]
+ getPhoneNumber(): String  [API 35+]
+ getRemoteVerificationState(): int  [API 35+]
+ getTimeUpdated(): long  [API 35+]
+ hashCode(): int  [API 35+]
+ writeToParcel(Parcel, int): void  [API 35+]
```

## E2eeContactKeysManager.E2eeSelfKey — framework; API 35+ (9 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 35+]
~ describeContents(): int  [API 35+]
+ equals(Object): boolean  [API 35+]
+ getAccountId(): String  [API 35+]
+ getDeviceId(): String  [API 35+]
+ getKeyValue(): byte[]  [API 35+]
+ getOwnerPackageName(): String  [API 35+]
+ getRemoteVerificationState(): int  [API 35+]
+ getTimeUpdated(): long  [API 35+]
+ hashCode(): int  [API 35+]
+ writeToParcel(Parcel, int): void  [API 35+]
```

## FontRequest — framework; API 26+, deprecated in 31 (7 +, 0 *, 0 ~, 0 -)

```
+ FontRequest(String, String, String)  [API 26+, deprecated in 31]
+ FontRequest(String, String, String, List)  [API 26+, deprecated in 31]
+ getCertificates(): List  [API 26+, deprecated in 31]
+ getProviderAuthority(): String  [API 26+, deprecated in 31]
+ getProviderPackage(): String  [API 26+, deprecated in 31]
+ getQuery(): String  [API 26+, deprecated in 31]
+ toString(): String  [API 26+]
```

## FontsContract — framework; API 26+, deprecated in 31 (3 +, 0 *, 0 ~, 0 -)

```
+ buildTypeface(Context, CancellationSignal, FontsContract.FontInfo[]): Typeface [static]  [API 26+, deprecated in 31]
+ fetchFonts(Context, CancellationSignal, FontRequest): FontsContract.FontFamilyResult [static]  [API 26+, deprecated in 31]
+ requestFonts(Context, FontRequest, Handler, CancellationSignal, FontsContract.FontRequestCallback): void [static]  [API 26+, deprecated in 31]
```

## FontsContract.Columns — framework; API 26+, deprecated in 31 (0 +, 0 *, 0 ~, 0 -)

## FontsContract.FontFamilyResult — framework; API 26+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ getFonts(): FontsContract.FontInfo[]  [API 26+, deprecated in 31]
+ getStatusCode(): int  [API 26+, deprecated in 31]
```

## FontsContract.FontInfo — framework; API 26+, deprecated in 31 (6 +, 0 *, 0 ~, 0 -)

```
+ getAxes(): FontVariationAxis[]  [API 26+, deprecated in 31]
+ getResultCode(): int  [API 26+, deprecated in 31]
+ getTtcIndex(): int  [API 26+, deprecated in 31]
+ getUri(): Uri  [API 26+, deprecated in 31]
+ getWeight(): int  [API 26+, deprecated in 31]
+ isItalic(): boolean  [API 26+, deprecated in 31]
```

## FontsContract.FontRequestCallback — framework; API 26+, deprecated in 31 (3 +, 0 *, 0 ~, 0 -)

```
+ FontRequestCallback()  [API 26+, deprecated in 31]
+ onTypefaceRequestFailed(int): void  [API 26+, deprecated in 31]
+ onTypefaceRetrieved(Typeface): void  [API 26+, deprecated in 31]
```

## LiveFolders — framework; API 3+, deprecated in 14 (0 +, 0 *, 0 ~, 0 -)

## MediaStore — framework; API 1+ (25 +, 0 *, 1 ~, 0 -)

```
+ AUTHORITY_URI [field]  [API 29+]
+ MediaStore()  [API 1+]
+ canManageMedia(Context): boolean [static]  [API 31+]
+ createDeleteRequest(ContentResolver, Collection): PendingIntent [static]  [API 30+]
+ createFavoriteRequest(ContentResolver, Collection, boolean): PendingIntent [static]  [API 30+]
+ createTrashRequest(ContentResolver, Collection, boolean): PendingIntent [static]  [API 30+]
+ createWriteRequest(ContentResolver, Collection): PendingIntent [static]  [API 30+]
+ getDocumentUri(Context, Uri): Uri [static]  [API 26+]
+ getExternalVolumeNames(Context): Set [static]  [API 29+]
+ getGeneration(Context, String): long [static]  [API 30+]
+ getMediaScannerUri(): Uri [static]  [API 1+]
+ getMediaUri(Context, Uri): Uri [static]  [API 29+]
+ getOriginalMediaFormatFileDescriptor(Context, ParcelFileDescriptor): ParcelFileDescriptor [static]  [API 31+]
~ getPickImagesMaxLimit(): int [static]  [API 33+]
+ getRecentExternalVolumeNames(Context): Set [static]  [API 30+]
+ getRedactedUri(ContentResolver, List): List [static]  [API 31+]
+ getRedactedUri(ContentResolver, Uri): Uri [static]  [API 31+]
+ getRequireOriginal(Uri): boolean [static]  [API 30+]
+ getVersion(Context): String [static]  [API 12+]
+ getVersion(Context, String): String [static]  [API 29+]
+ getVolumeName(Uri): String [static]  [API 29+]
+ isCurrentCloudMediaProviderAuthority(ContentResolver, String): boolean [static]  [API 33+]
+ isCurrentSystemGallery(ContentResolver, int, String): boolean [static]  [API 31+]
+ isSupportedCloudMediaProviderAuthority(ContentResolver, String): boolean [static]  [API 33+]
+ notifyCloudMediaChangedEvent(ContentResolver, String, String): void [static]  [API 33+]
+ setIncludePending(Uri): Uri [static]  [API 29+, deprecated in 30]
+ setRequireOriginal(Uri): Uri [static]  [API 29+]
```

## MediaStore.Audio — framework; API 1+ (2 +, 0 *, 0 ~, 0 -)

```
+ Audio()  [API 1+]
+ keyFor(String): String [static]  [API 1+, deprecated in 30]
```

## MediaStore.Audio.AlbumColumns — framework; API 1+ (0 +, 0 *, 0 ~, 0 -)

## MediaStore.Audio.Albums — framework; API 1+ (2 +, 0 *, 0 ~, 0 -)

```
+ Albums()  [API 1+]
+ EXTERNAL_CONTENT_URI [field]  [API 1+]
+ INTERNAL_CONTENT_URI [field]  [API 1+]
+ getContentUri(String): Uri [static]  [API 1+]
```

## MediaStore.Audio.ArtistColumns — framework; API 1+ (0 +, 0 *, 0 ~, 0 -)

## MediaStore.Audio.Artists — framework; API 1+ (2 +, 0 *, 0 ~, 0 -)

```
+ Artists()  [API 1+]
+ EXTERNAL_CONTENT_URI [field]  [API 1+]
+ INTERNAL_CONTENT_URI [field]  [API 1+]
+ getContentUri(String): Uri [static]  [API 1+]
```

## MediaStore.Audio.Artists.Albums — framework; API 1+ (2 +, 0 *, 0 ~, 0 -)

```
+ Albums()  [API 1+]
+ getContentUri(String, long): Uri [static]  [API 1+]
```

## MediaStore.Audio.AudioColumns — framework; API 1+ (0 +, 0 *, 0 ~, 0 -)

## MediaStore.Audio.Genres — framework; API 1+ (3 +, 0 *, 0 ~, 0 -)

```
+ EXTERNAL_CONTENT_URI [field]  [API 1+]
+ Genres()  [API 1+]
+ INTERNAL_CONTENT_URI [field]  [API 1+]
+ getContentUri(String): Uri [static]  [API 1+]
+ getContentUriForAudioId(String, int): Uri [static]  [API 11+]
```

## MediaStore.Audio.Genres.Members — framework; API 1+ (2 +, 0 *, 0 ~, 0 -)

```
+ Members()  [API 1+]
+ getContentUri(String, long): Uri [static]  [API 1+]
```

## MediaStore.Audio.GenresColumns — framework; API 1+ (0 +, 0 *, 0 ~, 0 -)

## MediaStore.Audio.Media — framework; API 1+ (4 +, 0 *, 0 ~, 0 -)

```
+ EXTERNAL_CONTENT_URI [field]  [API 1+]
+ INTERNAL_CONTENT_URI [field]  [API 1+]
+ Media()  [API 1+]
+ getContentUri(String): Uri [static]  [API 1+]
+ getContentUri(String, long): Uri [static]  [API 30+]
+ getContentUriForPath(String): Uri [static]  [API 1+, deprecated in 29]
```

## MediaStore.Audio.Playlists — framework; API 1+, deprecated in 31 (2 +, 0 *, 0 ~, 0 -)

```
+ EXTERNAL_CONTENT_URI [field]  [API 1+, deprecated in 31]
+ INTERNAL_CONTENT_URI [field]  [API 1+, deprecated in 31]
+ Playlists()  [API 1+, deprecated in 31]
+ getContentUri(String): Uri [static]  [API 1+, deprecated in 31]
```

## MediaStore.Audio.Playlists.Members — framework; API 1+, deprecated in 31 (3 +, 0 *, 0 ~, 0 -)

```
+ Members()  [API 1+, deprecated in 31]
+ getContentUri(String, long): Uri [static]  [API 1+, deprecated in 31]
+ moveItem(ContentResolver, long, int, int): boolean [static]  [API 8+, deprecated in 31]
```

## MediaStore.Audio.PlaylistsColumns — framework; API 1+, deprecated in 31 (0 +, 0 *, 0 ~, 0 -)

## MediaStore.Audio.Radio — framework; API 21+ (0 +, 0 *, 0 ~, 0 -)

## MediaStore.DownloadColumns — framework; API 29+ (0 +, 0 *, 0 ~, 0 -)

## MediaStore.Downloads — framework; API 29+ (2 +, 0 *, 0 ~, 0 -)

```
+ EXTERNAL_CONTENT_URI [field]  [API 29+]
+ INTERNAL_CONTENT_URI [field]  [API 29+]
+ getContentUri(String): Uri [static]  [API 29+]
+ getContentUri(String, long): Uri [static]  [API 30+]
```

## MediaStore.Files — framework; API 11+ (3 +, 0 *, 0 ~, 0 -)

```
+ Files()  [API 11+]
+ getContentUri(String): Uri [static]  [API 11+]
+ getContentUri(String, long): Uri [static]  [API 11+]
```

## MediaStore.Files.FileColumns — framework; API 11+ (0 +, 0 *, 0 ~, 0 -)

## MediaStore.Images — framework; API 1+ (1 +, 0 *, 0 ~, 0 -)

```
+ Images()  [API 1+]
```

## MediaStore.Images.ImageColumns — framework; API 1+ (0 +, 0 *, 0 ~, 0 -)

## MediaStore.Images.Media — framework; API 1+ (9 +, 0 *, 0 ~, 0 -)

```
+ EXTERNAL_CONTENT_URI [field]  [API 1+]
+ INTERNAL_CONTENT_URI [field]  [API 1+]
+ Media()  [API 1+]
+ getBitmap(ContentResolver, Uri): Bitmap [static]  [API 1+, deprecated in 29]
+ getContentUri(String): Uri [static]  [API 1+]
+ getContentUri(String, long): Uri [static]  [API 30+]
+ insertImage(ContentResolver, Bitmap, String, String): String [static]  [API 1+, deprecated in 29]
+ insertImage(ContentResolver, String, String, String): String [static]  [API 1+, deprecated in 29]
+ query(ContentResolver, Uri, String[]): Cursor [static]  [API 1+, deprecated in 29]
+ query(ContentResolver, Uri, String[], String, String): Cursor [static]  [API 1+, deprecated in 29]
+ query(ContentResolver, Uri, String[], String, String[], String): Cursor [static]  [API 1+, deprecated in 29]
```

## MediaStore.Images.Thumbnails — framework; API 1+, deprecated in 29 (10 +, 0 *, 0 ~, 0 -)

```
+ EXTERNAL_CONTENT_URI [field]  [API 1+, deprecated in 29]
+ INTERNAL_CONTENT_URI [field]  [API 1+, deprecated in 29]
+ Thumbnails()  [API 1+, deprecated in 29]
+ cancelThumbnailRequest(ContentResolver, long): void [static]  [API 5+, deprecated in 29]
+ cancelThumbnailRequest(ContentResolver, long, long): void [static]  [API 8+, deprecated in 29]
+ getContentUri(String): Uri [static]  [API 1+, deprecated in 29]
+ getKindSize(int): Size [static]  [API 30+, deprecated in 30]
+ getThumbnail(ContentResolver, long, int, BitmapFactory.Options): Bitmap [static]  [API 5+, deprecated in 29]
+ getThumbnail(ContentResolver, long, long, int, BitmapFactory.Options): Bitmap [static]  [API 8+, deprecated in 29]
+ query(ContentResolver, Uri, String[]): Cursor [static]  [API 1+, deprecated in 29]
+ queryMiniThumbnail(ContentResolver, long, int, String[]): Cursor [static]  [API 1+, deprecated in 29]
+ queryMiniThumbnails(ContentResolver, Uri, int, String[]): Cursor [static]  [API 1+, deprecated in 29]
```

## MediaStore.MediaColumns — framework; API 1+ (0 +, 0 *, 0 ~, 0 -)

## MediaStore.PickerMediaColumns — framework; API 33+ (0 +, 0 *, 0 ~, 0 -)

## MediaStore.Video — framework; API 1+ (2 +, 0 *, 0 ~, 0 -)

```
+ Video()  [API 1+]
+ query(ContentResolver, Uri, String[]): Cursor [static]  [API 1+, deprecated in 29]
```

## MediaStore.Video.Media — framework; API 1+ (3 +, 0 *, 0 ~, 0 -)

```
+ EXTERNAL_CONTENT_URI [field]  [API 1+]
+ INTERNAL_CONTENT_URI [field]  [API 1+]
+ Media()  [API 1+]
+ getContentUri(String): Uri [static]  [API 1+]
+ getContentUri(String, long): Uri [static]  [API 30+]
```

## MediaStore.Video.Thumbnails — framework; API 5+, deprecated in 29 (7 +, 0 *, 0 ~, 0 -)

```
+ EXTERNAL_CONTENT_URI [field]  [API 5+, deprecated in 29]
+ INTERNAL_CONTENT_URI [field]  [API 5+, deprecated in 29]
+ Thumbnails()  [API 5+, deprecated in 29]
+ cancelThumbnailRequest(ContentResolver, long): void [static]  [API 5+, deprecated in 29]
+ cancelThumbnailRequest(ContentResolver, long, long): void [static]  [API 8+, deprecated in 29]
+ getContentUri(String): Uri [static]  [API 5+, deprecated in 29]
+ getKindSize(int): Size [static]  [API 30+, deprecated in 30]
+ getThumbnail(ContentResolver, long, int, BitmapFactory.Options): Bitmap [static]  [API 5+, deprecated in 29]
+ getThumbnail(ContentResolver, long, long, int, BitmapFactory.Options): Bitmap [static]  [API 8+, deprecated in 29]
```

## MediaStore.Video.VideoColumns — framework; API 1+ (0 +, 0 *, 0 ~, 0 -)

## OpenableColumns — framework; API 1+ (0 +, 0 *, 0 ~, 0 -)

## SearchRecentSuggestions — framework; API 1+ (4 +, 0 *, 0 ~, 0 -)

```
+ QUERIES_PROJECTION_1LINE [field]  [API 1+]
+ QUERIES_PROJECTION_2LINE [field]  [API 1+]
+ SearchRecentSuggestions(Context, String, int)  [API 1+]
+ clearHistory(): void  [API 1+]
+ saveRecentQuery(String, String): void  [API 1+]
+ truncateHistory(ContentResolver, int): void  [API 1+]
```

## Settings — framework; API 1+ (2 +, 0 *, 0 ~, 0 -)

```
+ Settings()  [API 1+]
+ canDrawOverlays(Context): boolean [static]  [API 23+]
```

## Settings.Global — framework; API 17+ (13 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 17+]
+ Global()  [API 17+]
+ getFloat(ContentResolver, String): float [static]  [API 17+]
+ getFloat(ContentResolver, String, float): float [static]  [API 17+]
+ getInt(ContentResolver, String): int [static]  [API 17+]
+ getInt(ContentResolver, String, int): int [static]  [API 17+]
+ getLong(ContentResolver, String): long [static]  [API 17+]
+ getLong(ContentResolver, String, long): long [static]  [API 17+]
+ getString(ContentResolver, String): String [static]  [API 17+]
+ getUriFor(String): Uri [static]  [API 17+]
+ putFloat(ContentResolver, String, float): boolean [static]  [API 17+]
+ putInt(ContentResolver, String, int): boolean [static]  [API 17+]
+ putLong(ContentResolver, String, long): boolean [static]  [API 17+]
+ putString(ContentResolver, String, String): boolean [static]  [API 17+]
```

## Settings.NameValueTable — framework; API 1+ (3 +, 0 *, 0 ~, 0 -)

```
+ NameValueTable()  [API 1+]
+ getUriFor(Uri, String): Uri [static]  [API 1+]
+ putString(ContentResolver, Uri, String, String): boolean [static]  [API 1+]
```

## Settings.Panel — declaration; API 29+ (0 +, 0 *, 0 ~, 0 -)

## Settings.Secure — framework; API 3+ (14 +, 0 *, 1 ~, 0 -)

```
+ CONTENT_URI [field]  [API 3+]
+ Secure()  [API 3+]
+ getFloat(ContentResolver, String): float [static]  [API 3+]
+ getFloat(ContentResolver, String, float): float [static]  [API 3+]
+ getInt(ContentResolver, String): int [static]  [API 3+]
+ getInt(ContentResolver, String, int): int [static]  [API 3+]
+ getLong(ContentResolver, String): long [static]  [API 3+]
+ getLong(ContentResolver, String, long): long [static]  [API 3+]
+ getString(ContentResolver, String): String [static]  [API 3+]
+ getUriFor(String): Uri [static]  [API 3+]
+ isLocationProviderEnabled(ContentResolver, String): boolean [static]  [API 8+, deprecated in 19]
+ putFloat(ContentResolver, String, float): boolean [static]  [API 3+]
+ putInt(ContentResolver, String, int): boolean [static]  [API 3+]
+ putLong(ContentResolver, String, long): boolean [static]  [API 3+]
+ putString(ContentResolver, String, String): boolean [static]  [API 3+]
~ setLocationProviderEnabled(ContentResolver, String, boolean): void [static]  [API 8+, deprecated in 19]
```

## Settings.SettingNotFoundException — framework; API 1+ (1 +, 0 *, 0 ~, 0 -)

```
+ SettingNotFoundException(String)  [API 1+]
```

## Settings.System — framework; API 1+ (17 +, 0 *, 1 ~, 0 -)

```
+ CONTENT_URI [field]  [API 1+]
+ DEFAULT_ALARM_ALERT_URI [field]  [API 5+]
+ DEFAULT_NOTIFICATION_URI [field]  [API 1+]
+ DEFAULT_RINGTONE_URI [field]  [API 1+]
+ System()  [API 1+]
+ canWrite(Context): boolean [static]  [API 23+]
+ getConfiguration(ContentResolver, Configuration): void [static]  [API 1+]
+ getFloat(ContentResolver, String): float [static]  [API 1+]
+ getFloat(ContentResolver, String, float): float [static]  [API 1+]
+ getInt(ContentResolver, String): int [static]  [API 1+]
+ getInt(ContentResolver, String, int): int [static]  [API 1+]
+ getLong(ContentResolver, String): long [static]  [API 3+]
+ getLong(ContentResolver, String, long): long [static]  [API 3+]
+ getShowGTalkServiceStatus(ContentResolver): boolean [static]  [API 1+, deprecated in 17]
+ getString(ContentResolver, String): String [static]  [API 1+]
+ getUriFor(String): Uri [static]  [API 1+]
+ putConfiguration(ContentResolver, Configuration): boolean [static]  [API 1+]
+ putFloat(ContentResolver, String, float): boolean [static]  [API 1+]
+ putInt(ContentResolver, String, int): boolean [static]  [API 1+]
+ putLong(ContentResolver, String, long): boolean [static]  [API 3+]
+ putString(ContentResolver, String, String): boolean [static]  [API 1+]
~ setShowGTalkServiceStatus(ContentResolver, boolean): void [static]  [API 1+, deprecated in 17]
```

## SettingsSlicesContract — framework; API 28+ (0 +, 0 *, 0 ~, 0 -)

```
+ BASE_URI [field]  [API 28+]
```

## SimPhonebookContract — framework; API 31+ (0 +, 0 *, 0 ~, 0 -)

```
+ AUTHORITY_URI [field]  [API 31+]
```

## SimPhonebookContract.ElementaryFiles — framework; API 31+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 31+]
+ getItemUri(int, int): Uri [static]  [API 31+]
```

## SimPhonebookContract.SimRecords — framework; API 31+ (3 +, 0 *, 0 ~, 0 -)

```
+ getContentUri(int, int): Uri [static]  [API 31+]
+ getEncodedNameLength(ContentResolver, String): int [static]  [API 31+]
+ getItemUri(int, int, int): Uri [static]  [API 31+]
```

## SyncStateContract — framework; API 5+ (1 +, 0 *, 0 ~, 0 -)

```
+ SyncStateContract()  [API 5+]
```

## SyncStateContract.Columns — framework; API 5+ (0 +, 0 *, 0 ~, 0 -)

## SyncStateContract.Constants — framework; API 5+ (1 +, 0 *, 0 ~, 0 -)

```
+ Constants()  [API 5+]
```

## SyncStateContract.Helpers — framework; API 5+ (8 +, 0 *, 0 ~, 0 -)

```
+ Helpers()  [API 5+]
+ get(ContentProviderClient, Uri, Account): byte[] [static]  [API 5+]
+ getWithUri(ContentProviderClient, Uri, Account): Pair [static]  [API 5+]
+ insert(ContentProviderClient, Uri, Account, byte[]): Uri [static]  [API 5+]
+ newSetOperation(Uri, Account, byte[]): ContentProviderOperation [static]  [API 5+]
+ newUpdateOperation(Uri, byte[]): ContentProviderOperation [static]  [API 5+]
+ set(ContentProviderClient, Uri, Account, byte[]): void [static]  [API 5+]
+ update(ContentProviderClient, Uri, byte[]): void [static]  [API 5+]
```

## Telephony — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

## Telephony.BaseMmsColumns — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

## Telephony.CanonicalAddressesColumns — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

## Telephony.CarrierId — framework; API 28+ (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 28+]
+ getSpecificCarrierIdUriForSubscriptionId(int): Uri [static]  [API 29+]
+ getUriForSubscriptionId(int): Uri [static]  [API 28+]
```

## Telephony.Carriers — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
+ SIM_APN_URI [field]  [API 29+]
```

## Telephony.Mms — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
+ REPORT_REQUEST_URI [field]  [API 19+]
+ REPORT_STATUS_URI [field]  [API 19+]
```

## Telephony.Mms.Addr — framework; API 19+ (1 +, 0 *, 0 ~, 0 -)

```
+ getAddrUriForMessage(String): Uri [static]  [API 30+]
```

## Telephony.Mms.Draft — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.Mms.Inbox — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.Mms.Intents — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

## Telephony.Mms.Outbox — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.Mms.Part — framework; API 19+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 29+]
+ getPartUriForMessage(String): Uri [static]  [API 30+]
```

## Telephony.Mms.Rate — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.Mms.Sent — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.MmsSms — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_CONVERSATIONS_URI [field]  [API 19+]
+ CONTENT_DRAFT_URI [field]  [API 19+]
+ CONTENT_FILTER_BYPHONE_URI [field]  [API 19+]
+ CONTENT_LOCKED_URI [field]  [API 19+]
+ CONTENT_UNDELIVERED_URI [field]  [API 19+]
+ CONTENT_URI [field]  [API 19+]
+ SEARCH_URI [field]  [API 19+]
```

## Telephony.MmsSms.PendingMessages — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.ServiceStateTable — framework; API 26+ (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 26+]
+ getUriForSubscriptionId(int): Uri [static]  [API 26+]
+ getUriForSubscriptionIdAndField(int, String): Uri [static]  [API 26+]
```

## Telephony.Sms — framework; API 19+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
+ getDefaultSmsPackage(Context): String [static]  [API 19+]
```

## Telephony.Sms.Conversations — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.Sms.Draft — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.Sms.Inbox — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.Sms.Intents — framework; API 19+ (1 +, 0 *, 0 ~, 0 -)

```
+ getMessagesFromIntent(Intent): SmsMessage[] [static]  [API 19+]
```

## Telephony.Sms.Outbox — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.Sms.Sent — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
```

## Telephony.TextBasedSmsColumns — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

## Telephony.Threads — framework; API 19+ (2 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 19+]
+ OBSOLETE_THREADS_URI [field]  [API 19+]
+ getOrCreateThreadId(Context, Set): long [static]  [API 23+]
+ getOrCreateThreadId(Context, String): long [static]  [API 23+]
```

## Telephony.ThreadsColumns — framework; API 19+ (0 +, 0 *, 0 ~, 0 -)

## UserDictionary — framework; API 3+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 3+]
+ UserDictionary()  [API 3+]
```

## UserDictionary.Words — framework; API 3+ (3 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 3+]
+ Words()  [API 3+]
+ addWord(Context, String, int, String, Locale): void [static]  [API 16+]
+ addWord(Context, String, int, int): void [static]  [API 3+, deprecated in 16]
```

## VoicemailContract — framework; API 14+ (0 +, 0 *, 0 ~, 0 -)

## VoicemailContract.Status — framework; API 14+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ buildSourceUri(String): Uri [static]  [API 14+]
```

## VoicemailContract.Voicemails — framework; API 14+ (1 +, 0 *, 0 ~, 0 -)

```
+ CONTENT_URI [field]  [API 14+]
+ buildSourceUri(String): Uri [static]  [API 14+]
```

