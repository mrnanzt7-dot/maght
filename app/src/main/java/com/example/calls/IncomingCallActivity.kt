package com.example.calls

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.MainActivity
import com.example.data.MajlisRepository
import com.example.ui.theme.CoralDestructive
import com.example.ui.theme.MajlisTheme
import com.example.ui.theme.SandGoldSecondary
import com.example.ui.theme.StageBottom
import com.example.ui.theme.StageMid
import com.example.ui.theme.StageTop
import com.example.ui.theme.StatusOnline
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Full-screen incoming call screen shown over lockscreen or from outside-app CallStyle notification.
 */
class IncomingCallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        enableLockscreenDisplay()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        val callId = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALL_ID).orEmpty()
        val callerId = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALLER_ID).orEmpty()
        val callerName = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALLER_NAME)
            ?.ifBlank { "عضو مجلس" } ?: "عضو مجلس"
        val kind = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CALL_KIND).orEmpty()
        val majlisId = intent.getStringExtra(MajlisNotificationHelper.EXTRA_MAJLIS_ID).orEmpty()
        val channelId = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CHANNEL_ID).orEmpty()
        val channelName = intent.getStringExtra(MajlisNotificationHelper.EXTRA_CHANNEL_NAME).orEmpty()
        val isTest = intent.getBooleanExtra(MajlisNotificationHelper.EXTRA_IS_TEST_CALL, false)

        setContent {
            MajlisTheme {
                IncomingCallFullScreen(
                    callerName = callerName,
                    kind = kind,
                    channelName = channelName,
                    isTest = isTest,
                    onAnswer = {
                        MajlisNotificationHelper.cancelIncomingCallNotification(this)
                        val mainIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(MajlisNotificationHelper.EXTRA_ACTION, MajlisNotificationHelper.ACTION_ANSWER_CALL)
                            putExtra(MajlisNotificationHelper.EXTRA_CALL_ID, callId)
                            putExtra(MajlisNotificationHelper.EXTRA_CALLER_ID, callerId)
                            putExtra(MajlisNotificationHelper.EXTRA_CALLER_NAME, callerName)
                            putExtra(MajlisNotificationHelper.EXTRA_CALL_KIND, kind)
                            putExtra(MajlisNotificationHelper.EXTRA_MAJLIS_ID, majlisId)
                            putExtra(MajlisNotificationHelper.EXTRA_CHANNEL_ID, channelId)
                            putExtra(MajlisNotificationHelper.EXTRA_CHANNEL_NAME, channelName)
                            putExtra(MajlisNotificationHelper.EXTRA_IS_TEST_CALL, isTest)
                        }
                        startActivity(mainIntent)
                        finish()
                    },
                    onDecline = {
                        MajlisNotificationHelper.cancelIncomingCallNotification(this)
                        if (isTest) {
                            CallMonitorService.cancelTestRing(this)
                        } else if (callId.isNotBlank() && Firebase.auth.currentUser != null) {
                            CoroutineScope(Dispatchers.IO).launch {
                                MajlisRepository(applicationContext).updateCallStatus(callId, "declined")
                            }
                        }
                        finish()
                    }
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun enableLockscreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }
}

@Composable
private fun IncomingCallFullScreen(
    callerName: String,
    kind: String,
    channelName: String,
    isTest: Boolean,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "ring")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse"
    )
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(StageTop, StageMid, StageBottom)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = when {
                            isTest -> "تجربة رنين • مجلس"
                            kind == "voice_invite" -> "دعوة إلى غرفة صوتية"
                            else -> "اتصال وارد • مجلس"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                    )
                }
                if (channelName.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = channelName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(196.dp)) {
                    Box(
                        modifier = Modifier
                            .size(128.dp)
                            .scale(pulse)
                            .alpha(pulseAlpha)
                            .border(2.5.dp, SandGoldSecondary, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFDFECE7))
                            .border(3.dp, Color.White.copy(alpha = 0.9f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = callerName.trim().take(1).ifBlank { "م" },
                            style = MaterialTheme.typography.displayLarge,
                            color = StageTop,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = callerName,
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "يرن عليك الآن...",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFF9BE4B8),
                    fontWeight = FontWeight.Medium
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onDecline,
                        modifier = Modifier.size(76.dp).testTag("incoming_decline_button"),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = CoralDestructive,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CallEnd,
                            contentDescription = "رفض المكالمة",
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("رفض", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = onAnswer,
                        modifier = Modifier.size(76.dp).testTag("incoming_answer_button"),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = StatusOnline,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "رد على المكالمة",
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("رد", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
