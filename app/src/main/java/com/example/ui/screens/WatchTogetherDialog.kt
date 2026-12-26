package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ArabicTimeFormatter
import com.example.data.DirectThread
import com.example.ui.theme.CoralDestructive
import kotlinx.coroutines.delay

object WatchTogetherHelper {
    private val youtubeRegex = Regex(
        "(?:youtu\\.be/|youtube\\.com/(?:watch\\?.*v=|embed/|shorts/|live/))([a-zA-Z0-9_-]{11})"
    )

    fun extractYouTubeId(rawUrl: String): String? =
        youtubeRegex.find(rawUrl.trim())?.groupValues?.getOrNull(1)

    fun effectivePositionSec(thread: DirectThread?): Long {
        if (thread == null || thread.watchUrl.isBlank()) return 0L
        val base = thread.watchPositionSec.coerceAtLeast(0L)
        if (!thread.watchPlaying || thread.watchUpdatedAtMillis <= 0L) return base
        val elapsedSec = ((System.currentTimeMillis() - thread.watchUpdatedAtMillis) / 1000L).coerceAtLeast(0L)
        return base + elapsedSec
    }

    fun isSafeWebUrl(raw: String): Boolean {
        val lower = raw.trim().lowercase()
        return lower.startsWith("https://") || lower.startsWith("http://")
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WatchTogetherDialog(
    peerName: String,
    thread: DirectThread?,
    onDismiss: () -> Unit,
    onUpdateWatchState: (url: String, title: String, playing: Boolean, positionSec: Long) -> Unit
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val activeUrl = thread?.watchUrl.orEmpty()
    val isPlaying = thread?.watchPlaying == true
    val ytId = remember(activeUrl) { WatchTogetherHelper.extractYouTubeId(activeUrl) }

    var inputUrl by remember(activeUrl) { mutableStateOf(activeUrl) }
    var displayPosSec by remember(thread?.watchPositionSec, thread?.watchPlaying, thread?.watchUpdatedAtMillis) {
        mutableLongStateOf(WatchTogetherHelper.effectivePositionSec(thread))
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    // Advance synced playback timer locally while playing
    LaunchedEffect(activeUrl, isPlaying, thread?.watchPositionSec, thread?.watchUpdatedAtMillis) {
        if (activeUrl.isNotBlank() && isPlaying) {
            while (true) {
                displayPosSec = WatchTogetherHelper.effectivePositionSec(thread)
                delay(1000L)
            }
        } else {
            displayPosSec = WatchTogetherHelper.effectivePositionSec(thread)
        }
    }

    // Push play/pause/seek sync commands into embedded HTML player when Firestore changes
    LaunchedEffect(activeUrl, isPlaying, thread?.watchPositionSec, thread?.watchUpdatedAtMillis) {
        val wv = webViewRef ?: return@LaunchedEffect
        val targetSec = WatchTogetherHelper.effectivePositionSec(thread)
        if (ytId != null) {
            val cmd = if (isPlaying) "playVideo" else "pauseVideo"
            wv.evaluateJavascript(
                "try { player.seekTo($targetSec, true); player.$cmd(); } catch(e) {}",
                null
            )
        } else if (activeUrl.isNotBlank()) {
            val cmd = if (isPlaying) "v.play()" else "v.pause()"
            wv.evaluateJavascript(
                "try { var v = document.getElementById('vid'); if (v) { if (Math.abs(v.currentTime - $targetSec) > 2) v.currentTime = $targetSec; $cmd; } } catch(e) {}",
                null
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { webViewRef?.destroy() }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = cs.surface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.SmartDisplay, contentDescription = null, tint = cs.primary, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("المشاهدة معاً", style = MaterialTheme.typography.titleMedium, color = cs.onSurface, fontWeight = FontWeight.Bold)
                        Text("مزامنة فورية للتشغيل والإيقاف والتقديم مع $peerName", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = cs.onSurfaceVariant)
                    }
                }

                // URL Input Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputUrl,
                        onValueChange = { if (it.length <= 380) inputUrl = it },
                        placeholder = { Text("الصق رابط YouTube أو فيديو مباشر (mp4)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("watch_url_input")
                    )
                    Button(
                        onClick = {
                            val clean = inputUrl.trim()
                            if (WatchTogetherHelper.isSafeWebUrl(clean)) {
                                val title = if (WatchTogetherHelper.extractYouTubeId(clean) != null) "فيديو YouTube" else "فيديو مشترك"
                                onUpdateWatchState(clean, title, true, 0L)
                            }
                        },
                        enabled = WatchTogetherHelper.isSafeWebUrl(inputUrl),
                        colors = ButtonDefaults.buttonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(52.dp).testTag("watch_start_button")
                    ) {
                        Text("تشغيل", fontWeight = FontWeight.Bold)
                    }
                }

                // Video Stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (activeUrl.isBlank()) {
                        Text(
                            "أدخل رابط فيديو بالأعلى لتشاهدوه معاً في نفس اللحظة",
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        val html = remember(activeUrl, ytId) {
                            val startAt = WatchTogetherHelper.effectivePositionSec(thread)
                            if (ytId != null) {
                                """
                                <!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
                                <style>body,html{margin:0;padding:0;background:#000;overflow:hidden;height:100%;}#p{width:100%;height:100%;}</style></head>
                                <body><div id="p"></div>
                                <script src="https://www.youtube.com/iframe_api"></script>
                                <script>
                                var player;
                                function onYouTubeIframeAPIReady(){
                                  player = new YT.Player('p',{videoId:'$ytId',playerVars:{playsinline:1,autoplay:${if (isPlaying) 1 else 0},start:$startAt,rel:0}});
                                }
                                </script></body></html>
                                """.trimIndent()
                            } else {
                                val escapedUrl = activeUrl.replace("\"", "&quot;").replace("'", "&#39;")
                                """
                                <!DOCTYPE html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"/>
                                <style>body,html{margin:0;padding:0;background:#000;height:100%;display:flex;align-items:center;justify-content:center;}video{width:100%;height:100%;}</style></head>
                                <body><video id="vid" controls playsinline ${if (isPlaying) "autoplay" else ""} src="$escapedUrl"></video></body></html>
                                """.trimIndent()
                            }
                        }

                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    webChromeClient = WebChromeClient()
                                    webViewClient = WebViewClient()
                                    loadDataWithBaseURL("https://www.youtube-nocookie.com", html, "text/html", "utf-8", null)
                                    webViewRef = this
                                }
                            },
                            update = { wv ->
                                if (wv.tag != activeUrl) {
                                    wv.tag = activeUrl
                                    wv.loadDataWithBaseURL("https://www.youtube-nocookie.com", html, "text/html", "utf-8", null)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(215.dp)
                        )
                    }
                }

                // Synced Controls
                if (activeUrl.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${if (isPlaying) "يعمل الآن" else "متوقف مؤقتاً"} • ${ArabicTimeFormatter.formatDuration(displayPosSec)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = cs.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val nextPos = (displayPosSec - 10L).coerceAtLeast(0L)
                                    onUpdateWatchState(activeUrl, thread?.watchTitle.orEmpty(), isPlaying, nextPos)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Replay10, contentDescription = "ترجيع 10 ثوانٍ", tint = cs.onSurface)
                            }
                            FilledIconButton(
                                onClick = {
                                    onUpdateWatchState(activeUrl, thread?.watchTitle.orEmpty(), !isPlaying, displayPosSec)
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
                                modifier = Modifier.size(48.dp).testTag("watch_toggle_play_button")
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "إيقاف مؤقت للجميع" else "تشغيل للجميع"
                                )
                            }
                            IconButton(
                                onClick = {
                                    val nextPos = displayPosSec + 10L
                                    onUpdateWatchState(activeUrl, thread?.watchTitle.orEmpty(), isPlaying, nextPos)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Forward10, contentDescription = "تقديم 10 ثوانٍ", tint = cs.onSurface)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(activeUrl)))
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("فتح خارجياً", color = cs.primary)
                        }
                        TextButton(
                            onClick = { onUpdateWatchState("", "", false, 0L) }
                        ) {
                            Icon(Icons.Rounded.Stop, null, tint = CoralDestructive, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إنهاء الجلسة", color = CoralDestructive, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
