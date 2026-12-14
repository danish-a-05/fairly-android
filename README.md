# Fairly — scan a receipt, split it fairly

An Android app that reads a receipt with the camera, lets you tap who had what, and
works out the **fewest payments** needed to settle everyone across all your shared bills.

Built with **Kotlin, Jetpack Compose and Material 3**, following MVVM with Hilt
dependency injection, with secure authentication and a design system shaped by
Nielsen's usability heuristics.

> Screenshots: add 3–4 here (Home, Assign, Split, Group) once you've run the app.

---

## Features

- **Receipt flow**: Scan → Check → Assign → Split, with a visible 3-step progress indicator
- **OCR safety net**: warns when scanned items don't match the printed total
- **Shared items**: tap several people on one item; split to the exact cent
- **Fair tax and tip**: split in proportion to what each person ordered, or equally
- **Groups** with live balances for each member
- **Debt simplification**: "A owes B, B owes C" becomes "A pays C"
- **Activity** with search, category filters and monthly grouping
- **Insights**: your own share of spending by month and category
- **Secure accounts**: Firebase Auth, or hardened on-device accounts in demo mode
- **App lock** with fingerprint or screen lock
- Undo for deletions, share balances to WhatsApp or any app, light and dark themes

## Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.1 |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Architecture | MVVM, unidirectional data flow with `StateFlow`, repository pattern |
| DI | Hilt (KSP) |
| Persistence | DataStore (settings); in-memory repository (ready for Room) |
| Auth | Firebase Authentication / PBKDF2 on-device fallback |
| Security | BiometricPrompt, FLAG_SECURE, network security config, backup exclusion |
| Testing | JUnit 4 unit tests for split maths, debt simplification, hashing and validation |
| CI | GitHub Actions: build and unit tests on every push |

## Architecture

```
app/src/main/java/com/fairly/app
├── core/
│   ├── money/        Money value class (integer cents, never floats)
│   ├── split/        SplitCalculator (largest-remainder rounding), DebtSimplifier
│   └── security/     PasswordPolicy, PasswordHasher, BiometricAuth, AppLockManager
├── data/
│   ├── auth/         AuthRepository + Firebase and Local implementations
│   ├── expenses/     ExpenseRepository (single source of truth) + sample data
│   ├── settings/     DataStore-backed preferences
│   └── model/        Person, Group, Receipt, LineItem, Debt
├── di/               Hilt module (picks the auth back-end at build time)
└── ui/
    ├── theme/        Design tokens: colour, type, spacing, shape
    ├── components/   Shared building blocks (ScreenScaffold, ReceiptSurface, ...)
    ├── navigation/   Bottom navigation + routes
    └── onboarding · auth · lock · home · groups · scan · receipt · activity · settings
```

Screens read a single `StateFlow` from their ViewModel and send events back up, so
the UI is a pure function of state.

### The interesting algorithms

- **Exact splitting**: `SplitCalculator.allocate` uses the *largest remainder method*,
  so €10 split three ways is €3.34 / €3.33 / €3.33 and shares always add up to the bill.
- **Debt simplification**: `DebtSimplifier` greedily matches the biggest creditor with
  the biggest debtor using two priority queues: O(n log n), at most n − 1 payments.

## Getting started

1. Open the project in **Android Studio** (Ladybug or newer).
2. Let Gradle sync. The first sync downloads dependencies.
3. Run on an emulator or phone (Android 8.0+), or use **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.

The app runs immediately in **demo mode** with sample data and on-device accounts.

### Enable cloud accounts (optional)

1. Create a Firebase project and add an Android app with your `applicationId`.
2. In Firebase console → Authentication, enable **Email/Password**.
3. Download `google-services.json` into `app/`.
4. Rebuild. The app switches to Firebase automatically (`BuildConfig.FIREBASE_ENABLED`).

`google-services.json` is git-ignored. Don't commit it to a public repo.

### Run the tests

```bash
./gradlew testDebugUnitTest
```

## Design

See **[DESIGN.md](DESIGN.md)** for the visual design rationale and how each of
Nielsen's 10 usability heuristics is applied, and **[SECURITY.md](SECURITY.md)** for
the security design.

## Roadmap

- [ ] Camera scanning with ML Kit Document Scanner + Text Recognition
- [ ] Receipt parser that pairs item names with prices (with tests on real receipts)
- [ ] Room database for persistence
- [ ] Firestore sync so group members see the same balances
- [ ] Home-screen widget ("You owe €12.50 total")
- [ ] Multi-currency trips
- [ ] Revolut payment links with the amount pre-filled

## Licence

MIT. See `LICENSE`.
