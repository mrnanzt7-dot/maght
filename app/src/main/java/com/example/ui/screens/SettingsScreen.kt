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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.MajlisOutlineSubtle
import com.example.ui.theme.MajlisSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SandGoldContainer
import com.example.ui.theme.SandGoldSecondary
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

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
    onSelectAccent: (String) -> Unit = {},
    onSelectIconStyle: (MajlisIconStyle) -> Unit = {},
    onSelectThemeMode: (String) -> Unit = {},
    onToggleDataSaver: (Boolean) -> Unit = {},
    onSaveProfile: (displayName: String, bio: String, status: String) -> Unit,
    onUpdatePreferences: (ringtone: Boolean, backgroundListener: Boolean) -> Unit,
    onEnableAppLock: (String) -> Unit = {},
    onDisableAppLock: () -> Unit = {},
    onToggleBiometric: (Boolean) -> Unit = {},
    onUnblockUser: (String) -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var name by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var bio by remember(profile?.bio) { mutableStateOf(profile?.bio.orEmpty()) }
    var status by remember(profile?.status) { mutableStateOf(profile?.status ?: "online") }
    var showSetPinDialog by remember { mutableStateOf(false) }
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
    val cs = MaterialTheme.colorScheme
    val primary = cs.primary
    val primaryContainer = cs.primaryContainer
    val onPrimary = cs.onPrimary

    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = cs.background,
        unfocusedContainerColor = cs.background,
        focusedTextColor = cs.onSurface,
        unfocusedTextColor = cs.onSurface,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AvatarCircle(
                    name = profile?.displayName.orEmpty(),
                    photoUrl = profile?.photoUrl.orEmpty(),
                    size = 86.dp,
                    status = status
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    profile?.displayName?.ifBlank { "عضو مجلس" } ?: "عضو مجلس",
                    style = MaterialTheme.typography.headlineMedium,
                    color = cs.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "@${profile?.usernameTag.orEmpty()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = primary
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsStatPill("الأصدقاء", "$contactsCount", Modifier.weight(1f))
                    SettingsStatPill("المفضلة", "$favoritesCount", Modifier.weight(1f))
                    SettingsStatPill("الغرف", "$joinedRoomsCount", Modifier.weight(1f))
                }
            }
        }

        // Quick Share Invite Card
        item {
            Surface(
                onClick = {
                    val text = if (!inviteCode.isNullOrBlank()) {
                        "انضم إليّ في غرفة «${majlisName.orEmpty().ifBlank { "مجلس" }}» على تطبيق مجلس برمز الدعوة: $inviteCode"
                    } else {
                        "جرّب تطبيق «مجلس» للمراسلة والرنين والغرف الصوتية!"
                    }
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "مشاركة دعوة مجلس"))
                },
                shape = RoundedCornerShape(24.dp),
                color = primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, primary.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                    .testTag("settings_share_invite_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, tint = onPrimary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "دعوة صديق إلى مجلس",
                            style = MaterialTheme.typography.titleSmall,
                            color = cs.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (!inviteCode.isNullOrBlank()) "شارك رمز الدعوة: $inviteCode" else "أرسل رابطاً سريعاً لأصحابك للانضمام",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Theme Mode Switcher (Dark / Light)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "المظهر",
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val isDarkSelected = currentThemeMode != "light"
                        FilterChip(
                            selected = isDarkSelected,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectThemeMode("dark")
                            },
                            label = { Text("الوضع الداكن", maxLines = 1, fontWeight = if (isDarkSelected) FontWeight.Bold else FontWeight.Medium) },
                            leadingIcon = { Icon(Icons.Rounded.DarkMode, null, modifier = Modifier.size(18.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = cs.background,
                                labelColor = cs.onSurfaceVariant,
                                iconColor = cs.onSurfaceVariant,
                                selectedContainerColor = primaryContainer,
                                selectedLabelColor = primary,
                                selectedLeadingIconColor = primary
                            ),
                            border = null,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("theme_mode_dark")
                        )
                        FilterChip(
                            selected = !isDarkSelected,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectThemeMode("light")
                            },
                            label = { Text("الوضع الفاتح", maxLines = 1, fontWeight = if (!isDarkSelected) FontWeight.Bold else FontWeight.Medium) },
                            leadingIcon = { Icon(Icons.Rounded.LightMode, null, modifier = Modifier.size(18.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = cs.background,
                                labelColor = cs.onSurfaceVariant,
                                iconColor = cs.onSurfaceVariant,
                                selectedContainerColor = primaryContainer,
                                selectedLabelColor = primary,
                                selectedLeadingIconColor = primary
                            ),
                            border = null,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("theme_mode_light")
                        )
                    }
                }
            }
        }

        // App Icon Switcher (Real Android activity-alias switching)
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "شكل أيقونة التطبيق",
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "تتغير أيقونة «مجلس» على شاشة هاتفك فوراً",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MajlisIconStyle.entries.forEach { style ->
                            val selected = currentIconKey == style.key
                            IconStyleOptionTile(
                                style = style,
                                selected = selected,
                                accentColor = primary,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectIconStyle(style)
                                },
                                modifier = Modifier.weight(1f).testTag("icon_style_${style.key}")
                            )
                        }
                    }
                }
            }
        }

        // Accent Color Preset Switcher
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "اللون المميز",
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MajlisAccentPreset.entries.forEach { preset ->
                            val selected = currentAccentKey == preset.key
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectAccent(preset.key)
                                    }
                                    .padding(vertical = 8.dp)
                                    .testTag("accent_preset_${preset.key}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(preset.primary)
                                        .border(
                                            width = if (selected) 3.dp else 0.dp,
                                            color = if (selected) cs.onSurface else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, null, tint = preset.onPrimary, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) cs.onSurface else cs.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Profile Form
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("الملف الشخصي", style = MaterialTheme.typography.titleSmall, color = cs.onSurface, fontWeight = FontWeight.Bold)
                    TextField(
                        value = name,
                        onValueChange = { if (it.length <= 50) name = it },
                        placeholder = { Text("الاسم الظاهر", color = cs.onSurfaceVariant) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().testTag("settings_name_input")
                    )
                    TextField(
                        value = bio,
                        onValueChange = { if (it.length <= 160) bio = it },
                        placeholder = { Text("كلمة قصيرة عنك", color = cs.onSurfaceVariant) },
                        maxLines = 2,
                        shape = RoundedCornerShape(16.dp),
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
                                    containerColor = cs.background,
                                    labelColor = cs.onSurfaceVariant,
                                    selectedContainerColor = primaryContainer,
                                    selectedLabelColor = primary
                                ),
                                border = null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Button(
                        onClick = { onSaveProfile(name, bio, status) },
                        colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = onPrimary),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_profile_button")
                    ) {
                        Text("حفظ التغييرات", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Permissions & Call Preferences
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("المكالمات والأذونات", style = MaterialTheme.typography.titleSmall, color = cs.onSurface, fontWeight = FontWeight.Bold)

                    CalmPermissionRow(
                        icon = Icons.Rounded.NotificationsActive,
                        iconBg = primaryContainer,
                        iconTint = primary,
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
                            iconBg = cs.secondaryContainer,
                            iconTint = cs.secondary,
                            title = "عرض المكالمة بملء الشاشة",
                            granted = canFullScreen,
                            onRequest = { MajlisNotificationHelper.openFullScreenIntentSettings(context) }
                        )
                    }
                    CalmPermissionRow(
                        icon = Icons.Rounded.Mic,
                        iconBg = cs.secondaryContainer,
                        iconTint = cs.secondary,
                        title = "الميكروفون للغرف والصوتيات",
                        granted = hasMic,
                        onRequest = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    )

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("نغمة الرنين", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text("صوت رنين عند اتصال أحد بك", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        Switch(
                            checked = ringtoneEnabled,
                            onCheckedChange = { onUpdatePreferences(it, bgListenerEnabled) },
                            colors = SwitchDefaults.colors(checkedTrackColor = primary)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("الاستماع بالخلفية", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text("ليرن الهاتف حتى لو خرجت من التطبيق", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                        Switch(
                            checked = bgListenerEnabled,
                            onCheckedChange = { onUpdatePreferences(ringtoneEnabled, it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = primary)
                        )
                    }
                }
            }
        }

        // Data Saver Mode Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(24.dp))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DataSaverOn, contentDescription = null, tint = primary, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("وضع توفير البيانات", style = MaterialTheme.typography.titleSmall, color = cs.onSurface, fontWeight = FontWeight.Bold)
                        Text(
                            "تقليل جودة وحجم الصور تلقائياً عند استخدام بيانات الهاتف",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = dataSaverMode,
                        onCheckedChange = onToggleDataSaver,
                        colors = SwitchDefaults.colors(checkedTrackColor = primary),
                        modifier = Modifier.testTag("settings_data_saver_switch")
                    )
                }
            }
        }

        // Privacy & App Lock Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
                        Text("الخصوصية وقفل التطبيق", style = MaterialTheme.typography.titleSmall, color = cs.onSurface, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("قفل برمز PIN", style = MaterialTheme.typography.titleSmall, color = cs.onSurface)
                            Text(
                                if (appLockEnabled) "مفعّل — يُطلب الرمز عند العودة للتطبيق" else "احمِ محادثاتك برمز من 4 أرقام",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = appLockEnabled,
                            onCheckedChange = { wantEnable ->
                                if (wantEnable) showSetPinDialog = true else onDisableAppLock()
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = primary),
                            modifier = Modifier.testTag("settings_app_lock_switch")
                        )
                    }
                    if (appLockEnabled) {
                        OutlinedButton(
                            onClick = { showSetPinDialog = true },
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("تغيير رمز PIN", color = primary, fontWeight = FontWeight.Bold)
                        }
                        if (canUseBiometric) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("الفتح بالبصمة", style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = biometricEnabled,
                                    onCheckedChange = onToggleBiometric,
                                    colors = SwitchDefaults.colors(checkedTrackColor = primary)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Blocked Users Management Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, cs.outlineVariant, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Block, contentDescription = null, tint = CoralDestructive, modifier = Modifier.size(20.dp))
                        Text(
                            "المستخدمون المحظورون (${blockedUsers.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = cs.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (blockedUsers.isEmpty()) {
                        Text(
                            "لا يوجد مستخدمون محظورون حالياً. يمكنك حظر أي مستخدم أو الإبلاغ عنه من داخل المحادثة.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    } else {
                        blockedUsers.forEach { blocked ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarCircle(
                                    name = blocked.displayName.ifBlank { "عضو" },
                                    photoUrl = "",
                                    size = 38.dp
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = blocked.displayName.ifBlank { blocked.blockedUid.take(8) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { onUnblockUser(blocked.blockedUid) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("إلغاء الحظر", color = primary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, tint = CoralDestructive, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("تسجيل الخروج", color = CoralDestructive, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(84.dp))
        }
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
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) accentColor.copy(alpha = 0.14f) else Color.Transparent)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accentColor else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(bg)
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = style.label, tint = fg, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = style.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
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
    val cs = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, modifier = Modifier.weight(1f))
        if (granted) {
            Text("مفعّل", style = MaterialTheme.typography.labelLarge, color = StatusOnline, fontWeight = FontWeight.Bold)
        } else {
            Surface(onClick = onRequest, shape = RoundedCornerShape(16.dp), color = cs.primaryContainer, modifier = Modifier.height(48.dp)) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                    Text("تفعيل", style = MaterialTheme.typography.labelLarge, color = cs.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SettingsStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surface,
        modifier = modifier.border(1.dp, cs.outlineVariant, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = cs.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )
        }
    }
}
