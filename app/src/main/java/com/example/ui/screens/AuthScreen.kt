package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.data.registerWithUsernameAndPassword
import com.example.data.signInWithUsernameOrEmail

private val AuthBgDeep = Color(0xFF090A12)
private val AuthBgGlow = Color(0xFF151936)
private val AuthCardBg = Color(0xFF11131B)
private val AuthCardBorder = Color(0xFF1F2433)
private val AuthGoogleBtnBg = Color(0xFF141824)
private val AuthGoogleBtnBorder = Color(0xFF282E42)
private val AuthSegmentTrack = Color(0xFF090B11)
private val AuthIndigo = Color(0xFF636BF6)
private val AuthFieldBg = Color(0xFFEAF0FB)
private val AuthFieldText = Color(0xFF111521)
private val AuthFieldHint = Color(0xFF6B7387)
private val AuthTextPrimary = Color(0xFFFFFFFF)
private val AuthTextSecondary = Color(0xFF9BA2B8)
private val AuthDivider = Color(0xFF232838)
private val AuthErrorBg = Color(0xFF2A1418)
private val AuthErrorText = Color(0xFFFF6B6B)

private enum class AuthTabMode { LOGIN, REGISTER, PHONE }

@Composable
fun AuthScreen(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var mode by remember { mutableStateOf(AuthTabMode.LOGIN) }
    var displayName by remember { mutableStateOf("") }
    var usernameOrEmail by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { }
        )
    }

    val triggerGoogleSignIn = {
        errorMessage = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            onAuthCancelled = { isLoading = false }
        )
    }

    val submitAction = {
        errorMessage = null
        if (mode == AuthTabMode.PHONE) {
            errorMessage = "تسجيل الدخول برقم الهاتف غير مفعّل حالياً، استخدم Google أو اسم المستخدم."
        } else {
            isLoading = true
            if (mode == AuthTabMode.REGISTER) {
                registerWithUsernameAndPassword(
                    displayName = displayName,
                    usernameOrEmail = usernameOrEmail,
                    password = password,
                    scope = scope,
                    onSuccess = {
                        isLoading = false
                        onAuthSuccess()
                    },
                    onError = { msg ->
                        isLoading = false
                        errorMessage = msg
                    }
                )
            } else {
                signInWithUsernameOrEmail(
                    usernameOrEmail = usernameOrEmail,
                    password = password,
                    scope = scope,
                    onSuccess = {
                        isLoading = false
                        onAuthSuccess()
                    },
                    onError = { msg ->
                        isLoading = false
                        errorMessage = msg
                    }
                )
            }
        }
    }

    val fieldColors = TextFieldDefaults.colors(
        focusedContainerColor = AuthFieldBg,
        unfocusedContainerColor = AuthFieldBg,
        focusedTextColor = AuthFieldText,
        unfocusedTextColor = AuthFieldText,
        cursorColor = AuthIndigo,
        focusedPlaceholderColor = AuthFieldHint,
        unfocusedPlaceholderColor = AuthFieldHint,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(AuthBgGlow, AuthBgDeep, Color(0xFF06070C)),
                    radius = 1200f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp)
                .widthIn(max = 440.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f, fill = true))

            // App Icon matching the exact user-provided glowing indigo chat-bubble waveform emblem
            Box(
                modifier = Modifier
                    .size(78.dp)
                    .shadow(
                        elevation = 22.dp,
                        shape = RoundedCornerShape(20.dp),
                        ambientColor = AuthIndigo.copy(alpha = 0.45f),
                        spotColor = AuthIndigo.copy(alpha = 0.55f)
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF090C13))
                    .border(1.dp, AuthCardBorder, RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.majlis_app_icon_1798447189305),
                    contentDescription = "شعار مجلس",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = "مجلس",
                fontSize = 36.sp,
                color = AuthTextPrimary,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.2.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "دردشة فورية، مكالمات صوتية، ومشاركة شاشة في مكان واحد.",
                style = MaterialTheme.typography.bodyMedium,
                color = AuthTextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(26.dp))

            // Dark Indigo Login Card matching screenshot
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = AuthCardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AuthCardBorder, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Top Google Button
                    Surface(
                        onClick = { if (!isLoading) triggerGoogleSignIn() },
                        shape = RoundedCornerShape(12.dp),
                        color = AuthGoogleBtnBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .border(1.dp, AuthGoogleBtnBorder, RoundedCornerShape(12.dp))
                            .testTag("google_sign_in_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "المتابعة باستخدام Google",
                                style = MaterialTheme.typography.titleSmall,
                                color = AuthTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(10.dp))
                            GoogleBadgeIcon(modifier = Modifier.size(20.dp))
                        }
                    }

                    // Divider with "أو"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = AuthDivider)
                        Text(
                            text = "أو",
                            style = MaterialTheme.typography.labelMedium,
                            color = AuthTextSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = AuthDivider)
                    }

                    // Segmented 3-Tab Pill (دخول | حساب جديد | رقم الهاتف)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AuthSegmentTrack)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuthSegmentTab(
                            label = "دخول",
                            selected = mode == AuthTabMode.LOGIN,
                            onClick = { mode = AuthTabMode.LOGIN; errorMessage = null },
                            modifier = Modifier.weight(1f).testTag("auth_mode_login")
                        )
                        AuthSegmentTab(
                            label = "حساب جديد",
                            selected = mode == AuthTabMode.REGISTER,
                            onClick = { mode = AuthTabMode.REGISTER; errorMessage = null },
                            modifier = Modifier.weight(1.1f).testTag("auth_mode_register")
                        )
                        AuthSegmentTab(
                            label = "رقم الهاتف",
                            icon = Icons.Rounded.Phone,
                            selected = mode == AuthTabMode.PHONE,
                            onClick = { mode = AuthTabMode.PHONE; errorMessage = null },
                            modifier = Modifier.weight(1.25f).testTag("auth_mode_phone")
                        )
                    }

                    if (mode == AuthTabMode.PHONE) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AuthGoogleBtnBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AuthGoogleBtnBorder, RoundedCornerShape(14.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Phone,
                                    contentDescription = null,
                                    tint = AuthIndigo,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "تسجيل الدخول برقم الهاتف غير متاح حالياً في هذه النسخة. يمكنك الدخول فوراً باستخدام حساب Google أو اسم المستخدم وكلمة المرور.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AuthTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        AnimatedVisibility(visible = mode == AuthTabMode.REGISTER) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "الاسم الظاهر",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AuthTextSecondary,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                TextField(
                                    value = displayName,
                                    onValueChange = { if (it.length <= 50) displayName = it },
                                    placeholder = { Text("اسمك كما سيظهر للأصدقاء") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    modifier = Modifier.fillMaxWidth().testTag("auth_display_name_input")
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "اسم المستخدم",
                                style = MaterialTheme.typography.labelLarge,
                                color = AuthTextSecondary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.fillMaxWidth()
                            )
                            TextField(
                                value = usernameOrEmail,
                                onValueChange = { if (it.length <= 80) usernameOrEmail = it },
                                placeholder = { Text("name@example.com") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.fillMaxWidth().testTag("auth_username_input")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "كلمة المرور",
                                style = MaterialTheme.typography.labelLarge,
                                color = AuthTextSecondary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.fillMaxWidth()
                            )
                            TextField(
                                value = password,
                                onValueChange = { if (it.length <= 64) password = it },
                                placeholder = { Text("••••••••••••") },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showPassword = !showPassword },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showPassword) "إخفاء كلمة المرور" else "إظهار كلمة المرور",
                                            tint = AuthFieldHint
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { if (!isLoading) submitAction() }),
                                modifier = Modifier.fillMaxWidth().testTag("auth_password_input")
                            )
                        }
                    }

                    AnimatedVisibility(visible = errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = AuthErrorBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = AuthErrorText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }

                    // Primary Indigo Submit Button
                    Button(
                        onClick = {
                            if (mode == AuthTabMode.PHONE) {
                                triggerGoogleSignIn()
                            } else {
                                submitAction()
                            }
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AuthIndigo,
                            contentColor = AuthTextPrimary,
                            disabledContainerColor = AuthIndigo.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("auth_submit_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = AuthTextPrimary,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = when (mode) {
                                        AuthTabMode.REGISTER -> "إنشاء حساب"
                                        AuthTabMode.PHONE -> "المتابعة باستخدام Google"
                                        AuthTabMode.LOGIN -> "تسجيل الدخول"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Login,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f, fill = true))
            Spacer(Modifier.height(22.dp))

            // Footer attribution replacing "Meta" per user request
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(bottom = 6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(AuthIndigo)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "صنع من قبل كيان مطلق",
                    style = MaterialTheme.typography.labelLarge,
                    color = AuthTextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp
                )
            }
        }
    }
}

@Composable
private fun AuthSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) AuthIndigo else Color.Transparent,
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) AuthTextPrimary else AuthTextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) AuthTextPrimary else AuthTextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun GoogleBadgeIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.22f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -150f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 40f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -40f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        val barY = size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, barY),
            end = Offset(size.width - inset * 0.4f, barY),
            strokeWidth = strokeWidth * 0.92f,
            cap = StrokeCap.Butt
        )
    }
}
