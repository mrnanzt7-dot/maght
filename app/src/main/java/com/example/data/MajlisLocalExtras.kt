package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.edit
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MajlisIconStyle(
    val key: String,
    val label: String,
    val aliasClass: String
) {
    DEFAULT("default", "الأصلي", "com.example.IconDefault"),
    PINE("pine", "صنوبري", "com.example.IconPine"),
    AMBER("amber", "عنبري", "com.example.IconAmber"),
    OBSIDIAN("obsidian", "أسود", "com.example.IconObsidian");

    companion object {
        fun fromKey(key: String?): MajlisIconStyle =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

object AppIconManager {
    fun applyIcon(context: Context, style: MajlisIconStyle) {
        val pm = context.packageManager
        MajlisIconStyle.entries.forEach { entry ->
            val state = if (entry == style) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            pm.setComponentEnabledSetting(
                ComponentName(context.packageName, entry.aliasClass),
                state,
                PackageManager.DONT_KILL_APP
            )
        }
    }
}

/**
 * Lightweight device-local preferences for pinned favorite contacts,
 * custom accent color preset, and selected launcher icon style.
 */
class FavoritesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _favorites = MutableStateFlow(loadSet())
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()

    private val _accentKey = MutableStateFlow(prefs.getString(KEY_ACCENT, "blue") ?: "blue")
    val accentKey: StateFlow<String> = _accentKey.asStateFlow()

    private val _iconKey = MutableStateFlow(prefs.getString(KEY_ICON_STYLE, MajlisIconStyle.DEFAULT.key) ?: MajlisIconStyle.DEFAULT.key)
    val iconKey: StateFlow<String> = _iconKey.asStateFlow()

    private val _sortMode = MutableStateFlow(prefs.getString(KEY_SORT_MODE, "online") ?: "online")
    val sortMode: StateFlow<String> = _sortMode.asStateFlow()

    private val _themeMode = MutableStateFlow(prefs.getString(KEY_THEME_MODE, "dark") ?: "dark")
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _dataSaverMode = MutableStateFlow(prefs.getBoolean(KEY_DATA_SAVER, false))
    val dataSaverMode: StateFlow<Boolean> = _dataSaverMode.asStateFlow()

    private val _workUids = MutableStateFlow(prefs.getStringSet(KEY_WORK_UIDS, emptySet())?.toSet().orEmpty())
    val workUids: StateFlow<Set<String>> = _workUids.asStateFlow()

    private val _drafts = MutableStateFlow(loadStringMap(KEY_DRAFTS))
    val drafts: StateFlow<Map<String, String>> = _drafts.asStateFlow()

    private val _chatThemes = MutableStateFlow(loadStringMap(KEY_CHAT_THEMES))
    val chatThemes: StateFlow<Map<String, String>> = _chatThemes.asStateFlow()

    private val _nicknames = MutableStateFlow(loadStringMap(KEY_NICKNAMES))
    val nicknames: StateFlow<Map<String, String>> = _nicknames.asStateFlow()

    private val _pinnedChatUids = MutableStateFlow(prefs.getStringSet(KEY_PINNED_CHATS, emptySet())?.toSet().orEmpty())
    val pinnedChatUids: StateFlow<Set<String>> = _pinnedChatUids.asStateFlow()

    private val _archivedUids = MutableStateFlow(prefs.getStringSet(KEY_ARCHIVED_CHATS, emptySet())?.toSet().orEmpty())
    val archivedUids: StateFlow<Set<String>> = _archivedUids.asStateFlow()

    private val _acceptedRequestUids = MutableStateFlow(prefs.getStringSet(KEY_ACCEPTED_REQUESTS, emptySet())?.toSet().orEmpty())
    val acceptedRequestUids: StateFlow<Set<String>> = _acceptedRequestUids.asStateFlow()

    private val _soundEffectsEnabled = MutableStateFlow(prefs.getBoolean(KEY_SOUND_EFFECTS, true))
    val soundEffectsEnabled: StateFlow<Boolean> = _soundEffectsEnabled.asStateFlow()

    private val _quietModeEnabled = MutableStateFlow(prefs.getBoolean(KEY_QUIET_MODE, false))
    val quietModeEnabled: StateFlow<Boolean> = _quietModeEnabled.asStateFlow()

    private val _hideNotifPreview = MutableStateFlow(prefs.getBoolean(KEY_HIDE_NOTIF_PREVIEW, false))
    val hideNotifPreview: StateFlow<Boolean> = _hideNotifPreview.asStateFlow()

    private val _activityStatus = MutableStateFlow(prefs.getString(KEY_ACTIVITY_STATUS, "") ?: "")
    val activityStatus: StateFlow<String> = _activityStatus.asStateFlow()

    private val _savedMessages = MutableStateFlow(loadSavedNotes())
    val savedMessages: StateFlow<List<SavedNoteItem>> = _savedMessages.asStateFlow()

    private val _chatFontScale = MutableStateFlow(prefs.getFloat(KEY_FONT_SCALE, 1.0f).coerceIn(0.85f, 1.25f))
    val chatFontScale: StateFlow<Float> = _chatFontScale.asStateFlow()

    private val _lockedChatUids = MutableStateFlow(prefs.getStringSet(KEY_LOCKED_CHATS, emptySet())?.toSet().orEmpty())
    val lockedChatUids: StateFlow<Set<String>> = _lockedChatUids.asStateFlow()

    private val _selectiveGhostAllowedUids = MutableStateFlow(prefs.getStringSet(KEY_GHOST_ALLOWED, emptySet())?.toSet().orEmpty())
    val selectiveGhostAllowedUids: StateFlow<Set<String>> = _selectiveGhostAllowedUids.asStateFlow()

    private val _sharedNotes = MutableStateFlow(loadStringMap(KEY_SHARED_NOTES))
    val sharedNotes: StateFlow<Map<String, String>> = _sharedNotes.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(prefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f))
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _dataUsageSentBytes = MutableStateFlow(prefs.getLong(KEY_BYTES_SENT, 0L))
    val dataUsageSentBytes: StateFlow<Long> = _dataUsageSentBytes.asStateFlow()

    private val _dataUsageRecvBytes = MutableStateFlow(prefs.getLong(KEY_BYTES_RECV, 0L))
    val dataUsageRecvBytes: StateFlow<Long> = _dataUsageRecvBytes.asStateFlow()

    private val _acceptedGroupRules = MutableStateFlow(prefs.getStringSet(KEY_ACCEPTED_RULES, emptySet())?.toSet().orEmpty())
    val acceptedGroupRules: StateFlow<Set<String>> = _acceptedGroupRules.asStateFlow()

    private val _inviteReferrals = MutableStateFlow(prefs.getInt(KEY_REFERRALS, 0))
    val inviteReferrals: StateFlow<Int> = _inviteReferrals.asStateFlow()

    private val _lastSeenRemoteBuild = MutableStateFlow(prefs.getLong(KEY_REMOTE_BUILD, 0L))
    val lastSeenRemoteBuild: StateFlow<Long> = _lastSeenRemoteBuild.asStateFlow()

    private fun loadSet(): Set<String> =
        prefs.getStringSet(KEY_FAVORITE_UIDS, emptySet())?.toSet().orEmpty()

    private fun loadSavedNotes(): List<SavedNoteItem> = runCatching {
        val raw = prefs.getString(KEY_SAVED_MESSAGES, null) ?: return emptyList()
        val arr = org.json.JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "")
                val text = obj.optString("text", "")
                if (id.isNotBlank() && text.isNotBlank()) {
                    add(
                        SavedNoteItem(
                            id = id,
                            text = text,
                            sourceLabel = obj.optString("source", ""),
                            createdAtMillis = obj.optLong("ts", 0L)
                        )
                    )
                }
            }
        }
    }.getOrDefault(emptyList())

    private fun saveSavedNotes(items: List<SavedNoteItem>) {
        val arr = org.json.JSONArray()
        items.takeLast(200).forEach { note ->
            val obj = org.json.JSONObject()
                .put("id", note.id)
                .put("text", note.text)
                .put("source", note.sourceLabel)
                .put("ts", note.createdAtMillis)
            arr.put(obj)
        }
        prefs.edit { putString(KEY_SAVED_MESSAGES, arr.toString()) }
    }

    private fun loadStringMap(prefKey: String): Map<String, String> = runCatching {
        val raw = prefs.getString(prefKey, null) ?: return emptyMap()
        val obj = org.json.JSONObject(raw)
        buildMap {
            obj.keys().forEach { k -> put(k, obj.optString(k, "")) }
        }
    }.getOrDefault(emptyMap())

    private fun saveStringMap(prefKey: String, map: Map<String, String>) {
        val obj = org.json.JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit { putString(prefKey, obj.toString()) }
    }

    fun toggle(userId: String) {
        if (userId.isBlank()) return
        val next = _favorites.value.toMutableSet()
        if (!next.add(userId)) {
            next.remove(userId)
        }
        prefs.edit { putStringSet(KEY_FAVORITE_UIDS, next) }
        _favorites.value = next.toSet()
    }

    /** Returns true if pinned, false if unpinned, or null if max 3 limit reached. */
    fun togglePinChat(userId: String): Boolean? {
        if (userId.isBlank()) return null
        val next = _pinnedChatUids.value.toMutableSet()
        val pinned: Boolean
        if (userId in next) {
            next.remove(userId)
            pinned = false
        } else {
            if (next.size >= 3) return null
            next.add(userId)
            pinned = true
        }
        prefs.edit { putStringSet(KEY_PINNED_CHATS, next) }
        _pinnedChatUids.value = next.toSet()
        return pinned
    }

    fun setArchived(userId: String, archived: Boolean) {
        if (userId.isBlank()) return
        val next = _archivedUids.value.toMutableSet()
        if (archived) next.add(userId) else next.remove(userId)
        prefs.edit { putStringSet(KEY_ARCHIVED_CHATS, next) }
        _archivedUids.value = next.toSet()
    }

    fun acceptMessageRequest(userId: String) {
        if (userId.isBlank()) return
        val next = _acceptedRequestUids.value.toMutableSet()
        next.add(userId)
        prefs.edit { putStringSet(KEY_ACCEPTED_REQUESTS, next) }
        _acceptedRequestUids.value = next.toSet()
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SOUND_EFFECTS, enabled) }
        _soundEffectsEnabled.value = enabled
    }

    fun setQuietModeEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_QUIET_MODE, enabled) }
        _quietModeEnabled.value = enabled
    }

    fun setHideNotifPreview(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_HIDE_NOTIF_PREVIEW, enabled) }
        _hideNotifPreview.value = enabled
    }

    fun setActivityStatus(status: String) {
        val clean = status.trim().take(40)
        prefs.edit { putString(KEY_ACTIVITY_STATUS, clean) }
        _activityStatus.value = clean
    }

    fun addSavedNote(text: String, sourceLabel: String = "") {
        val clean = text.trim().take(1500)
        if (clean.isEmpty()) return
        val item = SavedNoteItem(
            id = "sv_${System.currentTimeMillis()}_${(100..999).random()}",
            text = clean,
            sourceLabel = sourceLabel.trim().take(60),
            createdAtMillis = System.currentTimeMillis()
        )
        val next = (_savedMessages.value + item).takeLast(200)
        saveSavedNotes(next)
        _savedMessages.value = next
    }

    fun removeSavedNote(noteId: String) {
        val next = _savedMessages.value.filterNot { it.id == noteId }
        saveSavedNotes(next)
        _savedMessages.value = next
    }

    fun setChatFontScale(scale: Float) {
        val safe = scale.coerceIn(0.85f, 1.25f)
        prefs.edit { putFloat(KEY_FONT_SCALE, safe) }
        _chatFontScale.value = safe
    }

    fun toggleLockedChat(userId: String) {
        if (userId.isBlank()) return
        val next = _lockedChatUids.value.toMutableSet()
        if (!next.add(userId)) next.remove(userId)
        prefs.edit { putStringSet(KEY_LOCKED_CHATS, next) }
        _lockedChatUids.value = next.toSet()
    }

    fun toggleGhostAllowed(userId: String) {
        if (userId.isBlank()) return
        val next = _selectiveGhostAllowedUids.value.toMutableSet()
        if (!next.add(userId)) next.remove(userId)
        prefs.edit { putStringSet(KEY_GHOST_ALLOWED, next) }
        _selectiveGhostAllowedUids.value = next.toSet()
    }

    fun setSharedNote(chatKey: String, note: String) {
        if (chatKey.isBlank()) return
        val next = _sharedNotes.value.toMutableMap()
        val clean = note.trim().take(120)
        if (clean.isBlank()) next.remove(chatKey) else next[chatKey] = clean
        saveStringMap(KEY_SHARED_NOTES, next)
        _sharedNotes.value = next.toMap()
    }

    fun setPlaybackSpeed(speed: Float) {
        val safe = when {
            speed >= 1.9f -> 2.0f
            speed >= 1.4f -> 1.5f
            else -> 1.0f
        }
        prefs.edit { putFloat(KEY_PLAYBACK_SPEED, safe) }
        _playbackSpeed.value = safe
    }

    fun recordDataUsage(sentBytes: Long = 0L, recvBytes: Long = 0L) {
        val nextSent = (_dataUsageSentBytes.value + sentBytes.coerceAtLeast(0L))
        val nextRecv = (_dataUsageRecvBytes.value + recvBytes.coerceAtLeast(0L))
        prefs.edit {
            putLong(KEY_BYTES_SENT, nextSent)
            putLong(KEY_BYTES_RECV, nextRecv)
        }
        _dataUsageSentBytes.value = nextSent
        _dataUsageRecvBytes.value = nextRecv
    }

    fun resetDataUsage() {
        prefs.edit {
            putLong(KEY_BYTES_SENT, 0L)
            putLong(KEY_BYTES_RECV, 0L)
        }
        _dataUsageSentBytes.value = 0L
        _dataUsageRecvBytes.value = 0L
    }

    fun markGroupRulesAccepted(majlisId: String) {
        if (majlisId.isBlank()) return
        val next = _acceptedGroupRules.value.toMutableSet().apply { add(majlisId) }
        prefs.edit { putStringSet(KEY_ACCEPTED_RULES, next) }
        _acceptedGroupRules.value = next.toSet()
    }

    fun incrementReferrals() {
        val next = _inviteReferrals.value + 1
        prefs.edit { putInt(KEY_REFERRALS, next) }
        _inviteReferrals.value = next
    }

    fun setLastSeenRemoteBuild(build: Long) {
        prefs.edit { putLong(KEY_REMOTE_BUILD, build) }
        _lastSeenRemoteBuild.value = build
    }

    fun exportBackupJson(): String {
        val obj = org.json.JSONObject()
            .put("notes", prefs.getString(KEY_SAVED_MESSAGES, "[]"))
            .put("drafts", prefs.getString(KEY_DRAFTS, "{}"))
            .put("themes", prefs.getString(KEY_CHAT_THEMES, "{}"))
            .put("nicknames", prefs.getString(KEY_NICKNAMES, "{}"))
            .put("sharedNotes", prefs.getString(KEY_SHARED_NOTES, "{}"))
            .put("fontScale", _chatFontScale.value.toDouble())
            .put("activityStatus", _activityStatus.value)
        return android.util.Base64.encodeToString(obj.toString().toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
    }

    fun importBackupJson(encoded: String): Boolean = runCatching {
        val raw = String(android.util.Base64.decode(encoded.trim(), android.util.Base64.NO_WRAP), Charsets.UTF_8)
        val obj = org.json.JSONObject(raw)
        prefs.edit {
            obj.optString("notes").takeIf { it.isNotBlank() }?.let { putString(KEY_SAVED_MESSAGES, it) }
            obj.optString("drafts").takeIf { it.isNotBlank() }?.let { putString(KEY_DRAFTS, it) }
            obj.optString("themes").takeIf { it.isNotBlank() }?.let { putString(KEY_CHAT_THEMES, it) }
            obj.optString("nicknames").takeIf { it.isNotBlank() }?.let { putString(KEY_NICKNAMES, it) }
            obj.optString("sharedNotes").takeIf { it.isNotBlank() }?.let { putString(KEY_SHARED_NOTES, it) }
        }
        _savedMessages.value = loadSavedNotes()
        _drafts.value = loadStringMap(KEY_DRAFTS)
        _chatThemes.value = loadStringMap(KEY_CHAT_THEMES)
        _nicknames.value = loadStringMap(KEY_NICKNAMES)
        _sharedNotes.value = loadStringMap(KEY_SHARED_NOTES)
        val fs = obj.optDouble("fontScale", 1.0).toFloat()
        setChatFontScale(fs)
        setActivityStatus(obj.optString("activityStatus", ""))
        true
    }.getOrDefault(false)

    fun toggleWorkFolder(userId: String) {
        if (userId.isBlank()) return
        val next = _workUids.value.toMutableSet()
        if (!next.add(userId)) next.remove(userId)
        prefs.edit { putStringSet(KEY_WORK_UIDS, next) }
        _workUids.value = next.toSet()
    }

    fun setDraft(chatKey: String, text: String) {
        if (chatKey.isBlank()) return
        val next = _drafts.value.toMutableMap()
        if (text.isBlank()) next.remove(chatKey) else next[chatKey] = text.take(1500)
        if (next == _drafts.value) return
        saveStringMap(KEY_DRAFTS, next)
        _drafts.value = next.toMap()
    }

    fun setChatTheme(chatKey: String, themeKey: String) {
        if (chatKey.isBlank()) return
        val next = _chatThemes.value.toMutableMap()
        if (themeKey.isBlank() || themeKey == "default") next.remove(chatKey) else next[chatKey] = themeKey
        saveStringMap(KEY_CHAT_THEMES, next)
        _chatThemes.value = next.toMap()
    }

    fun setNickname(userId: String, nickname: String) {
        if (userId.isBlank()) return
        val clean = nickname.trim().take(40)
        val next = _nicknames.value.toMutableMap()
        if (clean.isBlank()) next.remove(userId) else next[userId] = clean
        saveStringMap(KEY_NICKNAMES, next)
        _nicknames.value = next.toMap()
    }

    fun setDataSaverMode(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DATA_SAVER, enabled) }
        _dataSaverMode.value = enabled
    }

    fun setAccent(key: String) {
        prefs.edit { putString(KEY_ACCENT, key) }
        _accentKey.value = key
    }

    fun setIconStyle(key: String) {
        prefs.edit { putString(KEY_ICON_STYLE, key) }
        _iconKey.value = key
    }

    fun setSortMode(mode: String) {
        val safe = if (mode == "alpha") "alpha" else "online"
        prefs.edit { putString(KEY_SORT_MODE, safe) }
        _sortMode.value = safe
    }

    fun setThemeMode(mode: String) {
        val safe = if (mode == "light") "light" else "dark"
        prefs.edit { putString(KEY_THEME_MODE, safe) }
        _themeMode.value = safe
    }

    companion object {
        const val PREFS_NAME = "majlis_local_prefs"
        const val KEY_FAVORITE_UIDS = "favorite_contact_uids"
        const val KEY_WORK_UIDS = "work_folder_uids"
        const val KEY_DRAFTS = "chat_drafts_json"
        const val KEY_CHAT_THEMES = "chat_themes_json"
        const val KEY_NICKNAMES = "friend_nicknames_json"
        const val KEY_DATA_SAVER = "data_saver_mode_enabled"
        const val KEY_ACCENT = "accent_preset_key_v2"
        const val KEY_ICON_STYLE = "launcher_icon_style_key"
        const val KEY_SORT_MODE = "contacts_sort_mode"
        const val KEY_THEME_MODE = "app_theme_mode"
        const val KEY_PINNED_CHATS = "pinned_chat_uids_max3"
        const val KEY_ARCHIVED_CHATS = "archived_chat_uids"
        const val KEY_ACCEPTED_REQUESTS = "accepted_request_uids"
        const val KEY_SOUND_EFFECTS = "chat_sound_effects_enabled"
        const val KEY_QUIET_MODE = "quiet_mode_enabled"
        const val KEY_HIDE_NOTIF_PREVIEW = "hide_lockscreen_notif_preview"
        const val KEY_ACTIVITY_STATUS = "custom_activity_status"
        const val KEY_SAVED_MESSAGES = "saved_messages_json"
        const val KEY_FONT_SCALE = "chat_font_scale_f"
        const val KEY_LOCKED_CHATS = "locked_chat_uids"
        const val KEY_GHOST_ALLOWED = "selective_ghost_allowed_uids"
        const val KEY_SHARED_NOTES = "shared_chat_notes_json"
        const val KEY_PLAYBACK_SPEED = "voice_playback_speed_f"
        const val KEY_BYTES_SENT = "data_usage_sent_bytes"
        const val KEY_BYTES_RECV = "data_usage_recv_bytes"
        const val KEY_ACCEPTED_RULES = "accepted_group_rules_uids"
        const val KEY_REFERRALS = "invite_referrals_count"
        const val KEY_REMOTE_BUILD = "last_seen_remote_build_l"

        fun isQuietMode(context: Context): Boolean =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_QUIET_MODE, false)

        fun isHideNotifPreview(context: Context): Boolean =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_HIDE_NOTIF_PREVIEW, false)

        fun isSoundEffectsEnabled(context: Context): Boolean =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_SOUND_EFFECTS, true)

        fun computeCacheBytes(context: Context): Long {
            fun dirSize(file: java.io.File?): Long {
                if (file == null || !file.exists()) return 0L
                return if (file.isDirectory) {
                    file.listFiles()?.sumOf { dirSize(it) } ?: 0L
                } else {
                    file.length()
                }
            }
            return dirSize(context.cacheDir) + dirSize(context.externalCacheDir)
        }

        fun formatBytes(bytes: Long): String = when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }

        fun clearAppCache(context: Context): Long {
            val before = computeCacheBytes(context)
            runCatching { context.cacheDir?.deleteRecursively() }
            runCatching { context.externalCacheDir?.deleteRecursively() }
            val after = computeCacheBytes(context)
            return (before - after).coerceAtLeast(0L)
        }
    }
}

