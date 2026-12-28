# Local recording reserve and size cap
- Recording plan shows owner-selectable local free-space reserve (64–2048 MiB) and per-record cap (512/1024/2048 MiB). Default remains original 64 MiB and 2 GiB.
- Manual immediate start, delayed local start and scheduled worker all check actual local usable space before work. USB/Drive destinations still stage locally; no claims about external quota.
- Each recording snapshots the policy at start; current free space is checked under a shared process lock for each HLS segment/direct write. Known-length direct files are checked before downloading. Existing HLS partial finalization remains; direct incomplete files are not represented as completed media.
- Completed recording folders are rejected before recorder start; a temporary HLS segment is renamed only when complete. No automatic deletion of existing completed recordings. Other apps and processes can still affect actual free space.
- No re-encoding/quality change, and device/full-disk/concurrent-worker verification remains pending.
