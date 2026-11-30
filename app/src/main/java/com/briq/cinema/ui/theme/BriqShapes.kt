package com.briq.cinema.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

object BriqShapes {
    val Capsule = CircleShape
    val HeroCard = RoundedCornerShape(28.dp)
    val SearchBar = RoundedCornerShape(22.dp)
    val PosterCard = RoundedCornerShape(16.dp)
    val PanelCard = RoundedCornerShape(24.dp)
}

val BriqEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
