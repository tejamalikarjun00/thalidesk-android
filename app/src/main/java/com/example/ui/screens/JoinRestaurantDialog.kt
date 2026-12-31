package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.firebase.RestaurantInviteDoc
import com.example.data.repository.RestaurantTeamRepository
import com.example.data.repository.WorkspaceSession
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CardamomDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.VerifiedContainer
import com.example.ui.theme.VerifiedEmerald
import kotlinx.coroutines.launch

@Composable
fun JoinRestaurantDialog(
    teamRepository: RestaurantTeamRepository,
    onJoined: (WorkspaceSession) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var rawCode by remember { mutableStateOf("") }
    var isChecking by remember { mutableStateOf(false) }
    var isJoining by remember { mutableStateOf(false) }
    var previewInvite by remember { mutableStateOf<RestaurantInviteDoc?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.GroupAdd, contentDescription = null, tint = CardamomDeep)
                    Text("Join a Restaurant", style = MaterialTheme.typography.headlineSmall)
                }
                Text(
                    "Enter the invite code shared by the restaurant owner. You stay signed in with your own Google account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = rawCode,
                    onValueChange = {
                        rawCode = RestaurantTeamRepository.normalizeCode(it).take(16)
                        previewInvite = null
                        errorText = null
                    },
                    label = { Text("Invite Code (e.g. K7M9P2X4)") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFont),
                    modifier = Modifier.fillMaxWidth().testTag("join_invite_code_input"),
                )

                previewInvite?.let { invite ->
                    Surface(
                        color = VerifiedContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.Verified, contentDescription = null, tint = VerifiedEmerald, modifier = Modifier.size(18.dp))
                                Text(invite.restaurantName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = CardamomDeep)
                            }
                            Text(
                                "Assigned Role: ${invite.role}",
                                style = MaterialTheme.typography.labelMedium,
                                color = VerifiedEmerald,
                            )
                        }
                    }
                }

                errorText?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = AlertCrimson)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isChecking && !isJoining,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Cancel")
                    }
                    if (previewInvite == null) {
                        Button(
                            onClick = {
                                if (rawCode.length < 6) {
                                    errorText = "Enter the 8-character invite code."
                                    return@Button
                                }
                                isChecking = true
                                errorText = null
                                scope.launch {
                                    val result = teamRepository.lookupInvite(rawCode)
                                    isChecking = false
                                    result.onSuccess { previewInvite = it }
                                        .onFailure { errorText = it.message ?: "Invite code not found." }
                                }
                            },
                            enabled = !isChecking,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CardamomDeep),
                            modifier = Modifier.weight(1.2f).height(48.dp).testTag("join_lookup_button"),
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Text("Find Restaurant")
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                isJoining = true
                                errorText = null
                                scope.launch {
                                    val result = teamRepository.joinRestaurantWithInvite(rawCode)
                                    isJoining = false
                                    result.onSuccess { onJoined(it) }
                                        .onFailure { errorText = it.message ?: "Could not join restaurant." }
                                }
                            },
                            enabled = !isJoining,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                            modifier = Modifier.weight(1.2f).height(48.dp).testTag("join_confirm_button"),
                        ) {
                            if (isJoining) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text("Join Now")
                        }
                    }
                }
            }
        }
    }
}
