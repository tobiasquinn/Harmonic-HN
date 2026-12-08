package com.simon.harmonichackernews.settings

/** Stable, portable tag colors; Theme follows the current Material palette. */
enum class UserTagColor(val storageValue: String, val label: String) {
    Theme("theme", "Theme"),
    Red("red", "Red"),
    Orange("orange", "Orange"),
    Green("green", "Green"),
    Blue("blue", "Blue"),
    Purple("purple", "Purple");

    companion object {
        fun fromStorage(value: String?): UserTagColor =
            entries.firstOrNull { it.storageValue == value } ?: Theme

        /** Case-insensitive match for exported labels; null when the value is absent or unknown. */
        fun fromLabel(value: String?): UserTagColor? {
            val label = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
            return entries.firstOrNull { it.label.equals(label, ignoreCase = true) }
        }
    }
}
