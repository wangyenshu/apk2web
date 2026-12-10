# android.preference

`+` implemented, `*` derived from the declaration (a data class or builder: stores and returns values), `~` empty or constant body, `-` missing (a stub that logs and returns a default). "declaration": the class is declared from the SDK (runtime/framework-gen). Constants are not listed. See [API.md](../API.md).

## CheckBoxPreference — framework; API 1+, deprecated in 29 (15 +, 0 *, 0 ~, 0 -)

```
+ CheckBoxPreference(Context)  [API 1+, deprecated in 29]
+ CheckBoxPreference(Context, AttributeSet)  [API 1+, deprecated in 29]
+ CheckBoxPreference(Context, AttributeSet, int)  [API 1+, deprecated in 29]
+ CheckBoxPreference(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
+ getDisableDependentsState(): boolean  [API 1-13, removed in 14]
+ getSummaryOff(): CharSequence  [API 1-13, removed in 14]
+ getSummaryOn(): CharSequence  [API 1-13, removed in 14]
+ isChecked(): boolean  [API 1-13, removed in 14]
+ onBindView(View): void  [API 1+]
+ setChecked(boolean): void  [API 1-13, removed in 14]
+ setDisableDependentsState(boolean): void  [API 1-13, removed in 14]
+ setSummaryOff(CharSequence): void  [API 1-13, removed in 14]
+ setSummaryOff(int): void  [API 1-13, removed in 14]
+ setSummaryOn(CharSequence): void  [API 1-13, removed in 14]
+ setSummaryOn(int): void  [API 1-13, removed in 14]
```

## DialogPreference — framework; API 1+, deprecated in 29 (33 +, 0 *, 0 ~, 0 -)

```
+ DialogPreference(Context)  [API 21+, deprecated in 29]
+ DialogPreference(Context, AttributeSet)  [API 1+, deprecated in 29]
+ DialogPreference(Context, AttributeSet, int)  [API 1+, deprecated in 29]
+ DialogPreference(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
+ getDialog(): Dialog  [API 3+, deprecated in 29]
+ getDialogIcon(): Drawable  [API 1+, deprecated in 29]
+ getDialogLayoutResource(): int  [API 1+, deprecated in 29]
+ getDialogMessage(): CharSequence  [API 1+, deprecated in 29]
+ getDialogTitle(): CharSequence  [API 1+, deprecated in 29]
+ getNegativeButtonText(): CharSequence  [API 1+, deprecated in 29]
+ getPositiveButtonText(): CharSequence  [API 1+, deprecated in 29]
+ onActivityDestroy(): void  [API 1+]
+ onBindDialogView(View): void  [API 1+, deprecated in 29]
+ onClick(): void  [API 1+]
+ onClick(DialogInterface, int): void  [API 1+]
+ onCreateDialogView(): View  [API 1+, deprecated in 29]
+ onDialogClosed(boolean): void  [API 1+, deprecated in 29]
+ onDismiss(DialogInterface): void  [API 1+]
+ onPrepareDialogBuilder(AlertDialog.Builder): void  [API 1+, deprecated in 29]
+ onRestoreInstanceState(Parcelable): void  [API 1+]
+ onSaveInstanceState(): Parcelable  [API 1+]
+ setDialogIcon(Drawable): void  [API 1+, deprecated in 29]
+ setDialogIcon(int): void  [API 1+, deprecated in 29]
+ setDialogLayoutResource(int): void  [API 1+, deprecated in 29]
+ setDialogMessage(CharSequence): void  [API 1+, deprecated in 29]
+ setDialogMessage(int): void  [API 1+, deprecated in 29]
+ setDialogTitle(CharSequence): void  [API 1+, deprecated in 29]
+ setDialogTitle(int): void  [API 1+, deprecated in 29]
+ setNegativeButtonText(CharSequence): void  [API 1+, deprecated in 29]
+ setNegativeButtonText(int): void  [API 1+, deprecated in 29]
+ setPositiveButtonText(CharSequence): void  [API 1+, deprecated in 29]
+ setPositiveButtonText(int): void  [API 1+, deprecated in 29]
+ showDialog(Bundle): void  [API 1+, deprecated in 29]
```

## EditTextPreference — framework; API 1+, deprecated in 29 (16 +, 0 *, 0 ~, 0 -)

