# Astor

Personal Android app for tracking who you owe and who owes you, with partial payment logging and scheduled due-date reminders.

I kept forgetting personal debts and risking awkward misunderstandings, so I built Astor to keep every balance, due date, and payment in one synced ledger.

## Screenshots

| Debt detail | Ledger | Payment history | Record payment |
| --- | --- | --- | --- |
| <img src="docs/screenshots/astor_debt_detail.png" alt="Astor debt detail screen showing remaining balance in pesos and reminder toggle" width="190" /> | <img src="docs/screenshots/astor_ledger.png" alt="Astor ledger list screen with search bar and filter chips" width="190" /> | <img src="docs/screenshots/astor_payment_history.png" alt="Astor payment history grouped by month" width="190" /> | <img src="docs/screenshots/astor_record_payment.png" alt="Astor record payment sheet with partial and full amount chips" width="190" /> |

## Features

- **Track both sides of every debt:** Separate entries for **I Owe** and **Owed to Me** with remaining balance progress bars in Philippine pesos (`PHP`).
- **Search and filter quickly:** Filter by All, I Owe, Owed to Me, or Settled, and search by name, title, or note.
- **Record partial or full payments:** Quick chips for full remaining balance or 50%, payment date picker, method tags (Bank Transfer, Cash, Card, Check), and optional memos.
- **Due-date reminders:** Per-debt toggle that schedules an Android reminder notification before the due date.
- **Monthly payment history:** Chronological log grouped by month showing paid-out and received settlements.
- **Cloud sync with Google sign-in:** Backed by Firebase Authentication and Cloud Firestore so your ledger stays tied to your account.

## Tech stack

| Layer | Technology |
| --- | --- |
| Language & UI | Kotlin, Jetpack Compose, Material 3 (`Playfair Display` + `Plus Jakarta Sans`) |
| Architecture | MVVM (`Screens` -> `LedgerViewModel` -> `LedgerRepository`) |
| Auth & Database | Firebase Authentication (Google sign-in), Cloud Firestore |
| Notifications | Android `AlarmManager` (`ReminderScheduler` + `ReminderReceiver`) |

## Architecture overview

```mermaid
flowchart LR
  UI["Compose Screens & Bottom Sheets"] --> VM["LedgerViewModel"]
  VM --> Repo["LedgerRepository"]
  Repo --> FS["Cloud Firestore"]
  UI --> Auth["GoogleAuthHelper / Firebase Auth"]
  UI --> RS["ReminderScheduler"]
  RS --> AM["Android AlarmManager"]
  AM --> RR["ReminderReceiver"]
  RR --> Notif["Due-Date Notification"]
```

## How it was built

Designed and built using **AI-assisted development**. I defined the problem, directed the app structure, features, and visual direction (dark emerald and antique gold ledger palette), configured Firebase Auth and Cloud Firestore, and tested the Android flows.

## Running locally

1. Clone this repository and open it in **Android Studio**.
2. Create a Firebase project, enable **Google Sign-In** and **Cloud Firestore**, and register the Android package name.
3. Replace `app/google-services.json` with your own Firebase config file.
4. Sync Gradle and run the app on an Android emulator or physical device.

> **Security reminder:** Make sure your Cloud Firestore security rules restrict reads and writes so each signed-in user can only access their own records (`request.auth != null && request.auth.uid == userId`).

## Roadmap

- Add an export or shareable summary per debt entry.
- Expand automated unit tests for balance calculations and reminder scheduling.
- Polish the dashboard and onboarding screens with additional screenshots.
