import unittest
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]/"app/src/main/java/com/hayalos/launcher"
class LauncherSystemContract(unittest.TestCase):
    def test_owner_boundary_precedes_owner_settings_and_app_library(self):
        pages=(ROOT/"Pages.kt").read_text()
        advanced=(ROOT/"Advanced.kt").read_text()
        model=(ROOT/"Model.kt").read_text()
        quick=(ROOT/"QuickSettings.kt").read_text()
        for entry in ("fun AppsPage(","fun SettingsPage(","fun ControlCenterPage(","fun AppSheet("):
            self.assertIn("mayManageLibrary()",pages.split(entry,1)[1][:650])
        self.assertIn("RestrictedProfileSettings",advanced.split("fun AdvancedCenterPage(",1)[1][:350])
        self.assertIn("mayManageLibrary()",quick.split("fun QuickSettingsDialog(",1)[1][:300])
        self.assertIn("fun mayManageLibrary()",model)
        for entry in ("fun toggleHidden(","fun assignAppGroup(","fun assignAppFolder(","fun clearUsage(","fun resetAll("):
            self.assertIn("mayManageLibrary()",model.split(entry,1)[1][:180])
        self.assertIn("HayalProfile.CHILD -> { ChildAppHistoryStore.record",model)
    def test_restricted_scope_rechecks_allowlist_and_never_opens_system_settings(self):
        restricted=(ROOT/"RestrictedProfileSettings.kt").read_text()
        self.assertIn("advanced.verifyPin(pin)",restricted)
        self.assertIn("AdvancedPrefs.get(ctx).canLaunch(app.pkg)",restricted)
        self.assertIn("app.pkg in ui.store.hidden",restricted)
        self.assertNotIn("uninstall(",restricted)
        self.assertNotIn("appInfo(",restricted)
        self.assertNotIn("openSystemSettingsSafe",restricted)
    def test_backup_preview_is_read_only_and_old_profile_stays_local(self):
        backup=(ROOT/"Backup.kt").read_text()
        pages=(ROOT/"Pages.kt").read_text()
        inspect=backup.split("fun inspect(source:String)",1)[1].split("fun restoreLegacy",1)[0]
        self.assertNotIn("getSharedPreferences",inspect)
        self.assertIn('"profile", // Local authenticated session',backup)
        self.assertIn('key.startsWith("child_block_")',backup)
        self.assertIn("dataStoreSnapshot.orEmpty().filterKeys(::isSensitiveKey)",backup)
        self.assertIn("HayalBackup.impact(ctx,it)",pages)
        self.assertIn("fresh!=reviewed",pages)
    def test_usage_report_and_maintenance_read_actual_data(self):
        usage=(ROOT/"AppUsageReportDialog.kt").read_text()
        maintenance=(ROOT/"HayalLocalMaintenance.kt").read_text()
        for n in ("queryUsageStats","OPSTR_GET_USAGE_STATS","it.packageName in eligible","AppUsageReportPolicy.rows"):
            self.assertIn(n,usage)
        for n in ("StorageOverview.report(c)","LocalMaintenanceHistoryPolicy.append","history_v1","if(!LocalMaintenancePolicy.shouldRun"):
            self.assertIn(n,maintenance)
        self.assertNotIn("deleteRecursively",maintenance)
    def test_status_filter_uses_actual_value_not_title_text(self):
        p=(ROOT/"Pages.kt").read_text()
        self.assertIn("filter{statusScope.matches(it.value)}",p)
if __name__=="__main__":unittest.main()