```
+ EditTextPreference(Context)  [API 1+, deprecated in 29]
+ EditTextPreference(Context, AttributeSet)  [API 1+, deprecated in 29]
+ EditTextPreference(Context, AttributeSet, int)  [API 1+, deprecated in 29]
+ EditTextPreference(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
+ getEditText(): EditText  [API 1+, deprecated in 29]
+ getText(): String  [API 1+, deprecated in 29]
+ onAddEditTextToDialogView(View, EditText): void  [API 1+, deprecated in 29]
+ onBindDialogView(View): void  [API 1+]
+ onDialogClosed(boolean): void  [API 1+]
+ onGetDefaultValue(TypedArray, int): Object  [API 1+]
+ onRestoreInstanceState(Parcelable): void  [API 1+]
+ onSaveInstanceState(): Parcelable  [API 1+]
+ onSetInitialValue(boolean, Object): void  [API 1+]
+ setText(String): void  [API 1+, deprecated in 29]
+ shouldDisableDependents(): boolean  [API 1+]
+ showDialog(Bundle): void  [API 1+]
```

## ListPreference — framework; API 1+, deprecated in 29 (23 +, 0 *, 0 ~, 0 -)

```
+ ListPreference(Context)  [API 1+, deprecated in 29]
+ ListPreference(Context, AttributeSet)  [API 1+, deprecated in 29]
+ ListPreference(Context, AttributeSet, int)  [API 21+, deprecated in 29]
+ ListPreference(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
+ findIndexOfValue(String): int  [API 1+, deprecated in 29]
+ getEntries(): CharSequence[]  [API 1+, deprecated in 29]
+ getEntry(): CharSequence  [API 1+, deprecated in 29]
+ getEntryValues(): CharSequence[]  [API 1+, deprecated in 29]
+ getSummary(): CharSequence  [API 1+]
+ getValue(): String  [API 1+, deprecated in 29]
+ onDialogClosed(boolean): void  [API 1+]
+ onGetDefaultValue(TypedArray, int): Object  [API 1+]
+ onPrepareDialogBuilder(AlertDialog.Builder): void  [API 1+]
+ onRestoreInstanceState(Parcelable): void  [API 1+]
+ onSaveInstanceState(): Parcelable  [API 1+]
+ onSetInitialValue(boolean, Object): void  [API 1+]
+ setEntries(CharSequence[]): void  [API 1+, deprecated in 29]
+ setEntries(int): void  [API 1+, deprecated in 29]
+ setEntryValues(CharSequence[]): void  [API 1+, deprecated in 29]
+ setEntryValues(int): void  [API 1+, deprecated in 29]
+ setSummary(CharSequence): void  [API 1+]
+ setValue(String): void  [API 1+, deprecated in 29]
+ setValueIndex(int): void  [API 1+, deprecated in 29]
```

## MultiSelectListPreference — framework; API 11+, deprecated in 29 (18 +, 0 *, 0 ~, 0 -)

```
+ MultiSelectListPreference(Context)  [API 11+, deprecated in 29]
+ MultiSelectListPreference(Context, AttributeSet)  [API 11+, deprecated in 29]
+ MultiSelectListPreference(Context, AttributeSet, int)  [API 21+, deprecated in 29]
+ MultiSelectListPreference(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
+ findIndexOfValue(String): int  [API 11+, deprecated in 29]
+ getEntries(): CharSequence[]  [API 11+, deprecated in 29]
+ getEntryValues(): CharSequence[]  [API 11+, deprecated in 29]
+ getValues(): Set  [API 11+, deprecated in 29]
+ onDialogClosed(boolean): void  [API 11+]
+ onGetDefaultValue(TypedArray, int): Object  [API 11+]
+ onPrepareDialogBuilder(AlertDialog.Builder): void  [API 11+]
+ onSaveInstanceState(): Parcelable  [API 11+]
+ onSetInitialValue(boolean, Object): void  [API 11+]
+ setEntries(CharSequence[]): void  [API 11+, deprecated in 29]
+ setEntries(int): void  [API 11+, deprecated in 29]
+ setEntryValues(CharSequence[]): void  [API 11+, deprecated in 29]
+ setEntryValues(int): void  [API 11+, deprecated in 29]
+ setValues(Set): void  [API 11+, deprecated in 29]
```

