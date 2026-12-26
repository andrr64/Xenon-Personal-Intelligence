<div align="center">

<img src="./docs/assets/logo.svg" alt="Xenon Logo" width="80" height="80" />

# Xenon

**Your money, your phone, your rules.**

A private personal finance app for Android. Track wallets, spending, debts, and future cashflow, all encrypted on your device with no account, no server, and no trackers.

[![Latest Release](https://img.shields.io/github/v/release/andrr64/Xenon-Personal-Intelligence?label=Release&color=1A73E8&style=flat-square)](https://github.com/andrr64/Xenon-Personal-Intelligence/releases)
[![Android](https://img.shields.io/badge/Android-10%2B-34A853?style=flat-square)](#download--install)
[![Encryption](https://img.shields.io/badge/Storage-SQLCipher%20AES--256-5F6368?style=flat-square)](#security--privacy)
[![Language](https://img.shields.io/badge/App%20language-Indonesian-c62828?style=flat-square)](#frequently-asked-questions)

[Features](#features) · [Screenshots](#screenshots) · [Download](#download--install) · [Security](#security--privacy) · [AI Assistant](#optional-ai-assistant) · [Build](#building-from-source) · [FAQ](#frequently-asked-questions)

<br />

<img src="./docs/screenshots/01-dashboard.png" alt="Xenon dashboard showing total balance, income, expenses, shortcuts, and a monthly chart" width="32%" />
&nbsp;
<img src="./docs/screenshots/04-transactions.png" alt="Transactions screen with statistics, monthly chart, and spending by category" width="32%" />
&nbsp;
<img src="./docs/screenshots/05-add-transaction.png" alt="Add transaction screen with type selector, amount, wallet, and category" width="32%" />

</div>

---

> [!NOTE]
> **Current version: `3.3.1`.** Xenon is local-first: everything is stored on your phone. The app interface is currently in **Indonesian**; this README is in English for a wider audience.

---

## Why Xenon?

Most money apps ask you to sign up, sync to the cloud, and trust someone else with your financial life. Xenon takes the opposite approach.

| Typical finance app | Xenon |
| :--- | :--- |
| Needs an account and stores your data on a server. | No account. Your records never leave the phone unless you export a backup. |
| Shows ads or uses analytics trackers. | No ads and no third-party trackers. |
| Hard to plan beyond this month. | Projects your balance month by month, including debts and planned income. |
| Debts and installments live in a separate spreadsheet. | Debts, installments, and recurring bills sit next to your wallets. |

---

## Features

Xenon is built around three pillars. Finance is fully available today. Tasks and Calendars are planned next.

### 1. Finance (available now)

* **Wallets and transactions:** record income, expenses, and transfers between wallets, with exact timestamps, quick Morning/Afternoon/Evening shortcuts, a searchable category picker, file or camera/gallery attachments, and voice notes.
* **Custom categories:** use the built-in categories or create your own with icons from the in-app catalog.
* **Debts and installments:** manage one-time debts and monthly installments, with JSON import, per-creditor views, filters, charts, and statistics. Pay in full or in part, settle a creditor's monthly dues across several wallets, and undo payments.
* **Recurring bills:** schedule monthly reminders that become real transactions only when you tap Pay or Receive.
* **Future cashflow:** see where your balance is heading, starting from the current month. Add planned income, planned expenses, routine costs, and per-month adjustments for debts and plans.
* **Goals, Spend Limiter, and currencies:** track savings goals, set a Spend Limiter per category, and record transactions in other currencies with exchange-rate conversion.

### 2. Tasks and time management (planned)

* Local-first task tracking and priorities, without cloud lock-in.

### 3. Calendars (planned)

* An on-device schedule linked to your tasks and recurring bill due dates.

---

## Screenshots

<p align="center">
  <img src="./docs/screenshots/01-dashboard.png" alt="Dashboard" width="24%" />
  <img src="./docs/screenshots/02-wallets.png" alt="Wallets with total balance and 12-month chart" width="24%" />
  <img src="./docs/screenshots/03-tools.png" alt="Tools hub: future cashflow, debts, recurring transactions, goals, Spend Limiter" width="24%" />
  <img src="./docs/screenshots/04-transactions.png" alt="Transaction history and statistics" width="24%" />
</p>

<p align="center">
  <sub>Dashboard · Wallets · Tools · Transactions. Screenshots use sample data.</sub>
</p>

---

## Download & Install

1. Open the **[Releases](https://github.com/andrr64/Xenon-Personal-Intelligence/releases)** page.
2. Download `xenon-<version>.apk` from the **Assets** section of the latest release.
3. Open the file on your phone and allow installing from your browser or file manager if Android asks.

Updates install over the existing app, so your data is kept. Releases are signed with the same certificate every time. Requires **Android 10 or newer**.

---

## Security & Privacy

* **Encrypted at rest:** all records live in a local Room database encrypted with SQLCipher (AES-256).
* **Hardware-bound keys:** the data encryption key is wrapped by a key derived from your PIN (Argon2id) and bound to the Android Keystore.
* **Auto-lock:** when you leave the app, Xenon closes the database and wipes the key from memory.
* **Screenshot protection:** the app blocks screenshots and the Recent Apps preview.
* **Encrypted backups:** export and restore full backups protected by a password or Recovery Code. API keys are excluded unless you opt in.
* **Minimal network use:** data leaves your phone only when you export a backup, tap "check for updates" in Settings, or use the optional AI features.

---

## Optional AI Assistant

Xenon includes an assistant with text and voice chat. It is off until you turn it on.

* **Bring your own key:** connect Gemini, OpenAI, Claude, or OpenRouter, with automatic failover between keys.
* **Opt-in by design:** remote AI requests are sent only when you explicitly enable them.
* **Safe by default:** any action that deletes data needs your confirmation.

---

## Building from Source

**Requirements:** JDK 11, the Android SDK, and an Android 10+ device or emulator (`minSdk 29`, `targetSdk 36`). The Gradle wrapper is included.

```powershell
# Debug APK
.\gradlew.bat :app:assembleDebug

# Signed release APK (needs an untracked keystore.properties)
.\gradlew.bat :app:assembleRelease

# Unit tests
.\gradlew.bat :app:testDebugUnitTest

# Unit + instrumented tests on an emulator
.\scripts\test-avd.ps1
```

<details>
<summary>Architecture overview</summary>

Xenon is a single-module `:app` project with three strict layers:

| Layer | Packages | Responsibility |
| --- | --- | --- |
| **UI** | `feature/`, `navigation/`, `core/ui/` | Jetpack Compose (Material 3) screens, ViewModels, shared design system |
| **Domain** | `domain/` | Pure Kotlin models, repository contracts, use cases, assistant logic |
| **Data** | `data/` | Room over SQLCipher, Argon2id/Keystore crypto, backup codec, AI clients, update check |

Core rules: money is stored as whole-rupiah `Long` (never floating point), wallet balances are computed from the initial balance plus transactions, and Room schemas are exported and migrated without destructive steps.

</details>

<details>
<summary>Project documentation (written in Indonesian)</summary>

* [docs/architecture/00-baca-ini-dulu.md](docs/architecture/00-baca-ini-dulu.md): architecture entry point and core rules
* [docs/adr/](docs/adr/): architecture decision records
* [docs/design-system.md](docs/design-system.md): UI components, tokens, and styling rules
* [docs/versioning.md](docs/versioning.md): versioning scheme and release format
* [docs/update-check.md](docs/update-check.md): public release repository and update check
* [docs/debug-avd.md](docs/debug-avd.md): running and debugging on an emulator
* [docs/feature-workflow.md](docs/feature-workflow.md): feature workflow and emulator testing

</details>

---

## Frequently Asked Questions

**Do I need an account or internet connection?**
No. Xenon works fully offline. The internet is only used if you export a backup, check for updates, or turn on the AI assistant.

**What happens if I forget my PIN?**
Your data is encrypted with a key tied to your PIN, so it cannot be opened without it. Keep your Recovery Code and an encrypted backup in a safe place.

**Do I need an AI key to use Xenon?**
No. The assistant is optional. Everything else works without it.

**Is Xenon available in English?**
Not yet. The app interface is in Indonesian for now.

**Where is my data stored?**
Only on your phone, in an encrypted database. Nothing is uploaded unless you create a backup yourself.
