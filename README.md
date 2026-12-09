# Xenon

**Local-first Personal Intelligence for Android.**

[![Latest Release](https://img.shields.io/github/v/release/andrr64/Xenon-Personal-Intelligence?label=Release&color=1A73E8)](https://github.com/andrr64/Xenon-Personal-Intelligence/releases)
![Package](https://img.shields.io/badge/Package-com.andreas.xenon-1E1F20)
![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%E2%80%9336)-34A853)
![Encryption](https://img.shields.io/badge/Storage-SQLCipher%20AES--256-5F6368)

Xenon brings personal finance, task and time management, and calendars into one encrypted on-device workspace. Every record stays in a zero-knowledge SQLCipher database on your phone, with no backend server and no third-party trackers.

**Current version:** `3.0.1` (`versionCode 43`) · **[Download APK from Releases](https://github.com/andrr64/Xenon-Personal-Intelligence/releases)**

---

## Three Dimensions of Personal Intelligence

Xenon is built around three pillars of personal data sovereignty. Finance is the active foundation running today, while Tasks and Calendars are designed into the modular architecture as the next dimensions.

### 1. Finance (Active)

* **Wallets and transactions:** track income, expenses, and transfers between wallets with exact timestamps, quick Morning/Afternoon/Evening time shortcuts, a searchable category picker, file or camera/gallery attachments, and voice notes.
* **Custom categories:** use built-in categories or create your own with icons from the in-app vector catalog.
* **Debts and installments:** manage one-time debts and monthly installments with JSON import, compact and monthly per-creditor views, filters, charts, and statistics. Pay in full or in part (with excess installment payments rolling forward), settle a creditor's monthly dues across mixed wallets with evenly split totals, and undo individual payment actions.
* **Recurring bills:** schedule monthly bill reminders that turn into real transactions only when you tap Pay or Receive at your chosen date and time.
* **Future cashflow:** project balances starting from the current month without guessing from past spending. Configure planned income, planned expenses, routine costs, and per-month overrides or reductions for debts and plans.
* **Goals, spend limits, and FX:** track savings goals, monitor spending limits, and handle foreign exchange conversions.

### 2. Time-Management and Tasks (Expanding)

* Local-first task tracking and personal priority management without cloud lock-in.
* Focus and time allocation workflows kept alongside your daily commitments.

### 3. Calendars (Expanding)

* On-device schedule and recurring commitments linked to your tasks and recurring bill due dates.

---

## Optional AI Assistant (BYOK)

Xenon includes a modular assistant (`domain/assistant`) with voice and text chat.

* **Bring your own key:** connect Gemini, OpenAI, Claude, or OpenRouter with automatic API key failover.
* **Opt-in by design:** remote LLM intent resolution runs only when you explicitly enable it.
* **Strict guardrails:** any tool call that deletes data requires explicit confirmation.

---

## Security and Privacy

* **Encrypted at rest:** all records live in a local Room database encrypted with SQLCipher (AES-256).
* **Hardware-bound key hierarchy:** the Data Encryption Key (DEK) is wrapped by a Key Encryption Key (KEK) derived from your PIN using Argon2id and bound to Android Keystore.
* **Auto-lock lifecycle:** when you leave the app, Xenon clears active ViewModels, closes the database, and zeroes the DEK in memory.
* **Encrypted backups:** export and restore full backups (format v6) protected by a password or Recovery Code. API keys stay excluded from backups unless you opt in.
* **Minimal network footprint:** data leaves your phone only when you export a backup, manually check for updates in Settings > About, or use the optional AI features.

---

## Architecture

Xenon is a single-module `:app` Android project with strict three-layer boundaries:

| Layer | Packages | Responsibility |
| --- | --- | --- |
| **UI** | `feature/`, `navigation/`, `core/ui/` | Jetpack Compose (Material 3) screens, ViewModels, and shared design system components |
| **Domain** | `domain/` | Pure Kotlin models, repository contracts, use cases, and assistant logic (no Android or Room imports) |
| **Data** | `data/` | Room over SQLCipher, Argon2id/Keystore crypto, backup codec, AI clients, and update checks |

Core invariants enforced across the codebase:

* Money is always stored as `Long` in whole rupiah, never `Double` or `Float`.
* Wallet balances are computed from initial balance plus transactions rather than stored as mutable columns.
* Room schemas are exported and committed (`app/schemas/`, currently v12) with no destructive migrations.

---

## Building from Source

### Requirements

* Android 10 (`minSdk 29`) or newer (`targetSdk 36`, `compileSdk 36`)
* JDK 11 and Android SDK
* Included Gradle wrapper (Gradle 9.3.1, AGP 9.1.1)

### Commands (Windows PowerShell)

```powershell
# Build debug APK
.\gradlew.bat :app:assembleDebug

# Build signed release APK (requires untracked keystore.properties)
.\gradlew.bat :app:assembleRelease

# Run unit tests
.\gradlew.bat :app:testDebugUnitTest

# Run full test suite (unit + instrumented tests on AVD)
.\scripts\test-avd.ps1

# Run unit tests only via helper script
.\scripts\test-avd.ps1 -UnitOnly
```

---

## Documentation

Internal project documentation is written in Indonesian:

* [docs/architecture/00-baca-ini-dulu.md](docs/architecture/00-baca-ini-dulu.md): architecture entry point and core rules
* [docs/adr/](docs/adr/): Architecture Decision Records (ADR-001 through ADR-017)
* [docs/design-system.md](docs/design-system.md): UI components, tokens, and styling rules
* [docs/versioning.md](docs/versioning.md): versioning scheme and release format
* [docs/update-check.md](docs/update-check.md): public release repository and update-check flow
* [docs/debug-avd.md](docs/debug-avd.md): running and debugging on an emulator
* [docs/feature-workflow.md](docs/feature-workflow.md): feature development and AVD testing workflow
