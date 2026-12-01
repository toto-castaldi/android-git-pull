package com.totocastaldi.android.gitpull.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

/** Project rules run by detekt in the quality gate. */
class GitPullRuleSetProvider : RuleSetProvider {
    override val ruleSetId: String = "gitpull"

    override fun instance(config: Config): RuleSet = RuleSet(ruleSetId, listOf(HardcodedComposeText(config)))
}