## Preference — framework; API 1+, deprecated in 29 (94 +, 0 *, 0 ~, 0 -)

```
+ Preference(Context)  [API 1+, deprecated in 29]
+ Preference(Context, AttributeSet)  [API 1+, deprecated in 29]
+ Preference(Context, AttributeSet, int)  [API 1+, deprecated in 29]
+ Preference(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
+ callChangeListener(Object): boolean  [API 1+, deprecated in 29]
+ compareTo(Preference): int  [API 1+, deprecated in 29]
+ findPreferenceInHierarchy(String): Preference  [API 1+, deprecated in 29]
+ getContext(): Context  [API 1+, deprecated in 29]
+ getDependency(): String  [API 1+, deprecated in 29]
+ getEditor(): SharedPreferences.Editor  [API 1+, deprecated in 29]
+ getExtras(): Bundle  [API 11+, deprecated in 29]
+ getFragment(): String  [API 11+, deprecated in 29]
+ getIcon(): Drawable  [API 11+, deprecated in 29]
+ getIntent(): Intent  [API 1+, deprecated in 29]
+ getKey(): String  [API 1+, deprecated in 29]
+ getLayoutResource(): int  [API 1+, deprecated in 29]
+ getOnPreferenceChangeListener(): Preference.OnPreferenceChangeListener  [API 1+, deprecated in 29]
+ getOnPreferenceClickListener(): Preference.OnPreferenceClickListener  [API 1+, deprecated in 29]
+ getOrder(): int  [API 1+, deprecated in 29]
+ getParent(): PreferenceGroup  [API 26+, deprecated in 29]
+ getPersistedBoolean(boolean): boolean  [API 1+, deprecated in 29]
+ getPersistedFloat(float): float  [API 1+, deprecated in 29]
+ getPersistedInt(int): int  [API 1+, deprecated in 29]
+ getPersistedLong(long): long  [API 1+, deprecated in 29]
+ getPersistedString(String): String  [API 1+, deprecated in 29]
+ getPersistedStringSet(Set): Set  [API 24+, deprecated in 29]
+ getPreferenceDataStore(): PreferenceDataStore  [API 26+, deprecated in 29]
+ getPreferenceManager(): PreferenceManager  [API 1+, deprecated in 29]
+ getSharedPreferences(): SharedPreferences  [API 1+, deprecated in 29]
+ getShouldDisableView(): boolean  [API 1+, deprecated in 29]
+ getSummary(): CharSequence  [API 1+, deprecated in 29]
+ getTitle(): CharSequence  [API 1+, deprecated in 29]
+ getTitleRes(): int  [API 14+, deprecated in 29]
+ getView(View, ViewGroup): View  [API 1+, deprecated in 29]
+ getWidgetLayoutResource(): int  [API 1+, deprecated in 29]
+ hasKey(): boolean  [API 1+, deprecated in 29]
+ isEnabled(): boolean  [API 1+, deprecated in 29]
+ isIconSpaceReserved(): boolean  [API 26+, deprecated in 29]
+ isPersistent(): boolean  [API 1+, deprecated in 29]
+ isRecycleEnabled(): boolean  [API 26+, deprecated in 29]
+ isSelectable(): boolean  [API 1+, deprecated in 29]
+ isSingleLineTitle(): boolean  [API 26+, deprecated in 29]
+ notifyChanged(): void  [API 1+, deprecated in 29]
+ notifyDependencyChange(boolean): void  [API 1+, deprecated in 29]
+ notifyHierarchyChanged(): void  [API 1+, deprecated in 29]
+ onAttachedToActivity(): void  [API 1+, deprecated in 29]
+ onAttachedToHierarchy(PreferenceManager): void  [API 1+, deprecated in 29]
+ onBindView(View): void  [API 1+, deprecated in 29]
+ onClick(): void  [API 1+, deprecated in 29]
+ onCreateView(ViewGroup): View  [API 1+, deprecated in 29]
+ onDependencyChanged(Preference, boolean): void  [API 1+, deprecated in 29]
+ onGetDefaultValue(TypedArray, int): Object  [API 1+, deprecated in 29]
+ onParentChanged(Preference, boolean): void  [API 19+, deprecated in 29]
+ onPrepareForRemoval(): void  [API 1+, deprecated in 29]
+ onRestoreInstanceState(Parcelable): void  [API 1+, deprecated in 29]
+ onSaveInstanceState(): Parcelable  [API 1+, deprecated in 29]
+ onSetInitialValue(boolean, Object): void  [API 1+, deprecated in 29]
+ peekExtras(): Bundle  [API 11+, deprecated in 29]
+ persistBoolean(boolean): boolean  [API 1+, deprecated in 29]
+ persistFloat(float): boolean  [API 1+, deprecated in 29]
+ persistInt(int): boolean  [API 1+, deprecated in 29]
+ persistLong(long): boolean  [API 1+, deprecated in 29]
+ persistString(String): boolean  [API 1+, deprecated in 29]
+ persistStringSet(Set): boolean  [API 24+, deprecated in 29]
+ restoreHierarchyState(Bundle): void  [API 1+, deprecated in 29]
+ saveHierarchyState(Bundle): void  [API 1+, deprecated in 29]
+ setDefaultValue(Object): void  [API 1+, deprecated in 29]
+ setDependency(String): void  [API 1+, deprecated in 29]
+ setEnabled(boolean): void  [API 1+, deprecated in 29]
+ setFragment(String): void  [API 11+, deprecated in 29]
+ setIcon(Drawable): void  [API 11+, deprecated in 29]
+ setIcon(int): void  [API 11+, deprecated in 29]
+ setIconSpaceReserved(boolean): void  [API 26+, deprecated in 29]
+ setIntent(Intent): void  [API 1+, deprecated in 29]
+ setKey(String): void  [API 1+, deprecated in 29]
+ setLayoutResource(int): void  [API 1+, deprecated in 29]
+ setOnPreferenceChangeListener(Preference.OnPreferenceChangeListener): void  [API 1+, deprecated in 29]
+ setOnPreferenceClickListener(Preference.OnPreferenceClickListener): void  [API 1+, deprecated in 29]
+ setOrder(int): void  [API 1+, deprecated in 29]
+ setPersistent(boolean): void  [API 1+, deprecated in 29]
+ setPreferenceDataStore(PreferenceDataStore): void  [API 26+, deprecated in 29]
+ setRecycleEnabled(boolean): void  [API 26+, deprecated in 29]
+ setSelectable(boolean): void  [API 1+, deprecated in 29]
+ setShouldDisableView(boolean): void  [API 1+, deprecated in 29]
+ setSingleLineTitle(boolean): void  [API 26+, deprecated in 29]
+ setSummary(CharSequence): void  [API 1+, deprecated in 29]
+ setSummary(int): void  [API 1+, deprecated in 29]
+ setTitle(CharSequence): void  [API 1+, deprecated in 29]
+ setTitle(int): void  [API 1+, deprecated in 29]
+ setWidgetLayoutResource(int): void  [API 1+, deprecated in 29]
+ shouldCommit(): boolean  [API 1+, deprecated in 29]
+ shouldDisableDependents(): boolean  [API 1+, deprecated in 29]
+ shouldPersist(): boolean  [API 1+, deprecated in 29]
+ toString(): String  [API 1+]
```

