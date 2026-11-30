package app.phonehome

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import app.phonehome.ui.Themes
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG contrast for every theme: text, muted text, small accent text and button text. */
class ThemeContrastTest {
    private fun ratio(a: Color, b: Color): Double {
        val l1 = a.luminance() + 0.05
        val l2 = b.luminance() + 0.05
        return maxOf(l1, l2) / minOf(l1, l2)
    }

    @Test fun everyThemeIsReadable() {
        val problems = mutableListOf<String>()
        Themes.all.forEach { t ->
            fun check(what: String, fg: Color, bg: Color, min: Double) {
                val r = ratio(fg.compositeOver(bg), bg)
                if (r < min) problems += "${t.id} $what %.2f < $min".format(r)
            }
            listOf(t.slate, t.slateDeep).forEach { bg ->
                check("text", t.text, bg, 7.0)
                check("muted", t.muted, bg, 4.5)
                check("accentLight", t.accentLight, bg, 3.0)
            }
            check("onAccent/accent", t.onAccent, t.accent, 3.0)
            if (t.gradientAccent) check("onAccent/accentLight", t.onAccent, t.accentLight, 3.0)
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
        assertTrue(Themes.all.map { it.id }.toSet().size == Themes.all.size)
    }
}
