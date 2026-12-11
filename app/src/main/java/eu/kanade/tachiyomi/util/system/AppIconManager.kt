package eu.kanade.tachiyomi.util.system

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import eu.kanade.domain.ui.model.AppIcon
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.tachiyomi.R

/**
 * Switches the launcher icon by enabling exactly one of the manifest's `eu.kanade.tachiyomi.icon.*`
 * activity-aliases. Only touches the package manager when the wanted alias is not already the enabled
 * one, so calling it on every start costs a few reads.
 */
object AppIconManager {

    private const val PREFIX = "eu.kanade.tachiyomi.icon."

    private val themeAliases = mapOf(
        AppTheme.DEFAULT to "THEME_TOTORO",
        AppTheme.DS_TOTORO to "THEME_TOTORO",
        AppTheme.DS_ASUKA to "THEME_ASUKA",
        AppTheme.DS_ITSUKA to "THEME_ITSUKA",
        AppTheme.DS_KANADE to "THEME_KANADE",
        AppTheme.DS_MAMIMI to "THEME_MAMIMI",
        AppTheme.DS_MIKU to "THEME_MIKU",
        AppTheme.DS_MION to "THEME_MION",
        AppTheme.DS_RIKKA to "THEME_RIKKA",
        AppTheme.DS_SAKURA to "THEME_SAKURA",
        AppTheme.DS_SHANA to "THEME_SHANA",
        AppTheme.DS_LIME to "THEME_LIME",
        AppTheme.DS_AMBER to "THEME_AMBER",
        AppTheme.DS_SKY to "THEME_SKY",
        AppTheme.DS_ERZA to "THEME_ERZA",
    )

    private val allAliases = listOf("DEFAULT", "DEFAULT_WHITE", "DEFAULT_DARK", "DEFAULT_BLACK") +
        listOf("MONO_DARK", "MONO_LIGHT") +
        themeAliases.values.distinct().flatMap { listOf(it, "${it}_LIGHT", "${it}_OLED") }

    /** The app's own look; when it follows the system, the system's night mode decides. */
    fun look(mode: ThemeMode, amoled: Boolean): Look {
        val dark = when (mode) {
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
            ThemeMode.SYSTEM -> Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                Configuration.UI_MODE_NIGHT_YES
        }
        return when {
            !dark -> Look.LIGHT
            amoled -> Look.OLED
            else -> Look.DARK
        }
    }

    enum class Look { LIGHT, DARK, OLED }

    private fun aliasFor(icon: AppIcon, theme: AppTheme, look: Look): String = when (icon) {
        AppIcon.STATIC -> "DEFAULT"
        AppIcon.DEFAULT -> when (look) {
            Look.LIGHT -> "DEFAULT_WHITE"
            Look.DARK -> "DEFAULT_DARK"
            Look.OLED -> "DEFAULT_BLACK"
        }
        // A theme without its own icon (Monet follows the wallpaper) keeps the artwork.
        AppIcon.THEMED -> themeAliases[theme]?.let {
            when (look) {
                Look.LIGHT -> "${it}_LIGHT"
                Look.DARK -> it
                Look.OLED -> "${it}_OLED"
            }
        } ?: "DEFAULT"
        AppIcon.MONO -> if (look == Look.LIGHT) "MONO_LIGHT" else "MONO_DARK"
    }