## Preference.BaseSavedState — framework; API 1+, deprecated in 29 (2 +, 0 *, 0 ~, 0 -)

```
+ BaseSavedState(Parcel)  [API 1+, deprecated in 29]
+ BaseSavedState(Parcelable)  [API 1+, deprecated in 29]
+ CREATOR [field]  [API 1+, deprecated in 29]
```

## Preference.OnPreferenceChangeListener — framework; API 1+, deprecated in 29 (1 +, 0 *, 0 ~, 0 -)

```
+ onPreferenceChange(Preference, Object): boolean  [API 1+, deprecated in 29]
```

## Preference.OnPreferenceClickListener — framework; API 1+, deprecated in 29 (1 +, 0 *, 0 ~, 0 -)

```
+ onPreferenceClick(Preference): boolean  [API 1+, deprecated in 29]
```

## PreferenceActivity — framework; API 1+, deprecated in 29 (42 +, 0 *, 0 ~, 0 -)

```
+ PreferenceActivity()  [API 1+, deprecated in 29]
+ addPreferencesFromIntent(Intent): void  [API 1+, deprecated in 15]
+ addPreferencesFromResource(int): void  [API 1+, deprecated in 15]
+ findPreference(CharSequence): Preference  [API 1+, deprecated in 15]
+ finishPreferencePanel(Fragment, int, Intent): void  [API 11+, deprecated in 29]
+ getPreferenceManager(): PreferenceManager  [API 1+, deprecated in 15]
+ getPreferenceScreen(): PreferenceScreen  [API 1+, deprecated in 15]
+ hasHeaders(): boolean  [API 11+, deprecated in 29]
+ invalidateHeaders(): void  [API 11+, deprecated in 29]
+ isMultiPane(): boolean  [API 11+, deprecated in 29]
+ isValidFragment(String): boolean  [API 19+, deprecated in 29]
+ loadHeadersFromResource(int, List): void  [API 11+, deprecated in 29]
+ onActivityResult(int, int, Intent): void  [API 1+]
+ onBackPressed(): void  [API 1+]
+ onBuildHeaders(List): void  [API 11+, deprecated in 29]
+ onBuildStartFragmentIntent(String, Bundle, int, int): Intent  [API 14+, deprecated in 29]
+ onContentChanged(): void  [API 1+]
+ onCreate(Bundle): void  [API 1+]
+ onDestroy(): void  [API 1+]
+ onGetInitialHeader(): PreferenceActivity.Header  [API 11+, deprecated in 29]
+ onGetNewHeader(): PreferenceActivity.Header  [API 11+, deprecated in 29]
+ onHeaderClick(PreferenceActivity.Header, int): void  [API 11+, deprecated in 29]
+ onIsHidingHeaders(): boolean  [API 11+, deprecated in 29]
+ onIsMultiPane(): boolean  [API 11+, deprecated in 29]
+ onListItemClick(ListView, View, int, long): void  [API 1+]
+ onNewIntent(Intent): void  [API 1+]
+ onOptionsItemSelected(MenuItem): boolean  [API 1+]
+ onPreferenceStartFragment(PreferenceFragment, Preference): boolean  [API 1+]
+ onPreferenceTreeClick(PreferenceScreen, Preference): boolean  [API 1+, deprecated in 15]
+ onRestoreInstanceState(Bundle): void  [API 1+]
+ onSaveInstanceState(Bundle): void  [API 1+]
+ onStop(): void  [API 1+]
+ setListFooter(View): void  [API 11+, deprecated in 29]
+ setParentTitle(CharSequence, CharSequence, View.OnClickListener): void  [API 11+, deprecated in 29]
+ setPreferenceScreen(PreferenceScreen): void  [API 1+, deprecated in 15]
+ showBreadCrumbs(CharSequence, CharSequence): void  [API 11+, deprecated in 29]
+ startPreferenceFragment(Fragment, boolean): void  [API 11+, deprecated in 29]
+ startPreferencePanel(String, Bundle, int, CharSequence, Fragment, int): void  [API 11+, deprecated in 29]
+ startWithFragment(String, Bundle, Fragment, int): void  [API 11+, deprecated in 29]
+ startWithFragment(String, Bundle, Fragment, int, int, int): void  [API 14+, deprecated in 29]
+ switchToHeader(PreferenceActivity.Header): void  [API 11+, deprecated in 29]
+ switchToHeader(String, Bundle): void  [API 11+, deprecated in 29]
```

