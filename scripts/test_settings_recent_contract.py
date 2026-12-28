from pathlib import Path

root = Path(__file__).resolve().parents[1]
base = root / 'app/src/main/java/com/hayalos/launcher'
page = (base / 'Pages.kt').read_text()
store = (base / 'SettingsCenterHelpers.kt').read_text()
policy = (base / 'SettingsRecentPolicy.kt').read_text()
# Blocked dependency rows display a reason, not a successful direct activation.
assert 'onClick = { if(r.value!="Ön koşul")onRowActivated(r); r.onClick() }' in page
assert 'if(latest==null)row.onClick()' in page
assert 'onRowActivated={row -> rowPinIds[row]?.let { recordRowVisit(it) } }' in page
assert 'onClick={recordRowVisit(id);showRecentSettings=false;row.onClick()}' in page
assert 'getBoolean(KEY_RECENT_ROWS_ENABLED, false)' in store
assert 'if (!enabled) edit.remove(KEY_RECENT_ROWS)' in store
assert 'SettingsRecentPolicy.record(recentRows(context), key, rowHistoryEnabled(context))' in store
assert 'if (!enabled) return emptyList()' in policy
assert 'SettingsPinPolicy.resolve(rows' in policy
assert 'val group = settingsGroups.indexOfFirst { tabId in it.second }' in page
print('Settings row-history opt-in, storage, and safe navigation contract: PASS')
