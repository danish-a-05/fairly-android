# Fairly — Design rationale

This document explains *why* Fairly looks and behaves the way it does. Every decision
below is visible in the code; file references are given so a reviewer can check.

---

## 1. Design concept: "the receipt, made calm"

Splitting a bill is a small social negotiation, often at a noisy table, often with
mild awkwardness about money. The app's job is to make that moment **quick, fair and
drama-free**. Three ideas drive the visual design:

| Idea | How it shows up |
|---|---|
| **Familiar object** | The receipt is the hero. Cards that represent receipts have a torn zig-zag bottom edge (`ReceiptEdgeShape`), line items are set in monospace with tabular figures, and totals sit under a dashed rule, exactly like a till slip. Users already know how to read this layout. |
| **Calm, not "fintech"** | Warm paper background (`#FAF6EE`) and near-black ink (`#1C1B19`) instead of stark white and pure black. One confident evergreen (`#1F6F5C`) is the only action colour. Nothing flashes, nothing is red unless something is actually wrong. |
| **Money is never ambiguous** | A matched pair of semantic colours, green = *owed to you*, terracotta = *you owe*, and every amount is **also** labelled in words ("you owe €12.40"). Colour reinforces meaning; it never carries it alone (WCAG 1.4.1, colour-blind safe). |

### Colour system (`ui/theme/Theme.kt`)

| Token | Light | Dark | Use |
|---|---|---|---|
| Paper / background | `#FAF6EE` | `#151513` | Screen background |
| Receipt surface | `#FFFDF8` | `#1F1E1B` | Cards, receipts |
| Ink | `#1C1B19` | `#EDE8DE` | Primary text |
| Evergreen (primary) | `#1F6F5C` | `#86D5BC` | Buttons, selected states, focus |
| Owed green | `#1E7A4C` | `#8FD9AE` | Money coming to you |
| Terracotta | `#B5482F` | `#F2A48E` | Money you owe, warnings |
| Highlighter | `#F6E7A6` | `#5A5126` | "Look here" emphasis |

Dark mode is designed, not inverted: "a receipt under a desk lamp". Warm charcoal
rather than blue-black, and accent colours lifted in lightness so contrast stays
above 4.5:1 for text.

Dynamic colour (Material You) is deliberately **off**: in a money app, green and red
must mean the same thing on every phone.

### Typography

- System sans (Roboto / device default) for UI. No bundled font means a smaller APK
  and perfect rendering of every language and currency symbol.
- **Tabular numerals** (`fontFeatureSettings = "tnum"`) on every amount so columns of
  prices align digit-for-digit.
- Monospace (`ReceiptLine`) only for receipt line items. This is the one place the app
  openly imitates a till printer, so the metaphor stays special rather than gimmicky.
- Slightly tightened letter-spacing on large headings for a more editorial feel.

### Spacing, shape and touch

- A strict **4-point spacing scale** (`Spacing.xs…xxl`). No arbitrary margins.
- Corner radii grow with element size: 6 → 10 → 16 → 24 → 32dp.
- Every interactive element is at least **48×48dp** (`Spacing.touch`).
- Primary buttons are 56dp tall, full-width and anchored at the bottom of flows,
  within thumb reach on large phones.

### Iconography & illustration

Material Symbols (outlined) throughout, filled only for the selected tab.
Onboarding "illustrations" are built from the app's own components (a mini receipt
with highlighted line), so they load instantly and always match the theme.
The launcher icon is a receipt split down the middle by a dashed line: the whole
product in one shape.

---

## 2. Nielsen's 10 usability heuristics, applied

| # | Heuristic | Where and how |
|---|---|---|
| 1 | **Visibility of system status** | Scanning shows each stage in words ("Finding the edges…", "Reading the text…") with a progress bar, announced to TalkBack via a live region (`ScanScreen`). Buttons show a spinner and "Please wait…" while busy (`PrimaryButton`). The scan flow has a 3-step indicator ("1. Check · 2. Assign · 3. Split"). Onboarding has page dots. Per-person totals update live as you assign items. Every save shows a confirmation snackbar. |
| 2 | **Match between system and the real world** | The receipt metaphor. Plain language everywhere: "Who had what?", "You owe Aoife", "Fewest payments to settle", never "debit/credit" or "liabilities". Friendly dates ("Yesterday", "Monday"). Currency formatted in the user's locale. |
| 3 | **User control and freedom** | Onboarding is skippable. Every screen has back or close. **Close (✕)** is used for abandonable flows and **Back (←)** for normal navigation, so the icon tells you whether leaving loses work. Deleting an item or receipt offers **Undo**. All OCR output is editable. "Split evenly" resets assignments in one tap. Lock screen has a "Sign out instead" escape hatch so no one is ever stuck. |
| 4 | **Consistency and standards** | A single `ScreenScaffold` for every screen: title, back button and actions always in the same place. One filled button per screen; secondary actions are outlined. Material 3 components and Android conventions (bottom navigation, system back, share sheet). One shared message bar (`Messenger`) so confirmations and Undo always look the same. |
| 5 | **Error prevention** | The **totals check**: if scanned items don't add up to the printed total, a warning says by how much before anyone is charged wrongly. Live password checklist ticks rules off as you type instead of failing on submit. Destructive actions (discard, delete, sign out) need confirmation; account deletion also needs your password. Money is stored as integer cents, so rounding can't silently lose a cent. Double-taps on submit are ignored. |
| 6 | **Recognition rather than recall** | People appear as named avatars with consistent colours (derived from their id) on every screen. Items are assigned by tapping name chips, no typing. Group picker shows emoji and name. Category chips show icon and label. |
| 7 | **Flexibility and efficiency of use** | Three ways in: big centre **Scan** tab, Home quick actions, or "Add receipt" from inside a group (pre-selects that group). "Type it in instead" for when the camera isn't practical. Keyboard "Next/Done" moves between fields. Search plus category filter in Activity. |
| 8 | **Aesthetic and minimalist design** | One primary action per screen. Home shows only what needs attention: your net balance, who to settle with, and the last few receipts. Insights shows *your share*, not the whole bill, because that's the number people care about. |
| 9 | **Help users recognise, diagnose and recover from errors** | Every error says what happened **and** what to do: "You seem to be offline. Check your connection and try again." Errors appear next to the field that caused them. Sign-in errors are intentionally vague about which field was wrong (security), but still tell you the next step ("…or reset your password"). |
| 10 | **Help and documentation** | Searchable-by-question Help & FAQ answers real questions ("Where do rounding cents go?"). Empty states teach: they say what belongs there, why it's useful, and offer the one action to take. Short contextual hints sit under controls (e.g. what "split tip by what they had" means). |

---

## 3. Accessibility

- All icons that convey meaning have content descriptions; decorative ones are `null`.
- Balance rows, payment rows and charts have merged, readable TalkBack descriptions
  ("Aoife pays You €12.40").
- Colour is never the only signal (balances, password rules, errors all have text/icons).
- 48dp minimum touch targets; text respects the system font size.
- Scan progress uses a polite live region.
- Layouts cap width at 480dp on auth screens so they stay readable on tablets and foldables.

---

## 4. Motion

Motion explains change rather than decorating it: fade-through between top-level states
(onboarding → sign-in → app), a short slide for forward navigation, animated progress
for password strength, onboarding dots that stretch to show the current page, and a
scan line while the receipt is being read. Durations stay short (≤ 300ms for UI).
