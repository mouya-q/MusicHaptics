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
        assertTrue(script.contains("chmod 666"))
        assertFalse(script.contains("""\"$candidate"""))
    }

    @Test
    fun standardLsposedSchemaUsesModuleIdJoin() {
        val plan = LspScopeReader.buildScopeQuery(
            mapOf(
                "modules" to setOf("mid", "module_pkg_name", "apk_path"),
                "scope" to setOf("mid", "app_pkg_name", "user_id")
            ),
            "com.mouya.musichaptics"
        )

        assertTrue(plan?.sql?.contains("s.\"mid\" = m.\"mid\"") == true)
        assertTrue(plan?.sql?.contains("s.\"app_pkg_name\"") == true)
    }

    @Test
    fun schemaWithDirectModulePackageDoesNotRequireModuleId() {
        val plan = LspScopeReader.buildScopeQuery(
            mapOf("scope" to setOf("module_pkg_name", "app_pkg_name", "user_id")),
            "com.mouya.musichaptics"
        )

        assertTrue(plan?.sql?.contains("s.\"module_pkg_name\" = ?") == true)
        assertFalse(plan?.sql?.contains("JOIN") == true)
    }

    @Test
    fun schemaWithAlternateModuleIdUsesMatchingColumns() {
        val plan = LspScopeReader.buildScopeQuery(
            mapOf(
                "modules" to setOf("id", "package_name"),
                "scope" to setOf("module_id", "package_name", "user_id")
            ),
            "com.mouya.musichaptics"
        )

        assertTrue(plan?.sql?.contains("s.\"module_id\" = m.\"id\"") == true)
    }

    @Test
    fun unsupportedSchemaReturnsNoQuery() {
        val plan = LspScopeReader.buildScopeQuery(
            mapOf("scope" to setOf("package_name", "user_id")),
            "com.mouya.musichaptics"
        )

        assertFalse(plan != null)
    }

    @Test
    fun destinationPathIsShellEscaped() {
        val script = LspScopeReader.buildCopyScript("/tmp/cache'scope")

        assertTrue(script.contains("""'/tmp/cache'\''scope/modules_config.db'"""))
    }
}
