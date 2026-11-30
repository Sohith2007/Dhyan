package app.dhyan.core

import android.content.Context
import android.content.SharedPreferences

class Prefs(context: Context) {

    private val sp: SharedPreferences =
        context.getSharedPreferences("dhyan_prefs", Context.MODE_PRIVATE)

    var onboardingDone: Boolean
        get() = sp.getBoolean("onboarding_done", false)
        set(value) = sp.edit().putBoolean("onboarding_done", value).apply()

    var themeChoice: ThemeChoice
        get() = runCatching {
            ThemeChoice.valueOf(sp.getString("theme", ThemeChoice.MIDNIGHT.name) ?: ThemeChoice.MIDNIGHT.name)
        }.getOrDefault(ThemeChoice.MIDNIGHT)
        set(value) = sp.edit().putString("theme", value.name).apply()

    var focusSound: FocusSound
        get() = runCatching {
            FocusSound.valueOf(sp.getString("focus_sound", FocusSound.OFF.name) ?: FocusSound.OFF.name)
        }.getOrDefault(FocusSound.OFF)
        set(value) = sp.edit().putString("focus_sound", value.name).apply()

    var focusSoundVolume: Float
        get() = sp.getFloat("focus_sound_volume", 0.35f)
        set(value) = sp.edit().putFloat("focus_sound_volume", value.coerceIn(0f, 1f)).apply()

    var guardEnabled: Boolean
        get() = sp.getBoolean("guard_enabled", true)
        set(value) = sp.edit().putBoolean("guard_enabled", value).apply()

    var blockShortsInFocus: Boolean
        get() = sp.getBoolean("block_shorts_focus", false)
        set(value) = sp.edit().putBoolean("block_shorts_focus", value).apply()

    var dailyGoalMinutes: Int
        get() = sp.getInt("daily_goal_minutes", 0)
        set(value) = sp.edit().putInt("daily_goal_minutes", value).apply()

    var examName: String
        get() = sp.getString("exam_name", "") ?: ""
        set(value) = sp.edit().putString("exam_name", value).apply()

    var examDate: String
        get() = sp.getString("exam_date", "") ?: ""
        set(value) = sp.edit().putString("exam_date", value).apply()

    var defaultLimitMinutes: Int
        get() = sp.getInt("default_limit_minutes", 30)
        set(value) = sp.edit().putInt("default_limit_minutes", value).apply()

    var focusLockedByDefault: Boolean
        get() = sp.getBoolean("focus_locked_default", true)
        set(value) = sp.edit().putBoolean("focus_locked_default", value).apply()

    var lastAggregateDay: String
        get() = sp.getString("last_aggregate_day", "") ?: ""
        set(value) = sp.edit().putString("last_aggregate_day", value).apply()

    var distractionSelectionDone: Boolean
        get() = sp.getBoolean("distraction_selection_done", false)
        set(value) = sp.edit().putBoolean("distraction_selection_done", value).apply()

    var notificationAsked: Boolean
        get() = sp.getBoolean("notification_asked", false)
        set(value) = sp.edit().putBoolean("notification_asked", value).apply()

    // --- persisted focus session, so a running session survives process death ---

    var focusRunning: Boolean
        get() = sp.getBoolean("focus_running", false)
        set(value) = sp.edit().putBoolean("focus_running", value).apply()

    var focusMode: String
        get() = sp.getString("focus_mode", "TIMER") ?: "TIMER"
        set(value) = sp.edit().putString("focus_mode", value).apply()

    var focusStartedAt: Long
        get() = sp.getLong("focus_started_at", 0)
        set(value) = sp.edit().putLong("focus_started_at", value).apply()

    var focusPlannedMs: Long
        get() = sp.getLong("focus_planned_ms", 0)
        set(value) = sp.edit().putLong("focus_planned_ms", value).apply()

    var focusPaused: Boolean
        get() = sp.getBoolean("focus_paused", false)
        set(value) = sp.edit().putBoolean("focus_paused", value).apply()

    var focusPausedTotalMs: Long
        get() = sp.getLong("focus_paused_total_ms", 0)
        set(value) = sp.edit().putLong("focus_paused_total_ms", value).apply()

    var focusPausedAt: Long
        get() = sp.getLong("focus_paused_at", 0)
        set(value) = sp.edit().putLong("focus_paused_at", value).apply()

    var focusLockedIn: Boolean
        get() = sp.getBoolean("focus_locked_in", false)
        set(value) = sp.edit().putBoolean("focus_locked_in", value).apply()

    var focusLabel: String
        get() = sp.getString("focus_label", "") ?: ""
        set(value) = sp.edit().putString("focus_label", value).apply()

    // --- focus session shape (persisted so a pomodoro survives process death) ---

    var focusPhase: String
        get() = sp.getString("focus_phase", FocusPhase.FOCUS.name) ?: FocusPhase.FOCUS.name
        set(value) = sp.edit().putString("focus_phase", value).apply()

    var focusRound: Int
        get() = sp.getInt("focus_round", 1)
        set(value) = sp.edit().putInt("focus_round", value).apply()

    var focusRounds: Int
        get() = sp.getInt("focus_rounds", 1)
        set(value) = sp.edit().putInt("focus_rounds", value).apply()

    var focusFocusMs: Long
        get() = sp.getLong("focus_focus_ms", 0)
        set(value) = sp.edit().putLong("focus_focus_ms", value).apply()