## PreferenceActivity.Header — framework; API 11+, deprecated in 29 (7 +, 0 *, 1 ~, 0 -)

```
+ CREATOR [field]  [API 11+, deprecated in 29]
+ Header()  [API 11+, deprecated in 29]
+ breadCrumbShortTitle [field]  [API 11+, deprecated in 29]
+ breadCrumbShortTitleRes [field]  [API 11+, deprecated in 29]
+ breadCrumbTitle [field]  [API 11+, deprecated in 29]
+ breadCrumbTitleRes [field]  [API 11+, deprecated in 29]
~ describeContents(): int  [API 11+]
+ extras [field]  [API 11+, deprecated in 29]
+ fragment [field]  [API 11+, deprecated in 29]
+ fragmentArguments [field]  [API 11+, deprecated in 29]
+ getBreadCrumbShortTitle(Resources): CharSequence  [API 11+, deprecated in 29]
+ getBreadCrumbTitle(Resources): CharSequence  [API 11+, deprecated in 29]
+ getSummary(Resources): CharSequence  [API 11+, deprecated in 29]
+ getTitle(Resources): CharSequence  [API 11+, deprecated in 29]
+ iconRes [field]  [API 11+, deprecated in 29]
+ id [field]  [API 11+, deprecated in 29]
+ intent [field]  [API 11+, deprecated in 29]
+ readFromParcel(Parcel): void  [API 11+, deprecated in 29]
+ summary [field]  [API 11+, deprecated in 29]
+ summaryRes [field]  [API 11+, deprecated in 29]
+ title [field]  [API 11+, deprecated in 29]
+ titleRes [field]  [API 11+, deprecated in 29]
+ writeToParcel(Parcel, int): void  [API 11+]
```

