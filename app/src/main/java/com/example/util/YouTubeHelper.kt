package com.example.util

import java.util.regex.Pattern

object YouTubeHelper {
    private val YOUTUBE_REGEX = Pattern.compile(
        "^.*(?:(?:youtu\\.be\\/|v\\/|vi\\/|u\\/\\w\\/|embed\\/|shorts\\/)|(?:(?:watch)?\\?v(?:i)?=|\\&v(?:i)?=))([^#\\&\\?]*).*",
        Pattern.CASE_INSENSITIVE
    )

    /**
     * Extracts an 11-character YouTube video ID from various URL formats.
     */
    fun extractVideoId(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.length == 11 && trimmed.matches(Regex("^[a-zA-Z0-9_-]{11}$"))) {
            return trimmed
        }
        val matcher = YOUTUBE_REGEX.matcher(trimmed)
        if (matcher.matches()) {
            val id = matcher.group(1)
            if (id != null && id.length == 11) {
                return id
            }
        }
        return null
    }

    /**
     * Returns the high-resolution or standard thumbnail URL for a YouTube video.
     */
    fun getThumbnailUrl(youtubeId: String?): String {
        return if (!youtubeId.isNullOrBlank()) {
            "https://img.youtube.com/vi/$youtubeId/hqdefault.jpg"
        } else {
            "https://images.unsplash.com/photo-1611162617213-7d7a39e9b1d7?w=600&auto=format&fit=crop"
        }
    }

    /**
     * Checks if a URL is likely a YouTube Shorts link.
     */
    fun isShortsUrl(url: String): Boolean {
        return url.contains("/shorts/", ignoreCase = true)
    }

    fun formatViews(count: Long): String {
        return when {
            count >= 1_000_000_000 -> String.format("%.1fB", count / 1_000_000_000.0)
            count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000.0)
            count >= 1_000 -> String.format("%.1fK", count / 1_000.0)
            else -> count.toString()
        }
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0) return "0:00"
        val minutes = seconds / 60
        val remainingSeconds = seconds % 60
        val hours = minutes / 60
        val remainingMinutes = minutes % 60
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, remainingMinutes, remainingSeconds)
        } else {
            String.format("%d:%02d", remainingMinutes, remainingSeconds)
        }
    }

    fun formatCurrency(amount: Double): String {
        return "₹" + String.format("%,.2f", amount)
    }
}
