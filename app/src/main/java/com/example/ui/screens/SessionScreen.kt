package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GroupOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.repository.SecureCallRepository
import com.example.localization.AppStrings
import com.example.model.ChatMessage
import com.example.model.PeerUser
import com.example.model.QrSessionPayload
import com.example.model.SessionRole
import com.example.ui.components.HostQrShareCard
import com.example.ui.components.PeerContactCard
import com.example.ui.theme.BorderSlate
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CyanPulse
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.EncryptedEmerald
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SessionScreen(
    role: SessionRole,
    peers: List<PeerUser>,
    chatMessages: List<ChatMessage>,
    nicknamesMap: Map<String, String>,
    qrPayload: QrSessionPayload?,
    qrBitmap: Bitmap?,
    strings: AppStrings,
    onCallPeer: (PeerUser) -> Unit,
    onKickPeer: (String) -> Unit,
    onEndOrLeaveSession: () -> Unit,
    onSendChatMessage: (String, String?) -> Unit,
    onSaveNickname: (String, String) -> Unit,
    onGoToConnect: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showQrCard by rememberSaveable { mutableStateOf(false) }
    var messageDraft by rememberSaveable { mutableStateOf("") }
    var selectedDmPeer by remember { mutableStateOf<PeerUser?>(null) }
    var editingPeerNickname by remember { mutableStateOf<PeerUser?>(null) }
    var nicknameDraft by remember { mutableStateOf("") }

    if (editingPeerNickname != null) {
        val target = editingPeerNickname!!
        AlertDialog(
            onDismissRequest = { editingPeerNickname = null },
            containerColor = CardSlate,
            title = { Text(strings.editNickname, color = PureWhite) },
            text = {
                OutlinedTextField(
                    value = nicknameDraft,
                    onValueChange = { nicknameDraft = it },
                    label = { Text(strings.nicknameLabel) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = BorderSlate,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSaveNickname(target.displayName, nicknameDraft)
                        editingPeerNickname = null
                    }
                ) {
                    Text(strings.saveButton, color = CyanPulse)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPeerNickname = null }) {
                    Text(strings.cancelButton, color = MutedSilver)
                }
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentAlignment = Alignment.TopCenter
    ) {
        if (role == SessionRole.NONE) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 500.dp)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = CardSlate,
                    border = BorderStroke(1.dp, BorderSlate),
                    modifier = Modifier.size(84.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.GroupOff,
                            contentDescription = null,
                            tint = MutedSilver,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = strings.noSessionActiveTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = strings.noSessionActiveDesc,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onGoToConnect,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("go_to_connect_button")
                ) {
                    Text(strings.navConnect)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                // Top controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "${strings.connectedUsersTitle} (${peers.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = PureWhite
                        )
                        Text(
                            text = strings.ephemeralDataNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSilver
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (role == SessionRole.HOST && qrPayload != null) {
                            FilledTonalButton(
                                onClick = { showQrCard = !showQrCard },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = ElevatedSlate,
                                    contentColor = CyanPulse
                                ),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("toggle_qr_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCode2,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (showQrCard) strings.hideQr else strings.showQrToJoin)
                            }
                        }

                        Button(
                            onClick = onEndOrLeaveSession,
                            colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("end_or_leave_session_button")
                        ) {
                            Text(
                                if (role == SessionRole.HOST) strings.endSessionButton else strings.leaveSessionButton
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showQrCard && qrPayload != null) {
                        item {
                            HostQrShareCard(
                                payload = qrPayload,
                                qrBitmap = qrBitmap,
                                strings = strings
                            )
                        }
                    }

                    items(peers, key = { it.peerId }) { peer ->
                        val nick = nicknamesMap[SecureCallRepository.normalizePeerKey(peer.displayName)]
                        PeerContactCard(
                            peer = peer,
                            nickname = nick,
                            isHostViewing = role == SessionRole.HOST,
                            strings = strings,
                            onCallClick = { onCallPeer(peer) },
                            onMessageClick = { selectedDmPeer = peer },
                            onEditNicknameClick = {
                                editingPeerNickname = peer
                                nicknameDraft = nick ?: ""
                            },
                            onKickClick = if (role == SessionRole.HOST && !peer.isSelf) {
                                { onKickPeer(peer.peerId) }
                            } else null
                        )
                    }

                    // Session Chat Header
                    item {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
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
                                    text = strings.sessionChatTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureWhite
                                )
                            }

                            if (selectedDmPeer != null) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = NeonPurple.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, NeonPurple),
                                    onClick = { selectedDmPeer = null }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "DM: ${selectedDmPeer!!.displayName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PureWhite
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear DM filter",
                                            tint = PureWhite,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (chatMessages.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = DeepSpace),
                                border = BorderStroke(1.dp, BorderSlate)
                            ) {
                                Text(
                                    text = strings.sessionChatEmpty,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSilver,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(chatMessages, key = { it.id }) { msg ->
                            ChatBubbleItem(msg = msg)
                        }
                    }
                }

                // Bottom Chat Composer
                Surface(
                    color = DeepSpace,
                    border = BorderStroke(1.dp, BorderSlate)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = messageDraft,
                            onValueChange = { messageDraft = it },
                            placeholder = { Text(strings.messageHint) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ElectricBlue,
                                unfocusedBorderColor = BorderSlate,
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite,
                                cursorColor = CyanPulse
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("session_chat_input")
                        )
                        FilledIconButton(
                            onClick = {
                                if (messageDraft.isNotBlank()) {
                                    onSendChatMessage(messageDraft, selectedDmPeer?.peerId)
                                    messageDraft = ""
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = ElectricBlue,
                                contentColor = PureWhite
                            ),
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("session_send_message_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = strings.sendButton
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(msg: ChatMessage) {
    val timeText = remember(msg.timestampMillis) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.timestampMillis))
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (msg.isMine) 16.dp else 4.dp,
                bottomEnd = if (msg.isMine) 4.dp else 16.dp
            ),
            color = if (msg.isMine) ElectricBlue.copy(alpha = 0.25f) else CardSlate,
            border = BorderStroke(
                1.dp,
                if (msg.isMine) ElectricBlue.copy(alpha = 0.5f) else BorderSlate
            ),
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = msg.senderName + if (msg.recipientId != null) " (DM)" else "",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (msg.isMine) CyanPulse else NeonPurple
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSilver
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = PureWhite
                )
            }
        }
    }
}