## PreferenceCategory — framework; API 1+, deprecated in 29 (6 +, 0 *, 1 ~, 0 -)

```
+ PreferenceCategory(Context)  [API 1+, deprecated in 29]
+ PreferenceCategory(Context, AttributeSet)  [API 1+, deprecated in 29]
+ PreferenceCategory(Context, AttributeSet, int)  [API 1+, deprecated in 29]
+ PreferenceCategory(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
~ isEnabled(): boolean  [API 1+]
+ onPrepareAddPreference(Preference): boolean  [API 1+]
+ shouldDisableDependents(): boolean  [API 1+]
```

## PreferenceDataStore — framework; API 26+, deprecated in 29 (6 +, 0 *, 6 ~, 0 -)

```
+ getBoolean(String, boolean): boolean  [API 26+, deprecated in 29]
+ getFloat(String, float): float  [API 26+, deprecated in 29]
+ getInt(String, int): int  [API 26+, deprecated in 29]
+ getLong(String, long): long  [API 26+, deprecated in 29]
+ getString(String, String): String  [API 26+, deprecated in 29]
+ getStringSet(String, Set): Set  [API 26+, deprecated in 29]
~ putBoolean(String, boolean): void  [API 26+, deprecated in 29]
~ putFloat(String, float): void  [API 26+, deprecated in 29]
~ putInt(String, int): void  [API 26+, deprecated in 29]
~ putLong(String, long): void  [API 26+, deprecated in 29]
~ putString(String, String): void  [API 26+, deprecated in 29]
~ putStringSet(String, Set): void  [API 26+, deprecated in 29]
```

## PreferenceFragment — framework; API 11+, deprecated in 28 (18 +, 0 *, 0 ~, 0 -)

```
+ PreferenceFragment()  [API 11+, deprecated in 29]
+ addPreferencesFromIntent(Intent): void  [API 11+, deprecated in 29]
+ addPreferencesFromResource(int): void  [API 11+, deprecated in 29]
+ findPreference(CharSequence): Preference  [API 11+, deprecated in 29]
+ getPreferenceManager(): PreferenceManager  [API 11+, deprecated in 29]
+ getPreferenceScreen(): PreferenceScreen  [API 11+, deprecated in 29]
+ onActivityCreated(Bundle): void  [API 11+]
+ onActivityResult(int, int, Intent): void  [API 11+]
+ onCreate(Bundle): void  [API 11+]
+ onCreateView(LayoutInflater, ViewGroup, Bundle): View  [API 11+]
+ onDestroy(): void  [API 11+]
+ onDestroyView(): void  [API 11+]
+ onPreferenceTreeClick(PreferenceScreen, Preference): boolean  [API 11+, deprecated in 29]
+ onSaveInstanceState(Bundle): void  [API 11+]
+ onStart(): void  [API 11+]
+ onStop(): void  [API 11+]
+ onViewCreated(View, Bundle): void  [API 11+]
+ setPreferenceScreen(PreferenceScreen): void  [API 11+, deprecated in 29]
```

## PreferenceFragment.OnPreferenceStartFragmentCallback — framework; API 11+, deprecated in 28 (1 +, 0 *, 0 ~, 0 -)

```
+ onPreferenceStartFragment(PreferenceFragment, Preference): boolean  [API 11+, deprecated in 29]
```

## PreferenceGroup — framework; API 1+, deprecated in 29 (18 +, 0 *, 1 ~, 0 -)

