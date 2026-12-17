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
- Captured drafts use KES as the initial currency assumption and must be reviewed before any later import/sync workflow.

## Limitations and release requirements

The parser is deliberately conservative and is not a bank/M-Pesa statement parser. Notification formats vary by app, language and version. Users must verify amount, direction, date, source and reference before confirming a draft. Unsupported messages should be ignored rather than guessed.

Notification access is a sensitive Android capability. Before public release, complete the Google Play policy and prominent disclosure review for notification access, verify the app's core use case eligibility, and test permission grant/revocation on supported Android versions. Do not describe this feature as approved for Google Play until that review is complete.

The source-app list is based on launchable apps visible to Android's package-visibility rules. The app does not enumerate or monitor every installed package.
