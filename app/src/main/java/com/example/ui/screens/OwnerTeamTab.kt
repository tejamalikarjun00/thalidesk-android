package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.firebase.RestaurantInviteDoc
import com.example.data.firebase.RestaurantMemberDoc
import com.example.data.model.UserRole
import com.example.ui.components.DeterministicQrCode
import com.example.ui.theme.AlertContainer
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CardamomDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.VerifiedContainer
import com.example.ui.theme.VerifiedEmerald

@Composable
fun OwnerTeamTab(
    restaurantName: String,
    invites: List<RestaurantInviteDoc>,
    members: List<RestaurantMemberDoc>,
    onGenerateInvite: (UserRole) -> Unit,
    onToggleInviteActive: (String, Boolean) -> Unit,
    onDeleteInvite: (String) -> Unit,
    onToggleMemberActive: (String, Boolean) -> Unit,
    onRemoveMember: (String) -> Unit,
) {
    val context = LocalContext.current
    var qrInvite by remember { mutableStateOf<RestaurantInviteDoc?>(null) }

    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CardamomDeep.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = CardamomDeep)
                    Text(
                        text = "Staff and customers sign in with their own Google account and join using an invite code. They never get your Owner login, bank setup, or subscription details.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CardamomDeep,
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Create Role Invite Code", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Share a code with your Chef, Biller, or Customers to connect them directly to $restaurantName.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onGenerateInvite(UserRole.CHEF) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CardamomDeep),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("invite_create_chef_button"),
                        ) {
                            Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Chef")
                        }
                        Button(
                            onClick = { onGenerateInvite(UserRole.BILLER) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8C4A03)),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("invite_create_biller_button"),
                        ) {
                            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Biller")
                        }
                    }
                    OutlinedButton(
                        onClick = { onGenerateInvite(UserRole.CUSTOMER) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("invite_create_customer_button"),
                    ) {
                        Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Customer Access Code")
                    }
                }
            }
        }

        item {
            Text("Active Invite Codes (${invites.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (invites.isEmpty()) {
            item {
                Text(
                    "No invite codes yet. Create one above for your Chef, Biller, or Customers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(invites, key = { it.code }) { invite ->
                val accent = roleAccentColor(invite.role)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, if (invite.active) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Surface(
                                    color = accent.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(
                                        text = invite.role,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = invite.code,
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = JetBrainsMonoFont,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (invite.active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = invite.active,
                                onCheckedChange = { onToggleInviteActive(invite.code, it) },
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    copyInviteCode(context, invite.code)
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy invite code")
                            }
                            IconButton(
                                onClick = {
                                    shareInviteCode(context, restaurantName, invite.role, invite.code)
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share invite code")
                            }
                            IconButton(onClick = { qrInvite = invite }) {
                                Icon(Icons.Default.QrCode2, contentDescription = "Show invite QR code")
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { onDeleteInvite(invite.code) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete invite code", tint = AlertCrimson)
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Joined Staff & Members (${members.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (members.isEmpty()) {
            item {
                Text(
                    "No separate Google accounts have joined yet. Ask staff to sign in with Google and tap \"Join Restaurant\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(members, key = { it.id }) { member ->
                val accent = roleAccentColor(member.role)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(color = accent.copy(alpha = 0.14f), shape = CircleShape) {
                            Text(
                                text = member.displayName.take(1).uppercase().ifBlank { "M" },
                                style = MaterialTheme.typography.titleMedium,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(member.displayName, style = MaterialTheme.typography.titleSmall)
                            if (member.email.isNotBlank()) {
                                Text(member.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                color = if (member.active) VerifiedContainer else AlertContainer,
                                shape = RoundedCornerShape(50),
                            ) {
                                Text(
                                    text = if (member.active) "${member.role} · Active" else "${member.role} · Paused",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (member.active) VerifiedEmerald else AlertCrimson,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Switch(
                            checked = member.active,
                            onCheckedChange = { onToggleMemberActive(member.id, it) },
                        )
                        IconButton(onClick = { onRemoveMember(member.id) }) {
                            Icon(Icons.Default.PersonRemove, contentDescription = "Remove member", tint = AlertCrimson)
                        }
                    }
                }
            }
        }
    }

    qrInvite?.let { invite ->
        Dialog(onDismissRequest = { qrInvite = null }) {
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("${invite.role} Invite QR", style = MaterialTheme.typography.titleLarge)
                    Text(
                        restaurantName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, BrassGold.copy(alpha = 0.6f)),
                    ) {
                        DeterministicQrCode(
                            seedText = "THALIDESK_INVITE:${invite.code}",
                            sizeDp = 180.dp,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    Text(
                        text = invite.code,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = CardamomDeep,
                    )
                    Text(
                        "Ask the staff member to sign in with their own Google account, tap Join Restaurant, and enter this code.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = { qrInvite = null }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

private fun roleAccentColor(roleRaw: String): Color = when (roleRaw) {
    UserRole.CHEF.name -> CardamomDeep
    UserRole.BILLER.name -> Color(0xFF8C4A03)
    else -> SaffronPrimary
}

private fun copyInviteCode(context: Context, code: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("ThaliDesk Invite Code", code))
    Toast.makeText(context, "Invite code $code copied.", Toast.LENGTH_SHORT).show()
}

private fun shareInviteCode(context: Context, restaurantName: String, role: String, code: String) {
    val text = "Join $restaurantName on ThaliDesk as $role.\nSign in with your Google account, tap Join Restaurant, and enter code: $code"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share ThaliDesk Invite"))
    }
}
