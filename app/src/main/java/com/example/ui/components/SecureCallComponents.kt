package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.localization.AppStrings
import com.example.model.ConnectionStatus
import com.example.model.PeerUser
import com.example.model.QrSessionPayload
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.DimSlate
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EncryptedEmerald
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.PureWhite

@Composable
fun SecureCallLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val brush = Brush.linearGradient(
            colors = listOf(CyanPulse, ElectricBlue, NeonPurple),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.22f)
            lineTo(w * 0.86f, h * 0.58f)
            cubicTo(w * 0.80f, h * 0.78f, w * 0.65f, h * 0.90f, w * 0.50f, h * 0.95f)
            cubicTo(w * 0.35f, h * 0.90f, w * 0.20f, h * 0.78f, w * 0.14f, h * 0.58f)
            lineTo(w * 0.10f, h * 0.22f)
            close()
        }
        drawPath(
            path = shield,
            brush = brush,
            style = Stroke(width = w * 0.075f, cap = StrokeCap.Round)
        )

        // Soundwave bars inside shield
        val barWidth = w * 0.085f
        val barOffsets = listOf(-0.20f to 0.24f, 0f to 0.42f, 0.20f to 0.24f)
        barOffsets.forEach { (dx, heightRatio) ->
            val cx = w * (0.5f + dx)
            val bh = h * heightRatio
            drawRoundRect(
                brush = brush,
                topLeft = Offset(cx - barWidth / 2f, h * 0.50f - bh / 2f),
                size = Size(barWidth, bh),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun ConnectionStatusBadge(
    status: ConnectionStatus,
    strings: AppStrings,
    lowBatteryMode: Boolean,
    modifier: Modifier = Modifier
) {
    val (label, accent) = when (status) {
        ConnectionStatus.OFFLINE -> strings.statusOffline to MutedSilver
        ConnectionStatus.STARTING, ConnectionStatus.CONNECTING -> strings.statusConnecting to CyanPulse
        ConnectionStatus.HOSTING -> strings.statusHosting to NeonPurple
        ConnectionStatus.CONNECTED -> strings.statusConnected to EncryptedEmerald
        ConnectionStatus.DISCONNECTED -> strings.statusDisconnected to DimSlate
        ConnectionStatus.ERROR -> strings.statusError to DangerCrimson
    }

    val shouldAnimate = !lowBatteryMode && (
        status == ConnectionStatus.HOSTING ||
            status == ConnectionStatus.CONNECTED ||
            status == ConnectionStatus.CONNECTING ||
            status == ConnectionStatus.STARTING
        )

    val pulseScale = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "status_pulse")
        val value by transition.animateFloat(
            initialValue = 0.75f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_dot"
        )
        value
    } else {
        1f
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(14.dp)) {
                if (shouldAnimate) {
                    Box(
                        modifier = Modifier
                            .size((8 * pulseScale).dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.35f))
                    )
                }
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PeerContactCard(
    peer: PeerUser,
    nickname: String?,
    isHostViewing: Boolean,
    strings: AppStrings,
    onCallClick: () -> Unit,
    onMessageClick: () -> Unit,
    onEditNicknameClick: () -> Unit,
    onKickClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val primaryName = if (!nickname.isNullOrBlank()) nickname else peer.displayName
    val initial = primaryName.firstOrNull()?.uppercaseChar()?.toString() ?: "U"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("peer_card_${peer.peerId}"),
        colors = CardDefaults.cardColors(containerColor = CardSlate),
        border = BorderStroke(
            width = 1.dp,
            color = if (peer.isHost) NeonPurple.copy(alpha = 0.45f) else BorderSlate
        ),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            if (peer.isHost) listOf(NeonPurple, ElectricBlue)
                            else listOf(ElectricBlue, CyanPulse)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = primaryName,
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (peer.isHost) {
                        RoleTag(strings.hostTag, NeonPurple)
                    }
                    if (peer.isSelf) {
                        RoleTag(strings.youTag, CyanPulse)
                    }
                }

                if (!nickname.isNullOrBlank() && nickname != peer.displayName) {
                    Text(
                        text = peer.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (peer.sharedPhoneNumber.isNotBlank()) {
                        Text(
                            text = peer.sharedPhoneNumber,
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedSilver
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = DimSlate,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "ID Hidden",
                            style = MaterialTheme.typography.labelSmall,
                            color = DimSlate
                        )
                    }
                    Text(
                        text = "• ${peer.ipAddress}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DimSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!peer.isSelf) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onEditNicknameClick,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("edit_nickname_${peer.peerId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = strings.editNickname,
                            tint = MutedSilver
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onMessageClick,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = ElevatedSlate,
                            contentColor = CyanPulse
                        ),
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("message_peer_${peer.peerId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = strings.messageButton
                        )
                    }
                    FilledTonalIconButton(
                        onClick = onCallClick,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = ElectricBlue,
                            contentColor = PureWhite
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("call_peer_${peer.peerId}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = strings.voiceCallButton
                        )
                    }
                    if (isHostViewing && onKickClick != null) {
                        IconButton(
                            onClick = onKickClick,
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("kick_peer_${peer.peerId}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonRemove,
                                contentDescription = strings.removeUser,
                                tint = DangerCrimson
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleTag(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun HostQrShareCard(
    payload: QrSessionPayload,
    qrBitmap: Bitmap?,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardSlate),
        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f)),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = EncryptedEmerald,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "${strings.hostModeTitle} • ${strings.encryptedTag}",
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            if (qrBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite,
                    modifier = Modifier.size(210.dp)
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Session QR Code",
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "${payload.ip}:${payload.port}",
                style = MaterialTheme.typography.labelLarge,
                color = CyanPulse
            )
            if (payload.wifiSsidHint.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Wi-Fi: ${payload.wifiSsidHint}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
            }
        }
    }
}
