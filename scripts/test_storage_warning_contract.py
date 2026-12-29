from pathlib import Path
from unittest import TestCase
root=Path(__file__).resolve().parents[1]
class StorageWarningContract(TestCase):
    def test_owner_warning_is_bound_to_measured_category_not_deletion(self):
        ui=(root/'app/src/main/java/com/hayalos/launcher/StorageOverview.kt').read_text()
        policy=(root/'app/src/main/java/com/hayalos/launcher/StorageOverviewPolicy.kt').read_text()
        self.assertIn('StorageOverviewPolicy.warningStatus(row.bytes,row.partial,warning)',ui)
        self.assertIn('StorageOverview.saveWarning(context,warningRow.id,limit)',ui)
        self.assertIn('if(!allowed(context)||!StorageOverviewPolicy.warningCategory(id)',ui)
        self.assertIn('warningLimits',policy)
        self.assertIn('PARTIAL_UNKNOWN',policy)
