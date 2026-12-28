# C1 — HayCast TV notification summary (NB03–NB06 partial)

The existing remote notification button opens the TV notification page; it did not carry notification metadata to a phone.
Add the separate **Bildirim özeti · yalnızca sayı** device permission, default OFF at initial pairing. The TV system must also grant
Android notification listener access and the listener must be connected. Existing paired clients gain no permission automatically.
The new GET /notification-summary is host/auth/device-scoped on LAN and requires the same scope in the authenticated relay.
The endpoint returns only available, total, unread; media notifications and muted packages are excluded. No titles, bodies,
package labels, keys, images, OTPs, per-event timestamps or raw history cross the network. No background/push, no stored count.
The phone explicitly opens the summary dialog; visible connected sessions refresh it with their normal permission polling.
Closing/hiding, scope revocation or disconnect clears the text and cancels stale responses. v82 shell update does not cache API data.
Relay deployment and physical TV/phone permission and reconnect validation are still required. Previous workers cannot support this
new scope; no relay is deployed by this change. Existing TV notification UI and remote navigation remain unchanged.

Local Node relay/VM tests and PWA copy/contract checks; Android instrumentation covers scope sanitization and counts
(excluding media, muted/read entries, bounded to 60). Physical background push is not implemented or claimed.
