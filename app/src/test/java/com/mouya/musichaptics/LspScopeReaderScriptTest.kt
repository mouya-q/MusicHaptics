package com.mouya.musichaptics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LspScopeReaderScriptTest {
    @Test
    fun databasePathsUseShellQuotesInsteadOfLiteralQuoteCharacters() {
        val script = LspScopeReader.buildCopyScript("/data/user/0/com.mouya.musichaptics/cache/lspd")

        assertTrue(script.contains("""if [ -s "$candidate/modules_config.db" ]; then"""))
        assertTrue(script.contains("""cat "$source_file" > "$target_file""""))
        assertTrue(script.contains("chmod 644"))
        assertFalse(script.contains("""\\"$candidate"""))
    }

    @Test
    fun destinationPathIsShellEscaped() {
        val script = LspScopeReader.buildCopyScript("/tmp/cache'scope")

        assertTrue(script.contains("""'/tmp/cache'\\''scope/modules_config.db'"""))
    }
}
