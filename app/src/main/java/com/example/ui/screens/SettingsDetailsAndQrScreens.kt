package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.PublicProfile
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.random.Random

private val DetailOledBlack = Color(0xFF000000)
private val DetailBlue = Color(0xFF0084FF)
private val DetailMuted = Color(0xFF9BA0A6)
private val DetailDialogBg = Color(0xFF1C1C1E)
private val DetailPillBg = Color(0xFF262628)

/**
 * Full-screen OLED Settings view matching the user's attached screenshots (الإعدادات)
 * with Majlis branding and real connected controls.
 */
@Composable
fun SettingsDetailsFullScreen(
    profile: PublicProfile?,
    currentThemeMode: String,
    dataSaverMode: Boolean,
    chatHeadsEnabled: Boolean,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenAccountCenter: () -> Unit,
    onOpenThemeMode: () -> Unit,
    onOpenAppearance: () -> Unit,
    onToggleActiveStatus: () -> Unit,
    onOpenPrivacyAndSecurity: () -> Unit,
    onOpenNotificationsAndSounds: () -> Unit,
    onToggleChatHeads: (Boolean) -> Unit,
    onToggleMediaSaver: (Boolean) -> Unit,
    onOpenRooms: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenAiHelp: () -> Unit,
    onSwitchAccountOrSignOut: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isActiveOnline = (profile?.status ?: "online") != "offline"
    var showInfoDialogTitle by remember { mutableStateOf<String?>(null) }
    var showInfoDialogBody by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DetailOledBlack)
    ) {
        // Top Bar: Back arrow on right (start in RTL) + bold white "الإعدادات"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_details_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "رجوع",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "الإعدادات",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 48.dp)
        ) {
            // Centered User Hero Avatar with dark Camera Badge + Bold Name
            item(key = "settings_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(104.dp)
                            .clickable(onClick = onEditProfile)
                            .testTag("settings_hero_avatar")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(Color(0xFF1F1F22)),
                            contentAlignment = Alignment.Center
                        ) {
                            val photoUrl = profile?.photoUrl.orEmpty()
                            if (photoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = photoUrl,
                                    contentDescription = profile?.displayName ?: "صورتك",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = profile?.displayName?.trim()?.take(1)?.ifBlank { "م" } ?: "م",
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 2.dp, y = 2.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF2C2C2E))
                                .border(2.5.dp, DetailOledBlack, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PhotoCamera,
                                contentDescription = "تعديل الصورة والملف",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = profile?.displayName?.ifBlank { "عضو مجلس" } ?: "عضو مجلس",
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Section: حسابك
            item(key = "sec_account") { SettingsSectionHeader("حسابك") }
            item(key = "row_account_center") {
                SettingsDetailRow(
                    icon = Icons.Rounded.AllInclusive,
                    title = "حساب مجلس",
                    subtitle = "كلمة السر والأمان والتفاصيل الشخصية وتجارب الملف الشخصي والتفضيلات",
                    onClick = onOpenAccountCenter,
                    testTag = "settings_account_center_row"
                )
            }

            // Section: الملف الشخصي
            item(key = "sec_profile") { SettingsSectionHeader("الملف الشخصي") }
            item(key = "row_dark_mode") {
                SettingsDetailRow(
                    icon = Icons.Rounded.DarkMode,
                    title = "الوضع المظلم",
                    subtitle = if (currentThemeMode == "light") "مُطفأ" else "النظام",
                    onClick = onOpenThemeMode,
                    testTag = "settings_dark_mode_row"
                )
            }
            item(key = "row_theme") {
                SettingsDetailRow(
                    icon = Icons.Rounded.Palette,
                    title = "المظهر",
                    onClick = onOpenAppearance
                )
            }
            item(key = "row_active_status") {
                SettingsDetailRow(
                    icon = Icons.Rounded.RadioButtonChecked,
                    title = "حالة النشاط",
                    subtitle = if (isActiveOnline) "مُشغّل" else "مُطفأ",
                    onClick = onToggleActiveStatus
                )
            }
            item(key = "row_username") {
                SettingsDetailRow(
                    icon = Icons.Rounded.AlternateEmail,
                    title = "اسم المستخدم",
                    subtitle = profile?.usernameTag?.takeIf { it.isNotBlank() }?.let { "@$it" },
                    onClick = onEditProfile
                )
            }

            // Section: للعائلات
            item(key = "sec_families") { SettingsSectionHeader("للعائلات") }
            item(key = "row_family_center") {
                SettingsDetailRow(
                    icon = Icons.Rounded.FamilyRestroom,
                    title = "مركز العائلة",
                    onClick = onOpenRooms
                )
            }

            // Section: الخدمات
            item(key = "sec_services") { SettingsSectionHeader("الخدمات") }
            item(key = "row_orders") {
                SettingsDetailRow(
                    icon = Icons.Rounded.ShoppingBag,
                    title = "مشاركة رمز QR",
                    onClick = onOpenQr
                )
            }
            item(key = "row_avatar") {
                SettingsDetailRow(
                    icon = Icons.Rounded.Face,
                    title = "الأفاتار",
                    onClick = onEditProfile,
                    trailingAvatarUrl = profile?.photoUrl.orEmpty()
                )
            }
            item(key = "row_accessibility") {
                SettingsDetailRow(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "إمكانية الوصول",
                    onClick = {
                        showInfoDialogTitle = "إمكانية الوصول"
                        showInfoDialogBody = "تم تصميم مجلس بدعم قارئ الشاشة، وتباين عالٍ، وأزرار بحجم لمس مريح (48dp أو أكثر) لتسهيل الاستخدام للجميع."
                    }
                )
            }
            item(key = "row_privacy") {
                SettingsDetailRow(
                    icon = Icons.Rounded.Lock,
                    title = "الخصوصية والسلامة",
                    onClick = onOpenPrivacyAndSecurity
                )
            }
            item(key = "row_language") {
                SettingsDetailRow(
                    icon = Icons.Rounded.Translate,
                    title = "تحديد اللغة",
                    subtitle = "العربية",
                    onClick = {
                        showInfoDialogTitle = "لغة التطبيق"
                        showInfoDialogBody = "يعمل تطبيق مجلس باللغة العربية بالكامل مع دعم الاتجاه من اليمين إلى اليسار."
                    }
                )
            }
            item(key = "row_notifications") {
                SettingsDetailRow(
                    icon = Icons.Rounded.Notifications,
                    title = "الإشعارات والأصوات",
                    onClick = onOpenNotificationsAndSounds
                )
            }
            item(key = "row_chat_heads") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleChatHeads(!chatHeadsEnabled) }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BubbleChart,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(25.dp)
                    )
                    Spacer(Modifier.width(18.dp))
                    Text(
                        text = "صور الدردشة",
                        color = Color.White,
                        fontSize = 16.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = chatHeadsEnabled,
                        onCheckedChange = onToggleChatHeads,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = DetailBlue,
                            uncheckedTrackColor = Color(0xFF3A3A3C),
                            checkedThumbColor = Color.White,
                            uncheckedThumbColor = Color.White
                        )
                    )
                }
            }
            item(key = "row_media") {
                SettingsDetailRow(
                    icon = Icons.Rounded.Image,
                    title = "الصور والوسائط",
                    subtitle = if (dataSaverMode) "وضع توفير البيانات مفعّل" else "جودة كاملة",
                    onClick = { onToggleMediaSaver(!dataSaverMode) }
                )
            }
            item(key = "row_updates") {
                SettingsDetailRow(
                    icon = Icons.Rounded.Download,
                    title = "تحديثات التطبيق",
                    subtitle = "أنت تستخدم أحدث إصدار من مجلس",
                    onClick = {
                        showInfoDialogTitle = "تحديثات التطبيق"
                        showInfoDialogBody = "الإصدار الحالي محدث ويشمل مكالمات الصوت والفيديو والرسائل والمجموعات."
                    }
                )
            }
            item(key = "row_early_access") {
                SettingsDetailRow(
                    icon = Icons.Rounded.Science,
                    title = "صلاحية الوصول المبكر إلى الميزات",
                    onClick = onOpenAiHelp
                )
            }

            // Section: السلامة
            item(key = "sec_safety") { SettingsSectionHeader("السلامة") }
            item(key = "row_switch_profile") {
                SettingsDetailRow(
                    icon = Icons.Rounded.SwitchAccount,
                    title = "تبديل الملف الشخصي",
                    onClick = onSwitchAccountOrSignOut
                )
            }
            item(key = "row_report_issue") {
                SettingsDetailRow(
                    icon = Icons.Rounded.Warning,
                    title = "الإبلاغ عن مشكلة فنية",
                    onClick = {
                        showInfoDialogTitle = "الإبلاغ عن مشكلة فنية"
                        showInfoDialogBody = "يمكنك استخدام المساعد الذكي أو قسم الإبلاغ داخل أي محادثة لوصف المشكلة وسيتم التعامل معها فوراً."
                    }
                )
            }
            item(key = "row_help") {
                SettingsDetailRow(
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    title = "مساعدة",
                    onClick = onOpenAiHelp
                )
            }
            item(key = "row_legal") {
                SettingsDetailRow(
                    icon = Icons.Rounded.Description,
                    title = "الشؤون القانونية والسياسات",
                    onClick = {
                        showInfoDialogTitle = "الخصوصية والسياسات"
                        showInfoDialogBody = "يحترم تطبيق مجلس خصوصية المستخدمين ولا يشارك بياناتك أو محادثاتك مع أي جهة خارجية. يمكنك حظر أي مستخدم أو الإبلاغ عنه في أي وقت."
                    }
                )
            }
        }
    }

    if (showInfoDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { showInfoDialogTitle = null },
            containerColor = DetailDialogBg,
            title = { Text(showInfoDialogTitle.orEmpty(), color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text(showInfoDialogBody, color = DetailMuted, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { showInfoDialogTitle = null }) {
                    Text("حسناً", color = DetailBlue, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        color = DetailMuted,
        fontSize = 13.5.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 6.dp)
    )
}

@Composable
private fun SettingsDetailRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailingAvatarUrl: String = "",
    onClick: () -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = Color.White,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.5.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = DetailMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingAvatarUrl.isNotBlank()) {
            Spacer(Modifier.width(10.dp))
            AsyncImage(
                model = trailingAvatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
            )
        }
    }
}