```
+ PreferenceGroup(Context, AttributeSet)  [API 1+, deprecated in 29]
+ PreferenceGroup(Context, AttributeSet, int)  [API 1+, deprecated in 29]
+ PreferenceGroup(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
+ addItemFromInflater(Preference): void  [API 1+, deprecated in 29]
+ addPreference(Preference): boolean  [API 1+, deprecated in 29]
+ dispatchRestoreInstanceState(Bundle): void  [API 1+, deprecated in 29]
+ dispatchSaveInstanceState(Bundle): void  [API 1+, deprecated in 29]
+ findPreference(CharSequence): Preference  [API 1+, deprecated in 29]
+ getPreference(int): Preference  [API 1+, deprecated in 29]
+ getPreferenceCount(): int  [API 1+, deprecated in 29]
~ isOnSameScreenAsChildren(): boolean  [API 1+, deprecated in 29]
+ isOrderingAsAdded(): boolean  [API 1+, deprecated in 29]
+ notifyDependencyChange(boolean): void  [API 1+]
+ onAttachedToActivity(): void  [API 1+]
+ onPrepareAddPreference(Preference): boolean  [API 1+, deprecated in 29]
+ onPrepareForRemoval(): void  [API 1+]
+ removeAll(): void  [API 1+, deprecated in 29]
+ removePreference(Preference): boolean  [API 1+, deprecated in 29]
+ setOrderingAsAdded(boolean): void  [API 1+, deprecated in 29]
```

## PreferenceManager — framework; API 1+, deprecated in 29 (17 +, 0 *, 0 ~, 0 -)

```
+ createPreferenceScreen(Context): PreferenceScreen  [API 1+, deprecated in 29]
+ findPreference(CharSequence): Preference  [API 1+, deprecated in 29]
+ getDefaultSharedPreferences(Context): SharedPreferences [static]  [API 1+, deprecated in 29]
+ getDefaultSharedPreferencesName(Context): String [static]  [API 24+, deprecated in 29]
+ getPreferenceDataStore(): PreferenceDataStore  [API 26+, deprecated in 29]
+ getSharedPreferences(): SharedPreferences  [API 1+, deprecated in 29]
+ getSharedPreferencesMode(): int  [API 1+, deprecated in 29]
+ getSharedPreferencesName(): String  [API 1+, deprecated in 29]
+ isStorageDefault(): boolean  [API 24+, deprecated in 29]
+ isStorageDeviceProtected(): boolean  [API 24+, deprecated in 29]
+ setDefaultValues(Context, String, int, int, boolean): void [static]  [API 1+, deprecated in 29]
+ setDefaultValues(Context, int, boolean): void [static]  [API 1+, deprecated in 29]
+ setPreferenceDataStore(PreferenceDataStore): void  [API 26+, deprecated in 29]
+ setSharedPreferencesMode(int): void  [API 1+, deprecated in 29]
+ setSharedPreferencesName(String): void  [API 1+, deprecated in 29]
+ setStorageDefault(): void  [API 24+, deprecated in 29]
+ setStorageDeviceProtected(): void  [API 24+, deprecated in 29]
```

## PreferenceManager.OnActivityDestroyListener — framework; API 1+, deprecated in 29 (1 +, 0 *, 0 ~, 0 -)

```
+ onActivityDestroy(): void  [API 1+, deprecated in 29]
```

## PreferenceManager.OnActivityResultListener — framework; API 1+, deprecated in 29 (1 +, 0 *, 0 ~, 0 -)

```
+ onActivityResult(int, int, Intent): boolean  [API 1+, deprecated in 29]
```

## PreferenceManager.OnActivityStopListener — framework; API 1+, deprecated in 29 (1 +, 0 *, 0 ~, 0 -)

```
+ onActivityStop(): void  [API 1+, deprecated in 29]
```

## PreferenceScreen — framework; API 1+, deprecated in 29 (9 +, 0 *, 1 ~, 0 -)

```
+ bind(ListView): void  [API 1+, deprecated in 29]
+ getDialog(): Dialog  [API 1+, deprecated in 29]
+ getRootAdapter(): ListAdapter  [API 1+, deprecated in 29]
~ isOnSameScreenAsChildren(): boolean  [API 1+]
+ onClick(): void  [API 1+]
+ onCreateRootAdapter(): ListAdapter  [API 1+, deprecated in 29]
+ onDismiss(DialogInterface): void  [API 1+]
+ onItemClick(AdapterView, View, int, long): void  [API 1+]
+ onRestoreInstanceState(Parcelable): void  [API 1+]
+ onSaveInstanceState(): Parcelable  [API 1+]
```

