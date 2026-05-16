# Trackify — App Design Prompt for AI Design Tools

> Use this document as input to an AI design tool (Galileo AI, Uizard, v0, Figma AI, etc.)
> to generate screens, flows, and components for the Trackify mobile/web client.
> The document is self-contained — no other context is required.

---

## 1. Product Overview

**Trackify** is a personal and team expense tracker that helps individuals and groups manage their
finances across multiple accounts. Users can record income, expenses, and transfers; set spending
budgets; track savings goals; and analyze financial trends through rich reports.

The app supports a **multi-organization model**: every user gets a private *Personal* organization
automatically on signup (cannot be deleted). They can also create or join *Shared* organizations
for families, couples, or small teams. All financial data — accounts, transactions, categories,
budgets, goals — belongs to an organization, not the individual. Users switch between organizations
inside the app without logging out again.

**Core objects users work with:** Accounts · Transactions (Income / Expense / Transfer) ·
Categories (hierarchical, INCOME or EXPENSE type) · Tags · Budgets (multi-category spending limits)
· Goals (savings targets with deadlines) · Reports.

**Target platform:** Mobile-first (iOS and Android) with web parity. Design language: clean,
modern, Material 3 or iOS Human Interface Guidelines. Financial data must be immediately scannable
— large amounts, clear color semantics, minimal chrome.

---

## 2. Auth Flows

### 2a. Register Screen

**Fields:** Display Name · Email · Password · Confirm Password

**Primary CTA:** "Create Account"

- On success the server issues a JWT token and silently creates a Personal organization for the user.
  Navigate to the Home screen.
- If the user's email has pending organization invitations, show a dismissible banner or modal:
  "You have N pending organization invitations — View Invitations."
- Secondary link at bottom: "Already have an account? Sign In"

---

### 2b. Login Screen

**Fields:** Email · Password

**Primary CTA:** "Sign In"

- "Forgot password?" link — shown but disabled (out of scope for v1; display greyed out with
  tooltip "Coming soon").
- Secondary link: "Don't have an account? Register"

---

### 2c. Organization Switcher (in-app — no re-authentication required)

Accessible from every screen via the **top app bar**: show current org name + avatar chip.
Tapping opens a **bottom sheet** (or side drawer on tablet/web) listing all organizations the user
belongs to.

**Each org row shows:**
- Org name
- "PERSONAL" badge for the auto-created personal org
- Role chip for shared orgs: OWNER · ADMIN · MEMBER

**At the bottom of the list:**
- "＋ Create Organization" → inline name-input dialog → creates a new Shared org

**Pending invitations surface here** as special rows above the org list:
- "You've been invited to [Org Name] by [Inviter]" with **Accept** and **Decline** action buttons

Selecting an org switches the active organization context; the app reloads all dashboard data
automatically.

---

### 2d. Logout

Located in the **Profile / Settings** section (accessible from the "More" tab or top-bar avatar).

Show a confirmation dialog: "Sign out of Trackify?" → **Sign Out** (destructive) / Cancel.
On confirm: clear the stored token and navigate to the Login screen.

---

## 3. Primary / Home Screen (Dashboard)

The home screen is the daily entry point. It should feel like an at-a-glance financial health
summary — not a data dump.

**Top app bar:** Current org name chip (→ org switcher) + notification bell + user avatar

**Content (vertically scrollable):**

---

### Section 1 — Account Summary Row

Horizontal scrollable row of account cards.

**Each card:**
- Account name
- Currency code (e.g., USD)
- Current balance in large bold text
- Subtle trend arrow placeholder (▲ / ▼ vs. last month)

Last card in the row: **"＋ Add Account"** shortcut card (outlined, dashed border).

Tapping any account card navigates to the **Account Detail** screen.

---

### Section 2 — This Month Summary

Two stat tiles side by side, full-width row:

