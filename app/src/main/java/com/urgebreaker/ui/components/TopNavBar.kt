package com.urgebreaker.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.urgebreaker.R
import com.urgebreaker.ui.theme.CardStroke
import com.urgebreaker.ui.theme.ForestGreenDark
import com.urgebreaker.ui.theme.ForestGreenPrimary
import com.urgebreaker.ui.theme.SurfacePastelSage
import com.urgebreaker.ui.theme.SurfaceWhite
import com.urgebreaker.ui.theme.TextPrimary
import com.urgebreaker.ui.theme.TextSecondary
import com.urgebreaker.ui.theme.WarmIvory
import com.urgebreaker.ui.theme.WellnessActive
import com.urgebreaker.ui.theme.WellnessActiveBg
import com.urgebreaker.ui.theme.WellnessActiveStroke
import com.urgebreaker.ui.theme.WellnessClay
import com.urgebreaker.ui.theme.WellnessClayBg
import com.urgebreaker.ui.theme.WellnessClayStroke

@Composable
fun TopNavBar(
    title: String = "Urge Breaker",
    showBack: Boolean = false,
    onBackClick: () -> Unit = {},
    showSettings: Boolean = true,
    onSettingsClick: () -> Unit = {},
    isProtected: Boolean = false,
    isPaymentSafetyMode: Boolean = false,
    isAutoPausedForPayment: Boolean = false
) {
    if (showBack) {
        // Sub-screen header with Back Navigation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(WarmIvory)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(SurfaceWhite)
                    .border(1.dp, CardStroke, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = title,
                color = TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (showSettings) {
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(SurfaceWhite)
                        .border(1.dp, CardStroke, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(42.dp))
            }
        }
    } else {
        // Dashboard Main Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(WarmIvory)
                .statusBarsPadding()
                .displayCutoutPadding()
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Calm Minimal Brand Icon (Unified with Launcher Logo)
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(ForestGreenDark)
                        .border(1.dp, CardStroke, RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "Urge Breaker",
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Urge Breaker",
                        color = ForestGreenPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Mindful Focus Sanctuary",
                        color = TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal
                    )
                }

                if (showSettings) {
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(SurfaceWhite)
                            .border(1.dp, CardStroke, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Protection Status Indicator Pill
            val (badgeBg, strokeColor, dotColor, badgeText) = when {
                isPaymentSafetyMode -> Quad(
                    WellnessClayBg,
                    WellnessClayStroke,
                    WellnessClay,
                    "Protection Paused (Manual Safety)"
                )
                isAutoPausedForPayment -> Quad(
                    WellnessClayBg,
                    WellnessClayStroke,
                    WellnessClay,
                    "Protection Paused (Payment App)"
                )
                isProtected -> Quad(
                    WellnessActiveBg,
                    WellnessActiveStroke,
                    WellnessActive,
                    "Active Mindful Protection"
                )
                else -> Quad(
                    WellnessClayBg,
                    WellnessClayStroke,
                    WellnessClay,
                    "Setup Required"
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(badgeBg)
                        .border(1.dp, strokeColor, RoundedCornerShape(20.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = badgeText,
                            color = dotColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.2.sp
                        )
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