data class SavedNoteItem(
    val id: String,
    val text: String,
    val sourceLabel: String = "",
    val createdAtMillis: Long = 0L
)

object ActivityStatusPresets {
    val options: List<String> = listOf(
        "",
        "يدرس 📚",
        "يلعب 🎮",
        "مشغول ⏳",
        "في العمل 💼",
        "مسافر ✈️",
        "متفرغ للدردشة ☕",
        "يشرب قهوة ☕",
        "جاهز للعب 🎮",
        "بطارية ضعيفة 🪫"
    )
}

object ArabicTimeFormatter {
    fun formatRelative(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "الآن"
        return formatRelativeMillis(date.time)
    }

    fun formatRelativeMillis(timeMillis: Long): String {
        val now = System.currentTimeMillis()
        val diffSec = ((now - timeMillis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "الآن"
            diffSec < 120L -> "منذ دقيقة"
            diffSec < 3600L -> "منذ ${diffSec / 60L} د"
            diffSec < 7200L -> "منذ ساعة"
            diffSec < 86_400L -> {
                val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timeMillis))
                "اليوم $time"
            }
            diffSec < 172_800L -> {
                val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timeMillis))
                "أمس $time"
            }
            else -> SimpleDateFormat("dd/MM • HH:mm", Locale.getDefault()).format(Date(timeMillis))
        }
    }

    fun formatShortTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        val timeMillis = date.time
        val nowCal = java.util.Calendar.getInstance()
        val msgCal = java.util.Calendar.getInstance().apply { timeInMillis = timeMillis }
        val sameDay = nowCal.get(java.util.Calendar.YEAR) == msgCal.get(java.util.Calendar.YEAR) &&
            nowCal.get(java.util.Calendar.DAY_OF_YEAR) == msgCal.get(java.util.Calendar.DAY_OF_YEAR)
        if (sameDay) {
            return SimpleDateFormat("h:mm a", Locale("ar")).format(date)
        }
        val yesterdayCal = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        val isYesterday = yesterdayCal.get(java.util.Calendar.YEAR) == msgCal.get(java.util.Calendar.YEAR) &&
            yesterdayCal.get(java.util.Calendar.DAY_OF_YEAR) == msgCal.get(java.util.Calendar.DAY_OF_YEAR)
        return if (isYesterday) "أمس" else SimpleDateFormat("d/M", Locale("ar")).format(date)
    }

    fun formatDuration(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