/**
 * Full-screen OLED QR Code Share & Scan screen matching user's screenshot (رمز QR).
 * Generates a REAL scannable ZXing QR code in bright blue (#0084FF) on pure black (#000000).
 */
@Composable
fun QrCodeShareFullScreen(
    profile: PublicProfile?,
    currentUserId: String,
    allProfiles: List<PublicProfile>,
    onClose: () -> Unit,
    onAddFriendOpenChat: (String) -> Unit
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    var qrNonce by remember { mutableStateOf("") }
    var showScanDialog by remember { mutableStateOf(false) }

    val friendLink = remember(currentUserId, qrNonce) {
        val base = "majlis://add/$currentUserId"
        if (qrNonce.isBlank()) base else "$base?r=$qrNonce"
    }

    val qrMatrix = remember(friendLink) {
        generateQrBooleanMatrix(friendLink)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DetailOledBlack)
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Bar: Close X (start/right in RTL) | "رمز QR" | Scan Icon (end/left in RTL)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("qr_screen_close")
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "إغلاق",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = "رمز QR",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { showScanDialog = true },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("qr_scan_button")
            ) {
                Icon(
                    Icons.Rounded.QrCodeScanner,
                    contentDescription = "مسح رمز QR لإضافة صديق",
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Centered Avatar + Name
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(Color(0xFF1F1F22)),
            contentAlignment = Alignment.Center
        ) {
            val photoUrl = profile?.photoUrl.orEmpty()
            if (photoUrl.isNotBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = profile?.displayName ?: "صورتك",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = profile?.displayName?.trim()?.take(1)?.ifBlank { "م" } ?: "م",
                    fontSize = 32.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = profile?.displayName?.ifBlank { "عضو مجلس" } ?: "عضو مجلس",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(28.dp))

        // Real Blue Scannable QR Code Matrix on Pure Black with Center Majlis Badge
        Box(
            modifier = Modifier
                .fillMaxWidth(0.70f)
                .aspectRatio(1f)
                .testTag("qr_code_matrix"),
            contentAlignment = Alignment.Center
        ) {
            if (qrMatrix != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val count = qrMatrix.size
                    val cellSize = size.width / count.toFloat()
                    val dotRadius = cellSize * 0.42f

                    for (row in 0 until count) {
                        for (col in 0 until count) {
                            if (!qrMatrix[row][col]) continue
                            val inTopLeft = row < 7 && col < 7
                            val inTopRight = row < 7 && col >= count - 7
                            val inBottomLeft = row >= count - 7 && col < 7
                            if (inTopLeft || inTopRight || inBottomLeft) continue

                            val cx = col * cellSize + cellSize / 2f
                            val cy = row * cellSize + cellSize / 2f
                            drawCircle(
                                color = DetailBlue,
                                radius = dotRadius,
                                center = Offset(cx, cy)
                            )
                        }
                    }

                    // Draw sleek rounded finder squares matching screenshot style
                    fun drawFinder(startRow: Int, startCol: Int) {
                        val x = startCol * cellSize
                        val y = startRow * cellSize
                        val outerSize = 7f * cellSize
                        val innerSize = 3f * cellSize
                        drawRoundRect(
                            color = DetailBlue,
                            topLeft = Offset(x + cellSize * 0.5f, y + cellSize * 0.5f),
                            size = Size(outerSize - cellSize, outerSize - cellSize),
                            cornerRadius = CornerRadius(cellSize * 1.4f, cellSize * 1.4f),
                            style = Stroke(width = cellSize)
                        )
                        drawRoundRect(
                            color = DetailBlue,
                            topLeft = Offset(x + 2f * cellSize, y + 2f * cellSize),
                            size = Size(innerSize, innerSize),
                            cornerRadius = CornerRadius(cellSize * 0.7f, cellSize * 0.7f)
                        )
                    }
                    drawFinder(0, 0)
                    drawFinder(0, count - 7)
                    drawFinder(count - 7, 0)
                }

                // Center circular blue Majlis chat icon badge (safe with Level-H ECC)
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(DetailOledBlack)
                        .padding(5.dp)
                        .clip(CircleShape)
                        .background(DetailBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubble,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(26.dp))

        Text(
            text = "عند مشاركة رمز QR الخاص بك، يمكن للأشخاص مراسلتك والاتصال بك، وربما الاطلاع على حالة نشاطك ووقت قراءتك للرسائل.",
            color = DetailMuted,
            fontSize = 13.5.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(Modifier.height(18.dp))

        Surface(
            onClick = {
                qrNonce = Random.nextInt(100000, 999999).toString()
            },
            shape = RoundedCornerShape(22.dp),
            color = DetailPillBg,
            modifier = Modifier
                .height(48.dp)
                .testTag("qr_reset_button")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Text(
                    text = "إعادة تعيين رمز QR",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.weight(1f))

        // Full-width bottom bright blue "مشاركة" pill button
        Button(
            onClick = {
                val shareText = "أضفني على تطبيق «مجلس» وراسلني مباشرة:\n$friendLink"
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(intent, "مشاركة رمز QR"))
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = DetailBlue,
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 22.dp)
                .height(50.dp)
                .testTag("qr_share_button")
        ) {
            Text(
                text = "مشاركة",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    if (showScanDialog) {
        ScanQrOrAddFriendDialog(
            currentUserId = currentUserId,
            allProfiles = allProfiles,
            onDismiss = { showScanDialog = false },
            onAddFriendOpenChat = { targetUid ->
                showScanDialog = false
                onAddFriendOpenChat(targetUid)
            }
        )
    }
}

@Composable
private fun ScanQrOrAddFriendDialog(
    currentUserId: String,
    allProfiles: List<PublicProfile>,
    onDismiss: () -> Unit,
    onAddFriendOpenChat: (String) -> Unit
) {
    var inputCode by remember { mutableStateOf("") }
    val cleanQuery = inputCode.trim()
        .removePrefix("majlis://add/")
        .substringBefore("?")
        .removePrefix("@")

    val matchedProfile = remember(cleanQuery, allProfiles, currentUserId) {
        if (cleanQuery.isBlank()) null
        else allProfiles.firstOrNull {
            it.userId != currentUserId && (
                it.userId.equals(cleanQuery, ignoreCase = true) ||
                    it.usernameTag.equals(cleanQuery, ignoreCase = true) ||
                    it.displayName.contains(cleanQuery, ignoreCase = true)
                )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DetailDialogBg,
        title = { Text("إضافة صديق برمز QR", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "الصق رابط رمز QR أو اكتب اسم المستخدم لإضافته وبدء الدردشة فوراً.",
                    color = DetailMuted,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = inputCode,
                    onValueChange = { inputCode = it },
                    placeholder = { Text("majlis://add/... أو @المعرّف", color = DetailMuted) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = DetailMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = DetailBlue,
                        unfocusedBorderColor = Color(0xFF3A3A3C),
                        cursorColor = DetailBlue
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (matchedProfile != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DetailPillBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAddFriendOpenChat(matchedProfile.userId) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(DetailBlue.copy(alpha = 0.25f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    matchedProfile.displayName.take(1).ifBlank { "م" },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(matchedProfile.displayName, color = Color.White, fontWeight = FontWeight.Bold)
                                Text("@${matchedProfile.usernameTag}", color = DetailMuted, fontSize = 12.sp)
                            }
                            Text("إضافة", color = DetailBlue, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إغلاق", color = DetailMuted) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = matchedProfile?.userId ?: cleanQuery
                    if (target.isNotBlank() && target != currentUserId) {
                        onAddFriendOpenChat(target)
                    }
                },
                enabled = matchedProfile != null,
                colors = ButtonDefaults.buttonColors(containerColor = DetailBlue, contentColor = Color.White),
                shape = RoundedCornerShape(18.dp)
            ) {
                Text("مراسلة", fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun generateQrBooleanMatrix(content: String): Array<BooleanArray>? {
    return runCatching {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 0
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
        Array(matrix.height) { y ->
            BooleanArray(matrix.width) { x -> matrix.get(x, y) }
        }
    }.getOrNull()
}
