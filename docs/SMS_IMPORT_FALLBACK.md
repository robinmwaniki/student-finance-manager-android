# SMS import fallback

The Android client supports two permission-free manual import paths: a user can paste one transaction SMS into Settings, or share selected text from a messaging app using Android's Share action. Both paths require the user to explicitly create a local draft.

- No `READ_SMS` or `RECEIVE_SMS` permission is requested.
- The app accepts only Android `ACTION_SEND` intents with `text/plain` content, limits incoming shared text to 8,000 characters, and opens the manual import screen. Sharing text never creates a draft automatically.
- Shared text is held in UI memory for review; it is not written to preferences, files, logs, or network requests.
- The pasted message is parsed in memory on-device and is not written to Room, logs, or a network request.
- Only normalized draft fields are stored locally.
- Balance-only alerts, reversals, malformed amounts, and unrelated messages are rejected.
- Receipt-based idempotency keys are source-independent, so the same receipt imported from SMS and a supported notification resolves to the same unique key.
- Messages without a receipt use a source-specific key with the supplied event timestamp; review these drafts carefully.
- Drafts are not automatically posted to the financial ledger.

This is a manual single-message paste/share fallback, not historical inbox scanning or background SMS monitoring. Those capabilities need a separate permission and distribution-policy assessment. Google Play SMS/Call Log permissions are restricted; do not add them without eligibility review, prominent disclosure, and an approved release plan.
