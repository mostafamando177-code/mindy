# Phase 2 — wallets, jobs, savings, projects (builder checkpoint)

Base: `MINDY-2.0-phase2-step1-verified-63a32cb8` (216 tests, verified).
This checkpoint is NOT verified: the module compile never finishes inside this
sandbox's ~110 s command window (it reaches ~1450 classes, then the task is
killed and Gradle discards the partial output). Everything below is written and
reviewed by reading, not by a green build.

## What this checkpoint adds

### Prerequisites for multi-wallet (requested before shipping wallets)
1. `FinanceRepository.saveTransaction` resolves the wallet before writing: a
   transaction saved with `walletId == 0` gets the default wallet's id written
   into the row. No row can be stored with wallet 0 through the save path.
   `FinanceRepository` now takes a `WalletDao`; `QuickCommandsFlowTest` updated.
2. Backup/restore covers jobs, wallets, wallet transfers, savings goals,
   projects and debt payments, plus the new reference fields on existing
   records (`projectId` on tasks, `walletId` on transactions, `jobId`,
   `isRest`/`isAbsent` on work entries, `jobId`/`repaidAmount` on advances).
   Restore reinserts inside the same Room transaction, parents first.
3. Seeded default names are a stored flag (`usesDefaultName`), not a text match:
   a user who types the same Arabic default name keeps his own text and it is
   not translated. `rename()` clears the flag.

### New screens (wired into navigation)
- `ui/jobs` — jobs list, add/edit dialog (name, daily or monthly pay, payday
  day, start/end hour), delete. Shows work hours and payday per job.
- `ui/wallets` — total balance, per-wallet balance computed from actual
  movements (opening + income − expense + transfers in − transfers out),
  add wallet with opening balance, transfer dialog with validation.
- `ui/savings` — goals with progress bar, remaining amount, required monthly
  and daily amount, overdue warning, contribute dialog.
- `ui/projects` — project list with task and open-task counts, add/delete.
- Routes `jobs`, `wallets`, `savings`, `projects` added to `Routes`,
  `MindyNavHost` and the More screen, with Arabic and English labels.

## Deliberately not decided
The four pending policy forks are untouched: monthly pay proration, partial
advance repayment, rewards/deductions in the expected pay, and whether savings
contributions move money out of a wallet. Savings contributions only record the
accumulated amount; they do not touch any wallet. Monthly jobs store a monthly
rate and no deduction rule is applied.

## Known risks for the build
- `MoreEntry(Routes.JOBS, "", "", builtin = 5)` reuses the star icon; a
  dedicated job icon may be wanted later.
- New screens use `Money.format(...)` with the default currency, not the user's
  saved currency; FinanceScreen does the same today, so behaviour matches.
- `JobsViewModel`/`WalletsViewModel`/`SavingsViewModel`/`ProjectsViewModel`
  refresh from the repository after each mutation instead of observing flows.
