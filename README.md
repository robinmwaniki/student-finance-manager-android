# Student Finance Manager — Android

Native Android application for Student Finance Manager, built with Kotlin and Jetpack Compose.

This application will use the existing Laravel Student Finance Manager backend as its single source of truth. The Android client is being developed offline-first with Room persistence and a durable WorkManager synchronization queue.

## Development status

Initial repository setup. The implementation is tracked in the [backend epic](https://github.com/robinmwaniki/Student-finance-manager/issues/316).

## Planned architecture

- Kotlin and Jetpack Compose for the native UI.
- Retrofit/OkHttp for the versioned authenticated HTTPS API.
- Room for local persistence and offline drafts.
- WorkManager for durable synchronization and retry handling.
- Android Keystore-backed token protection.

Financial rules and authoritative ledger records remain on the Laravel backend. Imported SMS or notification data must be reviewed and explicitly confirmed before it can create a transaction. See [notification capture privacy, setup and limitations](docs/NOTIFICATION_CAPTURE.md).

## Requirements

- Android Studio with a compatible Android SDK.
- JDK 17 or the JDK version required by the Gradle wrapper.

The exact API contract and authentication flow will be finalized against the backend before authenticated features are connected.

## Notification capture privacy controls

Notification capture is off by default. The user must both grant Android notification access and enable capture in the app. Only packages individually selected in the source-app allowlist are processed. The in-app switch pauses capture immediately without requiring the user to revoke Android's system permission; turning it off prevents new notification content from being parsed or stored. Parsed transactions remain local drafts and are never posted automatically.

Raw notification text is read transiently for parsing and is not written to Room, logs, or network requests. Review Google Play's notification access disclosure and data-safety requirements before distribution.
