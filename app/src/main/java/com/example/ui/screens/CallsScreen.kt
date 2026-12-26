package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ArabicTimeFormatter
import com.example.data.CallSignal
import com.example.data.PublicProfile
import com.example.data.StatusLabels
import com.example.data.UiState
import com.example.ui.components.AvatarCircle
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MajlisOutlineSubtle
import com.example.ui.theme.MajlisSurface
import com.example.ui.theme.MajlisSurfaceHigh
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SandGoldSecondary
import com.example.ui.theme.StatusDnd
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import kotlinx.coroutines.delay

@Composable
fun CallsScreen(
    currentUserId: String,
    profilesState: UiState<List<PublicProfile>>,
    callsState: UiState<List<CallSignal>>,
    favoriteUids: Set<String> = emptySet(),
    sortMode: String = "online",
    inviteCode: String? = null,
    majlisName: String? = null,
    onSortModeChange: (String) -> Unit = {},
    onCallMember: (PublicProfile) -> Unit,
    onAnswerCall: (CallSignal) -> Unit,
    onDeclineCall: (CallSignal) -> Unit,
    onEndCall: (CallSignal) -> Unit,
    onOpenChat: (String) -> Unit = {},
    onOpenRoomsTab: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
    onQuickStatusChange: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var searchQuery by remember { mutableStateOf("") }
    var showMissedOnly by remember { mutableStateOf(false) }
    var showStatusMenu by remember { mutableStateOf(false) }

    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    val allProfiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val myProfile = allProfiles.firstOrNull { it.userId == currentUserId }
    val others = remember(allProfiles, searchQuery, currentUserId, favoriteUids, sortMode) {
        allProfiles
            .filter { it.userId != currentUserId }
            .filter {
                searchQuery.isBlank() ||
                    it.displayName.contains(searchQuery, ignoreCase = true) ||
                    it.usernameTag.contains(searchQuery, ignoreCase = true)
            }
            .sortedWith(
                if (sortMode == "alpha") {
                    compareByDescending<PublicProfile> { it.userId in favoriteUids }
                        .thenBy { it.displayName.lowercase() }
                } else {
                    compareByDescending<PublicProfile> { it.userId in favoriteUids }
                        .thenByDescending { StatusLabels.isActivelyOnline(it) }
                        .thenBy { it.displayName.lowercase() }
                }
            )
    }

    val favoriteList = remember(others, favoriteUids) { others.filter { it.userId in favoriteUids } }
    val regularList = remember(others, favoriteUids) { others.filter { it.userId !in favoriteUids } }
    val favoritePairs = remember(favoriteList) { favoriteList.chunked(2) }
    val regularPairs = remember(regularList) { regularList.chunked(2) }

    val calls = (callsState as? UiState.Success)?.data.orEmpty()
    val liveCall = calls.firstOrNull { it.status == "ringing" || it.status == "answered" }
    val missedCount = remember(calls) { calls.count { it.status in listOf("missed", "declined") } }
    val visibleCalls = remember(calls, showMissedOnly) {
        if (showMissedOnly) calls.filter { it.status in listOf("missed", "declined") } else calls
    }

    // Live stopwatch while a call is answered
    var activeElapsedSec by remember(liveCall?.id, liveCall?.status) { mutableLongStateOf(0L) }
    LaunchedEffect(liveCall?.id, liveCall?.status) {
        if (liveCall?.status == "answered") {
            val baseMillis = liveCall.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            while (true) {
                activeElapsedSec = ((System.currentTimeMillis() - baseMillis) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        } else {
            activeElapsedSec = 0L
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Sleek black header with quick status dropdown on avatar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "مجلس",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "اضغط على أي اسم للرنين فوراً",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { showStatusMenu = true }
                        .testTag("home_avatar_settings_button"),
                    contentAlignment = Alignment.Center
                ) {
                    AvatarCircle(
                        name = myProfile?.displayName ?: "م",
                        photoUrl = myProfile?.photoUrl.orEmpty(),
                        size = 44.dp,
                        status = myProfile?.status
                    )
                }

                DropdownMenu(
                    expanded = showStatusMenu,
                    onDismissRequest = { showStatusMenu = false },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    DropdownMenuItem(
                        text = { Text("متصل الآن", color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(Icons.Rounded.Circle, null, tint = StatusOnline, modifier = Modifier.size(12.dp)) },
                        onClick = {
                            showStatusMenu = false
                            onQuickStatusChange("online")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("مشغول", color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(Icons.Rounded.Circle, null, tint = StatusDnd, modifier = Modifier.size(12.dp)) },
                        onClick = {
                            showStatusMenu = false
                            onQuickStatusChange("dnd")
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("مخفي", color = MaterialTheme.colorScheme.onSurface) },
                        leadingIcon = { Icon(Icons.Rounded.Circle, null, tint = StatusOffline, modifier = Modifier.size(12.dp)) },
                        onClick = {
                            showStatusMenu = false
                            onQuickStatusChange("offline")
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    DropdownMenuItem(
                        text = { Text("إعدادات الحساب والأيقونة", color = primary, fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Rounded.Settings, null, tint = primary, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            showStatusMenu = false
                            onOpenSettings()
                        }
                    )
                }
            }
        }

        // Single soft dark search field
        TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("ابحث عن اسم لتتصل به...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "مسح البحث", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(26.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                cursorColor = primary,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(26.dp))
                .testTag("calls_search_input")
        )

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (liveCall != null) {
                val isIncoming = liveCall.calleeId == currentUserId
                val peerName = if (isIncoming) liveCall.callerName else liveCall.calleeName
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = primary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarCircle(peerName, "", size = 50.dp, speaking = true)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    peerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = onPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = when {
                                        liveCall.status == "ringing" && isIncoming -> "يرن عليك الآن..."
                                        liveCall.status == "ringing" -> "جاري الرنين..."
                                        else -> "متصل • ${ArabicTimeFormatter.formatDuration(activeElapsedSec)}"
                                    },
                                    fontFamily = if (liveCall.status == "answered") JetBrainsMonoFontFamily else null,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = onPrimary.copy(alpha = 0.85f)
                                )
                            }
                            if (liveCall.status == "ringing" && isIncoming) {
                                FilledIconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onDeclineCall(liveCall)
                                    },
                                    modifier = Modifier.size(48.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = CoralDestructive,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(Icons.Rounded.CallEnd, contentDescription = "رفض")
                                }
                                Spacer(Modifier.width(8.dp))
                                FilledIconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onAnswerCall(liveCall)
                                    },
                                    modifier = Modifier.size(48.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = StatusOnline,
                                        contentColor = Color(0xFF04140A)
                                    )
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = "رد")
                                }
                            } else {
                                FilledIconButton(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onEndCall(liveCall)
                                    },
                                    modifier = Modifier.size(48.dp),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = CoralDestructive,
                                        contentColor = Color.White
                                    )
                                ) {
                                    Icon(Icons.Rounded.CallEnd, contentDescription = "إنهاء")
                                }
                            }
                        }
                    }
                }
            }

            when (profilesState) {
                UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = primary)
                        }
                    }
                }
                else -> {
                    if (others.isEmpty()) {
                        item {
                            Text(
                                text = "اتصال سريع",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Call, contentDescription = null, tint = primary, modifier = Modifier.size(30.dp))
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = if (searchQuery.isNotBlank()) "ما في نتائج مطابقة" else "الأشخاص سيظهرون هنا",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "أول ما ينضم صاحبك للتطبيق بيطلع اسمه هنا وتقدر ترن عليه بضغطة وحدة أو تثبته في المفضلة.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    if (searchQuery.isBlank()) {
                                        Spacer(Modifier.height(18.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    val inviteText = if (!inviteCode.isNullOrBlank()) {
                                                        "انضم إليّ في غرفة «${majlisName.orEmpty().ifBlank { "مجلس" }}» على تطبيق مجلس برمز الدعوة: $inviteCode"
                                                    } else {
                                                        "جرّب تطبيق «مجلس» للرنين والغرف الصوتية السهلة!"
                                                    }
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, inviteText)
                                                    }
                                                    context.startActivity(Intent.createChooser(shareIntent, "مشاركة دعوة المجلس"))
                                                },
                                                shape = RoundedCornerShape(22.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = primary,
                                                    contentColor = onPrimary
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("empty_share_invite_button")
                                            ) {
                                                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("دعوة صديق", maxLines = 1, fontWeight = FontWeight.Bold)
                                            }
                                            OutlinedButton(
                                                onClick = onOpenRoomsTab,
                                                shape = RoundedCornerShape(22.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("empty_open_rooms_button")
                                            ) {
                                                Icon(Icons.Rounded.Groups, null, tint = primary, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("فتح الغرف", color = primary, maxLines = 1, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        if (favoriteList.isNotEmpty()) {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(top = 6.dp)
                                ) {
                                    Icon(Icons.Rounded.Star, null, tint = SandGoldSecondary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "المفضلون",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            items(favoritePairs, key = { pair -> "fav_" + pair.joinToString("_") { it.userId } }) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { person ->
                                        SpeedDialCard(
                                            person = person,
                                            isFavorite = true,
                                            onCall = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onCallMember(person)
                                            },
                                            onMessage = { onOpenChat(person.userId) },
                                            onToggleFavorite = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleFavorite(person.userId)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        if (regularList.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (favoriteList.isEmpty()) "اتصال سريع" else "كل الأشخاص",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = sortMode != "alpha",
                                        onClick = { onSortModeChange("online") },
                                        label = { Text("متصل") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            selectedContainerColor = primaryContainer,
                                            selectedLabelColor = primary
                                        ),
                                        border = null,
                                        modifier = Modifier.testTag("contacts_sort_online")
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    FilterChip(
                                        selected = sortMode == "alpha",
                                        onClick = { onSortModeChange("alpha") },
                                        label = { Text("أبجدي") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            selectedContainerColor = primaryContainer,
                                            selectedLabelColor = primary
                                        ),
                                        border = null,
                                        modifier = Modifier.testTag("contacts_sort_alpha")
                                    )
                                }
                            }
                            items(regularPairs, key = { pair -> "reg_" + pair.joinToString("_") { it.userId } }) { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { person ->
                                        SpeedDialCard(
                                            person = person,
                                            isFavorite = false,
                                            onCall = {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onCallMember(person)
                                            },
                                            onMessage = { onOpenChat(person.userId) },
                                            onToggleFavorite = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onToggleFavorite(person.userId)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Recent Calls with All / Missed filter pills
            if (calls.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "آخر المكالمات",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = !showMissedOnly,
                            onClick = { showMissedOnly = false },
                            label = { Text("الكل") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = primaryContainer,
                                selectedLabelColor = primary
                            ),
                            border = null,
                            modifier = Modifier.testTag("calls_filter_all")
                        )
                        Spacer(Modifier.width(6.dp))
                        FilterChip(
                            selected = showMissedOnly,
                            onClick = { showMissedOnly = true },
                            label = { Text(if (missedCount > 0) "الفائتة ($missedCount)" else "الفائتة") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                selectedLabelColor = CoralDestructive
                            ),
                            border = null,
                            modifier = Modifier.testTag("calls_filter_missed")
                        )
                    }
                }
                if (visibleCalls.isEmpty()) {
                    item {
                        Text(
                            text = "ما في مكالمات فائتة — أمورك تمام!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                        )
                    }
                } else {
                    items(visibleCalls, key = { it.id }) { call ->
                        val isIncoming = call.calleeId == currentUserId
                        val peerId = if (isIncoming) call.callerId else call.calleeId
                        val peerName = if (isIncoming) call.callerName else call.calleeName
                        val peerProfile = allProfiles.firstOrNull { it.userId == peerId }
                        val timeStr = ArabicTimeFormatter.formatRelative(call.createdAt)
                        val isMissed = call.status in listOf("missed", "declined")

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(enabled = peerProfile != null) {
                                    if (peerProfile != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onCallMember(peerProfile)
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarCircle(peerName, peerProfile?.photoUrl.orEmpty(), size = 46.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        peerName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isMissed) CoralDestructive else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (isIncoming) Icons.AutoMirrored.Rounded.CallReceived else Icons.AutoMirrored.Rounded.CallMade,
                                            contentDescription = null,
                                            tint = if (isMissed) CoralDestructive else StatusOnline,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "${StatusLabels.callStatusArabic(call.status)} • $timeStr",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (peerProfile != null) {
                                    IconButton(
                                        onClick = { onOpenChat(peerId) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.ChatBubbleOutline,
                                            contentDescription = "إرسال رسالة",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    FilledIconButton(
                                        onClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onCallMember(peerProfile)
                                        },
                                        modifier = Modifier.size(48.dp),
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = if (isMissed) MaterialTheme.colorScheme.errorContainer else primaryContainer,
                                            contentColor = if (isMissed) CoralDestructive else primary
                                        )
                                    ) {
                                        Icon(Icons.Rounded.Call, contentDescription = "إعادة الاتصال", modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(84.dp)) }
        }
    }
}

@Composable
private fun SpeedDialCard(
    person: PublicProfile,
    isFavorite: Boolean,
    onCall: () -> Unit,
    onMessage: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOnline = person.status == "online"
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(
                width = 1.dp,
                color = if (isFavorite) SandGoldSecondary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(26.dp)
            )
            .testTag("speed_dial_card_${person.userId}")
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .testTag("speed_dial_fav_${person.userId}")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                    contentDescription = if (isFavorite) "إزالة من المفضلة" else "إضافة للمفضلة",
                    tint = if (isFavorite) SandGoldSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp)
                )
            }
            IconButton(
                onClick = onMessage,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(48.dp)
                    .testTag("speed_dial_chat_${person.userId}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "إرسال رسالة",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AvatarCircle(
                    name = person.displayName,
                    photoUrl = person.photoUrl,
                    size = 64.dp,
                    status = if (isOnline) (if (person.status == "in_voice") "in_voice" else "online") else person.status
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = person.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = StatusLabels.presenceText(person),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOnline) StatusOnline else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onCall,
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("speed_dial_call_${person.userId}")
                ) {
                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("رنين", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
