package com.urgebreaker.ui.dashboard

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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.urgebreaker.monitor.UrgeMonitorService
import com.urgebreaker.ui.components.AppToggleRow
import com.urgebreaker.ui.components.StatCard
import com.urgebreaker.ui.components.TopNavBar
import com.urgebreaker.ui.theme.CardStroke
import com.urgebreaker.ui.theme.ForestGreenDark
import com.urgebreaker.ui.theme.ForestGreenPrimary
import com.urgebreaker.ui.theme.InstagramColor
import com.urgebreaker.ui.theme.SageGreen
import com.urgebreaker.ui.theme.SageGreenPill
import com.urgebreaker.ui.theme.SurfacePastelSage
import com.urgebreaker.ui.theme.SurfacePastelSageCard
import com.urgebreaker.ui.theme.SurfaceWhite
import com.urgebreaker.ui.theme.TextMuted
import com.urgebreaker.ui.theme.TextPrimary
import com.urgebreaker.ui.theme.TextSecondary
import com.urgebreaker.ui.theme.WarmIvory
import com.urgebreaker.ui.theme.WarmIvoryElevated
import com.urgebreaker.ui.theme.WellnessActive
import com.urgebreaker.ui.theme.WellnessActiveBg
import com.urgebreaker.ui.theme.WellnessActiveStroke
import com.urgebreaker.ui.theme.WellnessClay
import com.urgebreaker.ui.theme.WellnessClayBg
import com.urgebreaker.ui.theme.WellnessClayStroke
import com.urgebreaker.ui.theme.YouTubeColor
import com.urgebreaker.util.TimeFormatter

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToOnboarding: () -> Unit,
    onNavigateToDistractionManager: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
    ) {
        TopNavBar(
            title = "Urge Breaker",
            isProtected = state.isFullyProtected,
            isPaymentSafetyMode = state.isPaymentSafetyMode,
            isAutoPausedForPayment = UrgeMonitorService.isCurrentlyAutoPaused,
            onSettingsClick = onNavigateToSettings
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 6.dp, end = 20.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Calm Welcome Greeting Banner
            item {
                WelcomeHeaderSection(isProtected = state.isFullyProtected)
            }

            // Payment Safety Active Card (when manually paused)
            if (state.isPaymentSafetyMode) {
                item {
                    PaymentSafetyActiveCard(
                        onResumeProtection = { viewModel.setPaymentSafetyMode(false) }
                    )
                }
            }

            // Missing Permission Notice
            if (!state.isUsageAccessGranted || !state.isOverlayGranted) {
                item {
                    PermissionStatusCard(
                        isUsageAccessGranted = state.isUsageAccessGranted,
                        isOverlayGranted = state.isOverlayGranted,
                        onFixPermissions = onNavigateToOnboarding
                    )
                }
            }

            // Protection Active Hero Banner (when running normally)
            if (state.isFullyProtected && !state.isPaymentSafetyMode) {
                item {
                    ActiveProtectionHeroCard(
                        protectedCount = state.protectedAppsCount,
                        pauseDuration = state.countdownDuration
                    )
                }
            }

            // Distraction Manager Entry Card
            item {
                DistractionManagerCard(
                    protectedCount = state.protectedAppsCount,
                    installedCount = state.installedAppsCount,
                    onManageClick = onNavigateToDistractionManager
                )
            }

            // Today's Focus Statistics Section
            item {
                SectionHeader(
                    title = "Today's Focus",
                    subtitle = "Moments of mindful intention created today"
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Intercepted",
                        value = "${state.statistics.totalIntercepted}",
                        icon = Icons.Default.Shield,
                        iconTint = ForestGreenPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Resisted",
                        value = "${state.statistics.resistedCount}",
                        icon = Icons.Default.CheckCircle,
                        iconTint = WellnessActive,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        title = "Continued",
                        value = "${state.statistics.continuedCount}",
                        icon = Icons.Default.PlayArrow,
                        iconTint = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Mindful Pause Time",
                        value = TimeFormatter.formatPauseDuration(state.statistics.mindfulPauseSeconds),
                        icon = Icons.Default.SelfImprovement,
                        iconTint = ForestGreenPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Protected Distractions Quick Toggles
            item {
                SectionHeader(
                    title = "Quick Distraction Toggles",
                    subtitle = "Instantly guard or unguard frequent apps"
                )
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

            // Interruption Pause Duration
            item {
                SectionHeader(
                    title = "Breathing Pause Duration",
                    subtitle = "Length of the mindful pause when an app opens"
                )
                Spacer(modifier = Modifier.height(10.dp))
                DurationSelector(
                    currentSeconds = state.countdownDuration,
                    onSelect = { viewModel.setCountdownDuration(it) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun WelcomeHeaderSection(isProtected: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp)
    ) {
        Text(
            text = "Pause. Breathe. Reclaim your focus.",
            color = ForestGreenPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            lineHeight = 28.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isProtected) {
                "Your digital sanctuary is active. Impulses are paused before they become habits."
            } else {
                "Enable protection below to introduce mindful friction before distracting apps open."
            },
            color = TextSecondary,
            fontSize = 13.5.sp,
            lineHeight = 19.sp
        )
    }
}

@Composable
private fun ActiveProtectionHeroCard(
    protectedCount: Int,
    pauseDuration: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfacePastelSageCard)
            .border(1.dp, CardStroke, RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(WellnessActiveBg)
                    .border(1.dp, WellnessActiveStroke, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.SelfImprovement,
                    contentDescription = null,
                    tint = WellnessActive,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Protection is Active",
                    color = ForestGreenPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$protectedCount apps protected with a ${pauseDuration}s mindful pause.",
                    color = TextSecondary,
                    fontSize = 12.5.sp
                )
            }
        }
    }
}

@Composable
private fun DistractionManagerCard(
    protectedCount: Int,
    installedCount: Int,
    onManageClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceWhite)
            .border(1.dp, CardStroke, RoundedCornerShape(20.dp))
            .clickable(onClick = onManageClick)
            .padding(18.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfacePastelSage)
                        .border(1.dp, CardStroke, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = ForestGreenPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Distraction Manager",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Choose which apps trigger a conscious pause.",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }

                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Manage",
                    tint = TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfacePastelSage)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Column {
                        Text(
                            text = "PROTECTED",
                            color = TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "$protectedCount apps",
                            color = ForestGreenPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfacePastelSage)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Column {
                        Text(
                            text = "INSTALLED",
                            color = TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "$installedCount apps",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentSafetyActiveCard(
    onResumeProtection: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(WellnessClayBg)
            .border(1.dp, WellnessClayStroke, RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceWhite)
                        .border(1.dp, WellnessClayStroke, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = WellnessClay,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Payment Safety Mode",
                        color = ForestGreenPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Protection is temporarily paused",
                        color = WellnessClay,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Foreground monitoring is paused so banking, Google Pay, and UPI apps function without interference.",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onResumeProtection,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ForestGreenPrimary)
            ) {
                Text(
                    text = "Resume Protection",
                    color = SurfaceWhite,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String? = null) {
    Column {
        Text(
            text = title,
            color = ForestGreenPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun PermissionStatusCard(
    isUsageAccessGranted: Boolean,
    isOverlayGranted: Boolean,
    onFixPermissions: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(WellnessClayBg)
            .border(1.dp, WellnessClayStroke, RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = WellnessClay,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Permissions Required",
                    color = WellnessClay,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val missingList = buildList {
                if (!isUsageAccessGranted) add("Usage Access")
                if (!isOverlayGranted) add("Display Over Other Apps")
            }

            Text(
                text = "Urge Breaker cannot provide mindful pauses without: ${missingList.joinToString(", ")}.",
                color = TextSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onFixPermissions,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ForestGreenPrimary)
            ) {
                Text(
                    text = "Enable Permissions",
                    color = SurfaceWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun DurationSelector(
    currentSeconds: Int,
    onSelect: (Int) -> Unit
) {
    val durations = listOf(5, 10, 15, 30, 45, 60, 90)

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(durations) { seconds ->
            val isSelected = seconds == currentSeconds
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) ForestGreenPrimary else SurfaceWhite)
                    .border(
                        1.dp,
                        if (isSelected) ForestGreenPrimary else CardStroke,
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelect(seconds) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${seconds}s",
                    color = if (isSelected) SurfaceWhite else TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
