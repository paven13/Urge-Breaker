package com.urgebreaker.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.urgebreaker.model.InstalledAppInfo
import com.urgebreaker.model.TargetApp
import com.urgebreaker.overlay.UrgeOverlayManager
import com.urgebreaker.ui.components.AppToggleRow
import com.urgebreaker.ui.components.TopNavBar
import com.urgebreaker.ui.dashboard.DashboardUiState
import com.urgebreaker.ui.dashboard.DashboardViewModel
import com.urgebreaker.ui.theme.CardStroke
import com.urgebreaker.ui.theme.ForestGreenDark
import com.urgebreaker.ui.theme.ForestGreenPrimary
import com.urgebreaker.ui.theme.InstagramColor
import com.urgebreaker.ui.theme.SageGreen
import com.urgebreaker.ui.theme.SurfacePastelSage
import com.urgebreaker.ui.theme.SurfacePastelSageCard
import com.urgebreaker.ui.theme.SurfaceWhite
import com.urgebreaker.ui.theme.TextMuted
import com.urgebreaker.ui.theme.TextPrimary
import com.urgebreaker.ui.theme.TextSecondary
import com.urgebreaker.ui.theme.WarmIvory
import com.urgebreaker.ui.theme.WellnessActive
import com.urgebreaker.ui.theme.WellnessActiveBg
import com.urgebreaker.ui.theme.WellnessActiveStroke
import com.urgebreaker.ui.theme.WellnessClay
import com.urgebreaker.ui.theme.WellnessClayBg
import com.urgebreaker.ui.theme.WellnessClayStroke
import com.urgebreaker.ui.theme.YouTubeColor
import com.urgebreaker.util.PermissionHelper

