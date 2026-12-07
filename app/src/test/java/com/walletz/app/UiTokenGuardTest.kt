package com.walletz.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Penjaga regresi token (task.md C5 & T11.1): warna dan ukuran font di ui/compose serta ukuran font
 * mentah di ui/hig (di luar HigTokens.kt) harus lewat token, bukan literal.
 */
class UiTokenGuardTest {

    private val composeLiteral = Regex("""Color\(0x|fontSize\s*=\s*\d""")
    private val fontSizeLiteral = Regex("""fontSize\s*=\s*\d""")

    @Test
    fun compose_hasNoColorOrFontSizeLiterals() {
        val dir = File("src/main/java/com/walletz/app/ui/compose")
        val files = dir.listFiles { f -> f.extension == "kt" }.orEmpty()
        assertTrue("folder ui/compose tidak ditemukan dari ${File(".").absolutePath}", files.isNotEmpty())
        val hits = files.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                if (composeLiteral.containsMatchIn(line)) "${f.name}:${i + 1}: ${line.trim()}" else null
            }
        }
        assertTrue("Literal di luar ui/theme:
" + hits.joinToString("
"), hits.isEmpty())
    }

    @Test
    fun hig_hasNoRawFontSizeLiteralsOutsideTokens() {
        val dir = File("src/main/java/com/walletz/app/ui/hig")
        val files = dir.listFiles { f -> f.extension == "kt" && f.name != "HigTokens.kt" }.orEmpty()
        assertTrue("folder ui/hig tidak ditemukan dari ${File(".").absolutePath}", files.isNotEmpty())
        val hits = files.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                if (fontSizeLiteral.containsMatchIn(line)) "${f.name}:${i + 1}: ${line.trim()}" else null
            }
        }
        assertTrue("Raw fontSize di luar HigTokens.kt:
" + hits.joinToString("
"), hits.isEmpty())
    }
}
