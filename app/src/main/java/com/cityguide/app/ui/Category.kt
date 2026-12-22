package com.cityguide.app.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.cityguide.app.R

/** The categories. The enum names are what the server stores; each has its own pin icon and colour. */
enum class Category(
    @param:StringRes val label: Int,
    val emoji: String,
    val color: Color,
    val isEvent: Boolean = false,
) {
    CAFE(R.string.category_cafe, "☕", Color(0xFF8D5B3E)),
    STUDY(R.string.category_study, "💻", Color(0xFF3F6FD1)),
    RESTAURANT(R.string.category_restaurant, "🍽️", Color(0xFFD9512C)),
    HISTORY(R.string.category_history, "🏛️", Color(0xFFB08A1E)),
    NATURE(R.string.category_nature, "🌳", Color(0xFF2E8B57)),
    CONCERT(R.string.category_concert, "🎵", Color(0xFF8E3FB5), isEvent = true),
    EXHIBITION(R.string.category_exhibition, "🎨", Color(0xFFC2397B), isEvent = true);

    companion object {
        fun of(name: String): Category = entries.firstOrNull { it.name == name } ?: HISTORY
    }
}
