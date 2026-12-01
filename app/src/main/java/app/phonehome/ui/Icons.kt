package app.phonehome.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Line icons in one style (24 grid, 1.8 stroke, round caps). Drawn here, no icon library. */
object LineIcons {
    private fun icon(name: String, vararg paths: String, stroke: Float = 1.8f): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        paths.forEach {
            b.addPath(
                pathData = addPathNodes(it),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = stroke,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Plus = icon("plus", "M12 5v14M5 12h14", stroke = 2f)
    val Check = icon("check", "M5 12.5l4.5 4.5L19 7.5", stroke = 2.6f)
    val Sun = icon(
        "sun",
        "M12 8.5a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7z",
        "M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4",
    )
    val Drop = icon("drop", "M12 3.5c3.2 4 5.5 7 5.5 10a5.5 5.5 0 0 1-11 0c0-3 2.3-6 5.5-10z")
    val Pill = icon(
        "pill",
        "M10.2 4.9a4.4 4.4 0 0 1 6.2 6.2l-5.3 5.3a4.4 4.4 0 0 1-6.2-6.2z",
        "M7.6 7.5l6.2 6.2",
    )
    val Dumbbell = icon("dumbbell", "M6.5 6.5v11M17.5 6.5v11M3.5 9.5v5M20.5 9.5v5M6.5 12h11")
    val Lock = icon("lock", "M6.5 11h11v9h-11z", "M8.5 11V8a3.5 3.5 0 0 1 7 0v3")
    val Cloud = icon("cloud", "M7 18.5h10a4 4 0 0 0 .6-7.95A5.5 5.5 0 0 0 7.1 11.3 3.6 3.6 0 0 0 7 18.5z")
    val Gear = icon(
        "gear",
        "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6z",
        "M19.4 13.5a7.6 7.6 0 0 0 0-3l2-1.5-2-3.4-2.3 1a7.5 7.5 0 0 0-2.6-1.5L14 2.6h-4l-.5 2.5a7.5 7.5 0 0 0-2.6 1.5l-2.3-1-2 3.4 2 1.5a7.6 7.6 0 0 0 0 3l-2 1.5 2 3.4 2.3-1a7.5 7.5 0 0 0 2.6 1.5l.5 2.5h4l.5-2.5a7.5 7.5 0 0 0 2.6-1.5l2.3 1 2-3.4z",
    )
    val Back = icon("back", "M15 5l-7 7 7 7", stroke = 2f)
    val Trash = icon("trash", "M4.5 6.5h15M9.5 6.5V4.5h5v2M6.5 6.5l1 13h9l1-13M10 10.5v6M14 10.5v6")
    val Close = icon("close", "M6 6l12 12M18 6L6 18", stroke = 2f)
    val Search = icon("search", "M10.5 4a6.5 6.5 0 1 0 0 13a6.5 6.5 0 1 0 0-13z", "M15.5 15.5L20 20")

    private val PartCloud = icon("part-cloud", "M8 5.5a3 3 0 1 0 0 6a3 3 0 1 0 0-6z", "M8 2v1.2M2 8.5h1.2M3.8 4.3l.9.9M12.2 4.3l-.9.9", "M9.5 20h8a3.5 3.5 0 0 0 .4-6.98A5 5 0 0 0 8.8 14.3 3 3 0 0 0 9.5 20z")
    val Moon = icon("moon", "M19 14.5A7.5 7.5 0 0 1 9.5 5a7.5 7.5 0 1 0 9.5 9.5z")
    private val FogIcon = icon("fog", "M4 9h16M6 13h12M4 17h16")
    private val RainIcon = icon("rain", "M7 15.5h10a4 4 0 0 0 .6-7.95A5.5 5.5 0 0 0 7.1 8.3 3.6 3.6 0 0 0 7 15.5z", "M9 18.5l-1 2M13 18.5l-1 2M17 18.5l-1 2")
    private val SnowIcon = icon("snow", "M7 15.5h10a4 4 0 0 0 .6-7.95A5.5 5.5 0 0 0 7.1 8.3 3.6 3.6 0 0 0 7 15.5z", "M9 19h.01M12 20.5h.01M15 19h.01", stroke = 2.2f)
    private val StormIcon = icon("storm", "M7 14.5h10a4 4 0 0 0 .6-7.95A5.5 5.5 0 0 0 7.1 7.3 3.6 3.6 0 0 0 7 14.5z", "M12.5 15.5l-2 3.5h3l-2 3.5")

    fun sky(kind: app.phonehome.data.Sky, day: Boolean): ImageVector = when (kind) {
        app.phonehome.data.Sky.Clear -> if (day) Sun else Moon
        app.phonehome.data.Sky.PartlyCloudy -> if (day) PartCloud else Cloud
        app.phonehome.data.Sky.Cloudy -> Cloud
        app.phonehome.data.Sky.Fog -> FogIcon
        app.phonehome.data.Sky.Rain -> RainIcon
        app.phonehome.data.Sky.Snow -> SnowIcon
        app.phonehome.data.Sky.Storm -> StormIcon
    }

    val Glass = icon("glass", "M6.5 4h11l-1.4 15.2a1.5 1.5 0 0 1-1.5 1.3H9.4a1.5 1.5 0 0 1-1.5-1.3z", "M7.2 9.5h9.6")
    val Book = icon("book", "M4.5 5.5c2.5-1 5-1 7.5.5v13c-2.5-1.5-5-1.5-7.5-.5z", "M19.5 5.5c-2.5-1-5-1-7.5.5v13c2.5-1.5 5-1.5 7.5-.5z")
    val Walk = icon("walk", "M13 4.5a1.5 1.5 0 1 0 0 .1z", "M10 21l2-6 2.5 2.5V21M9 11l2.5-3 3 2.5 2.5 1M11.5 8l-1 5")
    val Bed = icon("bed", "M3.5 18.5v-11M3.5 14h17v4.5M20.5 14v-2.5a2.5 2.5 0 0 0-2.5-2.5h-7v5", "M7 11.5a1.5 1.5 0 1 0 0 .1z")
    val Tooth = icon("tooth", "M12 6.5c-1.5-1.5-6-2.5-6.5 1.5-.4 3 1 5 1.5 8 .4 2.5 1 4 2 4s1.2-3 3-3 2 3 3 3 1.6-1.5 2-4c.5-3 1.9-5 1.5-8-.5-4-5-3-6.5-1.5z")
    val Leaf = icon("leaf", "M5 19c0-8 5-13 14-14 0 9-5 14-13 14z", "M5 19c3-4 6-7 9-9")
    val Heart = icon("heart", "M12 20s-7.5-4.6-7.5-10.2A4.3 4.3 0 0 1 12 7.2a4.3 4.3 0 0 1 7.5 2.6C19.5 15.4 12 20 12 20z")
    val Lotus = icon("lotus", "M12 19c-4 0-7.5-2-8.5-5 3 0 6 1 8.5 5 2.5-4 5.5-5 8.5-5-1 3-4.5 5-8.5 5z", "M12 19c-2-3-2.5-7 0-12 2.5 5 2 9 0 12z")
    val Coffee = icon("coffee", "M5 9.5h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5z", "M16 11h1.5a2.5 2.5 0 0 1 0 5H16", "M8.5 3.5v3M12 3.5v3")
    val Star = icon("star", "M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.9l-5.2 2.7 1-5.8L3.5 9.7l5.9-.9z")
    val Bolt = icon("bolt", "M13 3L5.5 13.5H12L11 21l7.5-10.5H12z")
    val Briefcase = icon("briefcase", "M3.5 8h17v11h-17z", "M9 8V5.5h6V8M3.5 13h17")
    val Chat = icon("chat", "M4.5 5.5h15v10h-9l-4.5 4v-4h-1.5z")
    val Dollar = icon("dollar", "M12 3.5v17", "M16.5 7.5c-1-1.3-2.6-2-4.5-2-2.5 0-4 1.3-4 3s1.5 2.6 4 3.2 4.5 1.4 4.5 3.3-1.8 3.3-4.5 3.3c-2 0-3.8-.8-4.8-2.3")
    val Play = icon("play", "M4 5.5h16v13H4z", "M10 9.5v5l4.5-2.5z")
    val Navigate = icon("navigate", "M3.5 11l17-7.5-7.5 17-2-7.5z")
    val Image = icon("image", "M4 5h16v14H4z", "M4 16l5-5 4 4 2.5-2.5L20 17", "M15.5 8.5a1 1 0 1 0 0 .1z")
    val Wrench = icon("wrench", "M14.5 4a4.5 4.5 0 0 0-4.2 6L4 16.3 7.7 20l6.3-6.3A4.5 4.5 0 0 0 20 9.5l-2.7 2.7-3-.5-.5-3L16.5 6A4.5 4.5 0 0 0 14.5 4z")
    val Cart = icon("cart", "M3.5 4.5h2.5l2 11h10.5l2-8H7", "M9 19.5a1 1 0 1 0 0 .1zM17 19.5a1 1 0 1 0 0 .1z")
    val Gamepad = icon("gamepad", "M7 8h10a4 4 0 0 1 3.9 4.8l-.8 4a2.4 2.4 0 0 1-4 1.2L14 16h-4l-2.1 2a2.4 2.4 0 0 1-4-1.2l-.8-4A4 4 0 0 1 7 8z", "M7.5 11v3M6 12.5h3M15.5 12h.01M17.5 13.5h.01")
    val House = icon("house", "M4 11l8-6.5 8 6.5", "M6.5 9.5V19.5h11V9.5", "M10 19.5v-5h4v5")
    val Music = icon("music", "M9 17.5V5.5l10-2v12", "M9 17.5a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0zM19 15.5a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0z")
    val Camera = icon("camera", "M4 8h3.5L9 5.5h6L16.5 8H20v11H4z", "M12 10.5a3 3 0 1 0 0 6a3 3 0 1 0 0-6z")
    val Mail = icon("mail", "M3.5 6h17v12h-17z", "M3.5 6.5l8.5 6.5 8.5-6.5")
    val Plane = icon("plane", "M12 2.5c.8 0 1.4.7 1.4 1.5v5.5l7.1 4.2v2l-7.1-2.2v4.6l2.1 1.6v1.6L12 20.4l-3.5.9v-1.6l2.1-1.6v-4.6l-7.1 2.2v-2l7.1-4.2V4c0-.8.6-1.5 1.4-1.5z")
    val Globe = icon("globe", "M12 3.5a8.5 8.5 0 1 0 0 17a8.5 8.5 0 1 0 0-17z", "M3.5 12h17M12 3.5c2.5 2.5 3.5 5.5 3.5 8.5s-1 6-3.5 8.5c-2.5-2.5-3.5-5.5-3.5-8.5s1-6 3.5-8.5z")

    val Bike = icon("bike", "M3 16.5a3 3 0 1 0 6 0a3 3 0 1 0-6 0z", "M15 16.5a3 3 0 1 0 6 0a3 3 0 1 0-6 0z", "M6 16.5l3.5-7h5l3.5 7M9.5 9.5l2.5 7M14.5 9.5l-1-2.5h-2")
    val Swim = icon("swim", "M3 17c1.5 0 1.5-1 3-1s1.5 1 3 1 1.5-1 3-1 1.5 1 3 1 1.5-1 3-1 1.5 1 3 1", "M3 20.5c1.5 0 1.5-1 3-1s1.5 1 3 1 1.5-1 3-1 1.5 1 3 1 1.5-1 3-1 1.5 1 3 1", "M16 6.5a1.5 1.5 0 1 0 0 .1z", "M5.5 13.5l4-4 3 2 2-2")
    val Apple = icon("apple", "M12 7.5c-2-1.5-6-1-6 3.5 0 4 2.5 8.5 4.5 8.5 1 0 1-.5 1.5-.5s.5.5 1.5.5c2 0 4.5-4.5 4.5-8.5 0-4.5-4-5-6-3.5z", "M12 7.5c0-2 1-3.5 2.5-4")
    val Bulb = icon("bulb", "M9 17.5h6M10 20.5h4", "M12 3.5a6 6 0 0 0-3.5 10.9c.4.3.5.8.5 1.1v2h6v-2c0-.3.1-.8.5-1.1A6 6 0 0 0 12 3.5z")
    val Pen = icon("pen", "M4 20l1-4.5L15.5 5a2.1 2.1 0 0 1 3 3L8 18.5z", "M13.5 7l3 3")
    val Phone = icon("phone", "M7.5 3h9v18h-9z", "M11 18h2")
    val Broom = icon("broom", "M15.5 3l-3.5 8.5", "M7 11.5h8l1 9H6z", "M9.5 15v5.5M12.5 15v5.5")
    val NoSign = icon("no", "M12 3.5a8.5 8.5 0 1 0 0 17a8.5 8.5 0 1 0 0-17z", "M6 6l12 12")
    val Timer = icon("timer", "M12 7.5a6.5 6.5 0 1 0 0 13a6.5 6.5 0 1 0 0-13z", "M12 10.5v3.5l2 1.5", "M10 3.5h4M12 3.5v4")
    val Sprout = icon("sprout", "M12 20.5v-9", "M12 11.5c0-3-2-5-6-5 0 3 2 5 6 5z", "M12 13.5c0-3.5 2.5-6 6.5-6 0 3.5-2.5 6-6.5 6z")
    val ListCheck = icon("list", "M10 6.5h10M10 12h10M10 17.5h10", "M4 6.5l1 1 2-2M4 12l1 1 2-2M4 17.5l1 1 2-2")
    val Smile = icon("smile", "M12 3.5a8.5 8.5 0 1 0 0 17a8.5 8.5 0 1 0 0-17z", "M8.5 14c1 1.5 2 2 3.5 2s2.5-.5 3.5-2", "M9 9.5h.01M15 9.5h.01", stroke = 2f)
    val Fire = icon("fire", "M12 21c-3.5 0-6-2.5-6-6 0-3 2-5 3.5-7 .5 2 1.5 3 2.5 3.5 0-3 1-6 3.5-8 0 3 4.5 6 4.5 11.5 0 3.5-2.5 6-6 6z")
    val Scale = icon("scale", "M4.5 5h15v14.5h-15z", "M8.5 10a4 4 0 0 1 7 0", "M12 10l1.2-1.6")
    val Eye = icon("eye", "M2.5 12s3.5-6 9.5-6 9.5 6 9.5 6-3.5 6-9.5 6-9.5-6-9.5-6z", "M12 9.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z")

    /** Icons a habit can have (40, widened on 29 Nov 2026). Keys are stored in Habit.icon. */
    val habitIcons: List<Pair<String, ImageVector>> by lazy {
        listOf(
            "glass" to Glass, "sun" to Sun, "drop" to Drop, "pill" to Pill, "dumbbell" to Dumbbell,
            "book" to Book, "walk" to Walk, "bed" to Bed, "tooth" to Tooth, "leaf" to Leaf,
            "heart" to Heart, "lotus" to Lotus, "coffee" to Coffee, "star" to Star, "bolt" to Bolt,
            "moon" to Moon, "bike" to Bike, "swim" to Swim, "apple" to Apple, "bulb" to Bulb,
            "pen" to Pen, "phone" to Phone, "broom" to Broom, "no" to NoSign, "timer" to Timer,
            "sprout" to Sprout, "list" to ListCheck, "smile" to Smile, "fire" to Fire, "scale" to Scale,
            "eye" to Eye, "music" to Music, "camera" to Camera, "globe" to Globe, "dollar" to Dollar,
            "chat" to Chat, "house" to House, "briefcase" to Briefcase, "gamepad" to Gamepad, "plane" to Plane,
        )
    }

    fun habit(key: String): ImageVector = habitIcons.firstOrNull { it.first == key }?.second ?: Star

    /** Icons he can give an app folder. Folders show only their icon. */
    val folderIcons: List<Pair<String, ImageVector>> by lazy {
        listOf(
            "briefcase" to Briefcase, "chat" to Chat, "dollar" to Dollar, "play" to Play, "navigate" to Navigate,
            "image" to Image, "wrench" to Wrench, "heart" to Heart, "cart" to Cart, "gamepad" to Gamepad,
            "house" to House, "music" to Music, "camera" to Camera, "mail" to Mail, "book" to Book,
            "plane" to Plane, "globe" to Globe, "star" to Star, "bolt" to Bolt, "leaf" to Leaf,
        )
    }

    fun folder(key: String): ImageVector = folderIcons.firstOrNull { it.first == key }?.second ?: Star

    /** One small glyph per quest area. */
    fun area(area: String): ImageVector = when (area) {
        "Body" -> icon("body", "M12 20.5s-7-4.3-7-10a4 4 0 0 1 7-2.6 4 4 0 0 1 7 2.6c0 5.7-7 10-7 10z")
        "Home" -> icon("home", "M4 11l8-6.5 8 6.5", "M6.5 9.5V19h11V9.5")
        "Style" -> icon("style", "M8 4l4 2 4-2 4 4-3 2v10H7V10L4 8z")
        "Tech" -> icon("tech", "M4 5.5h16v10H4z", "M9 19.5h6M12 15.5v4")
        "Mind" -> Bulb
        "Work" -> Briefcase
        "Money" -> Dollar
        "Travel" -> Plane
        "Social" -> Chat
        "Learn" -> Book
        "Wheels" -> icon("wheels", "M7 17.5a2 2 0 1 0 0 .1zM17 17.5a2 2 0 1 0 0 .1z", "M4 15v-3l2-4.5h12l2 4.5v3")
        else -> icon("life", "M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.9l-5.2 2.7 1-5.8L3.5 9.7l5.9-.9z")
    }
}
