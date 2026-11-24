package com.urgebreaker.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TimeFormatter {

    fun formatSecondsToClock(seconds: Int): String {
        val mins = seconds / 60
        val secs = seconds % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun formatPauseDuration(totalSeconds: Int): String {
        if (totalSeconds <= 0) return "0s"
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60

        return when {
            hours > 0 -> if (minutes > 0) "${hours}h ${minutes}m" else "${hours}h"
            minutes > 0 -> if (seconds > 0) "${minutes}m ${seconds}s" else "${minutes}m"
            else -> "${seconds}s"
        }
    }

    fun formatMinutesSaved(minutes: Int): String {
        return when {
            minutes < 60 -> "${minutes}m"
            else -> {
                val hrs = minutes / 60
                val remainingMins = minutes % 60
                if (remainingMins == 0) "${hrs}h" else "${hrs}h ${remainingMins}m"
            }
        }
    }

    fun formatRelativeTimestamp(epochMillis: Long): String {
        val diff = System.currentTimeMillis() - epochMillis
        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24

        return when {
            seconds < 60 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days == 1L -> "Yesterday"
            days < 7 -> "${days}d ago"
            else -> {
                val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                sdf.format(Date(epochMillis))
            }
        }
    }
}
