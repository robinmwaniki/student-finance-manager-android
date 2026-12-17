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
