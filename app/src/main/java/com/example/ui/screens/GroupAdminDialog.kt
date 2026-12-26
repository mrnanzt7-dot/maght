package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Majlis
import com.example.data.PublicProfile
import com.example.ui.components.AvatarCircle
import com.example.ui.theme.CoralDestructive

@Composable
fun GroupAdminMembersDialog(
    majlis: Majlis,
    currentUserId: String,
    allProfiles: List<PublicProfile>,
    onDismiss: () -> Unit,
    onAddMember: (PublicProfile) -> Unit,
    onRemoveMember: (String) -> Unit,
    onToggleAdmin: (targetUid: String, makeAdmin: Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isOwner = majlis.ownerId == currentUserId
    val isAdmin = isOwner || currentUserId in majlis.adminUids
    var search by remember { mutableStateOf("") }

    val memberProfiles = remember(majlis.memberUids, allProfiles) {
        majlis.memberUids.map { uid ->
            allProfiles.firstOrNull { it.userId == uid } ?: PublicProfile(userId = uid, displayName = "عضو مجلس")
        }
    }
    val addableProfiles = remember(majlis.memberUids, allProfiles, search) {
        allProfiles
            .filter { it.userId !in majlis.memberUids }
            .filter {
                search.isBlank() ||
                    it.displayName.contains(search, ignoreCase = true) ||
                    it.usernameTag.contains(search, ignoreCase = true)
            }
            .take(5)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cs.surface,
        title = {
            Text("أعضاء «${majlis.name}» (${majlis.memberUids.size})", color = cs.onSurface, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isAdmin) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("ابحث لإضافة عضو بالاسم أو @المعرّف") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("admin_add_member_search")
                    )
                    if (addableProfiles.isNotEmpty() && search.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            addableProfiles.forEach { candidate ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cs.primaryContainer.copy(alpha = 0.55f))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    AvatarCircle(candidate.displayName, candidate.photoUrl, size = 32.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(candidate.displayName, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                                        Text("@${candidate.usernameTag}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { onAddMember(candidate); search = "" }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.PersonAdd, contentDescription = "إضافة عضو", tint = cs.primary)
                                    }
                                }
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(memberProfiles, key = { it.userId }) { member ->
                        val mIsOwner = member.userId == majlis.ownerId
                        val mIsAdmin = member.userId in majlis.adminUids
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cs.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarCircle(member.displayName, member.photoUrl, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.displayName, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, fontWeight = FontWeight.SemiBold)
                                    val role = when {
                                        mIsOwner -> "منشئ المجموعة"
                                        mIsAdmin -> "مشرف"
                                        else -> "عضو"
                                    }
                                    Text(
                                        text = role,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (mIsOwner || mIsAdmin) cs.primary else cs.onSurfaceVariant
                                    )
                                }
                                if (isOwner && !mIsOwner) {
                                    IconButton(
                                        onClick = { onToggleAdmin(member.userId, !mIsAdmin) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.AdminPanelSettings,
                                            contentDescription = if (mIsAdmin) "إزالة الإشراف" else "ترقية لمشرف",
                                            tint = if (mIsAdmin) cs.primary else cs.onSurfaceVariant
                                        )
                                    }
                                }
                                if (isAdmin && !mIsOwner && member.userId != currentUserId) {
                                    IconButton(
                                        onClick = { onRemoveMember(member.userId) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.PersonRemove, contentDescription = "إزالة العضو", tint = CoralDestructive)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق", color = cs.primary) }
        }
    )
}
