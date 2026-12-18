# Phase 1 verification notes (independent build recovery)

Built and tested on a fresh host: JDK 17 (Temurin), Android SDK platform 34 + build-tools 34.0.0,
Gradle 8.7, Robolectric 4.12.2. Unit tests only. No emulator and no physical device ran here, so
Redmi/MIUI delivery is still unverified.

## Result
- `:app:testDebugUnitTest`: 202 tests, 0 failures, 0 errors, 0 skipped.
- `:app:assembleRelease`: BUILD SUCCESSFUL (3m08s). `app-release-unsigned.apk`, 7.3 MB;
  `apksigner verify` reports no signature block; aapt badging: package `com.mindy.app`,
  versionCode 7, versionName 1.0.6, targetSdk 34, label MINDY, permissions POST_NOTIFICATIONS /
  SCHEDULE_EXACT_ALARM / RECEIVE_BOOT_COMPLETED / VIBRATE / WAKE_LOCK, no INTERNET.

## What changed in this tree

### 1. Restore re-arms every kind of reminder
`reminder/ReminderRearm.kt` previously re-armed only the two work alerts and the payday alert.
Restore replaces every task, event and habit, so those alarms kept the pre-restore schedule until
the 6-hour sweep. It now arms tasks, events and habits from the restored data as well.

### 2. Identity registry (new file `reminder/AlarmRegistry.kt`)
AlarmManager cannot list what it holds, so nothing could cancel an alarm belonging to a record the
backup removed. The registry maps a stable identity (`task:12`, `event:7`, `habit:3`, `timer`,
`payday`, `work:before`, `work:at`) to the request code actually used, in SharedPreferences.
- Same identity always resolves to the same code, so a changed due time or lead updates one alarm
  instead of stacking a second one.
- If a preferred code is already held by a different identity, the new identity gets a free code
  from 6,000,000 upward, so two records whose ids differ by exactly 100,000 no longer collide.
- Restore then cancels every registered identity that the restored data no longer contains.

### 3. `reminder/ReminderScheduler.kt`
Adds `scheduleFor(identity, ...)` and `cancelIdentity(identity)`. A trigger already in the past now
cancels that identity's alarm instead of returning early and leaving the old one queued. The timer,
payday and work alerts moved onto the same identity path. Existing `schedule`/`cancel` entry points
are kept.

### 4. Call sites
`WorkStartReminder`, `WorkPayReminder`, `TasksViewModel`, `CalendarViewModel` now schedule and
cancel by identity. `armHabit` also cancels an archived habit.

### 5. Tests (`app/src/test/java/com/mindy/app/RestoredAlertSchedulingTest.kt`, 9 tests)
- restoreArmsTheBackupsRemindersAndCancelsOnesTheNextBackupDropped: goes through
  `BackupManager.restore` with a real payload, then a second restore that drops the records, and
  asserts the alarms are armed and then cancelled.
- reminderMovedIntoThePastIsCancelledInsteadOfStayingQueued.
- changingATasksDueTimeUpdatesOneAlarmInsteadOfStacking.
- tasksWhoseIdsDifferByOneHundredThousandGetSeparateAlarms.
- taskEventAndHabitWithTheSameNumberStayDistinct.
- restoreRearmsTaskEventAndHabitReminders.
- restoreRearmsWorkAlertsWithTheRestoredLeadTime (work start is now relative to the current hour,
  so it no longer fails when the suite runs between 08:15 and 09:00).
- restoredSwitchesTurnedOffRemoveTheAlerts.
- schedulingTheSameReminderTwiceKeepsOneAlarm.

## Known limits
- Robolectric's alarm queue is not Redmi/MIUI delivery. Physical acceptance is still open.
- The stale-identity sweep runs on the restore path only. Boot and the periodic sweep re-arm
  current records but do not cancel identities the database no longer holds.
- The timer identity is deliberately kept through a restore: timer state lives in settings and is
  reconciled by `TimerRecovery`, not by the backup records.
- The registry lives in SharedPreferences; if it were cleared, an alarm whose identity was
  allocated a fallback code (above 6,000,000) could not be cancelled later.
- Request codes still start from `id % 100,000` per type; the registry only prevents a collision
  from mattering, it does not change the preferred numbering.
