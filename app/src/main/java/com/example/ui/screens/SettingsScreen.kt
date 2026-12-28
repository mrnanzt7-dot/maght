package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.runtime.collectAsState
import com.example.data.ActivityStatusPresets
import com.example.data.ArabicTimeFormatter
import com.example.data.FavoritesStore
import com.example.data.StoryItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import com.example.calls.MajlisNotificationHelper
import com.example.calls.VoiceAudioEngine
import com.example.data.AppLockManager
import com.example.data.BlockedUser
import com.example.data.MajlisIconStyle
import com.example.data.PrivateUser
import com.example.data.PublicProfile
import com.example.ui.components.AvatarCircle
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.MajlisAccentPreset
import com.example.ui.theme.StatusOnline

private val MenuOledBlack = Color(0xFF000000)
private val MenuDividerColor = Color(0xFF1F1F22)
private val MenuSubtitleGray = Color(0xFF9BA0A6)
private val MenuBlueBadge = Color(0xFF0084FF)
private val MenuDialogSurface = Color(0xFF1C1C1E)
private val MenuFieldSurface = Color(0xFF2A2A2D)

@Composable
fun SettingsScreen(
    profile: PublicProfile?,
    privateUser: PrivateUser?,
    currentAccentKey: String = MajlisAccentPreset.SLATE_BLUE.key,
    currentIconKey: String = MajlisIconStyle.DEFAULT.key,
    currentThemeMode: String = "dark",
    joinedRoomsCount: Int = 0,
    favoritesCount: Int = 0,
    contactsCount: Int = 0,
    inviteCode: String? = null,
    majlisName: String? = null,
    blockedUsers: List<BlockedUser> = emptyList(),
    appLockEnabled: Boolean = false,
    biometricEnabled: Boolean = true,
    dataSaverMode: Boolean = false,
    soundEffectsEnabled: Boolean = true,
    quietModeEnabled: Boolean = false,
    hideNotifPreview: Boolean = false,
    activityStatus: String = "",
    onSelectAccent: (String) -> Unit = {},
    onSelectIconStyle: (MajlisIconStyle) -> Unit = {},
    onSelectThemeMode: (String) -> Unit = {},
    onToggleDataSaver: (Boolean) -> Unit = {},
    onToggleSoundEffects: (Boolean) -> Unit = {},
    onToggleQuietMode: (Boolean) -> Unit = {},
    onToggleHideNotifPreview: (Boolean) -> Unit = {},
    onSetActivityStatus: (String) -> Unit = {},
    observeMyArchivedStories: () -> Flow<List<StoryItem>> = { flowOf(emptyList()) },
    onSaveProfile: (displayName: String, bio: String, status: String) -> Unit,
    onUpdatePreferences: (ringtone: Boolean, backgroundListener: Boolean) -> Unit,
    onEnableAppLock: (String) -> Unit = {},
    onDisableAppLock: () -> Unit = {},
    onToggleBiometric: (Boolean) -> Unit = {},
    onUnblockUser: (String) -> Unit = {},
    onOpenRoomsTab: () -> Unit = {},
    onOpenChatsTab: () -> Unit = {},
    onOpenSavedMessages: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenChat: (String) -> Unit = {},
    currentUserId: String = "",
    allProfiles: List<PublicProfile> = emptyList(),
    onSignOut: () -> Unit,
    chatFontScale: Float = 1f,
    onSetChatFontScale: (Float) -> Unit = {},
    hasDecoyPin: Boolean = false,
    onSetDecoyPin: (String) -> Unit = {},
    onClearDecoyPin: () -> Unit = {},
    dataUsageSentBytes: Long = 0L,
    dataUsageRecvBytes: Long = 0L,
    onResetDataUsage: () -> Unit = {},
    onExportBackup: () -> String = { "" },
    onImportBackup: (String) -> Boolean = { false },
    voiceBioBase64: String = "",
    onSaveVoiceBio: (String) -> Unit = {},
    openToChatActive: Boolean = false,
    onToggleOpenToChat: (Boolean) -> Unit = {},
    selectiveGhostAllowedUids: Set<String> = emptySet(),
    onToggleGhostAllowed: (String) -> Unit = {},
    inviteReferrals: Int = 0
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var name by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var bio by remember(profile?.bio) { mutableStateOf(profile?.bio.orEmpty()) }
    var status by remember(profile?.status) { mutableStateOf(profile?.status ?: "online") }

    var showProfileDialog by remember { mutableStateOf(false) }
    var showPreferencesDialog by remember { mutableStateOf(false) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showSecurityDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var showArchiveInfoDialog by remember { mutableStateOf(false) }
    var showActivityDialog by remember { mutableStateOf(false) }
    var showStorageDialog by remember { mutableStateOf(false) }
    var showDevicesDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showDecoyPinDialog by remember { mutableStateOf(false) }
    var showGhostPickerDialog by remember { mutableStateOf(false) }
    var showVoiceBioDialog by remember { mutableStateOf(false) }
    var cacheBytes by remember { mutableStateOf(FavoritesStore.computeCacheBytes(context)) }
    var showFullSettingsScreen by remember { mutableStateOf(false) }
    var showFullQrScreen by remember { mutableStateOf(false) }
    var chatHeadsEnabled by remember { mutableStateOf(true) }

    val canUseBiometric = remember { AppLockManager.canUseBiometric(context) }
    var hasNotif by remember { mutableStateOf(MajlisNotificationHelper.hasNotificationPermission(context)) }
    var hasMic by remember { mutableStateOf(VoiceAudioEngine.hasMicPermission(context)) }
    val canFullScreen = remember { MajlisNotificationHelper.canUseFullScreenIntent(context) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasNotif = granted }

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasMic = granted }

    val ringtoneEnabled = privateUser?.ringtoneEnabled ?: true
    val bgListenerEnabled = privateUser?.backgroundCallListener ?: true

    val shareInviteAction = {
        val text = if (!inviteCode.isNullOrBlank()) {
            "انضم إليّ في غرفة «${majlisName.orEmpty().ifBlank { "مجلس" }}» على تطبيق مجلس برمز الدعوة: $inviteCode"
        } else {
            "جرّب تطبيق «مجلس» للمراسلة والمكالمات!"
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(shareIntent, "مشاركة دعوة مجلس"))
    }

    if (showFullQrScreen) {
        QrCodeShareFullScreen(
            profile = profile,
            currentUserId = currentUserId.ifBlank { profile?.userId.orEmpty() },
            allProfiles = allProfiles,
            onClose = { showFullQrScreen = false },
            onAddFriendOpenChat = { targetUid ->
                showFullQrScreen = false
                onOpenChat(targetUid)
            }
        )
    } else if (showFullSettingsScreen) {
        SettingsDetailsFullScreen(
            profile = profile,
            currentThemeMode = currentThemeMode,
            dataSaverMode = dataSaverMode,
            chatHeadsEnabled = chatHeadsEnabled,
            onBack = { showFullSettingsScreen = false },
            onEditProfile = { showProfileDialog = true },
            onOpenAccountCenter = { showSecurityDialog = true },
            onOpenThemeMode = {
                val next = if (currentThemeMode == "light") "dark" else "light"
                onSelectThemeMode(next)
            },
            onOpenAppearance = { showAppearanceDialog = true },
            onToggleActiveStatus = {
                val next = if ((profile?.status ?: "online") == "offline") "online" else "offline"
                onSaveProfile(name.ifBlank { profile?.displayName.orEmpty() }, bio, next)
            },
            onOpenPrivacyAndSecurity = { showSecurityDialog = true },
            onOpenNotificationsAndSounds = { showPreferencesDialog = true },
            onToggleChatHeads = { chatHeadsEnabled = it },
            onToggleMediaSaver = onToggleDataSaver,
            onOpenRooms = {
                showFullSettingsScreen = false
                onOpenRoomsTab()
            },
            onOpenQr = {
                showFullSettingsScreen = false
                showFullQrScreen = true
            },
            onOpenAiHelp = {
                showFullSettingsScreen = false
                onOpenAiAssistant()
            },
            onSwitchAccountOrSignOut = onSignOut
        )
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MenuOledBlack),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
        // Top Bar: bold white "القائمة" on right (start in RTL), QR icon on left (end in RTL)
        item(key = "menu_top_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "القائمة",
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    modifier = Modifier.weight(1f).testTag("menu_screen_title")
                )
                IconButton(
                    onClick = { showFullQrScreen = true },
                    modifier = Modifier.size(48.dp).testTag("settings_share_invite_card")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = "رمز الدعوة والمشاركة",
                        tint = Color.White,
                        modifier = Modifier.size(27.dp)
                    )
                }
            }
        }

        // Group 1: User Profile Row + Settings Row
        item(key = "menu_profile_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showProfileDialog = true }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .testTag("menu_edit_profile_row"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .then(
                            if (inviteReferrals >= 3) Modifier.border(2.5.dp, Color(0xFFF59E0B), CircleShape).padding(2.dp)
                            else Modifier
                        )
                        .clip(CircleShape)
                        .background(Color(0xFF1F1F22)),
                    contentAlignment = Alignment.Center
                ) {
                    val photoUrl = profile?.photoUrl.orEmpty()
                    if (photoUrl.isNotBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = profile?.displayName ?: "صورتك الشخصية",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = profile?.displayName?.trim()?.take(1)?.ifBlank { "م" } ?: "م",
                            fontSize = 20.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile?.displayName?.ifBlank { "عضو مجلس" } ?: "عضو مجلس",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = "تعديل الملف الشخصي",
                        fontSize = 13.5.sp,
                        color = MenuSubtitleGray
                    )
                }
            }
        }

        item(key = "menu_settings_row") {
            MenuCleanRow(
                icon = Icons.Rounded.Settings,
                title = "الإعدادات",
                onClick = { showFullSettingsScreen = true },
                testTag = "menu_settings_row"
            )
        }

        item(key = "menu_div_1") {
            HorizontalDivider(
                color = MenuDividerColor,
                thickness = 1.dp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        // Group 2: Communities (with blue "جديد" badge), Message Requests, Archive
        item(key = "menu_communities_row") {
            MenuCleanRow(
                icon = Icons.Rounded.Groups,
                title = "المجتمعات",
                badgeText = "جديد",
                onClick = onOpenRoomsTab,
                testTag = "menu_communities_row"
            )
        }

        item(key = "menu_requests_row") {
            MenuCleanRow(
                icon = Icons.Rounded.ChatBubble,
                title = "طلبات المراسلة",
                onClick = onOpenChatsTab,
                testTag = "menu_requests_row"
            )
        }

        item(key = "menu_archive_row") {
            MenuCleanRow(
                icon = Icons.Rounded.Inventory2,
                title = "الأرشيف",
                onClick = { showArchiveInfoDialog = true },
                testTag = "menu_archive_row"
            )
        }

        item(key = "menu_div_2") {
            HorizontalDivider(
                color = MenuDividerColor,
                thickness = 1.dp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        // Group 3: Friends / Contacts & Close Friends
        item(key = "menu_friends_row") {
            MenuCleanRow(
                icon = Icons.Rounded.People,
                title = "الأصدقاء",
                trailingText = if (contactsCount > 0) "$contactsCount" else null,
                onClick = { showInviteDialog = true },
                testTag = "menu_friends_row"
            )
        }

        item(key = "menu_close_friends_row") {
            MenuCleanRow(
                icon = Icons.Rounded.Stars,
                title = "الأصدقاء المقربون",
                trailingText = if (favoritesCount > 0) "$favoritesCount" else null,
                onClick = onOpenChatsTab,
                testTag = "menu_close_friends_row"
            )
        }

        // Section Label: "التخصيص والمزايا" (matching "الاشتراكات" in screenshot)
        item(key = "menu_section_custom") {
            Text(
                text = "التخصيص والمزايا",
                fontSize = 14.sp,
                color = MenuSubtitleGray,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp)
            )
        }

        item(key = "menu_appearance_row") {
            MenuCleanRow(
                icon = Icons.Rounded.Palette,
                title = "مظهر التطبيق والأيقونة",
                onClick = { showAppearanceDialog = true },
                testTag = "menu_appearance_row"
            )
        }

        item(key = "menu_security_row") {
            MenuCleanRow(
                icon = Icons.Rounded.Shield,
                title = "الأمان وقفل التطبيق",
                onClick = { showSecurityDialog = true },
                testTag = "menu_security_row"
            )
        }

        // Section Label: "أيضاً من مجلس" (matching "أيضاً من ..." in screenshot)
        item(key = "menu_section_more") {
            Text(
                text = "أيضاً من مجلس",
                fontSize = 14.sp,
                color = MenuSubtitleGray,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp)
            )
        }

        item(key = "menu_ai_row") {
            MenuCleanRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "المساعد الذكي",
                onClick = onOpenAiAssistant,
                testTag = "menu_ai_row"
            )
        }

        item(key = "menu_qr_hero_card") {
            Surface(
                onClick = { showFullQrScreen = true },
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF141824),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .border(1.dp, MenuBlueBadge.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .testTag("settings_qr_hero_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)).background(MenuBlueBadge),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.QrCode2, null, tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("بطاقة رمز QR الشخصية", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                        Text("شاركها ليضيفك أصدقاؤك فوراً", color = MenuSubtitleGray, fontSize = 12.sp)
                    }
                }
            }
        }

        item(key = "menu_activity_status_row") {
            MenuCleanRow(
                icon = Icons.Rounded.Mood,
                title = "حالة النشاط",
                trailingText = activityStatus.ifBlank { "اختر حالة" },
                onClick = { showActivityDialog = true },
                testTag = "menu_activity_status_row"
            )
        }

        item(key = "menu_saved_messages_row") {
            MenuCleanRow(
                icon = Icons.Rounded.ChatBubble,
                title = "الرسائل المحفوظة",
                onClick = onOpenSavedMessages,
                testTag = "menu_saved_messages_row"
            )
        }

        item(key = "menu_stories_archive_row") {
            MenuCleanRow(
                icon = Icons.Rounded.History,
                title = "أرشيف القصص",
                onClick = { showArchiveInfoDialog = true },
                testTag = "menu_stories_archive_row"
            )
        }

        item(key = "menu_storage_row") {
            MenuCleanRow(
                icon = Icons.Rounded.CleaningServices,
                title = "إدارة التخزين ومسح الكاش",
                trailingText = FavoritesStore.formatBytes(cacheBytes),
                onClick = {
                    cacheBytes = FavoritesStore.computeCacheBytes(context)
                    showStorageDialog = true
                },
                testTag = "menu_storage_row"
            )
        }

        item(key = "menu_devices_row") {
            MenuCleanRow(
                icon = Icons.Rounded.Devices,
                title = "الأجهزة النشطة",
                trailingText = "1 جهاز",
                onClick = { showDevicesDialog = true },
                testTag = "menu_devices_row"
            )
        }

        item(key = "menu_quiet_mode_row") {
            MenuSwitchRow(
                icon = Icons.Rounded.Bedtime,
                title = "وضع الهدوء 🌙",
                subtitle = "كتم إشعارات الرسائل وعرض الهلال بجانب اسمك",
                checked = quietModeEnabled,
                onCheckedChange = onToggleQuietMode,
                testTag = "settings_quiet_mode_switch"
            )
        }

        item(key = "menu_sound_effects_row") {
            MenuSwitchRow(
                icon = Icons.Rounded.VolumeUp,
                title = "أصوات الإرسال والاستقبال",
                checked = soundEffectsEnabled,
                onCheckedChange = onToggleSoundEffects,
                testTag = "settings_sound_effects_switch"
            )
        }

        item(key = "menu_hide_notif_preview_row") {
            MenuSwitchRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "إخفاء نص الإشعار على شاشة القفل",
                subtitle = "إخفاء اسم المرسل ومحتوى الرسالة خارج التطبيق",
                checked = hideNotifPreview,
                onCheckedChange = onToggleHideNotifPreview,
                testTag = "settings_hide_notif_preview_switch"
            )
        }

        item(key = "menu_data_saver_row") {
            MenuSwitchRow(
                icon = Icons.Rounded.DataSaverOn,
                title = "وضع توفير البيانات",
                checked = dataSaverMode,
                onCheckedChange = onToggleDataSaver,
                testTag = "settings_data_saver_switch"
            )
        }

        item(key = "menu_open_to_chat_row") {
            MenuSwitchRow(
                icon = Icons.Rounded.ChatBubble,
                title = "متاح للدردشة الآن (ساعة)",
                subtitle = "يُظهر حلقة مضيئة حول صورتك لأصدقائك",
                checked = openToChatActive,
                onCheckedChange = onToggleOpenToChat,
                testTag = "settings_open_to_chat_switch"
            )
        }

        item(key = "menu_font_scale_row") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("حجم خط المحادثات", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(
                        when {
                            chatFontScale <= 0.92f -> "صغير"
                            chatFontScale >= 1.12f -> "كبير"
                            else -> "متوسط"
                        },
                        color = MenuBlueBadge,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = chatFontScale,
                    onValueChange = onSetChatFontScale,
                    valueRange = 0.85f..1.25f,
                    steps = 3,
                    modifier = Modifier.fillMaxWidth().testTag("settings_font_scale_slider")
                )
            }
        }

        item(key = "menu_voice_bio_row") {
            MenuCleanRow(
                icon = Icons.Rounded.GraphicEq,
                title = "النبذة الصوتية (5 ثوانٍ)",
                trailingText = if (voiceBioBase64.isNotBlank()) "مسجّلة ✓" else "إضافة",
                onClick = { showVoiceBioDialog = true },
                testTag = "menu_voice_bio_row"
            )
        }

        item(key = "menu_ghost_mode_row") {
            MenuCleanRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "الوضع الشبح الانتقائي",
                trailingText = if (selectiveGhostAllowedUids.isEmpty()) "الكل" else "${selectiveGhostAllowedUids.size} مستثنى",
                onClick = { showGhostPickerDialog = true },
                testTag = "menu_ghost_mode_row"
            )
        }

        item(key = "menu_backup_data_row") {
            MenuCleanRow(
                icon = Icons.Rounded.Inventory2,
                title = "النسخ الاحتياطي واستهلاك البيانات",
                trailingText = FavoritesStore.formatBytes(dataUsageSentBytes + dataUsageRecvBytes),
                onClick = { showBackupDialog = true },
                testTag = "menu_backup_data_row"
            )
        }

        item(key = "menu_signout_row") {
            MenuCleanRow(
                icon = Icons.AutoMirrored.Rounded.Logout,
                title = "تسجيل الخروج",
                iconTint = CoralDestructive,
                titleColor = CoralDestructive,
                onClick = onSignOut,
                testTag = "sign_out_button"
            )
        }
        }
    }

    // --- Dialogs keeping 100% of real Settings features ---

    if (showProfileDialog) {
        val fieldColors = TextFieldDefaults.colors(
            focusedContainerColor = MenuFieldSurface,
            unfocusedContainerColor = MenuFieldSurface,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("تعديل الملف الشخصي", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextField(
                        value = name,
                        onValueChange = { if (it.length <= 50) name = it },
                        placeholder = { Text("الاسم الظاهر", color = MenuSubtitleGray) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("settings_name_input")
                    )
                    TextField(
                        value = bio,
                        onValueChange = { if (it.length <= 160) bio = it },
                        placeholder = { Text("ملاحظة قصيرة عنك", color = MenuSubtitleGray) },
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("online" to "متصل", "dnd" to "مشغول", "offline" to "مخفي").forEach { (key, label) ->
                            val selected = status == key
                            FilterChip(
                                selected = selected,
                                onClick = { status = key },
                                label = { Text(label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MenuFieldSurface,
                                    labelColor = MenuSubtitleGray,
                                    selectedContainerColor = MenuBlueBadge,
                                    selectedLabelColor = Color.White
                                ),
                                border = null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showProfileDialog = false
                        onSaveProfile(name, bio, status)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MenuBlueBadge, contentColor = Color.White),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("settings_save_profile_button")
                ) {
                    Text("حفظ", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text("إلغاء", color = MenuSubtitleGray)
                }
            }
        )
    }

    if (showPreferencesDialog) {
        AlertDialog(
            onDismissRequest = { showPreferencesDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("الإعدادات والأذونات", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CalmPermissionRow(
                        icon = Icons.Rounded.NotificationsActive,
                        iconBg = MenuFieldSurface,
                        iconTint = MenuBlueBadge,
                        title = "إشعارات الرنين خارج التطبيق",
                        granted = hasNotif,
                        onRequest = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                MajlisNotificationHelper.openAppNotificationSettings(context)
                            }
                        }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        CalmPermissionRow(
                            icon = Icons.Rounded.OpenInNew,
                            iconBg = MenuFieldSurface,
                            iconTint = MenuBlueBadge,
                            title = "عرض المكالمة بملء الشاشة",
                            granted = canFullScreen,
                            onRequest = { MajlisNotificationHelper.openFullScreenIntentSettings(context) }
                        )
                    }
                    CalmPermissionRow(
                        icon = Icons.Rounded.Mic,
                        iconBg = MenuFieldSurface,
                        iconTint = MenuBlueBadge,
                        title = "الميكروفون للمكالمات",
                        granted = hasMic,
                        onRequest = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    )
                    HorizontalDivider(color = MenuDividerColor)
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("نغمة الرنين", color = Color.White, fontWeight = FontWeight.Medium)
                            Text("صوت رنين عند اتصال أحد بك", style = MaterialTheme.typography.bodySmall, color = MenuSubtitleGray)
                        }
                        Switch(
                            checked = ringtoneEnabled,
                            onCheckedChange = { onUpdatePreferences(it, bgListenerEnabled) },
                            colors = SwitchDefaults.colors(checkedTrackColor = MenuBlueBadge)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الاستماع بالخلفية", color = Color.White, fontWeight = FontWeight.Medium)
                            Text("ليرن الهاتف حتى خارج التطبيق", style = MaterialTheme.typography.bodySmall, color = MenuSubtitleGray)
                        }
                        Switch(
                            checked = bgListenerEnabled,
                            onCheckedChange = { onUpdatePreferences(ringtoneEnabled, it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = MenuBlueBadge)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPreferencesDialog = false }) {
                    Text("إغلاق", color = MenuBlueBadge, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showAppearanceDialog) {
        AlertDialog(
            onDismissRequest = { showAppearanceDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("مظهر التطبيق والأيقونة", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("الوضع", color = MenuSubtitleGray, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val isDark = currentThemeMode != "light"
                        FilterChip(
                            selected = isDark,
                            onClick = { onSelectThemeMode("dark") },
                            label = { Text("داكن", maxLines = 1) },
                            leadingIcon = { Icon(Icons.Rounded.DarkMode, null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MenuFieldSurface,
                                labelColor = MenuSubtitleGray,
                                iconColor = MenuSubtitleGray,
                                selectedContainerColor = MenuBlueBadge,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            border = null,
                            modifier = Modifier.weight(1f).testTag("theme_mode_dark")
                        )
                        FilterChip(
                            selected = !isDark,
                            onClick = { onSelectThemeMode("light") },
                            label = { Text("فاتح", maxLines = 1) },
                            leadingIcon = { Icon(Icons.Rounded.LightMode, null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MenuFieldSurface,
                                labelColor = MenuSubtitleGray,
                                iconColor = MenuSubtitleGray,
                                selectedContainerColor = MenuBlueBadge,
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White
                            ),
                            border = null,
                            modifier = Modifier.weight(1f).testTag("theme_mode_light")
                        )
                    }

                    Text("اللون المميز", color = MenuSubtitleGray, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MajlisAccentPreset.entries.forEach { preset ->
                            val selected = currentAccentKey == preset.key
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectAccent(preset.key)
                                    }
                                    .padding(vertical = 6.dp)
                                    .testTag("accent_preset_${preset.key}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(preset.primary)
                                        .border(if (selected) 2.5.dp else 0.dp, if (selected) Color.White else Color.Transparent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(preset.label, color = if (selected) Color.White else MenuSubtitleGray, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }

                    Text("أيقونة التطبيق على الهاتف", color = MenuSubtitleGray, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MajlisIconStyle.entries.forEach { style ->
                            val selected = currentIconKey == style.key
                            IconStyleOptionTile(
                                style = style,
                                selected = selected,
                                accentColor = MenuBlueBadge,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectIconStyle(style)
                                },
                                modifier = Modifier.weight(1f).testTag("icon_style_${style.key}")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppearanceDialog = false }) {
                    Text("إغلاق", color = MenuBlueBadge, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showSecurityDialog) {
        AlertDialog(
            onDismissRequest = { showSecurityDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("الأمان وقفل التطبيق", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("قفل برمز PIN", color = Color.White, fontWeight = FontWeight.Medium)
                            Text(
                                if (appLockEnabled) "مفعّل عند فتح التطبيق" else "احمِ محادثاتك برمز من 4 أرقام",
                                style = MaterialTheme.typography.bodySmall,
                                color = MenuSubtitleGray
                            )
                        }
                        Switch(
                            checked = appLockEnabled,
                            onCheckedChange = { want ->
                                if (want) showSetPinDialog = true else onDisableAppLock()
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = MenuBlueBadge),
                            modifier = Modifier.testTag("settings_app_lock_switch")
                        )
                    }
                    if (appLockEnabled) {
                        OutlinedButton(
                            onClick = { showSetPinDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("تغيير رمز PIN", color = MenuBlueBadge, fontWeight = FontWeight.Bold)
                        }
                        if (canUseBiometric) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Fingerprint, null, tint = MenuBlueBadge, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("الفتح بالبصمة", color = Color.White, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = biometricEnabled,
                                    onCheckedChange = onToggleBiometric,
                                    colors = SwitchDefaults.colors(checkedTrackColor = MenuBlueBadge)
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { showDecoyPinDialog = true },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(
                                if (hasDecoyPin) "تعديل رمز PIN الوهمي (إخفاء المحادثات المقفلة)" else "إضافة رمز PIN وهمي",
                                color = Color(0xFFA78BFA),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    HorizontalDivider(color = MenuDividerColor)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Block, null, tint = CoralDestructive, modifier = Modifier.size(18.dp))
                        Text("المحظورون (${blockedUsers.size})", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    if (blockedUsers.isEmpty()) {
                        Text("لا يوجد مستخدمون محظورون حالياً.", style = MaterialTheme.typography.bodySmall, color = MenuSubtitleGray)
                    } else {
                        blockedUsers.forEach { blocked ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarCircle(blocked.displayName.ifBlank { "عضو" }, "", size = 34.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    blocked.displayName.ifBlank { blocked.blockedUid.take(8) },
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onUnblockUser(blocked.blockedUid) }) {
                                    Text("إلغاء الحظر", color = MenuBlueBadge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSecurityDialog = false }) {
                    Text("إغلاق", color = MenuBlueBadge, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showInviteDialog) {
        AlertDialog(
            onDismissRequest = { showInviteDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("دعوة صديق إلى مجلس", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (!inviteCode.isNullOrBlank()) {
                            "رمز دعوتك الحالي لغرفة «${majlisName.orEmpty().ifBlank { "مجلس" }}»: $inviteCode"
                        } else {
                            "شارك التطبيق مع أصدقائك ليتواصلوا معك فوراً بالرسائل والمكالمات."
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "الأصدقاء المتاحون: $contactsCount • المجتمعات: $joinedRoomsCount",
                        color = MenuSubtitleGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showInviteDialog = false
                        shareInviteAction()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MenuBlueBadge, contentColor = Color.White),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("مشاركة الدعوة", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteDialog = false }) {
                    Text("إغلاق", color = MenuSubtitleGray)
                }
            }
        )
    }

    if (showDecoyPinDialog) {
        var decoyPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDecoyPinDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("رمز PIN الوهمي", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "عند إدخال هذا الرمز بدلاً من رمزك الحقيقي، يفتح التطبيق وتُخفى جميع المحادثات المقفلة تماماً.",
                        color = MenuSubtitleGray,
                        fontSize = 12.5.sp
                    )
                    OutlinedTextField(
                        value = decoyPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) decoyPin = it },
                        label = { Text("رمز من 4 أرقام أو أكثر") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                if (hasDecoyPin) {
                    TextButton(onClick = { onClearDecoyPin(); showDecoyPinDialog = false }) {
                        Text("إزالة", color = CoralDestructive)
                    }
                } else {
                    TextButton(onClick = { showDecoyPinDialog = false }) { Text("إلغاء", color = MenuSubtitleGray) }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (decoyPin.length >= 4) {
                            onSetDecoyPin(decoyPin)
                            showDecoyPinDialog = false
                        }
                    },
                    enabled = decoyPin.length >= 4,
                    colors = ButtonDefaults.buttonColors(containerColor = MenuBlueBadge)
                ) { Text("حفظ", fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showBackupDialog) {
        var backupInput by remember { mutableStateOf("") }
        var backupStatus by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("النسخ الاحتياطي واستهلاك البيانات", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "مُرسل: ${FavoritesStore.formatBytes(dataUsageSentBytes)} • مُستقبل: ${FavoritesStore.formatBytes(dataUsageRecvBytes)}",
                        color = Color(0xFF93C5FD),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = { onResetDataUsage() }) {
                        Text("تصفير عداد البيانات", color = CoralDestructive)
                    }
                    HorizontalDivider(color = MenuDividerColor)
                    Button(
                        onClick = {
                            val code = onExportBackup()
                            val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("majlis_backup", code))
                            backupStatus = "تم نسخ النسخة الاحتياطية إلى الحافظة ✓"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MenuBlueBadge),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("تصدير نسخة مشفرة للحافظة") }
                    OutlinedTextField(
                        value = backupInput,
                        onValueChange = { backupInput = it },
                        label = { Text("لصق رمز الاستعادة") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (backupStatus.isNotBlank()) {
                        Text(backupStatus, color = StatusOnline, fontSize = 12.sp)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { showBackupDialog = false }) { Text("إغلاق", color = MenuSubtitleGray) } },
            confirmButton = {
                Button(
                    onClick = {
                        val ok = onImportBackup(backupInput.trim())
                        backupStatus = if (ok) "تمت استعادة الإعدادات بنجاح ✓" else "رمز النسخة غير صالح"
                    },
                    enabled = backupInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusOnline, contentColor = Color.Black)
                ) { Text("استعادة", fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showGhostPickerDialog) {
        AlertDialog(
            onDismissRequest = { showGhostPickerDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("الوضع الشبح الانتقائي", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "اختر الأشخاص الذين تريد إظهار اتصالك وحالة «متصل الآن» لهم فقط عند تفعيل الوضع الشبح:",
                        color = MenuSubtitleGray,
                        fontSize = 12.sp
                    )
                    allProfiles.filter { it.userId != currentUserId }.take(20).forEach { person ->
                        val allowed = person.userId in selectiveGhostAllowedUids
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MenuFieldSurface)
                                .clickable { onToggleGhostAllowed(person.userId) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(person.displayName, color = Color.White, modifier = Modifier.weight(1f))
                            Text(if (allowed) "مسموح ✓" else "مخفي", color = if (allowed) StatusOnline else MenuSubtitleGray, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showGhostPickerDialog = false }) { Text("تم", color = MenuBlueBadge) } }
        )
    }

    if (showVoiceBioDialog) {
        val bioRecorder = remember(context) { com.example.data.VoiceNoteRecorder(context) }
        var recordingBio by remember { mutableStateOf(false) }
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        AlertDialog(
            onDismissRequest = {
                bioRecorder.stopAndDiscard()
                showVoiceBioDialog = false
            },
            containerColor = MenuDialogSurface,
            title = { Text("النبذة الصوتية (5 ثوانٍ)", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        if (recordingBio) "جارٍ التسجيل... اضغط إيقاف للحفظ"
                        else if (voiceBioBase64.isNotBlank()) "لديك نبذة صوتية مسجّلة. يمكنك الاستماع أو إعادة التسجيل."
                        else "سجّل ترحيباً صوتياً قصيراً يظهر في ملفك الشخصي.",
                        color = MenuSubtitleGray,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    if (voiceBioBase64.isNotBlank() && !recordingBio) {
                        OutlinedButton(
                            onClick = {
                                com.example.data.VoiceNotePlayer.togglePlay(
                                    context = context,
                                    scope = scope,
                                    messageId = "voice_bio_preview",
                                    base64 = voiceBioBase64,
                                    senderName = "نبذتي الصوتية",
                                    durationSec = 5L
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.VolumeUp, null, tint = MenuBlueBadge)
                            Spacer(Modifier.width(6.dp))
                            Text("استماع", color = MenuBlueBadge)
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    bioRecorder.stopAndDiscard()
                    recordingBio = false
                    showVoiceBioDialog = false
                }) { Text("إغلاق", color = MenuSubtitleGray) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (recordingBio) {
                            recordingBio = false
                            bioRecorder.stopAndEncode().onSuccess { payload ->
                                onSaveVoiceBio(payload.base64)
                                showVoiceBioDialog = false
                            }
                        } else {
                            if (VoiceAudioEngine.hasMicPermission(context)) {
                                if (bioRecorder.start(maxDurationMs = 5_000).isSuccess) recordingBio = true
                            } else {
                                micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (recordingBio) CoralDestructive else MenuBlueBadge)
                ) { Text(if (recordingBio) "إيقاف وحفظ" else "بدء التسجيل", fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showArchiveInfoDialog) {
        val archivedStoriesFlow = remember(observeMyArchivedStories) { observeMyArchivedStories() }
        val archivedStories by archivedStoriesFlow.collectAsState(initial = emptyList())
        AlertDialog(
            onDismissRequest = { showArchiveInfoDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("أرشيف القصص (${archivedStories.size})", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                if (archivedStories.isEmpty()) {
                    Text(
                        "لا توجد قصص مؤرشفة حتى الآن. القصص التي تنشرها تظهر هنا.",
                        color = MenuSubtitleGray,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        archivedStories.forEach { st ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MenuFieldSurface)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (st.mediaType == "video") "🎬" else if (st.imageBase64.isNotBlank()) "🖼️" else "📝",
                                    fontSize = 20.sp
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = st.text.ifBlank { if (st.mediaType == "video") "قصة فيديو" else "قصة صورة" },
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = ArabicTimeFormatter.formatRelative(st.createdAt),
                                        color = MenuSubtitleGray,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showArchiveInfoDialog = false }) {
                    Text("حسناً", color = MenuBlueBadge, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showActivityDialog) {
        AlertDialog(
            onDismissRequest = { showActivityDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("اختر حالة نشاطك", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActivityStatusPresets.options.forEach { preset ->
                        val label = preset.ifBlank { "بدون حالة" }
                        val selected = activityStatus == preset
                        Surface(
                            onClick = {
                                onSetActivityStatus(preset)
                                showActivityDialog = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MenuBlueBadge else MenuFieldSurface,
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 14.dp)) {
                                Text(label, color = Color.White, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showActivityDialog = false }) { Text("إغلاق", color = MenuBlueBadge) }
            }
        )
    }

    if (showStorageDialog) {
        AlertDialog(
            onDismissRequest = { showStorageDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("إدارة التخزين ومسح الكاش", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "حجم الملفات المؤقتة (الكاش) على جهازك: ${FavoritesStore.formatBytes(cacheBytes)}",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "مسح الكاش لا يحذف محادثاتك أو رسائلك المحفوظة في السحابة.",
                        color = MenuSubtitleGray,
                        fontSize = 12.5.sp
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showStorageDialog = false }) { Text("إغلاق", color = MenuSubtitleGray) }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val freed = FavoritesStore.clearAppCache(context)
                        cacheBytes = FavoritesStore.computeCacheBytes(context)
                        android.widget.Toast.makeText(
                            context,
                            "تم مسح ${FavoritesStore.formatBytes(freed)} من الكاش",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                        showStorageDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MenuBlueBadge, contentColor = Color.White)
                ) { Text("مسح الكاش", fontWeight = FontWeight.Bold) }
            }
        )
    }

    if (showDevicesDialog) {
        AlertDialog(
            onDismissRequest = { showDevicesDialog = false },
            containerColor = MenuDialogSurface,
            title = { Text("الأجهزة النشطة", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MenuFieldSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", color = MenuSubtitleGray, fontSize = 12.5.sp)
                            Text("• هذا الجهاز — نشط الآن", color = StatusOnline, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDevicesDialog = false }) { Text("إغلاق", color = MenuBlueBadge) }
            }
        )
    }

    if (showSetPinDialog) {
        SetPinDialog(
            onDismiss = { showSetPinDialog = false },
            onConfirmPin = { pin ->
                showSetPinDialog = false
                onEnableAppLock(pin)
            }
        )
    }
}

@Composable
private fun MenuSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(25.dp))
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 16.5.sp, color = Color.White, fontWeight = FontWeight.Normal)
            if (!subtitle.isNullOrBlank()) {
                Text(text = subtitle, fontSize = 12.sp, color = MenuSubtitleGray, maxLines = 2)
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MenuBlueBadge,
                uncheckedTrackColor = Color(0xFF3A3A3C),
                checkedThumbColor = Color.White,
                uncheckedThumbColor = Color.White
            )
        )
    }
}

@Composable
private fun MenuCleanRow(
    icon: ImageVector,
    title: String,
    badgeText: String? = null,
    trailingText: String? = null,
    iconTint: Color = Color.White,
    titleColor: Color = Color.White,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(25.dp)
        )
        Spacer(Modifier.width(18.dp))
        Text(
            text = title,
            fontSize = 17.sp,
            color = titleColor,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!badgeText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MenuBlueBadge
            ) {
                Text(
                    text = badgeText,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 3.dp)
                )
            }
        } else if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                color = MenuSubtitleGray,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun IconStyleOptionTile(
    style: MajlisIconStyle,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bg, fg, icon) = when (style) {
        MajlisIconStyle.DEFAULT -> Triple(Color(0xFF171C22), Color(0xFF5AD1B0), Icons.Rounded.Mosque)
        MajlisIconStyle.PINE -> Triple(Color(0xFF0E241E), Color(0xFF5AD1B0), Icons.Rounded.GraphicEq)
        MajlisIconStyle.AMBER -> Triple(Color(0xFF26170D), Color(0xFFF0A965), Icons.Rounded.Call)
        MajlisIconStyle.OBSIDIAN -> Triple(Color(0xFF0A0B0D), Color(0xFFF3F4F6), Icons.Rounded.GraphicEq)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accentColor.copy(alpha = 0.14f) else Color.Transparent)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accentColor else MenuDividerColor,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg)
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = style.label, tint = fg, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = style.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accentColor else MenuSubtitleGray,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun CalmPermissionRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    granted: Boolean,
    onRequest: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
        if (granted) {
            Text("مفعّل", style = MaterialTheme.typography.labelLarge, color = StatusOnline, fontWeight = FontWeight.Bold)
        } else {
            Surface(onClick = onRequest, shape = RoundedCornerShape(14.dp), color = MenuBlueBadge, modifier = Modifier.height(48.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text("تفعيل", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
