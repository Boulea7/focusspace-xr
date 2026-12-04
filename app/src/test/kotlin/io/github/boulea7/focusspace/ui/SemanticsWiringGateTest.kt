package io.github.boulea7.focusspace.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Source-level accessibility gate for the wooden-fish A− / A+ scale buttons
 * (onboarding F10; SPEC §5.6 / §6: every clickable element exposes a
 * contentDescription / semantics).
 *
 * [FocusSquareButton]'s `label` parameter used to be accepted but never wired
 * into semantics, so TalkBack announced only the decorative glyph "A 减 / A 加".
 * The button now exposes `contentDescription = label`, and the glyph Texts clear
 * their own semantics so the merged node announces the localized
 * 缩小木鱼 / Shrink wooden fish (and 放大木鱼 / Enlarge wooden fish) plus the
 * Button role. Real TalkBack focus/announcement behaviour remains a device
 * walkthrough item; this gate locks the wiring that makes it possible.
 */
class SemanticsWiringGateTest {

    private val mainKotlinRoot: File = locateMainKotlinRoot()
    private val componentsSource: String =
        File(mainKotlinRoot, "io/github/boulea7/focusspace/ui/FocusComponents.kt").readText(Charsets.UTF_8)
    private val padSource: String =
        File(mainKotlinRoot, "io/github/boulea7/focusspace/ui/WoodfishPad.kt").readText(Charsets.UTF_8)

    @Test
    fun focusSquareButtonWiresLabelAsContentDescription() {
        val body = functionBody(componentsSource, "fun FocusSquareButton(")
        assertTrue(
            "FocusSquareButton must attach the caller label as contentDescription",
            body.contains(".semantics { contentDescription = label }"),
        )
        assertTrue(
            "FocusComponents must import androidx.compose.ui.semantics.contentDescription",
            componentsSource.contains("import androidx.compose.ui.semantics.contentDescription"),
        )
    }

    @Test
    fun woodfishScaleButtonsPassLocalizedDescriptionsAndSilenceGlyphs() {
        // The two production call sites pass the localized scale descriptions.
        assertTrue(
            "A− button must pass copy.fishScaleMinusDesc",
            padSource.contains("label = copy.fishScaleMinusDesc"),
        )
        assertTrue(
            "A+ button must pass copy.fishScalePlusDesc",
            padSource.contains("label = copy.fishScalePlusDesc"),
        )

        // Both pure-visual glyph Texts opt out of the accessibility tree so
        // the merged button node reads only the localized description.
        assertEquals(
            "both A− and A+ glyph Texts must clear their semantics",
            2,
            Regex("Modifier\\.clearAndSetSemantics \\{ \\}").findAll(padSource).count(),
        )
        assertTrue(
            "WoodfishPad must import clearAndSetSemantics",
            padSource.contains("import androidx.compose.ui.semantics.clearAndSetSemantics"),
        )
    }

    private fun locateMainKotlinRoot(): File {
        val candidates = listOf(
            File("src/main/kotlin"),
            File("../app/src/main/kotlin"),
            File(System.getProperty("user.dir"), "src/main/kotlin"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("Cannot locate app/src/main/kotlin from user.dir=${System.getProperty("user.dir")}")
    }

    /** Extracts the balanced-brace body of the first function whose signature starts with [signature]. */
    private fun functionBody(source: String, signature: String): String {
        val start = source.indexOf(signature)
        check(start >= 0) { "signature not found: $signature" }
        val braceStart = source.indexOf('{', start)
        check(braceStart >= 0) { "opening brace not found for $signature" }
        var depth = 0
        var i = braceStart
        while (i < source.length) {
            when (source[i]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return source.substring(braceStart, i + 1)
                }
            }
            i++
        }
        error("unbalanced braces for $signature")
    }
}
