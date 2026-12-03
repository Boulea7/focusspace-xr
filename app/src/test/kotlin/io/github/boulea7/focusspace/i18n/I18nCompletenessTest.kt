package io.github.boulea7.focusspace.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Locks the bilingual contract (SPEC §9):
 *  - the ZH and EN [FocusStrings] bundles expose exactly the same data-class
 *    property set (so a new key is added to both locales);
 *  - every plain `String` field is non-blank in both locales;
 *  - no main-source Kotlin file outside [FocusStrings.kt] contains a CJK
 *    character inside a string literal (comments / KDoc are allowed).
 */
class I18nCompletenessTest {

    @Test
    fun zhAndEnBundlesAreComplete() {
        // Both locales are instances of the same data class and are constructed with
        // every named key, so a missing/renamed key is a compile error. Here we lock
        // that every plain String field carries non-blank copy in both locales and
        // that the key count stays large (guards against accidental field deletion).
        val stringFieldCount = FocusStrings::class.java.declaredFields.count {
            it.type == String::class.java
        }
        assertTrue("expected a full bilingual table, was $stringFieldCount string keys", stringFieldCount >= 70)
        assertStringFieldsNonBlank(FocusStringsBank.ZH_CN, "ZH")
        assertStringFieldsNonBlank(FocusStringsBank.EN_US, "EN")
    }

    @Test
    fun localeBundlesResolve() {
        assertEquals(FocusStringsBank.ZH_CN, FocusStringsBank.forLocale(io.github.boulea7.focusspace.core.AppLanguage.ZH_CN))
        assertEquals(FocusStringsBank.EN_US, FocusStringsBank.forLocale(io.github.boulea7.focusspace.core.AppLanguage.EN_US))
    }

    @Test
    fun noUserVisibleCjkLiteralsOutsideStringsTable() {
        val kotlinRoot = locateMainKotlinRoot()
        val violations = mutableListOf<String>()
        kotlinRoot.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            if (file.name == "FocusStrings.kt") return@forEach
            val stripped = stripComments(file.readText(Charsets.UTF_8))
            STRING_LITERAL.findAll(stripped).forEach { match ->
                if (CJK.containsMatchIn(match.value)) {
                    violations += "${file.relativeTo(kotlinRoot)}: ${match.value.take(60)}"
                }
            }
        }
        assertTrue(
            "CJK string literals must live only in FocusStrings.kt; found:\n${violations.joinToString("\n")}",
            violations.isEmpty(),
        )
    }

    private fun assertStringFieldsNonBlank(bundle: FocusStrings, locale: String) {
        FocusStrings::class.java.declaredFields.forEach { field ->
            if (field.type != String::class.java) return@forEach
            field.isAccessible = true
            val value = field.get(bundle) as? String
            assertTrue("$locale field ${field.name} must be non-blank", !value.isNullOrBlank())
        }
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

    private companion object {
        val CJK = Regex("[\\u4e00-\\u9fff]")
        // Double-quoted Kotlin string literal (handles escaped quotes / backslashes).
        val STRING_LITERAL = Regex("\"(?:[^\"\\\\]|\\\\.)*\"")

        /** Remove block comments (incl. KDoc) and line comments while preserving newlines. */
        fun stripComments(source: String): String {
            val noBlock = BLOCK_COMMENT.replace(source) { match ->
                "\n".repeat(match.value.count { it == '\n' })
            }
            return LINE_COMMENT.replace(noBlock, "")
        }

        val BLOCK_COMMENT = Regex("/\\*[\\s\\S]*?\\*/")
        val LINE_COMMENT = Regex("(?m)//[^\n]*")
    }
}