## RingtonePreference — framework; API 1+, deprecated in 29 (18 +, 0 *, 0 ~, 0 -)

```
+ RingtonePreference(Context)  [API 1+, deprecated in 29]
+ RingtonePreference(Context, AttributeSet)  [API 1+, deprecated in 29]
+ RingtonePreference(Context, AttributeSet, int)  [API 1+, deprecated in 29]
+ RingtonePreference(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
+ getRingtoneType(): int  [API 1+, deprecated in 29]
+ getShowDefault(): boolean  [API 1+, deprecated in 29]
+ getShowSilent(): boolean  [API 1+, deprecated in 29]
+ onActivityResult(int, int, Intent): boolean  [API 1+]
+ onAttachedToHierarchy(PreferenceManager): void  [API 1+]
+ onClick(): void  [API 1+]
+ onGetDefaultValue(TypedArray, int): Object  [API 1+]
+ onPrepareRingtonePickerIntent(Intent): void  [API 1+, deprecated in 29]
+ onRestoreRingtone(): Uri  [API 1+, deprecated in 29]
+ onSaveRingtone(Uri): void  [API 1+, deprecated in 29]
+ onSetInitialValue(boolean, Object): void  [API 1+]
+ setRingtoneType(int): void  [API 1+, deprecated in 29]
+ setShowDefault(boolean): void  [API 1+, deprecated in 29]
+ setShowSilent(boolean): void  [API 1+, deprecated in 29]
```

## SwitchPreference — framework; API 14+, deprecated in 29 (11 +, 0 *, 0 ~, 0 -)

```
+ SwitchPreference(Context)  [API 14+, deprecated in 29]
+ SwitchPreference(Context, AttributeSet)  [API 14+, deprecated in 29]
+ SwitchPreference(Context, AttributeSet, int)  [API 14+, deprecated in 29]
+ SwitchPreference(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
+ getSwitchTextOff(): CharSequence  [API 14+, deprecated in 29]
+ getSwitchTextOn(): CharSequence  [API 14+, deprecated in 29]
+ onBindView(View): void  [API 14+]
+ setSwitchTextOff(CharSequence): void  [API 14+, deprecated in 29]
+ setSwitchTextOff(int): void  [API 14+, deprecated in 29]
+ setSwitchTextOn(CharSequence): void  [API 14+, deprecated in 29]
+ setSwitchTextOn(int): void  [API 14+, deprecated in 29]
```

## TwoStatePreference — framework; API 14+, deprecated in 29 (20 +, 0 *, 0 ~, 0 -)

```
+ TwoStatePreference(Context)  [API 14+, deprecated in 29]
+ TwoStatePreference(Context, AttributeSet)  [API 14+, deprecated in 29]
+ TwoStatePreference(Context, AttributeSet, int)  [API 14+, deprecated in 29]
+ TwoStatePreference(Context, AttributeSet, int, int)  [API 21+, deprecated in 29]
+ getDisableDependentsState(): boolean  [API 14+, deprecated in 29]
+ getSummaryOff(): CharSequence  [API 14+, deprecated in 29]
+ getSummaryOn(): CharSequence  [API 14+, deprecated in 29]
+ isChecked(): boolean  [API 14+, deprecated in 29]
+ onClick(): void  [API 14+]
+ onGetDefaultValue(TypedArray, int): Object  [API 14+]
+ onRestoreInstanceState(Parcelable): void  [API 14+]
+ onSaveInstanceState(): Parcelable  [API 14+]
+ onSetInitialValue(boolean, Object): void  [API 14+]
+ setChecked(boolean): void  [API 14+, deprecated in 29]
+ setDisableDependentsState(boolean): void  [API 14+, deprecated in 29]
+ setSummaryOff(CharSequence): void  [API 14+, deprecated in 29]
+ setSummaryOff(int): void  [API 14+, deprecated in 29]
+ setSummaryOn(CharSequence): void  [API 14+, deprecated in 29]
+ setSummaryOn(int): void  [API 14+, deprecated in 29]
+ shouldDisableDependents(): boolean  [API 14+]
```

