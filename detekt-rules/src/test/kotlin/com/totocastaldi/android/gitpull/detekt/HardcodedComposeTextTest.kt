package com.totocastaldi.android.gitpull.detekt

import io.gitlab.arturbosch.detekt.test.lint
import org.junit.Assert.assertEquals
import org.junit.Test

class HardcodedComposeTextTest {
    private val rule = HardcodedComposeText()

    @Test
    fun reportsLiteralsPassedToComposeTexts() {
        val code = """
            @Composable
            fun Screen(snackbar: SnackbarHostState) {
                Text("Hello")
                Text(text = "Repositories", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(value = url, onValueChange = {}, label = { Text(stringResource(R.string.url)) })
                Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                LaunchedEffect(Unit) { snackbar.showSnackbar("Pull failed") }
            }
        """.trimIndent()

        val findings = rule.lint(code)

        assertEquals(listOf(3, 4, 6, 7), findings.map { it.location.source.line })
    }

    @Test
    fun allowsStringResourcesAndLiteralsWithoutLetters() {
        val code = """
            @Composable
            fun Row(count: Int, total: Int) {
                Text(stringResource(R.string.app_name))
                Text("${'$'}count · ${'$'}total")
                Text(" - ")
                Box(modifier = Modifier.testTag("list"))
            }
        """.trimIndent()

        assertEquals(emptyList<Int>(), rule.lint(code).map { it.location.source.line })
    }

    @Test
    fun reportsTheToastMessage() {
        val code = """
            fun notify(context: Context) {
                Toast.makeText(context, "Done", Toast.LENGTH_SHORT).show()
            }
        """.trimIndent()

        assertEquals(1, rule.lint(code).size)
    }
}
