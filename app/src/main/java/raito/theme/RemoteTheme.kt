package raito.theme

import androidx.compose.ui.graphics.Color
import org.json.JSONObject

// RK --> Online themes. Same schema and limits as Raito Theme Studio's validate(), so what the Studio exports is what loads.

data class ThemeEffect(val type: String, val count: Int, val speed: Float, val color: Color)

data class NavBarSpec(
    val radius: Int? = null, val height: Int? = null, val elevation: Int? = null, val borderWidth: Float? = null,
    val alwaysShowLabels: Boolean? = null, val container: Color? = null, val selected: Color? = null,
    val selectedContent: Color? = null, val content: Color? = null, val border: Color? = null,
)

data class SplashSpec(val background: Color? = null, val size: Int? = null)

data class RemoteTheme(
    val id: String,
    val name: String,
    val light: Map<String, Color>,
    val dark: Map<String, Color>,
    val shapes: Map<String, Int>,
    val textScale: Float,
    val coverColors: Boolean,
    val navBar: NavBarSpec,
    val effect: ThemeEffect?,
    val decorations: Map<String, String>,
    /** Absolute path of the downloaded icon.png, if the package has one. */
    val iconPath: String?,
    /** Optional in-app splash: colour and icon size from theme.json, image from splash.png. */
    val splash: SplashSpec? = null,
    val splashPath: String? = null,
)

class ThemeParseException(message: String) : Exception(message)

object RemoteThemeParser {
    val colorRoles = setOf(
        "primary", "onPrimary", "primaryContainer", "onPrimaryContainer", "secondary", "onSecondary",
        "secondaryContainer", "onSecondaryContainer", "tertiary", "onTertiary", "tertiaryContainer",
        "onTertiaryContainer", "background", "onBackground", "surface", "onSurface", "surfaceVariant",
        "onSurfaceVariant", "surfaceContainerLowest", "surfaceContainerLow", "surfaceContainer",
        "surfaceContainerHigh", "surfaceContainerHighest", "outline", "outlineVariant", "error", "onError",
    )
    private val shapeKeys = setOf("extraSmall", "small", "medium", "large", "extraLarge")
    private val slots = setOf("topBar", "navBar", "button", "card")
    private val effectTypes = setOf("snow", "hearts", "stars", "embers")
    private val hex = Regex("^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")
    private val idPattern = Regex("^[a-z0-9][a-z0-9._-]{2,63}$")

    /** #RRGGBB or #AARRGGBB (Android order). */
    fun color(name: String, v: String): Color {
        if (!hex.matches(v)) throw ThemeParseException("$name must be #RRGGBB or #AARRGGBB")
        val rgb = v.substring(1).toLong(16)
        return Color(if (v.length == 7) 0xFF000000L or rgb else rgb)
    }

    private fun JSONObject.only(where: String, keys: Set<String>) {
        val bad = keys().asSequence().filterNot { it in keys }.toList()
        if (bad.isNotEmpty()) throw ThemeParseException("Unknown keys in $where: ${bad.joinToString()}")
    }

    private fun JSONObject.palette(where: String): Map<String, Color> {
        only(where, colorRoles)
        return keys().asSequence().associateWith { color("$where.$it", getString(it)) }
    }

    private fun JSONObject.num(name: String, min: Double, max: Double): Double? {
        if (!has(name)) return null
        val v = optDouble(name, Double.NaN)
        if (v.isNaN() || v < min || v > max) throw ThemeParseException("$name must be $min to $max")
        return v
    }

    fun parse(id: String, name: String, themeJson: String, iconPath: String?, splashPath: String? = null): RemoteTheme {
        if (!idPattern.matches(id)) throw ThemeParseException("Package id is invalid")
        val t = JSONObject(themeJson)
        t.only("theme", setOf("colors", "shapes", "textScale", "coverColors", "navBar", "effect", "decorations", "icon", "splash"))
        val colors = t.optJSONObject("colors")
        colors?.only("colors", setOf("light", "dark"))
        val shapes = t.optJSONObject("shapes")?.also { it.only("shapes", shapeKeys) }
            ?.let { s -> s.keys().asSequence().associateWith { (s.num(it, 0.0, 48.0) ?: 0.0).toInt() } }.orEmpty()
        val nav = t.optJSONObject("navBar")?.let { n ->
            n.only("navBar", setOf("radius", "height", "elevation", "borderWidth", "alwaysShowLabels", "container", "selected", "selectedContent", "content", "border"))
            fun c(k: String) = if (n.has(k)) color(k, n.getString(k)) else null
            NavBarSpec(
                radius = n.num("radius", 0.0, 50.0)?.toInt(), height = n.num("height", 56.0, 88.0)?.toInt(),
                elevation = n.num("elevation", 0.0, 24.0)?.toInt(), borderWidth = n.num("borderWidth", 0.0, 4.0)?.toFloat(),
                alwaysShowLabels = if (n.has("alwaysShowLabels")) n.getBoolean("alwaysShowLabels") else null,
                container = c("container"), selected = c("selected"), selectedContent = c("selectedContent"),
                content = c("content"), border = c("border"),
            )
        } ?: NavBarSpec()
        val effect = t.optJSONObject("effect")?.let { e ->
            e.only("effect", setOf("type", "count", "speed", "color"))
            val type = e.getString("type")
            if (type !in effectTypes) throw ThemeParseException("Unknown effect type")
            ThemeEffect(type, (e.num("count", 1.0, 80.0) ?: 30.0).toInt(), (e.num("speed", 0.2, 3.0) ?: 1.0).toFloat(), color("effect.color", e.optString("color", "#CCFFFFFF")))
        }
        val deco = t.optJSONObject("decorations")?.let { d ->
            d.only("decorations", slots)
            d.keys().asSequence().associateWith { d.getString(it) }
        }.orEmpty()
        val splash = t.optJSONObject("splash")?.let { sp ->
            sp.only("splash", setOf("icon", "background", "size"))
            if (sp.has("icon") && sp.getString("icon") != "splash.png") throw ThemeParseException("splash.icon must be \"splash.png\"")
            SplashSpec(
                background = if (sp.has("background")) color("splash.background", sp.getString("background")) else null,
                size = sp.num("size", 64.0, 240.0)?.toInt(),
            )
        }
        val scale = t.num("textScale", 0.85, 1.2)?.toFloat() ?: 1f
        if (t.has("icon") && t.getString("icon") != "icon.png") throw ThemeParseException("icon must be \"icon.png\"")
        return RemoteTheme(
            id = id, name = name,
            light = colors?.optJSONObject("light")?.palette("light").orEmpty(),
            dark = colors?.optJSONObject("dark")?.palette("dark").orEmpty(),
            shapes = shapes, textScale = scale, coverColors = t.optBoolean("coverColors", true),
            navBar = nav, effect = effect, decorations = deco, iconPath = iconPath, splash = splash, splashPath = splashPath,
        )
    }
}
// RK <--
