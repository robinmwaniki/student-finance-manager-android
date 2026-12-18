# Student Finance Manager — Android

Native Android companion for Student Finance Manager, built with Kotlin and Jetpack Compose. The Laravel application remains the source of truth for accounts, financial rules and posted ledger records.

## Current implementation status

The repository has a working Android foundation, but it is **not yet a complete or backend-connected finance client**.

Implemented on the `develop` branch:

- Compose navigation for Home, Transactions, Budgets and Settings.
- Room-backed local transaction drafts with decimal-string amounts, unique local idempotency keys and explicit sync states.
- A DAO recovery primitive that returns stale, interrupted `SYNCING` drafts to a retryable failure state; no background sync worker invokes it yet.
- An `AuthTokenStore` boundary backed by Android Keystore AES-256-GCM encryption for access-token storage; login, refresh and logout API flows are not wired yet.
- Manual income/expense draft creation, editing and deletion safeguards.
- Opt-in `NotificationListenerService` capture with an explicit source-app allowlist, local parsing and reviewable drafts.
- Permission-free SMS paste and Android share-sheet import. Shared text is held in UI memory, capped at 8,000 characters and cleared after a successful draft save.
- Parser coverage for supported KES income, expense, person-to-person transfer, receipt, counterparty and transaction-date formats.

Not implemented yet:

- Laravel API login, session/refresh lifecycle and authenticated client integration (secure local token storage is implemented, but no API flow consumes it yet).
- Authenticated read/write finance endpoints and server-backed dashboard, wallets, budgets, savings, debts and reports.
- WorkManager-backed durable synchronization, server reconciliation and end-to-end conflict resolution.
- WorkManager scheduling, backend idempotency/reconciliation and production release validation.

The backend mobile-auth/API work is tracked in [Student Finance Manager issue #342](https://github.com/robinmwaniki/Student-finance-manager/issues/342). The overall delivery plan is [epic #316](https://github.com/robinmwaniki/Student-finance-manager/issues/316). Do not treat local drafts as server-posted transactions or claim that offline synchronization is available yet.

## Architecture and data boundaries

- Kotlin and Jetpack Compose for the native UI.
- Room for device-local drafts.
- The Laravel backend remains authoritative; Android must not duplicate financial calculations or become a second ledger.
- Future authenticated networking is expected to use the versioned HTTPS API. Its contract and authentication flow must be implemented and tested on the backend before wiring production client calls.
- Future durable synchronization must use idempotency keys, explicit retry/reconciliation behavior and visible conflicts. Never silently overwrite server records.

Raw SMS bodies and raw notification text must never be uploaded, logged or persisted. Imported content is parsed locally and remains a draft until the user explicitly reviews it. See [notification capture privacy, setup and limitations](docs/NOTIFICATION_CAPTURE.md) and [SMS import fallback](docs/SMS_IMPORT_FALLBACK.md).

## Build and test

Requirements:

- JDK 17
- Android SDK compatible with the project's compile SDK (36)
- Gradle 8.13

Run the same verification tasks used by CI:

```bash
gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug
```

CI also verifies that the generated Room schema is committed:

```bash
git diff --exit-code -- app/schemas/
```

## Privacy and release gates

- Notification capture is off by default and requires both Android notification access and explicit in-app opt-in.
- Only individually selected source apps are processed.
- The service rechecks capture preferences before saving a draft; revoking access or disabling capture must stop further capture.
- The app does not request `READ_SMS` or `RECEIVE_SMS`. SMS import is user-initiated paste/share only; historical inbox scanning and background SMS reception are not implemented.
- Complete Android device validation and Google Play notification-access disclosure/policy review before public distribution. The current capture implementation is not a claim of Play approval.
- Keep Android and web functionality operational independently while the shared backend API is developed.
