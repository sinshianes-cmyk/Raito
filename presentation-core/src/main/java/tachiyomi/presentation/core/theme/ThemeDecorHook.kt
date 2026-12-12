package tachiyomi.presentation.core.theme

import androidx.compose.ui.Modifier

// RK --> Lets shared components carry the live theme's decorations without depending on the app module.
object ThemeDecorHook {
    var decorate: (Modifier, String) -> Modifier = { modifier, _ -> modifier }
}

fun Modifier.themeDecor(slot: String): Modifier = ThemeDecorHook.decorate(this, slot)
// RK <--
