package com.salmane.quran

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

object StringUtils {
    fun formatRelativeTime(timestamp: Long): String {
        if (timestamp == 0L) return ""
        val diff = System.currentTimeMillis() - timestamp
        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24

        return when {
            days > 0 -> "$days يوم مضى"
            hours > 0 -> "$hours ساعة مضت"
            minutes > 0 -> "$minutes دقيقة مضت"
            else -> "الآن"
        }
    }

    fun formatRelativeTimeEn(timestamp: Long): String {
        if (timestamp == 0L) return ""
        val diff = System.currentTimeMillis() - timestamp
        val seconds = diff / 1000
        val minutes = seconds / 60
        val hours = minutes / 60
        val days = hours / 24

        return when {
            days > 0 -> "$days day${if (days > 1) "s" else ""} ago"
            hours > 0 -> "$hours hour${if (hours > 1) "s" else ""} ago"
            minutes > 0 -> "$minutes min ago"
            else -> "just now"
        }
    }

    fun getHizbText(quarterIndex: Int, isEnglish: Boolean): String {
        if (quarterIndex == 0) return ""
        val hizb = ((quarterIndex - 1) / 4) + 1
        val remainder = (quarterIndex - 1) % 4
        val fraction = when (remainder) {
            1 -> "1/4"
            2 -> "1/2"
            3 -> "3/4"
            else -> ""
        }
        return if (isEnglish) {
            if (fraction.isNotEmpty()) "Hizb $hizb | $fraction" else "Hizb $hizb"
        } else {
            if (fraction.isNotEmpty()) " ح $hizb | $fraction" else "$hizb ح"
        }
    }

    fun getHizbNotificationText(quarterIndex: Int, isEnglish: Boolean): String {
        if (quarterIndex == 0) return ""
        val hizb = ((quarterIndex - 1) / 4) + 1
        val remainder = (quarterIndex - 1) % 4
        return if (isEnglish) {
            when (remainder) {
                0 -> "Start of Hizb $hizb"
                1 -> "First Quarter - Hizb $hizb"
                2 -> "Half - Hizb $hizb"
                3 -> "Third Quarter - Hizb $hizb"
                else -> ""
            }
        } else {
            when (remainder) {
                0 -> "بداية الحزب $hizb"
                1 -> "الربع الأول - الحزب $hizb"
                2 -> "النصف - الحزب $hizb"
                3 -> "الربع الثالث - الحزب $hizb"
                else -> ""
            }
        }
    }

    fun buildSingleAyahText(text: String, number: Int) = buildAnnotatedString {
        append(text)
        withStyle(style = SpanStyle(color = Color(0xFFB48E43))) {
            append(" \uFD3F$number\uFD3E")
        }
    }
}
