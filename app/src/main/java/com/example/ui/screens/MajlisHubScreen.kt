package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ActiveVoiceSession
import com.example.data.Channel
import com.example.data.Majlis
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.ui.components.AvatarCircle
import com.example.ui.components.CreateChannelDialog
import com.example.ui.components.CreateMajlisDialog
import com.example.ui.components.JoinMajlisDialog
import com.example.ui.components.majlisIconVector
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MajlisOutlineSubtle
import com.example.ui.theme.MajlisSurface
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnEmeraldPrimary
import com.example.ui.theme.SandGoldContainer
import com.example.ui.theme.SandGoldSecondary
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun MajlisHubScreen(
    currentUserId: String,
    allProfiles: List<PublicProfile>,
    majlisesState: UiState<List<Majlis>>,
    selectedMajlis: Majlis?,
    channelsState: UiState<List<Channel>>,
    activeVoice: ActiveVoiceSession?,
    isBusy: Boolean,
    onSelectMajlis: (String) -> Unit,
    onOpenTextChannel: (Majlis, Channel) -> Unit,
    onJoinVoiceRoom: (Majlis, Channel) -> Unit,
    onCreateMajlis: (name: String, description: String, iconKey: String, onSuccess: () -> Unit) -> Unit,
    onJoinMajlisByCode: (code: String, onSuccess: () -> Unit) -> Unit,
    onCreateChannel: (name: String, kind: String, topic: String, onSuccess: () -> Unit) -> Unit,
    onAddMember: (Majlis, PublicProfile) -> Unit = { _, _ -> },
    onRemoveMember: (Majlis, String) -> Unit = { _, _ -> },
    onToggleAdmin: (Majlis, String, Boolean) -> Unit = { _, _, _ -> },
    myProfile: PublicProfile? = null,
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    var showCreateMajlis by remember { mutableStateOf(false) }
    var showJoinMajlis by remember { mutableStateOf(false) }
    var showCreateChannel by remember { mutableStateOf(false) }
    var showMembersDialog by remember { mutableStateOf(false) }

    val majlises = (majlisesState as? UiState.Success)?.data.orEmpty()
    val channels = (channelsState as? UiState.Success)?.data.orEmpty()
    val textChannels = channels.filter { it.kind == "text" }
    val voiceChannels = channels.filter { it.kind == "voice" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenSettings)
                    .testTag("rooms_avatar_settings_button"),
                contentAlignment = Alignment.Center
            ) {
                AvatarCircle(
                    name = myProfile?.displayName ?: "م",
                    photoUrl = myProfile?.photoUrl.orEmpty(),
                    size = 38.dp,
                    status = myProfile?.status
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "الغرف",
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                modifier = Modifier
                    .weight(1f)
                    .testTag("rooms_screen_title")
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            ) {
                IconButton(
                    onClick = { showJoinMajlis = true },
                    modifier = Modifier.size(48.dp).testTag("join_majlis_rail_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = "انضمام برمز دعوة", tint = MaterialTheme.colorScheme.onSurface)
                }
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = primary
            ) {
                IconButton(
                    onClick = { showCreateMajlis = true },
                    modifier = Modifier.size(48.dp).testTag("create_majlis_rail_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "إنشاء مجلس جديد", tint = onPrimary)
                }
            }
        }

        when (majlisesState) {
            UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = primary)
                }
            }
            is UiState.Error -> {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(majlisesState.message, color = CoralDestructive, style = MaterialTheme.typography.bodyMedium)
                }
            }
            is UiState.Success -> {
                if (selectedMajlis == null) {
                    EmptyMajlisState(
                        onCreate = { showCreateMajlis = true },
                        onJoin = { showJoinMajlis = true }
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(majlises, key = { it.id }) { majlis ->
                            val isSelected = selectedMajlis.id == majlis.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectMajlis(majlis.id) },
                                label = { Text(majlis.name, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(
                                        majlisIconVector(majlis.iconKey),
                                        null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                shape = RoundedCornerShape(22.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    selectedContainerColor = primary,
                                    selectedLabelColor = onPrimary,
                                    selectedLeadingIconColor = onPrimary
                                ),
                                border = if (isSelected) null else FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = false,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.testTag("server_rail_${majlis.id}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("invite", selectedMajlis.inviteCode))
                                Toast.makeText(context, "تم نسخ رمز الدعوة: ${selectedMajlis.inviteCode}", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.testTag("copy_invite_code_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.ContentCopy, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "الرمز: ${selectedMajlis.inviteCode}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "انضم إليّ في غرفة «${selectedMajlis.name}» على تطبيق مجلس باستخدام رمز الدعوة: ${selectedMajlis.inviteCode}"
                                    )
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "مشاركة رمز الدعوة"))
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .size(48.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                .testTag("share_invite_code_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Share, contentDescription = "مشاركة الدعوة", tint = primary, modifier = Modifier.size(18.dp))
                            }
                        }

                        Surface(
                            onClick = { showMembersDialog = true },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                                .testTag("manage_members_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Groups, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "${selectedMajlis.memberUids.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        Surface(
                            onClick = { showCreateChannel = true },
                            shape = RoundedCornerShape(18.dp),
                            color = primaryContainer,
                            modifier = Modifier.testTag("add_channel_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("غرفة", style = MaterialTheme.typography.labelMedium, color = primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                text = "غرف الصوت",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(voiceChannels, key = { it.id }) { channel ->
                            val isHere = activeVoice?.majlisId == selectedMajlis.id &&
                                activeVoice.channelId == channel.id
                            CalmRoomCard(
                                channel = channel,
                                isActiveVoice = isHere,
                                onClick = { onJoinVoiceRoom(selectedMajlis, channel) }
                            )
                        }

                        item {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "محادثات المجموعة",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(textChannels, key = { it.id }) { channel ->
                            CalmRoomCard(
                                channel = channel,
                                isActiveVoice = false,
                                onClick = { onOpenTextChannel(selectedMajlis, channel) }
                            )
                        }

                        if (channelsState is UiState.Loading) {
                            item {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp), color = primary)
                                }
                            }
                        }

                        item { Spacer(Modifier.height(84.dp)) }
                    }
                }
            }
        }
    }

    if (showCreateMajlis) {
        CreateMajlisDialog(
            isBusy = isBusy,
            onDismiss = { showCreateMajlis = false },
            onCreate = { name, desc, icon ->
                onCreateMajlis(name, desc, icon) { showCreateMajlis = false }
            }
        )
    }
    if (showJoinMajlis) {
        JoinMajlisDialog(
            isBusy = isBusy,
            onDismiss = { showJoinMajlis = false },
            onJoin = { code ->
                onJoinMajlisByCode(code) { showJoinMajlis = false }
            }
        )
    }
    if (showCreateChannel) {
        CreateChannelDialog(
            isBusy = isBusy,
            onDismiss = { showCreateChannel = false },
            onCreate = { name, kind, topic ->
                onCreateChannel(name, kind, topic) { showCreateChannel = false }
            }
        )
    }
    if (showMembersDialog && selectedMajlis != null) {
        GroupAdminMembersDialog(
            majlis = selectedMajlis,
            currentUserId = currentUserId,
            allProfiles = allProfiles,
            onDismiss = { showMembersDialog = false },
            onAddMember = { profile -> onAddMember(selectedMajlis, profile) },
            onRemoveMember = { uid -> onRemoveMember(selectedMajlis, uid) },
            onToggleAdmin = { uid, makeAdmin -> onToggleAdmin(selectedMajlis, uid, makeAdmin) }
        )
    }
}

@Composable
private fun CalmRoomCard(
    channel: Channel,
    isActiveVoice: Boolean,
    onClick: () -> Unit
) {
    val isVoice = channel.kind == "voice"
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isActiveVoice) primaryContainer else MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isActiveVoice) primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(22.dp)
            )
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("channel_row_${channel.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        when {
                            isActiveVoice -> StatusOnline
                            isVoice -> primary
                            else -> MaterialTheme.colorScheme.secondaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        isActiveVoice -> Icons.Rounded.GraphicEq
                        isVoice -> Icons.Rounded.HeadsetMic
                        else -> Icons.Rounded.Tag
                    },
                    contentDescription = channel.name,
                    tint = when {
                        isActiveVoice -> Color(0xFF04140A)
                        isVoice -> onPrimary
                        else -> MaterialTheme.colorScheme.secondary
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (channel.topic.isNotBlank()) {
                    Text(
                        text = channel.topic,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isActiveVoice) StatusOnline else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isVoice) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isActiveVoice) StatusOnline else primaryContainer
                ) {
                    Text(
                        text = if (isActiveVoice) "بالداخل" else "دخول",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isActiveVoice) Color(0xFF04140A) else primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyMajlisState(
    onCreate: () -> Unit,
    onJoin: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Groups, null, tint = primary, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text("أنشئ أول غرفة", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            "غرفة بسيطة تجمع أصحابك للصوت والدردشة، أو ادخل برمز دعوة.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onCreate,
            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = onPrimary),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("إنشاء غرفة جديدة", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onJoin,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("الانضمام برمز دعوة", color = primary, fontWeight = FontWeight.Bold)
        }
    }
}
