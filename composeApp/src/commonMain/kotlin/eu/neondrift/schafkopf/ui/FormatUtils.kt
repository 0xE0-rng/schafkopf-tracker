package eu.neondrift.schafkopf.ui

import androidx.compose.runtime.compositionLocalOf
import kotlin.math.abs

val LocalDisplayInCents = compositionLocalOf { false }

fun formatPts(pts: Int, displayInCents: Boolean, signed: Boolean = true): String {
    val sign = if (signed && pts >= 0) "+" else ""
    return if (!displayInCents) {
        "$sign$pts Pt"
    } else {
        formatCentsAmount(pts, signed)
    }
}

fun formatCentsAmount(cents: Int, signed: Boolean = true): String {
    val sign = if (signed && cents >= 0) "+" else if (cents < 0) "-" else ""
    val absCents = abs(cents)
    return if (absCents < 100) {
        "$sign${absCents} ct"
    } else {
        val euros = absCents / 100
        val remain = absCents % 100
        if (remain == 0) "$sign${euros} €" else "$sign${euros},${remain.toString().padStart(2, '0')} €"
    }
}
