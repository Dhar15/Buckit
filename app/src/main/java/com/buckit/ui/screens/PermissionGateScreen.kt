package com.buckit.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.buckit.ui.theme.BuckitTokens

@Composable
fun PermissionGateScreen(onAllGranted: () -> Unit) {
    val context = LocalContext.current

    fun hasSms() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
                && ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    fun hasNotif() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    else true

    var smsGranted by remember { mutableStateOf(hasSms()) }
    var notifGranted by remember { mutableStateOf(hasNotif()) }

    LaunchedEffect(smsGranted, notifGranted) {
        if (smsGranted && notifGranted) onAllGranted()
    }

    val smsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        smsGranted = results[Manifest.permission.RECEIVE_SMS] == true &&
                results[Manifest.permission.READ_SMS] == true
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    LaunchedEffect(Unit) {
        if (!hasSms()) smsLauncher.launch(
            arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
        )
    }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Surface(modifier = Modifier.fillMaxSize(), color = BuckitTokens.Ink) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Logo mark
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(600)) + scaleIn(tween(600, easing = FastOutSlowInEasing), initialScale = 0.85f)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(BuckitTokens.GoldDim)
                            .border(0.5.dp, BuckitTokens.GoldMuted.copy(alpha = 0.5f), RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "B",
                            style = MaterialTheme.typography.headlineLarge,
                            color = BuckitTokens.Gold,
                            fontWeight = FontWeight.W300
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    Text(
                        "BUCKIT",
                        style = MaterialTheme.typography.labelLarge,
                        color = BuckitTokens.Gold,
                        letterSpacing = 4.sp
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        "Before we begin, Buckit needs\ntwo permissions to work.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = BuckitTokens.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(44.dp))

            // Permission cards
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(500, delayMillis = 250)) +
                        slideInVertically(tween(500, delayMillis = 250)) { 40 }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PermissionCard(
                        icon = Icons.Default.Sms,
                        title = "Read SMS",
                        description = "Detects bank transactions automatically when they arrive",
                        granted = smsGranted,
                        onGrant = {
                            smsLauncher.launch(
                                arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)
                            )
                        }
                    )

                    PermissionCard(
                        icon = Icons.Default.Notifications,
                        title = "Send notifications",
                        description = "Prompts you to classify a transaction the moment it's detected",
                        granted = notifGranted,
                        onGrant = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    )
                }
            }

            if (!smsGranted) {
                Spacer(Modifier.height(24.dp))
                Text(
                    "SMS access is required. Buckit cannot detect transactions without it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BuckitTokens.Debit.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun PermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    val borderColor = if (granted) BuckitTokens.Credit.copy(alpha = 0.35f) else BuckitTokens.InkBorder
    val bgColor = if (granted) androidx.compose.ui.graphics.Color(0xFF0D2016) else BuckitTokens.InkRaised

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(0.5.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Icon badge
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (granted) BuckitTokens.Credit.copy(alpha = 0.15f)
                    else BuckitTokens.GoldDim
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (granted) BuckitTokens.Credit else BuckitTokens.Gold,
                modifier = Modifier.size(20.dp)
            )
        }

        // Text
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = BuckitTokens.TextPrimary
            )
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = BuckitTokens.TextSecondary
            )
        }

        // State indicator
        if (granted) {
            Icon(
                Icons.Default.Check,
                contentDescription = "Granted",
                tint = BuckitTokens.Credit,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(BuckitTokens.GoldDim)
                    .border(0.5.dp, BuckitTokens.GoldMuted.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                    .clickable(onClick = onGrant)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    "Allow",
                    style = MaterialTheme.typography.labelLarge,
                    color = BuckitTokens.Gold
                )
            }
        }
    }
}