package com.mindy.app.ui.nav

object Routes {
    const val DASHBOARD = "dashboard"
    const val TASKS = "tasks"
    const val CALENDAR = "calendar"
    const val NOTES = "notes"
    const val FINANCE = "finance"
    const val HABITS = "habits"
    const val TIME = "time"
    const val FILES = "files"
    const val REPORTS = "reports"
    const val TOOLS = "tools"
    const val COMMANDS = "commands"
    const val SETTINGS = "settings"
    const val MORE = "more"
    const val WORK = "work"
    const val JOBS = "jobs"
    const val WALLETS = "wallets"
    const val SAVINGS = "savings"
    const val PROJECTS = "projects"
    const val GOALS = "goals"
    const val DEBT_LEDGER = "debt_ledger"
    const val ACTIVITY_LOG = "activity_log"
    const val TRANSACTIONS = "transactions"
    const val PROFILE = "profile"
    const val SEARCH = "search"
    const val LIFE_RADAR = "life_radar"
    const val NOTIFICATIONS = "notifications"

    /** مسار سجل سداد دين واحد. */
    fun debtLedger(debtId: Long): String = "$DEBT_LEDGER/$debtId"
}
