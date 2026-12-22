package com.cityguide.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Sea blue and orange, for Antalya.
private val colors = lightColorScheme(
    primary = Color(0xFF00658A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC4E8FF),
    onPrimaryContainer = Color(0xFF001E2C),
    inversePrimary = Color(0xFF7CD0FF),
    secondary = Color(0xFFB4520A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDCC7),
    onSecondaryContainer = Color(0xFF331200),
    background = Color(0xFFF8FAFC),
    surface = Color(0xFFF8FAFC),
)

@Composable
fun CityGuideTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colors, content = content)