@Composable
fun SettingsScreen(
    viewModel: DashboardViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToPaymentApps: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
    ) {
        TopNavBar(
            title = "Settings",
            showBack = true,
            onBackClick = onNavigateBack,
            showSettings = false
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // Permission Controls Section
            item {
                SectionTitle("System Permissions")
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PermissionRow(
                        title = "Usage Access",
                        subtitle = "Detects when target apps launch into the foreground without accessibility hooks.",
                        isGranted = state.isUsageAccessGranted,
                        icon = Icons.Default.QueryStats,
                        onClick = { PermissionHelper.openUsageAccessSettings(context) }
                    )
                    PermissionRow(
                        title = "Display Over Other Apps",
                        subtitle = "Allows Urge Breaker to display the serene mindful pause overlay.",
                        isGranted = state.isOverlayGranted,
                        icon = Icons.Default.Layers,
                        onClick = { PermissionHelper.openOverlaySettings(context) }
                    )
                    PermissionRow(
                        title = "Notification Permission",
                        subtitle = "Keeps the mindful focus monitor running reliably in the background.",
                        isGranted = state.isNotificationGranted,
                        icon = Icons.Default.Notifications,
                        onClick = { PermissionHelper.openNotificationSettings(context) }
                    )
                    PermissionRow(
                        title = "Battery Optimization",
                        subtitle = if (PermissionHelper.isIgnoringBatteryOptimizations(context))
                            "Unrestricted: Protection is immune to background task killers."
                        else
                            "Recommended: Exclude from battery optimization to keep monitoring active.",
                        isGranted = PermissionHelper.isIgnoringBatteryOptimizations(context),
                        icon = Icons.Default.BatteryChargingFull,
                        onClick = { PermissionHelper.requestIgnoreBatteryOptimizations(context) }
                    )
                }
            }

            // Focus Protection Engine Section
            item {
                SectionTitle("Protection Engine & Status")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Monitors foreground applications via Android Usage Access. Zero accessibility service required, fully compatible with Google Pay, PhonePe, and banking apps.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                UsageStatsPrototypeCard(
                    state = state,
                    onStart = { viewModel.startProtection(context) },
                    onStop = { viewModel.stopProtection(context) },
                    onOpenUsageAccessSettings = { PermissionHelper.openUsageAccessSettings(context) },
                    onOpenNotificationSettings = { PermissionHelper.openNotificationSettings(context) }
                )
            }

            // UPI & Banking Safety Section (Automatic Payment Safety)
            item {
                SectionTitle("UPI & Banking Safety")
                Text(
                    text = "Banking and UPI apps block transactions when active overlays are running. Urge Breaker detects payment apps and automatically pauses protection while they are open.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                )
                AutomaticPaymentSafetyCard(
                    isAutoEnabled = state.isAutoPaymentSafetyEnabled,
                    onToggleAuto = { viewModel.setAutoPaymentSafetyEnabled(it) },
                    installedPaymentApps = state.installedPaymentApps,
                    configuredPackages = state.configuredPaymentPackages,
                    onToggleApp = { pkg, isChecked -> viewModel.togglePaymentPackage(pkg, isChecked) },
                    onManageAll = onNavigateToPaymentApps
                )
                Spacer(modifier = Modifier.height(10.dp))
                ManualSafetySettingsCard(
                    isEnabled = state.isPaymentSafetyMode,
                    onToggle = { viewModel.setPaymentSafetyMode(it) }
                )
            }

            // Target Apps Section
            item {
                SectionTitle("Monitored Distractions")
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppToggleRow(
                        appName = "Instagram",
                        packageName = "com.instagram.android",
                        accentColor = InstagramColor,
                        initials = "IG",
                        isEnabled = state.isInstagramProtected,
                        onToggle = { viewModel.toggleInstagramProtection(it) }
                    )
                    AppToggleRow(
                        appName = "YouTube",
                        packageName = "com.google.android.youtube",
                        accentColor = YouTubeColor,
                        initials = "YT",
                        isEnabled = state.isYouTubeProtected,
                        onToggle = { viewModel.toggleYouTubeProtection(it) }
                    )
                }
            }

            // Pause Duration Selection
            item {
                SectionTitle("Countdown Duration")
                Text(
                    text = "How long the mindful pause lasts before Continue unlocks.",
                    color = TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
                )
                val durations = listOf(5, 10, 15, 30, 45, 60, 90)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(durations) { sec ->
                        val isSelected = sec == state.countdownDuration
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) ForestGreenPrimary else SurfaceWhite)
                                .border(
                                    1.dp,
                                    if (isSelected) ForestGreenPrimary else CardStroke,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { viewModel.setCountdownDuration(sec) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${sec}s",
                                color = if (isSelected) SurfaceWhite else TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Test Interruption Overlay Button
            item {
                SectionTitle("Test Interruption")
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceWhite)
                        .border(1.dp, CardStroke, RoundedCornerShape(18.dp))
                        .clickable {
                            if (PermissionHelper.canDrawOverlays(context)) {
                                UrgeOverlayManager.showOverlay(
                                    context = context,
                                    targetApp = TargetApp.INSTAGRAM,
                                    durationSeconds = state.countdownDuration,
                                    onTakeMeBack = { _, _ -> },
                                    onContinue = { _, _ -> }
                                )
                            } else {
                                PermissionHelper.openOverlaySettings(context)
                            }
                        }
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(SurfacePastelSage)
                                .border(1.dp, CardStroke, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayCircleOutline,
                                contentDescription = null,
                                tint = ForestGreenPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Preview Mindful Interruption",
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Experience the breathing pause screen right now.",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = TextMuted
                        )
                    }
                }
            }

            // Privacy & Architecture Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceWhite)
                        .border(1.dp, CardStroke, RoundedCornerShape(18.dp))
                        .padding(18.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(WellnessActiveBg)
                                    .border(1.dp, WellnessActiveStroke, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = WellnessActive,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Zero-Telemetry Guarantee",
                                color = ForestGreenPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Urge Breaker requires no account, does not use the internet, and never records your keystrokes, personal messages, or screen contents. All statistics are stored locally on your device.",
                            color = TextSecondary,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        color = ForestGreenPrimary,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    )
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    isGranted: Boolean,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceWhite)
            .border(1.dp, CardStroke, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (isGranted) WellnessActiveBg else WellnessClayBg)
                    .border(
                        1.dp,
                        if (isGranted) WellnessActiveStroke else WellnessClayStroke,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isGranted) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (isGranted) WellnessActive else WellnessClay,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isGranted) WellnessActiveBg else ForestGreenPrimary)
                    .border(
                        1.dp,
                        if (isGranted) WellnessActiveStroke else ForestGreenPrimary,
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isGranted) "Enabled" else "Grant",
                    color = if (isGranted) WellnessActive else SurfaceWhite,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AutomaticPaymentSafetyCard(
    isAutoEnabled: Boolean,
    onToggleAuto: (Boolean) -> Unit,
    installedPaymentApps: List<InstalledAppInfo>,
    configuredPackages: Set<String>,
    onToggleApp: (String, Boolean) -> Unit,
    onManageAll: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceWhite)
            .border(
                1.dp,
                if (isAutoEnabled) WellnessActiveStroke else CardStroke,
                RoundedCornerShape(18.dp)
            )
            .padding(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (isAutoEnabled) WellnessActiveBg else SurfacePastelSage
                        )
                        .border(
                            1.dp,
                            if (isAutoEnabled) WellnessActiveStroke else CardStroke,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (isAutoEnabled) WellnessActive else TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Automatic Payment Safety",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isAutoEnabled) "Active: Pauses protection in payment apps" else "Disabled: Protection stays active",
                        color = if (isAutoEnabled) WellnessActive else TextMuted,
                        fontSize = 12.sp
                    )
                }

                Switch(
                    checked = isAutoEnabled,
                    onCheckedChange = onToggleAuto,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SurfaceWhite,
                        checkedTrackColor = ForestGreenPrimary,
                        uncheckedThumbColor = TextMuted,
                        uncheckedTrackColor = SurfacePastelSage,
                        uncheckedBorderColor = CardStroke
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Urge Breaker automatically removes screen overlays and pauses monitoring whenever you open a banking or UPI app, and automatically resumes when you return to your home screen or another app.",
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )

            if (isAutoEnabled) {
                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Installed Payment Apps (${installedPaymentApps.size})",
                    color = ForestGreenPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (installedPaymentApps.isEmpty()) {
                        Text(
                            text = "No payment apps detected on this device. You can configure any app manually below.",
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    } else {
                        installedPaymentApps.forEach { app ->
                            val isChecked = configuredPackages.contains(app.packageName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SurfacePastelSage)
                                    .border(
                                        1.dp,
                                        if (isChecked) WellnessActiveStroke else CardStroke,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (app.iconBitmap != null) {
                                    Image(
                                        bitmap = app.iconBitmap,
                                        contentDescription = app.appName,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(SurfaceWhite),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = app.appName.firstOrNull()?.uppercase() ?: "?",
                                            color = ForestGreenPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(10.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        color = TextPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = app.packageName,
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }

                                Switch(
                                    checked = isChecked,
                                    onCheckedChange = { onToggleApp(app.packageName, it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = SurfaceWhite,
                                        checkedTrackColor = ForestGreenPrimary,
                                        uncheckedThumbColor = TextMuted,
                                        uncheckedTrackColor = SurfaceWhite,
                                        uncheckedBorderColor = CardStroke
                                    )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfacePastelSage)
                            .border(1.dp, CardStroke, RoundedCornerShape(12.dp))
                            .clickable(onClick = onManageAll)
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = ForestGreenPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Manage All Payment Apps (${configuredPackages.size} active)",
                            color = ForestGreenPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualSafetySettingsCard(
    isEnabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isEnabled) WellnessClayBg else SurfaceWhite)
            .border(
                1.dp,
                if (isEnabled) WellnessClayStroke else CardStroke,
                RoundedCornerShape(18.dp)
            )
            .padding(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isEnabled) SurfaceWhite else SurfacePastelSage
                        )
                        .border(
                            1.dp,
                            if (isEnabled) WellnessClayStroke else CardStroke,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (isEnabled) WellnessClay else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Manual Safety Pause",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isEnabled) "Protection paused everywhere" else "Normal monitoring active",
                        color = if (isEnabled) WellnessClay else TextMuted,
                        fontSize = 12.sp
                    )
                }

                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SurfaceWhite,
                        checkedTrackColor = if (isEnabled) WellnessClay else ForestGreenPrimary,
                        uncheckedThumbColor = TextMuted,
                        uncheckedTrackColor = SurfacePastelSage,
                        uncheckedBorderColor = CardStroke
                    )
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Temporarily suspend Urge Breaker across all apps until manually resumed. Useful if you need uninterrupted access to your device without pause overlays.",
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun UsageStatsPrototypeCard(
    state: DashboardUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    val isRunning = state.isMonitorServiceRunning
    val hasUsage = state.isUsageAccessGranted

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceWhite)
            .border(
                1.dp,
                if (isRunning) WellnessActiveStroke else CardStroke,
                RoundedCornerShape(18.dp)
            )
            .padding(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (isRunning) WellnessActiveBg else SurfacePastelSage
                        )
                        .border(
                            1.dp,
                            if (isRunning) WellnessActiveStroke else CardStroke,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Default.Speed else Icons.Default.QueryStats,
                        contentDescription = null,
                        tint = if (isRunning) WellnessActive else ForestGreenPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Focus Protection Engine",
                            color = TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isRunning) WellnessActiveBg else WellnessClayBg
                                )
                                .border(
                                    1.dp,
                                    if (isRunning) WellnessActiveStroke else WellnessClayStroke,
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isRunning) "ACTIVE" else "STOPPED",
                                color = if (isRunning) WellnessActive else WellnessClay,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = if (isRunning) "Focus monitoring active (UPI & Banking Safe)" else "Protection stopped",
                        color = if (isRunning) WellnessActive else TextMuted,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Permission Status Checklist
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfacePastelSage)
                    .border(1.dp, CardStroke, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenUsageAccessSettings),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (hasUsage) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (hasUsage) WellnessActive else WellnessClay,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Android Usage Access:",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (hasUsage) "Granted" else "Tap to Grant",
                        color = if (hasUsage) WellnessActive else ForestGreenPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (!hasUsage) {
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = ForestGreenPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNotificationSettings),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val hasNotif = state.isNotificationGranted
                    Icon(
                        imageVector = if (hasNotif) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (hasNotif) WellnessActive else TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Foreground Notification:",
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (hasNotif) "Enabled" else "Tap to Enable",
                        color = if (hasNotif) WellnessActive else TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Explicit Start / Stop Button
            if (isRunning) {
                Button(
                    onClick = onStop,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WellnessClayBg,
                        contentColor = WellnessClay
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, WellnessClayStroke)
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Stop Focus Protection", fontWeight = FontWeight.SemiBold)
                }
            } else {
                Button(
                    onClick = {
                        if (!hasUsage) {
                            onOpenUsageAccessSettings()
                        } else {
                            onStart()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ForestGreenPrimary,
                        contentColor = SurfaceWhite
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (hasUsage) "Start Focus Protection" else "Grant Usage Access First",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Real-time Empirical Latency & Polling Metrics
            if (isRunning || state.totalEventsDetectedCount > 0) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Live Detection Performance Metrics",
                    color = ForestGreenPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricBox(
                        title = "Last Latency",
                        value = "${state.lastDetectedLatencyMs} ms",
                        highlight = state.lastDetectedLatencyMs < 300,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        title = "Avg Latency",
                        value = "${state.avgDetectedLatencyMs} ms",
                        highlight = state.avgDetectedLatencyMs < 300,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBox(
                        title = "IPC Cost",
                        value = "${state.lastQueryDurationUs} µs",
                        highlight = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricBox(
                        title = "Min / Max",
                        value = "${state.minDetectedLatencyMs} / ${state.maxDetectedLatencyMs} ms",
                        highlight = true,
                        modifier = Modifier.weight(1.5f)
                    )
                    MetricBox(
                        title = "App Switches",
                        value = "${state.totalEventsDetectedCount}",
                        highlight = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Urge Breaker monitors foreground apps via adaptive low-power Usage Access polling that automatically suspends when the screen is off to conserve battery. Zero accessibility permissions required.",
                color = TextSecondary,
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun MetricBox(
    title: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfacePastelSage)
            .border(1.dp, CardStroke, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Column {
            Text(
                text = title,
                color = TextSecondary,
                fontSize = 10.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                color = if (highlight) ForestGreenPrimary else TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
