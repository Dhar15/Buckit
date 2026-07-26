# Buckit

A personal Android app for virtually splitting a shared bank account into named wallets — without moving a single rupee.

---

## The Problem

When multiple people share one bank account, the balance is a single number that tells you nothing about whose money is whose. Buckit solves this by maintaining virtual allocations on top of your real balance — purely on your device, with no cloud, no login, and no third party involved.

---

## How It Works

Your bank account holds ₹50,000. Inside Buckit, you decide:

| Wallet | Balance |
|--------|---------|
| Mom    | ₹30,000 |
| Sister | ₹3,000  |
| Me     | ₹17,000 |

When a transaction happens, Buckit detects the SMS, notifies you, and asks one question: *who does this belong to?* One tap. Done. The right wallet updates automatically.

---

## Features

### Core
- **Virtual wallets** — split one real balance into named allocations that always sum to your actual bank balance
- **SMS transaction detection** — automatically parses bank SMS messages and fires a classification prompt
- **One-tap classification** — assign a detected transaction to a wallet in a single tap, directly from the notification
- **Manual transactions** — add debits or credits manually when needed
- **Wallet-to-wallet transfer** — move money between wallets without affecting the total
- **Balance reconciliation** — sync your recorded balance with the actual bank balance at any time

### Transaction History
- Full log of all transactions per wallet and across the account
- Filter by debit or credit
- Source tagged as SMS or Manual

### Smart Banners
- Unclassified transactions appear as individual staggered banners on the home screen — one per transaction, color-coded by type
- Permission warnings appear inline if SMS or notification access is revoked, with a one-tap link to Settings

### Privacy First
- Entirely local — SQLite database on device, no cloud sync
- No login, no account, no internet dependency
- No analytics, no ads

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM + StateFlow |
| Database | Room (SQLite) |
| Dependency Injection | Hilt |
| SMS Detection | BroadcastReceiver |
| Minimum SDK | Android 8.0 (API 26) |

---

## Project Structure

```
app/src/main/java/com/buckit/
│
├── data/
│   ├── db/                  # Room entities, DAOs, database definition
│   └── repository/          # BuckitRepository — single source of truth
│
├── domain/
│   └── model/               # Core models: BankAccount, Wallet, Transaction, PendingTransaction
│
├── service/
│   └── SmsReceiver.kt       # BroadcastReceiver — detects bank SMS, fires notifications
│
├── ui/
│   ├── screens/
│   │   ├── HomeScreen.kt        # Balance hero, wallet cards, pending banners
│   │   ├── ClassifyActivity.kt  # Opened from notification — one-tap wallet assignment
│   │   ├── SetupScreen.kt       # First-launch account and wallet creation
│   │   ├── PermissionGateScreen.kt  # First-launch permission flow
│   │   └── OtherScreens.kt     # History, Wallet Detail, Manual TX, Transfer, Reconcile, Manage Wallets
│   └── theme/
│       └── Theme.kt            # BuckitTokens, BuckitColors, typography
│
├── util/
│   └── SmsParser.kt            # Strategy-pattern SMS parsers (DCB, HDFC, Axis, Generic)
│
├── AppModule.kt                # Hilt DI module + BuckitApp
└── MainActivity.kt             # Navigation host + SplashViewModel
```

---

## SMS Parsing

Buckit uses a strategy pattern for SMS parsing. Each bank has its own parser class; a central registry tries them in order and falls back to a generic parser.

**Currently supported banks:**
- DCB Bank (`JD-DCBANK-T`)
- HDFC Bank
- Axis Bank
- SBI, ICICI, Kotak, Yes Bank, IndusInd, Federal Bank
- Generic fallback (covers most Indian bank formats)

**Adding a new bank** requires one new class implementing `BankSmsParser`:

```kotlin
class MyBankSmsParser : BankSmsParser {
    override fun canParse(sender: String, body: String): Boolean { ... }
    override fun parse(sender: String, body: String): ParsedSms? { ... }
}
```

Register it in `SmsParserRegistry.parsers` before `GenericBankSmsParser`.

---

## Getting Started

### Prerequisites
- Android Studio Hedgehog or later
- Android device or emulator running API 26+

### Build

1. Clone the repo
2. Open the `Buckit/` folder in Android Studio
3. Let Gradle sync complete
4. Run on a physical device (recommended — SMS detection requires real messages)

### Permissions Required

| Permission | Purpose |
|-----------|---------|
| `RECEIVE_SMS` | Detect incoming bank messages |
| `READ_SMS` | Parse message content |
| `POST_NOTIFICATIONS` | Show classification prompt |

Permissions are requested on first launch. If revoked later, a warning banner appears on the home screen with a direct link to app settings.

---

## Data Model

```
BankAccount
  └── Wallet (many)
        └── Transaction (many)

PendingTransaction   ← temporary, cleared after classification
```

All monetary values are stored as `Long` in **paise** (1 ₹ = 100 paise) to avoid floating-point precision issues.

---

## Design

Buckit uses a custom dark theme built around a single gold accent — designed to feel like a premium physical wallet rather than a generic finance dashboard.

| Token | Value | Usage |
|-------|-------|-------|
| `Ink` | `#0A0A0F` | App background |
| `InkRaised` | `#131318` | Card surfaces |
| `Gold` | `#C9A96E` | Primary accent, CTAs |
| `Debit` | `#E05C5C` | Debit amounts, warnings |
| `Credit` | `#4CAF7D` | Credit amounts, success states |

---

## Roadmap

Features not yet implemented but architecturally supported:

- [ ] Multiple bank accounts
- [ ] Home screen widget
- [ ] CSV export
- [ ] Backup and restore
- [ ] PIN / biometric lock
- [ ] AI-predicted wallet assignment
- [ ] Search across transactions

---

## License

Personal use. Not published to Play Store.