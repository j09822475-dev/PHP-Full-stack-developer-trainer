package com.phptrainer.app.ui.stories

import com.phptrainer.app.R
import com.phptrainer.app.data.star.Competency
import com.phptrainer.app.data.star.StarHint

fun Competency.labelRes(): Int = when (this) {
    Competency.OWNERSHIP -> R.string.comp_ownership
    Competency.CONFLICT -> R.string.comp_conflict
    Competency.MENTORING -> R.string.comp_mentoring
    Competency.FAILURE -> R.string.comp_failure
    Competency.DEADLINE -> R.string.comp_deadline
    Competency.INFLUENCE -> R.string.comp_influence
    Competency.STAKEHOLDERS -> R.string.comp_stakeholders
    Competency.TECH_DECISION -> R.string.comp_tech_decision
    Competency.LEGACY -> R.string.comp_legacy
    Competency.PROCESS -> R.string.comp_process
    Competency.REMOTE -> R.string.comp_remote
}

fun StarHint.labelRes(): Int = when (this) {
    StarHint.MISSING_SITUATION -> R.string.hint_missing_situation
    StarHint.MISSING_TASK -> R.string.hint_missing_task
    StarHint.MISSING_ACTION -> R.string.hint_missing_action
    StarHint.MISSING_RESULT -> R.string.hint_missing_result
    StarHint.RESULT_NOT_MEASURABLE -> R.string.hint_result_not_measurable
    StarHint.TOO_MUCH_WE -> R.string.hint_too_much_we
    StarHint.TOO_MUCH_CONTEXT -> R.string.hint_too_much_context
    StarHint.TOO_SHORT -> R.string.hint_too_short
    StarHint.TOO_LONG -> R.string.hint_too_long
    StarHint.NO_COMPETENCY -> R.string.hint_no_competency
}
