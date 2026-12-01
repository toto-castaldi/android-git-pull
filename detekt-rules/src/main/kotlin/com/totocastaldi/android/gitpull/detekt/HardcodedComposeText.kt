package com.totocastaldi.android.gitpull.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtLiteralStringTemplateEntry
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.KtValueArgument

/**
 * A user-facing text written in the Kotlin code instead of a string resource (REQ-NFR-002): a string literal
 * with letters passed as the text of `Text`, `BasicText` or `showSnackbar`, as the message of `Toast.makeText`
 * or to a `text`, `label`, `placeholder`, `title`, `contentDescription` or `message` argument of any call.
 * Literals without letters (symbols, templates of values such as `"$a · $b"`) are allowed.
 */
class HardcodedComposeText(config: Config = Config.empty) : Rule(config) {
    override val issue = Issue(
        id = javaClass.simpleName,
        severity = Severity.Defect,
        description = "User-facing texts come from string resources (REQ-NFR-002), never from literals.",
        debt = Debt.FIVE_MINS
    )

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val positional = expression.valueArguments.filter { it.getArgumentName() == null }
        val textArgument = when (expression.calleeExpression?.text) {
            in TEXT_CALLS -> positional.firstOrNull()
            MAKE_TEXT -> positional.getOrNull(1)
            else -> null
        }
        val named = expression.valueArguments.filter { it.getArgumentName()?.asName?.asString() in TEXT_ARGUMENTS }
        (listOfNotNull(textArgument) + named).filter(::isTextLiteral).forEach { argument ->
            report(
                CodeSmell(
                    issue,
                    Entity.from(argument),
                    "Text written in the code: ${argument.getArgumentExpression()?.text}. Use a string resource."
                )
            )
        }
    }

    private fun isTextLiteral(argument: KtValueArgument): Boolean {
        val literal = argument.getArgumentExpression() as? KtStringTemplateExpression ?: return false
        return literal.entries
            .filterIsInstance<KtLiteralStringTemplateEntry>()
            .any { entry -> entry.text.any(Char::isLetter) }
    }

    private companion object {
        val TEXT_CALLS = setOf("Text", "BasicText", "showSnackbar")
        const val MAKE_TEXT = "makeText"
        val TEXT_ARGUMENTS = setOf("text", "label", "placeholder", "title", "contentDescription", "message")
    }
}
