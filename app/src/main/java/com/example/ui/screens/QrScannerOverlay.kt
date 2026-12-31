package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.ScannerMode
import com.example.ui.components.DeterministicQrCode
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CardamomDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SaffronPrimary

@Composable
fun QrScannerOverlay(
    mode: ScannerMode,
    totalTables: Int,
    restaurantName: String,
    onTableScanned: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
        permissionMessage = if (granted) {
            "Camera access granted. Tap a table QR below to test instant recognition."
        } else {
            "Camera permission denied. Use the table QR selector below to scan manually."
        }
    }

    val infinite = rememberInfiniteTransition(label = "scan_line")
    val lineOffset by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scan_line_y",
    )

    val tables = remember(totalTables) { (1..totalTables.coerceIn(1, 100)).toList() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1D16))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("qr_scanner_overlay"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = if (mode == ScannerMode.ORDER_TABLE) "Scan Table QR" else "Scan to Rate Food",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                    Text(
                        text = restaurantName,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFAAD2BD),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_scanner_button"),
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close scanner", tint = Color.White)
                }
            }

            Spacer(Modifier.height(14.dp))

            // Animated QR Viewfinder Frame
            Box(
                modifier = Modifier
                    .size(210.dp)
                    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center,
            ) {
                DeterministicQrCode(
                    seedText = "THALIDESK:$restaurantName:${mode.name}",
                    sizeDp = 152.dp,
                    moduleColor = CardamomDeep,
                    backgroundColor = Color(0xFFFCF8F2),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(3.dp)
                        .align(Alignment.TopCenter)
                        .offset(y = (16 + lineOffset * 174).dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, SaffronPrimary, BrassGold, Color.Transparent)
                            )
                        )
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (mode == ScannerMode.ORDER_TABLE) SaffronPrimary else BrassGold,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            if (mode == ScannerMode.ORDER_TABLE) Icons.Default.QrCode2 else Icons.Default.Star,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (mode == ScannerMode.ORDER_TABLE) "ORDER MODE" else "RATING MODE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }
            }

            Spacer(Modifier.height(26.dp))

            if (!cameraGranted) {
                Button(
                    onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("request_camera_button"),
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Enable Camera Permission")
                }
                Spacer(Modifier.height(8.dp))
            }

            Text(
                text = permissionMessage ?: "Same QR scanner works for ordering & rating your eaten food. Select a table QR to scan:",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFD7EAE0),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 96.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                items(tables) { tableNum ->
                    Surface(
                        modifier = Modifier
                            .height(54.dp)
                            .clickable { onTableScanned(tableNum) }
                            .testTag("scan_table_$tableNum"),
                        color = Color(0xFF1F3D2F),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.Default.QrCode2,
                                contentDescription = null,
                                tint = BrassGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "T-${tableNum.toString().padStart(2, '0')}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFont),
                                color = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}