    var focusShortBreakMs: Long
        get() = sp.getLong("focus_short_break_ms", 0)
        set(value) = sp.edit().putLong("focus_short_break_ms", value).apply()

    var focusLongBreakMs: Long
        get() = sp.getLong("focus_long_break_ms", 0)
        set(value) = sp.edit().putLong("focus_long_break_ms", value).apply()

    var focusBreaksTaken: Int
        get() = sp.getInt("focus_breaks_taken", 0)
        set(value) = sp.edit().putInt("focus_breaks_taken", value).apply()

    var focusSessionStartedAt: Long
        get() = sp.getLong("focus_session_started_at", 0)
        set(value) = sp.edit().putLong("focus_session_started_at", value).apply()

    var focusBlockNotifications: Boolean
        get() = sp.getBoolean("focus_block_notifications", false)
        set(value) = sp.edit().putBoolean("focus_block_notifications", value).apply()

    var focusBlockLauncher: Boolean
        get() = sp.getBoolean("focus_block_launcher", false)
        set(value) = sp.edit().putBoolean("focus_block_launcher", value).apply()

    var focusBlockAllApps: Boolean
        get() = sp.getBoolean("focus_block_all_apps", false)
        set(value) = sp.edit().putBoolean("focus_block_all_apps", value).apply()

    var focusAllowedApps: Set<String>
        get() = sp.getStringSet("focus_allowed_apps", emptySet())?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet("focus_allowed_apps", value).apply()

    var focusTagColor: Int
        get() = sp.getInt("focus_tag_color", 0)
        set(value) = sp.edit().putInt("focus_tag_color", value).apply()

    var focusEndWaitSec: Int
        get() = sp.getInt("focus_end_wait_sec", 5)
        set(value) = sp.edit().putInt("focus_end_wait_sec", value.coerceIn(0, 60)).apply()

    var focusAutoBreak: Boolean
        get() = sp.getBoolean("focus_auto_break", true)
        set(value) = sp.edit().putBoolean("focus_auto_break", value).apply()

    var focusAutoFocus: Boolean
        get() = sp.getBoolean("focus_auto_focus", false)
        set(value) = sp.edit().putBoolean("focus_auto_focus", value).apply()

    // --- pomodoro defaults ---

    var pomodoroFocusMin: Int
        get() = sp.getInt("pomodoro_focus_min", 25)
        set(value) = sp.edit().putInt("pomodoro_focus_min", value.coerceIn(5, 120)).apply()

    var pomodoroShortBreakMin: Int
        get() = sp.getInt("pomodoro_short_break_min", 5)
        set(value) = sp.edit().putInt("pomodoro_short_break_min", value.coerceIn(1, 30)).apply()

    var pomodoroLongBreakMin: Int
        get() = sp.getInt("pomodoro_long_break_min", 15)
        set(value) = sp.edit().putInt("pomodoro_long_break_min", value.coerceIn(5, 60)).apply()

    var pomodoroRounds: Int
        get() = sp.getInt("pomodoro_rounds", 4)
        set(value) = sp.edit().putInt("pomodoro_rounds", value.coerceIn(1, 8)).apply()

    // --- protection defaults ---

    var blockAllInFocus: Boolean
        get() = sp.getBoolean("block_all_in_focus", false)
        set(value) = sp.edit().putBoolean("block_all_in_focus", value).apply()

    var allowedApps: Set<String>
        get() = sp.getStringSet("allowed_apps", emptySet())?.toSet() ?: emptySet()
        set(value) = sp.edit().putStringSet("allowed_apps", value).apply()

    var holdNotifications: Boolean
        get() = sp.getBoolean("hold_notifications", false)
        set(value) = sp.edit().putBoolean("hold_notifications", value).apply()

    var notificationDigest: Boolean
        get() = sp.getBoolean("notification_digest", true)
        set(value) = sp.edit().putBoolean("notification_digest", value).apply()

    var notificationAccessAsked: Boolean
        get() = sp.getBoolean("notification_access_asked", false)
        set(value) = sp.edit().putBoolean("notification_access_asked", value).apply()

    var blockLauncher: Boolean
        get() = sp.getBoolean("block_launcher", false)
        set(value) = sp.edit().putBoolean("block_launcher", value).apply()

    var splitPopupBlock: Boolean
        get() = sp.getBoolean("split_popup_block", false)
        set(value) = sp.edit().putBoolean("split_popup_block", value).apply()

    var uninstallProtection: Boolean
        get() = sp.getBoolean("uninstall_protection", false)
        set(value) = sp.edit().putBoolean("uninstall_protection", value).apply()

    var lastDefaultHome: String
        get() = sp.getString("last_default_home", "") ?: ""
        set(value) = sp.edit().putString("last_default_home", value).apply()

    // --- study layer ---

    var websiteBlocking: Boolean
        get() = sp.getBoolean("website_blocking", false)
        set(value) = sp.edit().putBoolean("website_blocking", value).apply()

    var productiveMode: Boolean
        get() = sp.getBoolean("productive_mode", false)
        set(value) = sp.edit().putBoolean("productive_mode", value).apply()

    var youtubeStudyMode: Boolean
        get() = sp.getBoolean("youtube_study_mode", false)
        set(value) = sp.edit().putBoolean("youtube_study_mode", value).apply()
}
