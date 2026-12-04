package io.github.boulea7.focusspace.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Source-level gates for the W1 first-screen chrome / break-ring merge
 * (glass P1-3/P1-4/P1-2/P2-8/P2-11/P2-16, interaction #18 CE-010).
 *
 * Like [io.github.boulea7.focusspace.i18n.I18nCompletenessTest], these walk the
 * real main sources instead of rendering Compose; they lock the structural
 * fixes that the screenshot frames cannot assert by themselves:
 *  - BottomControlBar no longer renders the READY-state disabled ghost「结束」
 *    button (`enabled = false` + empty onClick); the primary CTA takes the full
 *    row and the rail gap uses the 24 dp destructive spacing;
 *  - OverlayScrim carries `Role.Button` (spatial-lint CE-010);
 *  - the top-bar language switch is a GlassInput / AccentPressed chrome button
 *    and the stats-open dot announces `statsOpenBadgeDesc`;
 *  - the W1 scroll fade is the strengthened 40 dp three-stop gradient shared
 *    from FocusComponents;
 *  - the break round label moved out of the breathing ring into the break row;
 *  - the test-only FISH_CONTROLS framing composes the tuning rows so its anchor
 *    is not a no-op.
 */
class FocusDeskChromeGateTest {

    private val mainKotlinRoot: File = locateMainKotlinRoot()
    private val deskSource: String =
        File(mainKotlinRoot, "io/github/boulea7/focusspace/ui/FocusDesk.kt").readText(Charsets.UTF_8)
    private val ringSource: String =
        File(mainKotlinRoot, "io/github/boulea7/focusspace/ui/TimerRing.kt").readText(Charsets.UTF_8)
    private val componentsSource: String =
        File(mainKotlinRoot, "io/github/boulea7/focusspace/ui/FocusComponents.kt").readText(Charsets.UTF_8)

    @Test
    fun bottomControlBarHasNoDisabledGhostEndButton() {
        val body = functionBody(deskSource, "private fun BottomControlBar(")
        assertFalse(
            "BottomControlBar must not keep an enabled=false end-button branch",
            body.contains("enabled = false"),
        )
        assertFalse(
            "the READY ghost button had an empty onClick; it must be removed",
            body.contains("onClick = { }"),
        )
        assertTrue(body.contains("val showSecondary"))
        assertTrue(body.contains("Arrangement.spacedBy(FocusTokens.DestructiveGap)"))
        assertTrue(body.contains("Modifier.weight(if (showSecondary) 2f else 1f)"))
        // The two real rails remain: end (focus active) and skip (break).
        assertTrue(body.contains("controller.requestEndConfirm()"))
        assertTrue(body.contains("controller.skipBreak()"))
    }

    @Test
    fun overlayScrimExposesButtonRole() {
        val body = functionBody(deskSource, "private fun OverlayScrim(")
        assertTrue("OverlayScrim clickable must declare Role.Button (CE-010)", body.contains("Role.Button"))
        assertTrue(
            "FocusDesk must import androidx.compose.ui.semantics.Role",
            deskSource.contains("import androidx.compose.ui.semantics.Role"),
        )
    }

    @Test
    fun topBarLanguageButtonIsGlassAndStatsDotIsAnnounced() {
        val topBar = functionBody(deskSource, "private fun TopBar(")
        // The language switch no longer uses the solid Accent fill / white ink.
        assertFalse(topBar.contains("containerColor = FocusTokens.Accent,"))
        assertFalse(topBar.contains("color = FocusTokens.TextOnAccent"))
        assertTrue(topBar.contains("containerColor = FocusTokens.GlassInput"))
        assertTrue(topBar.contains("contentColor = FocusTokens.AccentPressed"))
        assertTrue(topBar.contains("color = FocusTokens.AccentPressed"))
        // The green stats-open dot is wired to the previously dead badge desc.
        assertTrue(deskSource.contains(".semantics { contentDescription = copy.statsOpenBadgeDesc }"))
    }

    @Test
    fun w1FadeIsStrengthenedTo40DpThreeStopGradient() {
        assertTrue(deskSource.contains("private const val SCROLL_FADE_HEIGHT_DP = 40"))
        val fade = functionBody(componentsSource, "fun ScrollBottomFade(")
        assertTrue(fade.contains("0.55f to FocusTokens.SolidSurface.copy(alpha = 0.55f)"))
        assertTrue(fade.contains("1f to FocusTokens.SolidSurface"))
    }

    @Test
    fun breakRoundLabelMovesOutOfBreathingRing() {
        val ring = functionBody(ringSource, "fun TimerRing(")
        // Softer breathing inner ring multiplier.
        assertTrue(ringSource.contains("(0.22f + 0.33f * glowAlpha)"))
        // Quieter phase line: middle size/weight/color and the "·" separator.
        // Build the expected source literal with ${'$'} so the test's own string
        // template does not interpolate the TimerRing template variables.
        val phaseLineLiteral = "\"${'$'}phaseText · ${'$'}{breath.phaseCountdownSeconds}\""
        assertTrue(ringSource.contains(phaseLineLiteral))
        assertTrue(ring.contains("fontSize = FocusTokens.MetaSize"))
        assertFalse(ringSource.contains("fontSize = phaseSize"))
        // The round label is only rendered in the ring when no breath frame.
        assertTrue(ringSource.contains("if (breath == null) {"))
        // The break title row in FocusDesk carries the moved, end-aligned round.
        val timerSection = functionBody(deskSource, "private fun TimerSection(")
        assertTrue(timerSection.contains("copy.roundLabel(state.frame.roundIndex, settings.roundsBeforeLong)"))
        assertTrue(timerSection.contains("textAlign = TextAlign.End"))
        assertTrue(deskSource.contains("import androidx.compose.ui.text.style.TextAlign"))
    }

    @Test
    fun wideFishHeroComposesCompactTuningRowsAndKeepsControlsAnchor() {
        // Interaction 问题 3/4 + glass P2-15: the production wide right-column
        // WoodfishPad must carry the three-timbre segmented row and the scale
        // row in compact mode (the store fish-controls frame must match the
        // head path), instead of hiding the whole tuning block unless the
        // FISH_CONTROLS test anchor is requested.
        val wideCall = functionBody(deskSource, "if (wide) {")
        assertTrue(
            "wide WoodfishPad call must always compose the tuning block",
            wideCall.contains("showTuningControls = true"),
        )
        assertTrue(
            "wide WoodfishPad call must use compactTuning = true",
            wideCall.contains("compactTuning = true"),
        )
        // The FISH_CONTROLS anchor still re-mounts on the timbre row.
        assertTrue(
            deskSource.contains(
                "controlsAnchorModifier = if (anchorSection == DeskScrollAnchor.FISH_CONTROLS)",
            ),
        )
        // WoodfishPad itself owns the compact typography switch.
        val padSource = File(mainKotlinRoot, "io/github/boulea7/focusspace/ui/WoodfishPad.kt")
            .readText(Charsets.UTF_8)
        assertTrue(padSource.contains("compactTuning: Boolean = false"))
        assertTrue(padSource.contains("fontSize = if (compactTuning) FocusTokens.CaptionSize else FocusTokens.MetaSize"))
    }

    @Test
    fun rootKeyMapDelegatesToTestedRouterAndCyclesTimbreWithT() {
        // ITEM 4: the root onKeyEvent is now a thin mapping over the pure
        // routeDeskKey (covered by DeskKeyRoutingTest). The modal flag must
        // include the demo-seed confirm card added in 73c6a9b, and T still
        // cycles WoodfishTimbre via the tested nextTimbre pure function.
        assertTrue(deskSource.contains("routeDeskKey(native.keyCode, modalOpen)"))
        assertTrue(deskSource.contains("state.demoSeedConfirmOpen"))
        assertTrue(deskSource.contains("DeskKeyIntent.CYCLE_TIMBRE"))
        assertTrue(
            "the T branch must keep the nextTimbre controller call",
            deskSource.contains("controller.setTimbre(nextTimbre(state.settings.woodfishTimbre))"),
        )
        val routingSource = File(mainKotlinRoot, "io/github/boulea7/focusspace/ui/DeskKeyRouting.kt")
            .readText(Charsets.UTF_8)
        assertTrue(
            "router must map T to CYCLE_TIMBRE",
            routingSource.contains("AndroidKeyEvent.KEYCODE_T -> DeskKeyIntent.CYCLE_TIMBRE"),
        )
        assertTrue(
            "router must sleep every shortcut while modalOpen",
            routingSource.contains("if (modalOpen) return DeskKeyIntent.NONE"),
        )
        assertTrue(
            "Esc must stay BACK before the modal guard",
            routingSource.contains("keyCode == AndroidKeyEvent.KEYCODE_ESCAPE) return DeskKeyIntent.BACK"),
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
