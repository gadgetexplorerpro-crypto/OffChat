package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.connectivity.ActiveCallSessionUi
import com.example.domain.model.LiveCallState
import com.example.domain.model.MessageStatus
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.SkySecondary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.StatusRelay
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OffChatLogoMark(modifier: Modifier = Modifier, size: Dp = 32.dp) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawCircle(
            brush = Brush.linearGradient(listOf(primary.copy(alpha = 0.22f), secondary.copy(alpha = 0.16f))),
            radius = w * 0.48f
        )
        drawArc(
            color = primary,
            startAngle = 210f,
            sweepAngle = 120f,
            useCenter = false,
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.72f),
            style = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
        )
        drawArc(
            color = secondary,
            startAngle = 218f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.28f),
            size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.44f),
            style = Stroke(width = w * 0.10f, cap = StrokeCap.Round)
        )
        drawCircle(
            color = primary,
            radius = w * 0.12f,
            center = Offset(w * 0.5f, h * 0.62f)
        )
    }
}

@Composable
fun UserAvatar(
    name: String,
    avatarUri: String? = null,
    isOnline: Boolean = false,
    isGroup: Boolean = false,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val initials = name.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "OC" }

    val gradient = Brush.linearGradient(
        colors = listOf(
            MintPrimary.copy(alpha = 0.85f),
            SkySecondary.copy(alpha = 0.85f)
        )
    )

    Box(modifier = modifier.size(size)) {
        if (!avatarUri.isNullOrBlank()) {
            AsyncImage(
                model = avatarUri,
                contentDescription = "$name avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(gradient),
                contentAlignment = Alignment.Center
            ) {
                if (isGroup) {
                    Icon(
                        imageVector = Icons.Filled.Group,
                        contentDescription = "$name group",
                        tint = Color(0xFF06201A),
                        modifier = Modifier.size(size * 0.52f)
                    )
                } else {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF06201A)
                    )
                }
            }
        }

        if (isOnline) {
            Box(
                modifier = Modifier
                    .size(size * 0.28f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(StatusOnline)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

@Composable
fun MessageStatusIcon(
    status: MessageStatus,
    hopCount: Int = 0,
    showLabel: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (icon, tint, label) = when (status) {
        MessageStatus.QUEUED -> Triple(Icons.Filled.Schedule, StatusWarning, "Queued")
        MessageStatus.WAITING_FOR_RELAY -> Triple(Icons.Filled.Sync, StatusRelay, "Waiting for relay")
        MessageStatus.FORWARDED -> Triple(
            Icons.Filled.Share,
            StatusRelay,
            if (hopCount > 0) "Forwarded ($hopCount hop${if (hopCount > 1) "s" else ""})" else "Forwarded"
        )
        MessageStatus.DELIVERED -> Triple(Icons.Filled.DoneAll, MaterialTheme.colorScheme.onSurfaceVariant, "Delivered")
        MessageStatus.READ -> Triple(Icons.Filled.DoneAll, MaterialTheme.colorScheme.primary, "Read")
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        if (showLabel) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint
            )
        }
    }
}

@Composable
fun PermissionRationaleDialog(
    title: String,
    explanation: String,
    confirmLabel: String = "Continue",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(explanation, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("permission_rationale_confirm")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("permission_rationale_dismiss")
            ) {
                Text("Not now")
            }
        }
    )
}

@Composable
fun ActiveCallOverlay(
    call: ActiveCallSessionUi,
    onAccept: () -> Unit,
    onReject: () -> Unit,
    onEnd: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 8.dp,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UserAvatar(name = call.peerName, isOnline = true, size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = call.peerName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val timeLabel = if (call.state == LiveCallState.ACTIVE) {
                        val mins = call.durationSeconds / 60
                        val secs = call.durationSeconds % 60
                        String.format(Locale.US, "%02d:%02d • %s", mins, secs, call.statusMessage)
                    } else {
                        call.statusMessage
                    }
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (call.state == LiveCallState.INCOMING_RINGING) {
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusOnline, contentColor = Color.Black),
                        modifier = Modifier.testTag("call_accept_button")
                    ) {
                        Icon(Icons.Filled.Phone, contentDescription = "Accept call")
                        Spacer(Modifier.width(6.dp))
                        Text("Accept")
                    }
                    Button(
                        onClick = onReject,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusError, contentColor = Color.White),
                        modifier = Modifier.testTag("call_reject_button")
                    ) {
                        Icon(Icons.Filled.CallEnd, contentDescription = "Decline call")
                        Spacer(Modifier.width(6.dp))
                        Text("Decline")
                    }
                } else {
                    IconButton(
                        onClick = onToggleMute,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("call_mute_button")
                    ) {
                        Icon(
                            imageVector = if (call.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = if (call.isMuted) "Unmute microphone" else "Mute microphone"
                        )
                    }
                    IconButton(
                        onClick = onToggleSpeaker,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("call_speaker_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Toggle speaker",
                            tint = if (call.isSpeakerOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = onEnd,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = StatusError,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("call_end_button")
                    ) {
                        Icon(Icons.Filled.CallEnd, contentDescription = "End call")
                    }
                }
            }
        }
    }
}

fun formatTimestamp(ts: Long): String {
    val now = System.currentTimeMillis()
    val diff = now - ts
    return when {
        diff < 24 * 3600_000L -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))
        diff < 7 * 24 * 3600_000L -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(ts))
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ts))
    }
}