| Tile | Color | Value |
|------|-------|-------|
| Total Income | Green (#4CAF50) | Sum of INCOME transactions in current calendar month |
| Total Expenses | Red (#F44336) | Sum of EXPENSE transactions in current calendar month |

Tapping a tile navigates to the **Transaction List** pre-filtered by type and current month.

---

### Section 3 — Recent Transactions

Section header: "Recent Transactions" + "View All →" link

List of the **5 most recent** transactions. Each row:
- Left: category icon circle (colored) + category name
- Center: description (truncated to 1 line) + date
- Right: amount, color-coded (green for income, red for expense, blue for transfer)

Swipe left on a row → reveal quick **Delete** action (red, trash icon). On delete show undo toast
for 4 seconds.

---

### Section 4 — Budget Highlights

Section header: "Budgets" + "View All →" link

Horizontal scrollable row of budget summary cards.

**Each card:**
- Budget name
- Period label (e.g., "May 2026 · Monthly")
- Progress bar (full width of card)
- `$spent / $limit` below bar
- Days remaining (e.g., "19 days left")
- Progress color: green (< 75%) · amber (75–99%) · red (≥ 100% — "Over Budget")

Empty state: "No budgets yet. Tap ＋ to create one."

---

### Section 5 — Active Goals

Section header: "Goals" + "View All →" link

Horizontal scrollable row of goal cards.

**Each card:**
- Goal name
- Circular progress ring (% of target saved)
- `$saved / $target` label
- Deadline countdown: "12 days left" / "3 months left" / "Achieved!" / "Expired"
- Status badge: **ACTIVE** (blue) · **ACHIEVED** (green) · **EXPIRED** (grey)

---

**Floating Action Button (FAB):** Large "＋" center-bottom → opens Quick Add bottom sheet (§4).

---

## 4. Add Expense / Income Flow

This flow should be fast. It is the most-used action in the app — optimize for speed, not
completeness.

### 4a. Quick Add Bottom Sheet

Opens as a full-height modal bottom sheet from the FAB or any "＋" transaction button.

**Top:** Two tabs — **Expense** | **Income** (toggle; defaults to Expense)

**Primary fields (always visible):**

| Field | Detail |
|-------|--------|
| Amount | Large numpad-style input, monospaced font, currency symbol prefix |
| Account | Dropdown chip, defaults to last-used account |
| Category | Searchable modal; shows hierarchical EXPENSE or INCOME categories matching the active tab |
| Date | Defaults to today; tap → inline calendar picker |

**Optional fields (collapsed by default; expand via "＋ More details" toggle):**

| Field | Visible on tab |
|-------|---------------|
| Description | Both |
| Tags | Both (multi-select chips from org tag list) |
| Link to Budget | Expense only |
| Link to Goal | Income only |

**Primary CTA:** "Save Expense" / "Save Income"
On save: close sheet, show toast "Expense saved — **Undo**" (4 s).

**Secondary link at bottom:** "Add Transfer →" → opens Transfer Flow (§4b).

---

### 4b. Transfer Flow

Separate bottom sheet or full screen.

**Fields:**
- From Account (dropdown)
- To Account (dropdown; cannot equal From Account)
- Amount
- Date (defaults to today)
- Description (optional)

Note: Category, Tags, Budget, and Goal are **not applicable** for transfers — hide these fields.

**CTA:** "Transfer"

A transfer creates two linked transaction records on the backend (TRANSFER_OUT + TRANSFER_IN). The
UI shows transfers as a single entry with a ⇄ icon.

---

### 4c. Edit Transaction Screen

Full screen (not bottom sheet) with same layout as Quick Add, pre-populated.

**For transfer transactions:** Amount and Date remain editable. Category, Budget, Goal fields are
hidden. Show informational chip: "This is part of a transfer — edit both sides together."

**Destructive action:** "Delete Transaction" button at the bottom (red, outlined). Tap → confirmation
dialog. For transfers, warn: "Deleting this will also delete the paired transfer entry."

---

## 5. Account Management

### 5a. Account List Screen

Accessible from the Home account row header or the **More** tab → Accounts.

**Header:** "Net Worth: $X,XXX.XX" (sum of all account balances in display currency)

**Each row:** Account name · Currency flag/code · Balance (right-aligned, bold)

Tap row → Account Detail.

Top-right "＋" button (or FAB) → Create Account screen.

---

### 5b. Create / Edit Account Screen

**Fields:**

| Field | Detail |
|-------|--------|
| Account Name | Text input, required |
| Currency | Searchable dropdown, ISO 4217 codes with flag icon and full name |

On edit, **Balance is read-only** — shown as an informational tile: "Balance is updated
automatically by your transactions."

**CTA:** "Save Account"

Role restriction: Only OWNER and ADMIN can edit or delete accounts. For MEMBERs, show the edit
screen in view-only mode with a locked banner.

---

### 5c. Account Detail Screen

**Header:** Account name (large) · Balance (very large, bold) · Currency

**Body:** Paginated transaction list scoped to this account (20 per page), same row format as
Home §3. Pull-to-refresh.

Filter bar below header: All Types · Income · Expense · Transfer (chip filter)

**Top-right actions:**
- Pencil icon → Edit Account screen
- Trash icon → Delete (shows confirmation dialog). If the account has transactions, the button is
  disabled and shows tooltip: "Remove all transactions from this account before deleting."

---

## 6. Budget Creation & Management

### 6a. Budget List Screen

Accessible from Home §4 "View All" or More → Budgets.

Card list, each card:
- Budget name
- Period label (e.g., "May 2026 · Monthly")
- Horizontal progress bar
- `$spent of $limit`
- Status chip: **On Track** (green) · **At Risk** (amber) · **Over Budget** (red)

FAB "＋" → Create Budget (two-step wizard).

---

### 6b. Create / Edit Budget — Step 1: Details

| Field | Detail |
|-------|--------|
| Budget Name | Text, required |
| Budget Amount | Numeric, required — this is the spending *limit* |
| Period Type | Segmented control: **Monthly** \| **Yearly** \| **Custom** |
| Start Date | Visible only for Custom; date picker |
| End Date | Visible only for Custom; date picker, must be after Start Date |

For Monthly/Yearly: start and end dates are computed automatically (current month or year) and
shown as an informational label below the selector.

"Next →" → Step 2.

---

### 6c. Create / Edit Budget — Step 2: Categories

Full-screen category picker (EXPENSE categories only).

- Hierarchical list with checkboxes (parent categories expand to show children)
- Selected categories shown as removable chips in a header strip
- Search bar to filter by name
- Validation: at least one category must be selected

**CTA:** "Save Budget"

---

### 6d. Budget Detail Screen

**Header:** Budget name · Period · `$X of $Y limit`

Large horizontal progress bar (full width, color-coded).

**Breakdown list:** Each linked category as a row:
- Category name
- Amount spent in that category (right-aligned)
- Mini progress bar relative to overall budget

**Actions:** Edit (pencil) · Delete (trash, with confirmation).

---

## 7. Goal Creation & Management

### 7a. Goal List Screen

Accessible from Home §5 "View All" or More → Goals.

Card list, each card:
- Goal name
- Circular progress ring (large, center of card)
- `$saved / $target` and percentage
- Countdown: "12 days left" / "Achieved!" / "Expired"
- Status badge: **ACTIVE** (blue) · **ACHIEVED** (green, checkmark) · **EXPIRED** (grey)

FAB "＋" → Create Goal screen.

---

### 7b. Create / Edit Goal Screen

| Field | Detail |
|-------|--------|
| Goal Name | Text, required |
| Target Amount | Numeric, required |
| Target Date | Date picker; on create, must be a future date |
| Description | Multi-line text, optional |

**CTA:** "Save Goal"

Progress is accumulated automatically from any Income or Transfer-In transaction linked to this
goal at the time of entry. There is no manual "mark as saved" toggle.

---

### 7c. Goal Detail Screen

**Header:** Goal name · Status badge

**Center:** Large circular progress ring with `$saved / $target` and `XX%` inside

**Below ring:** Deadline countdown in large text ("12 days remaining")

**Linked Transactions section:** List of all Income and Transfer-In transactions tagged to this
goal, same row format as Home §3.

**Actions:** Edit (pencil) · Delete (trash, with confirmation).

---

## 8. Reporting Screen

The Reporting screen is a dedicated tab in the bottom navigation. It is the analytics hub — users
come here to understand patterns, not enter data.

### 8a. Reporting Landing Screen Layout

**Top bar:** "Reports" title + **filter icon** (→ Filters Panel) + **"Compare"** toggle button

**Global date range chip** (e.g., "This Month ▾") just below the top bar — applies to all report
cards. Tap → date range picker (presets: This Week · This Month · Last Month · Last 3 Months ·
Last 6 Months · This Year · Custom).

**Body:** Vertically scrollable stack of full-width report cards.

---

### Card 1 — Spending by Category

**Chart type:** Donut chart

**API:** `GET /api/reports/aggregated?groupBy=CATEGORY&transactionType=EXPENSE&topN=5`

**Default period:** Current calendar month

- Donut slices for top 5 EXPENSE categories; remaining merged into a grey "Other" slice
- Legend below chart: color swatch · category name · amount · percentage
- Tap a slice → navigate to Transaction List filtered by that category + current period
- **Tab toggle above chart:** Expense | Income (switches `transactionType` parameter; Income tab
  shows INCOME categories instead)

---

### Card 2 — Income vs. Expense Trend

**Chart type:** Dual-series line chart (smooth curves); can toggle to grouped bar chart

**API:** `GET /api/reports/trend?metrics=INCOME,EXPENSE&interval=MONTH`

**Default period:** Last 6 months

- X-axis: months; Y-axis: currency amount
- Line 1 (green): Income per month
- Line 2 (red): Expenses per month
- **Toggle:** "Show Net Balance" → adds a third line (blue, dashed) for INCOME − EXPENSE
- Tap a data point → show tooltip with exact values for that month
- Tap-and-hold a data point → option to drill down to week or day interval

---

### Card 3 — Budget Progress

**Chart type:** Horizontal stacked progress bars (one per budget)

**API:** `GET /api/reports/budgets`

Each budget row:
- Budget name (left) + period label (right)
- Full-width horizontal progress bar
- `$spent / $limit` label
- Status chip: **On Track** · **At Risk** · **Over Budget**
- Color: green (< 75%) · amber (75–99%) · red (≥ 100%)

Empty state card: "No budgets set up yet." + "Create Budget" CTA button.

"Manage Budgets →" link at the bottom of the card.

---

### Card 4 — Net Balance Over Time

**Chart type:** Area chart (single series)

**API:** `GET /api/reports/trend?metrics=BALANCE&interval=DAY`

**Default period:** Current calendar month

- X-axis: days; Y-axis: cumulative net balance (INCOME − EXPENSE, day by day)
- Filled area: green when balance is positive, red when negative
- Zero line clearly marked
- Tap data point → tooltip with that day's net balance

---

### Card 5 — Income Breakdown

**Chart type:** Donut chart (same style as Card 1)

**API:** `GET /api/reports/aggregated?groupBy=CATEGORY&transactionType=INCOME&topN=5`

**Default period:** Current calendar month

- Shows income sources by category (top 5 + "Other")
- Same legend and tap-to-filter behavior as Card 1
- No tab toggle (always INCOME)

---

### 8b. Filters Panel

Opens as a bottom sheet from the filter icon.

| Filter | Input type |
|--------|-----------|
| Date Range | Preset chips + custom date range pickers |
| Accounts | Multi-select checklist (shows all org accounts) |
| Grouping Interval | Segmented control: Day \| Week \| Month (applies to trend cards) |

"Apply Filters" CTA — updates all visible report cards simultaneously.

---

### 8c. Comparison Mode

Activated by tapping **"Compare"** toggle in the top bar.

- All cards switch to a split view: **Current Period** (left/top) vs. **Previous Period** (right/bottom)
- Uses `compareWith=PREVIOUS_PERIOD` API parameter
- Delta badges appear on each card's totals:
  - ↑ +12% (green) when current period is higher for Income
  - ↓ −8% (red) when current period is higher for Expenses
- Deactivate by tapping "Compare" again

---

## 9. Navigation Structure

**Bottom Navigation Bar (5 items):**

| Tab | Icon | Screen |
|-----|------|--------|
| Home | House | Dashboard (§3) |
| Transactions | List | Full paginated transaction list with filter bar |
| ＋ | Elevated FAB, center | Quick Add bottom sheet (§4a) |
| Reports | Bar chart | Reporting landing screen (§8) |
| More | Hamburger / grid | Side menu: Accounts · Budgets · Goals · Members · Invitations · Settings · Logout |

The **Transactions** screen (tab 2) is a full list with:
- Filter chips: All · Income · Expense · Transfer
- Date range filter
- Account selector
- Category selector
- Search bar
- Paginated, pull-to-refresh

---

## 10. Design Tokens & Visual Style Guidance

### Color Semantics

| Concept | Hex | Usage |
|---------|-----|-------|
| Income | `#4CAF50` | Income amounts, income chart line, Achieved badge |
| Expense | `#F44336` | Expense amounts, expense chart line, destructive actions |
| Transfer | `#2196F3` | Transfer amounts, transfer icon |
| Neutral | `#9E9E9E` | Expired badge, disabled states |
| Warning | `#FF9800` | At Risk budget status |
| Over Budget | `#F44336` | Over Budget status (same as Expense) |
| Primary Brand | `#1565C0` (deep blue) | App bar, FAB, primary buttons |

### Required Palette Colors

These two colors **must appear somewhere in the UI**. They are not required to be primary or brand
colors — they should be integrated as accents, surfaces, or decorative elements so the overall
palette feels warm and natural rather than purely corporate.

| Color | Hex | Suggested placements |
|-------|-----|----------------------|
| **Grass-green** (light/medium green) | `#7CB342` | Background tint on Goal Achieved cards; empty-state illustration fills; positive-trend accent on the Net Balance chart; section header backgrounds for Goals screen |
| **Beige** (warm off-white) | `#F5F0E8` | Screen background (replaces pure white); card fill behind financial data to soften contrast; section divider surfaces; onboarding/auth screen backgrounds |

### Typography

- Account balances and large amounts: **bold monospaced font** for digit alignment
- Section headers: medium weight, 16 sp
- Transaction amounts: right-aligned always
- Status badges and chips: 12 sp, medium weight, rounded pill shape

### Components

- **Cards:** 12 dp corner radius, elevation 1 (subtle shadow), white background
- **Progress bars:** 8 dp height, rounded ends, always show current value as label
- **Charts:** Smooth entry animations (300 ms); tap triggers tooltip overlay with exact value and
  date; long-press reveals secondary actions
- **Empty states:** Centered illustration + one-sentence description + single CTA button
- **FAB:** 56 dp, brand primary color, persistent across Home and Transactions tabs
- **Toasts / Snackbars:** Bottom of screen, 4 s auto-dismiss, include Undo action where applicable

### Currency & Locale

- Currency symbol always prefixes the amount (e.g., `$1,234.56`)
- Format respects the account's ISO 4217 currency code
- Negative balances: always shown in red with a `−` prefix (never parentheses)
- All amounts in lists are right-aligned for scanability