    /** The launcher drawable [apply] would show, for the picker tiles. */
    fun iconRes(icon: AppIcon, theme: AppTheme, look: Look): Int = when (aliasFor(icon, theme, look)) {
        "DEFAULT_WHITE" -> R.mipmap.ic_launcher_default_white
        "DEFAULT_DARK" -> R.mipmap.ic_launcher_default_dark
        "DEFAULT_BLACK" -> R.mipmap.ic_launcher_default_black
        "MONO_DARK" -> R.mipmap.ic_launcher_mono_dark
        "MONO_LIGHT" -> R.mipmap.ic_launcher_mono_light
        "THEME_TOTORO" -> R.mipmap.ic_launcher_theme_totoro
        "THEME_TOTORO_LIGHT" -> R.mipmap.ic_launcher_theme_totoro_light
        "THEME_TOTORO_OLED" -> R.mipmap.ic_launcher_theme_totoro_oled
        "THEME_ASUKA" -> R.mipmap.ic_launcher_theme_asuka
        "THEME_ASUKA_LIGHT" -> R.mipmap.ic_launcher_theme_asuka_light
        "THEME_ASUKA_OLED" -> R.mipmap.ic_launcher_theme_asuka_oled
        "THEME_ITSUKA" -> R.mipmap.ic_launcher_theme_itsuka
        "THEME_ITSUKA_LIGHT" -> R.mipmap.ic_launcher_theme_itsuka_light
        "THEME_ITSUKA_OLED" -> R.mipmap.ic_launcher_theme_itsuka_oled
        "THEME_KANADE" -> R.mipmap.ic_launcher_theme_kanade
        "THEME_KANADE_LIGHT" -> R.mipmap.ic_launcher_theme_kanade_light
        "THEME_KANADE_OLED" -> R.mipmap.ic_launcher_theme_kanade_oled
        "THEME_MAMIMI" -> R.mipmap.ic_launcher_theme_mamimi
        "THEME_MAMIMI_LIGHT" -> R.mipmap.ic_launcher_theme_mamimi_light
        "THEME_MAMIMI_OLED" -> R.mipmap.ic_launcher_theme_mamimi_oled
        "THEME_MIKU" -> R.mipmap.ic_launcher_theme_miku
        "THEME_MIKU_LIGHT" -> R.mipmap.ic_launcher_theme_miku_light
        "THEME_MIKU_OLED" -> R.mipmap.ic_launcher_theme_miku_oled
        "THEME_MION" -> R.mipmap.ic_launcher_theme_mion
        "THEME_MION_LIGHT" -> R.mipmap.ic_launcher_theme_mion_light
        "THEME_MION_OLED" -> R.mipmap.ic_launcher_theme_mion_oled
        "THEME_RIKKA" -> R.mipmap.ic_launcher_theme_rikka
        "THEME_RIKKA_LIGHT" -> R.mipmap.ic_launcher_theme_rikka_light
        "THEME_RIKKA_OLED" -> R.mipmap.ic_launcher_theme_rikka_oled
        "THEME_SAKURA" -> R.mipmap.ic_launcher_theme_sakura
        "THEME_SAKURA_LIGHT" -> R.mipmap.ic_launcher_theme_sakura_light
        "THEME_SAKURA_OLED" -> R.mipmap.ic_launcher_theme_sakura_oled
        "THEME_SHANA" -> R.mipmap.ic_launcher_theme_shana
        "THEME_SHANA_LIGHT" -> R.mipmap.ic_launcher_theme_shana_light
        "THEME_SHANA_OLED" -> R.mipmap.ic_launcher_theme_shana_oled
        "THEME_LIME" -> R.mipmap.ic_launcher_theme_lime
        "THEME_LIME_LIGHT" -> R.mipmap.ic_launcher_theme_lime_light
        "THEME_LIME_OLED" -> R.mipmap.ic_launcher_theme_lime_oled
        "THEME_AMBER" -> R.mipmap.ic_launcher_theme_amber
        "THEME_AMBER_LIGHT" -> R.mipmap.ic_launcher_theme_amber_light
        "THEME_AMBER_OLED" -> R.mipmap.ic_launcher_theme_amber_oled
        "THEME_SKY" -> R.mipmap.ic_launcher_theme_sky
        "THEME_SKY_LIGHT" -> R.mipmap.ic_launcher_theme_sky_light
        "THEME_SKY_OLED" -> R.mipmap.ic_launcher_theme_sky_oled
        "THEME_ERZA" -> R.mipmap.ic_launcher_theme_erza
        "THEME_ERZA_LIGHT" -> R.mipmap.ic_launcher_theme_erza_light
        "THEME_ERZA_OLED" -> R.mipmap.ic_launcher_theme_erza_oled
        else -> R.mipmap.ic_launcher
    }

    fun apply(context: Context, icon: AppIcon, theme: AppTheme, look: Look) {
        val wanted = aliasFor(icon, theme, look)
        val pm = context.packageManager
        fun component(alias: String) = ComponentName(context.packageName, PREFIX + alias)
        fun enabled(alias: String): Boolean = when (pm.getComponentEnabledSetting(component(alias))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED -> false
            // DEFAULT: whatever the manifest says, and only the default alias ships enabled.
            else -> alias == "DEFAULT"
        }
        if (enabled(wanted) && allAliases.none { it != wanted && enabled(it) }) return
        // The new entry goes on first, so there is never a moment without a launcher icon.
        pm.setComponentEnabledSetting(
            component(wanted),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        allAliases.filter { it != wanted }.forEach {
            pm.setComponentEnabledSetting(
                component(it),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}
