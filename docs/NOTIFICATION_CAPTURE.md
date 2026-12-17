# Notification-based transaction capture

The notification listener is an optional Android-only capture source. It is not part of the Laravel PWA and does not request SMS inbox permissions.

## User control

1. Open **Settings → Notification capture** in the Android app.
2. Read the disclosure and select only the installed apps that send financial notifications.
3. Open Android notification access and explicitly grant access to Student Finance Manager.
4. Disable source-app switches or revoke notification access in Android Settings to stop capture.

The service ignores every package not in the user's allowlist. No package is selected by default.

## Data handling

- Notification title and body are read in memory only for allowlisted apps.
- Parsing happens locally on the device.
- Raw notification text and notification history are not persisted or uploaded.
- A supported-looking amount creates a local pending transaction draft; nothing is posted to the ledger automatically.
- The Room unique idempotency key prevents duplicate receipt references from creating multiple drafts.
- Balance-only messages, unrelated text and unsupported formats are ignored.
- Supported transaction messages can provide a counterparty (for example, the name after `from`, `to` or `at`) and a transaction date in `dd/MM/yy` or `dd/MM/yyyy` form, optionally followed by `at h:mm AM/PM`.
- Parsed dates are interpreted in `Africa/Nairobi`; when no valid transaction date is present, the notification timestamp is used and the review screen must treat it as a capture-time fallback.
- Captured drafts use KES as the initial currency assumption and must be reviewed before any later import/sync workflow.

## Limitations and release requirements

The parser is deliberately conservative and is not a bank/M-Pesa statement parser. Notification formats vary by app, language and version. Users must verify amount, direction, date, source and reference before confirming a draft. Unsupported messages should be ignored rather than guessed.

Notification access is a sensitive Android capability. Before public release, complete the Google Play policy and prominent disclosure review for notification access, verify the app's core use case eligibility, and test permission grant/revocation on supported Android versions. Do not describe this feature as approved for Google Play until that review is complete.

The source-app list is based on launchable apps visible to Android's package-visibility rules. The app does not enumerate or monitor every installed package.


## Permission-free SMS paste import

The Settings screen also accepts one user-pasted financial SMS at a time. This does not read the SMS inbox and does not request `READ_SMS` or `RECEIVE_SMS`. Parsing occurs locally; the raw pasted text is cleared after a successful draft save and is not stored or uploaded. The same date and counterparty extraction rules apply. Historical inbox scanning, date-range selection, background SMS reception and bulk cancellation are not implemented; do not describe the current paste flow as full SMS inbox import.

## Parser coverage

The parser currently recognizes a conservative set of KES amount, direction, receipt/reference, counterparty and transaction-date patterns. It ignores balance-only alerts, reversals, malformed amounts and unrelated text. Formats that do not match supported patterns remain unsupported and must be reviewed manually rather than inferred.
