import pathlib
import unittest
ROOT = pathlib.Path(__file__).resolve().parents[1] / 'app/src/main/java/com/hayalos/launcher'
class NotificationCenterLifecycleContract(unittest.TestCase):
    def test_read_facets_intersect_package_and_live_read_state(self):
        page = (ROOT / 'Pages.kt').read_text()
        self.assertIn('NotificationCenterPolicy.filter(', page)
        self.assertIn('NotificationCenterPolicy.ReadFilter.UNREAD', page)
        self.assertIn('NotificationCenterPolicy.ReadFilter.READ', page)
        self.assertIn('remember(list, selectedPkg, readFilter, stateVersion, notificationTimeFilter, notificationGroupByApp, notificationNow,notificationCategoryFilter)', page)
        self.assertIn('NotificationCenterPolicy.inTimeWindow(', page)
        self.assertIn('HayalNotificationListener.markUnread(n.key)', page)
        self.assertIn('HayalNotificationListener.markRead(n.key)', page)
        self.assertIn('notificationFilterScope', page)
    def test_heads_up_queue_drops_hidden_muted_removed_or_read_notices(self):
        ui = (ROOT / 'NotificationUi.kt').read_text()
        listener = (ROOT / 'service/HayalNotificationListener.kt').read_text()
        self.assertIn('LaunchedEffect(presentationActive,quietWindow,presentation.priority,presentation.priorityGroups,presentation.categoryPrivacy,presentation.revealPrivateHeadsUp)', ui)
        self.assertIn('var cursor = HayalNotificationListener.latestEventId()', ui)
        self.assertIn('NotificationCenterPolicy.reconcileQueue(', ui)
        self.assertIn('HayalNotificationListener.isHeadsUpCurrent(notificationContext', ui)
        self.assertIn('if (!presentationActive || notice == null', ui)
        self.assertIn('fun isHeadsUpCurrent(context: Context, notice: Notice)', listener)
        self.assertIn('items.any { it == notice }', listener)
        self.assertIn('if (!isLocalTest && !ownerHasAccess(context)) return false', listener)
        self.assertIn('AdvancedPrefs.get(context).profile == HayalProfile.MAIN && connected && accessAllowed(context)', listener)
        self.assertIn('!notice.cached && !notice.isMediaPlayback', listener)
    def test_player_focus_is_opt_in_real_route_and_setting(self):
        ui = (ROOT / 'NotificationUi.kt').read_text()
        main = (ROOT / 'MainActivity.kt').read_text()
        page = (ROOT / 'Pages.kt').read_text()
        self.assertIn('getBoolean("quiet_player", false)', ui)
        self.assertIn('playerPage = radioPlayerPage', main)
        self.assertIn('putBoolean("quiet_player", !notificationQuietPlayer)', page)
        self.assertIn('Bildirimler merkezde kalır', page)
if __name__ == "__main__": unittest.main()
