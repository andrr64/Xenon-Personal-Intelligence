package com.andreas.smartmoney.domain.assistant

import java.time.LocalDate

/** Salah satu pelanggaran skema pada sebuah [ToolCall]. */
data class CallViolation(val problem: Problem, val param: String)

/**
 * Memeriksa [ToolCall] terhadap [ToolSpec] sebelum kemampuan disentuh, apa pun resolver yang
 * menghasilkannya (aturan hari ini, model bahasa nanti). Tool tetap boleh memeriksa aturan bisnisnya sendiri.
 */
object ToolCallValidator {
    fun validate(spec: ToolSpec, call: ToolCall): CallViolation? {
        val known = spec.params.associateBy { it.name }
        call.args.keys.firstOrNull { it !in known }?.let { return CallViolation(Problem.INVALID_ARGUMENT, it) }

        for (param in spec.params) {
            val value = call.args[param.name]
            if (value == null) {
                if (param.required) {
                    val problem = if (param.type == ParamType.AMOUNT) Problem.AMOUNT_MISSING else Problem.MISSING_ARGUMENT
                    return CallViolation(problem, param.name)
                }
                continue
            }
            if (!isValid(param, value)) return CallViolation(Problem.INVALID_ARGUMENT, param.name)
        }
        return null
    }

    private fun isValid(param: ToolParam, value: String): Boolean = when (param.type) {
        ParamType.TEXT -> value.isNotBlank()
        ParamType.ENUM -> value in param.enumValues
        ParamType.AMOUNT -> value.toLongOrNull()?.let { it > 0 } == true
        ParamType.DATE -> runCatching { LocalDate.parse(value) }.isSuccess
        ParamType.INTEGER -> value.toIntOrNull()?.let { param.range == null || it in param.range } == true
    }
}
