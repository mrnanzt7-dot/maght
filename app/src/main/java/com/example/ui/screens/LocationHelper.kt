package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.LocationAttachment
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale

object MajlisLocationHelper {
    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun fetchCurrentLocation(
        context: Context,
        onResult: (Result<LocationAttachment>) -> Unit
    ) {
        if (!hasLocationPermission(context)) {
            onResult(Result.failure(SecurityException("يجب منح إذن الموقع أولاً")))
            return
        }
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    val label = String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude)
                    onResult(Result.success(LocationAttachment(loc.latitude, loc.longitude, label)))
                } else {
                    client.lastLocation.addOnSuccessListener { last ->
                        if (last != null) {
                            val label = String.format(Locale.US, "%.5f, %.5f", last.latitude, last.longitude)
                            onResult(Result.success(LocationAttachment(last.latitude, last.longitude, label)))
                        } else {
                            onResult(Result.failure(IllegalStateException("تعذر تحديد موقعك الحالي، تأكد من تشغيل GPS")))
                        }
                    }.addOnFailureListener { err ->
                        onResult(Result.failure(err))
                    }
                }
            }
            .addOnFailureListener { err ->
                onResult(Result.failure(err))
            }
    }

    fun openInMaps(context: Context, lat: Double, lng: Double, label: String) {
        val encodedLabel = Uri.encode(label.ifBlank { "موقع مشترك" })
        val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($encodedLabel)")
        val intent = Intent(Intent.ACTION_VIEW, uri)
        runCatching { context.startActivity(intent) }
            .onFailure {
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://maps.google.com/?q=$lat,$lng")
                )
                runCatching { context.startActivity(webIntent) }
                    .onFailure { Toast.makeText(context, "لا يوجد تطبيق خرائط متاح", Toast.LENGTH_SHORT).show() }
            }
    }
}

@Composable
fun LocationBubbleContent(
    latitude: Double,
    longitude: Double,
    label: String,
    isMine: Boolean
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val fg = if (isMine) cs.onPrimary else cs.onSurface
    val iconTint = if (isMine) cs.onPrimary else cs.primary

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { MajlisLocationHelper.openInMaps(context, latitude, longitude, label) }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconTint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = "موقع مباشر",
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.widthIn(max = 190.dp)) {
            Text(
                text = "موقع مباشر",
                style = MaterialTheme.typography.bodyMedium,
                color = fg,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label.ifBlank { String.format(Locale.US, "%.4f, %.4f", latitude, longitude) },
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "اضغط للفتح على الخريطة",
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.72f),
                maxLines = 1
            )
        }
    }
}
