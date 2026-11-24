package com.urgebreaker.ui.onboarding

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.urgebreaker.R
import com.urgebreaker.ui.theme.CardStroke
import com.urgebreaker.ui.theme.ForestGreenDark
import com.urgebreaker.ui.theme.ForestGreenPrimary
import com.urgebreaker.ui.theme.SageGreen
import com.urgebreaker.ui.theme.SurfacePastelSage
import com.urgebreaker.ui.theme.SurfaceWhite
import com.urgebreaker.ui.theme.TextMuted
import com.urgebreaker.ui.theme.TextPrimary
import com.urgebreaker.ui.theme.TextSecondary
import com.urgebreaker.ui.theme.WarmIvory
import com.urgebreaker.ui.theme.WellnessActive
import com.urgebreaker.ui.theme.WellnessActiveBg
import com.urgebreaker.ui.theme.WellnessActiveStroke
import com.urgebreaker.util.PermissionHelper

@Composable
fun OnboardingScreen(
    isUsageAccessGranted: Boolean,
    isOverlayGranted: Boolean,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val isReady = isUsageAccessGranted && isOverlayGranted

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        // Hero Logo Icon in unified dark forest squircle
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(ForestGreenDark)
                .border(1.dp, CardStroke, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = "Urge Breaker",
                modifier = Modifier.size(54.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "URGE BREAKER",
            color = ForestGreenPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Pause. Breathe.\nReclaim your attention.",
            color = ForestGreenPrimary,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 32.sp,
            letterSpacing = (-0.4).sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Whenever you open Instagram or YouTube out of habit, Urge Breaker pauses you with a calm, conscious breath before deciding.",
            color = TextSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Required Permissions Block
        Text(
            text = "TWO PERMISSIONS REQUIRED",
            color = TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            modifier = Modifier.align(Alignment.Start)
        )

        Spacer(modifier = Modifier.height(12.dp))

        OnboardingPermissionCard(
            stepNumber = "1",
            title = "Usage Access",
            description = "Allows Urge Breaker to detect when distracting apps are opened without inspecting your screen, messages, or keystrokes. 100% UPI & banking safe.",
            isGranted = isUsageAccessGranted,
            icon = Icons.Default.QueryStats,
            actionLabel = if (isUsageAccessGranted) "Granted" else "Grant Access",
            onClick = { PermissionHelper.openUsageAccessSettings(context) }
        )

        Spacer(modifier = Modifier.height(12.dp))

        OnboardingPermissionCard(
            stepNumber = "2",
            title = "Display Over Other Apps",
            description = "Allows Urge Breaker to present the serene interruption pause right over the target app so you can take a breath.",
            isGranted = isOverlayGranted,
            icon = Icons.Default.Layers,
            actionLabel = if (isOverlayGranted) "Granted" else "Grant Permission",
            onClick = { PermissionHelper.openOverlaySettings(context) }
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Privacy Guarantee Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfacePastelSage)
                .border(1.dp, CardStroke, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = WellnessActive,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Zero accessibility required. 100% offline & banking safe.",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Action Button
        Button(
            onClick = onComplete,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(27.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isReady) ForestGreenPrimary else SurfacePastelSage,
                contentColor = if (isReady) SurfaceWhite else TextMuted
            ),
            border = if (!isReady) androidx.compose.foundation.BorderStroke(1.dp, CardStroke) else null
        ) {
            Text(
                text = if (isReady) "Enter Urge Breaker" else "Grant Permissions to Continue",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(28.dp))
    }
}

@Composable
private fun OnboardingPermissionCard(
    stepNumber: String,
    title: String,
    description: String,
    isGranted: Boolean,
    icon: ImageVector,
    actionLabel: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SurfaceWhite)
            .border(
                1.dp,
                if (isGranted) WellnessActiveStroke else CardStroke,
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(18.dp)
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
                            if (isGranted) WellnessActiveBg else SurfacePastelSage
                        )
                        .border(
                            1.dp,
                            if (isGranted) WellnessActiveStroke else CardStroke,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isGranted) Icons.Default.CheckCircle else icon,
                        contentDescription = null,
                        tint = if (isGranted) WellnessActive else ForestGreenPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "STEP $stepNumber",
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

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
                        text = actionLabel,
                        color = if (isGranted) WellnessActive else SurfaceWhite,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = description,
                color = TextSecondary,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
        }
    }
}
