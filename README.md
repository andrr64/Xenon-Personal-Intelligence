<div align="center">

<img src="./docs/assets/logo.svg" alt="Xenon Logo" width="80" height="80" />

# Xenon

**Your money, your phone, your rules.**

A private, local-first personal finance app for Android. Track wallets, spending, debts, and future cashflow inside an encrypted on-device workspace, with no account, no server, and no trackers.

[![Latest Release](https://img.shields.io/github/v/release/andrr64/Xenon-Personal-Intelligence?label=Release&color=1F242D&style=flat-square)](https://github.com/andrr64/Xenon-Personal-Intelligence/releases)
[![Android](https://img.shields.io/badge/Android-10%2B%20(API%2029%E2%80%9336)-34A853?style=flat-square)](#download--install)
[![Encryption](https://img.shields.io/badge/Storage-SQLCipher%20AES--256-5F6368?style=flat-square)](#security--privacy)
[![Language](https://img.shields.io/badge/App%20language-Indonesian-C93B62?style=flat-square)](#frequently-asked-questions)

[Features](#features) · [Screenshots](#screenshots) · [Design](#design--typography) · [Download](#download--install) · [Security](#security--privacy) · [AI Assistant](#optional-ai-assistant) · [Build](#building-from-source) · [FAQ](#frequently-asked-questions)

<br />

<img src="./docs/screenshots/01-dashboard.png" alt="Xenon v3.4.0 dashboard in Light Mode showing total balance, cashflow tiles, shortcuts, spend limiter, and monthly bar chart" width="31%" />
&nbsp;
<img src="./docs/screenshots/03-tools.png" alt="Xenon v3.4.0 Tools hub featuring flat editorial pastel bento cards and custom icons" width="31%" />
&nbsp;
<img src="./docs/screenshots/08-dashboard-dark.png" alt="Xenon v3.4.0 dashboard in Orbital Graphite Dark Mode" width="31%" />

</div>

---

> [!NOTE]
> **Current version: `4.0.0` (`versionCode 51`)** · Room schema `v14` · Encrypted backup format `v7`. Everything is stored locally on your phone. The app interface is currently in **Indonesian**; this README is in English for a wider audience.

---

## Why Xenon?

Most finance apps ask you to create an account, sync to the cloud, and trust someone else with your financial history. Xenon takes the opposite approach.

| Typical finance app | Xenon |
| :--- | :--- |
| Requires an account and stores data on a server. | No account. Data never leaves your phone unless you export a backup. |
| Displays ads or embeds analytics trackers. | Zero ads and zero third-party trackers. |
| Hard to see beyond the current month. | Projects balances month by month using active plans, recurring bills, and debts. |
| Debts and PayLater schedules live in a spreadsheet. | One-time debts, fixed installments, and variable monthly schedules live alongside your wallets with AI-ready JSON import. |

---

## Features

Xenon is built around three pillars of Personal Intelligence. **Finance** is fully active today; **Tasks** and **Calendars** are designed into the modular architecture as upcoming dimensions.

### 1. Finance (available now)

* **Wallets and transactions:** record income, expenses, and transfers with exact timestamps, Morning/Afternoon/Evening shortcuts, a searchable category picker with inline **+ New Category**, multi-category splits, multi-currency FX conversions, and file or camera/gallery attachments.
* **Custom categories:** use built-in categories or create your own with icons from the in-app vector catalog.
* **Debts and installments:** track one-time debts, flat monthly installments, and **variable monthly installment schedules** (such as PayLater or BNPL bills). Import directly from **AI-ready JSON** using built-in **Copy Rules** (paste into ChatGPT, Gemini, or Claude alongside a spreadsheet screenshot or bill list). Includes compact Normal and per-creditor Monthly views, filters, charts, statistics, partial payments with automatic rollover, mixed-wallet monthly settlement, and per-action undo.
* **Recurring bills:** schedule monthly reminders that turn into real transactions only when you tap Pay or Receive.
* **Future cashflow:** project balances starting from the current month without guessing from past spending. Configure planned income, planned expenses, routine costs, and per-month toggles or amount reductions for debts and plans.
* **Spend Limiter and goals:** monitor category budgets on **daily, weekly, monthly, or custom billing-day cycles**, and track savings goals with target dates and photos.

### 2. Tasks and time management (planned)

* Local-first task tracking and personal priority management without cloud lock-in.

### 3. Calendars (planned)

* An on-device schedule linked to your tasks and recurring bill due dates.

---

## Screenshots

<p align="center">
  <img src="./docs/screenshots/01-dashboard.png" alt="Dashboard (Light Mode)" width="24%" />
  <img src="./docs/screenshots/02-wallets.png" alt="Wallets with net worth and 12-month cashflow chart" width="24%" />
  <img src="./docs/screenshots/03-tools.png" alt="Tools bento hub with custom flat icons" width="24%" />
  <img src="./docs/screenshots/04-transactions.png" alt="Transaction history, rolling chart, and category donut" width="24%" />
</p>
<p align="center">
  <sub>Dashboard · Wallets · Tools · Transactions</sub>
</p>

<p align="center">
  <img src="./docs/screenshots/05-add-transaction.png" alt="Add transaction screen with currency selector, wallet chips, and searchable category picker" width="24%" />
  <img src="./docs/screenshots/06-hutang.png" alt="Debts and installments with variable schedules and JSON import shortcut" width="24%" />
  <img src="./docs/screenshots/07-future.png" alt="Future cashflow projection with 4-series chart and monthly ledger" width="24%" />
  <img src="./docs/screenshots/08-dashboard-dark.png" alt="Dashboard in Orbital Graphite Dark Mode" width="24%" />
</p>
<p align="center">
  <sub>Add Transaction · Debts &amp; Installments · Future Cashflow · Dark Mode (sample data)</sub>
</p>

---

## Design & Typography

Xenon `3.4.0` uses the **Orbital Graphite Material 3 — Flat Design** visual system:

* **Calm Light & Dark palettes:** neutral paper canvas (`#F7F7F8` / `#FFFFFF`) paired with soft editorial pastels in Light Mode, and crisp dark slate (`#0D0F12` / `#16191F`) in Dark Mode.
* **Offline-first typography:** bundled **`Newsreader`** serif headings paired with **`Inter`** UI/tabular numerals (`tnum`) for crisp balance alignment.
* **Flat precision:** `0 dp` elevation across cards and surfaces separated by hairline borders, full-pill controls, and custom flat geometric duotone icons (`XenonIcons`).

---

## Download & Install

1. Open the **[Releases](https://github.com/andrr64/Xenon-Personal-Intelligence/releases)** page.
2. Download `xenon-<version>.apk` from the **Assets** section of the latest release.
3. Open the APK on your phone and allow installation from your browser or file manager if prompted.

Releases are signed with the same certificate every time, so updates install directly over an existing version without losing data. Requires **Android 10 or newer** (`minSdk 29`).

---

## Security & Privacy

* **Encrypted at rest:** all records live in a local Room database encrypted with **SQLCipher (AES-256)**.
* **Hardware-bound keys:** the Data Encryption Key (DEK) is wrapped by a key derived from your PIN (**Argon2id**) and bound to the Android Keystore.
* **Auto-lock lifecycle:** leaving the app clears active ViewModels, closes the database, and zeroes the DEK in memory.
* **Screenshot protection:** `FLAG_SECURE` blocks screenshots and hides content in the Recent Apps switcher.
* **Encrypted backups:** export and restore full backups (format `v7`) protected by a password or Recovery Code. API keys stay excluded unless you opt in.
* **Minimal network footprint:** data leaves your phone only when you export a backup, manually check for updates in Settings › About, or enable optional AI features.

---

## Optional AI Assistant

Xenon includes a modular text assistant (`domain/assistant`) that stays off until you explicitly enable it.

* **Editorial chat experience:** symmetric user and assistant bubbles with safe offline Markdown rich-text rendering and `Newsreader` typography for AI replies.
* **Bring your own key (BYOK):** connect **Gemini**, **OpenAI**, **Claude**, **OpenRouter**, or a custom OpenAI-compatible endpoint with automatic key failover.
* **Opt-in by design:** remote LLM intent resolution runs only with your explicit consent.
* **Strict guardrails:** any action that deletes data always requires explicit confirmation.

---

## Building from Source

**Requirements:** JDK 11, Android SDK (`compileSdk 36`, `targetSdk 36`, `minSdk 29`), and an Android 10+ device or emulator. The Gradle wrapper (`Gradle 9.3.1`, `AGP 9.1.1`) is included.

```powershell
# Build debug APK
.\gradlew.bat :app:assembleDebug

# Build signed release APK (requires untracked keystore.properties)
.\gradlew.bat :app:assembleRelease

# Run unit tests
.\gradlew.bat :app:testDebugUnitTest

# Run full test suite (unit + instrumented tests on AVD)
.\scripts\test-avd.ps1
```

<details>
<summary>Architecture overview</summary>

Xenon is a single-module `:app` project with strict three-layer boundaries:

| Layer | Packages | Responsibility |
| --- | --- | --- |
| **UI** | `feature/`, `navigation/`, `core/ui/` | Jetpack Compose (Material 3) screens, ViewModels, `XenonIcons`, shared design system |
| **Domain** | `domain/` | Pure Kotlin models, repository contracts, use cases, assistant logic (no Android or Room imports) |
| **Data** | `data/` | Room over SQLCipher, Argon2id/Keystore crypto, backup codec, AI clients, update checks |

Core invariants: money is always stored as whole-rupiah `Long` (never `Double` or `Float`), wallet balances are computed from initial balance plus transactions, and Room schemas are exported and committed (`app/schemas/`, currently `v13`) with no destructive migrations.

</details>

<details>
<summary>Project documentation (written in Indonesian)</summary>

* [docs/architecture/00-baca-ini-dulu.md](docs/architecture/00-baca-ini-dulu.md): architecture entry point and core rules
* [docs/adr/](docs/adr/): Architecture Decision Records
* [docs/design-system.md](docs/design-system.md): Orbital Graphite UI components, tokens, and styling rules
* [docs/versioning.md](docs/versioning.md): versioning scheme and release format
* [docs/update-check.md](docs/update-check.md): public release repository and update-check flow
* [docs/debug-avd.md](docs/debug-avd.md): running and debugging on an emulator
* [docs/feature-workflow.md](docs/feature-workflow.md): feature development and emulator testing workflow

</details>

---

## Frequently Asked Questions

**Do I need an account or internet connection?**
No. Xenon works completely offline. The network is only used when you export a backup, manually check for updates, or enable the optional AI assistant.

**What happens if I forget my PIN?**
Your database is encrypted with a key bound to your PIN and cannot be opened without it. Keep your Recovery Code and an encrypted backup stored safely.

**Do I need an AI API key to use Xenon?**
No. The assistant is optional. All finance features, including JSON debt import with Copy Rules (for use in external AI chats), work without any API key.

**Is the app available in English?**
Not yet. The app interface is currently in Indonesian, while this README is provided in English.

**Where is my data stored?**
Strictly on your phone inside an encrypted SQLCipher database. Nothing is uploaded anywhere unless you export a backup yourself.
