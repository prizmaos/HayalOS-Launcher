-- D1 / SQLite schema. No account, free-text, raw IP, source, email, cookie, or bearer token stored.
CREATE TABLE IF NOT EXISTS community_entries (
 id TEXT PRIMARY KEY NOT NULL CHECK(length(id)=36),
 kind TEXT NOT NULL CHECK(kind IN ('support','theme')),
 token_hash TEXT NOT NULL CHECK(length(token_hash)=64),
 state TEXT NOT NULL CHECK((kind='support' AND state IN ('pending','reviewed','resolved','closed')) OR (kind='theme' AND state IN ('pending','published','rejected','withdrawn'))),
 payload TEXT NOT NULL CHECK(length(payload)<=20000),
 created_at INTEGER NOT NULL,
 expires_at INTEGER NOT NULL CHECK(expires_at>created_at),
 published_at INTEGER,
 CHECK(kind='theme' OR published_at IS NULL),
 CHECK(state<>'published' OR published_at IS NOT NULL)
);
CREATE INDEX IF NOT EXISTS community_kind_state ON community_entries(kind,state,created_at,id);
CREATE INDEX IF NOT EXISTS community_catalog ON community_entries(kind,state,published_at DESC,id);
CREATE INDEX IF NOT EXISTS community_expiry ON community_entries(expires_at);
CREATE TABLE IF NOT EXISTS community_rate (
 bucket TEXT PRIMARY KEY NOT NULL,
 hits INTEGER NOT NULL CHECK(hits>0),
 expires_at INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS community_rate_expiry ON community_rate(expires_at);
