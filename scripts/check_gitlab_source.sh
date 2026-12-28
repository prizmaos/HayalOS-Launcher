#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
python3 scripts/check_launcher_regressions.py
python3 -m unittest discover -s scripts -p 'test_audit_ready_catalog.py'
python3 -m unittest discover -s scripts -p 'test_release_ui.py'
python3 -m unittest discover -s scripts -p 'test_gallery_quality.py'
for check in test_experience_readiness test_haybook_audit_contract test_haybook_text_search_contract test_integrated_experience test_catalog_delta_contract test_ambient_gallery test_continue_shelf_visibility test_gallery_contract test_next_generation_health test_player_first_frame_contract test_release_channel_order test_epg_channel_offset test_app_detail_facts test_new_app_badges test_exam_topic_map test_app_search_contract test_player_search_contract test_player_night_audio test_haybook_timeline test_haybook_annotation_export test_haybook_author_collections test_settings_recent_contract; do
  python3 "scripts/$check.py"
done
python3 scripts/check_haycast_remote.py
node --check /tmp/haycast-inline.js
node --check haycast-pwa/sw.js
node scripts/test_haycast_relay.mjs
node --test scripts/test_haycast_sync_contract.mjs scripts/test_haycast_diagnostics.mjs scripts/test_haycast_volume_sync.mjs
echo 'Kaynak ve JavaScript denetimleri tamamlandı; Android cihaz testi değildir.'
