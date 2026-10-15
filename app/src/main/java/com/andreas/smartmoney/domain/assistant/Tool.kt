package com.andreas.smartmoney.domain.assistant

import com.andreas.smartmoney.core.result.UserMsg

/**
 * Satu kemampuan asisten. Hanya berisi apa yang dilakukan, tidak tahu cara mengenalinya dari kalimat
 * (itu urusan [com.andreas.smartmoney.domain.assistant.understanding.IntentResolver]).
 *
 * Dua jenis ini sengaja dipisah di tingkat tipe: [QueryTool] tidak punya cara untuk menulis, dan
 * [ActionTool] tidak punya jalan ke eksekusi selain lewat [Assistant.confirm].
 */
sealed interface Tool {
    val spec: ToolSpec
}

/** Kemampuan baca-saja ([Risk.READ]): dijawab langsung. */
interface QueryTool : Tool {
    suspend fun query(call: ToolCall, ctx: AssistantContext): ToolReply
}

/** Kemampuan yang mengubah data ([Risk.WRITE] atau [Risk.DESTRUCTIVE]): disiapkan dulu, dijalankan setelah disetujui. */
interface ActionTool : Tool {
    /** Memeriksa dan menerjemahkan argumen menjadi ringkasan. Tidak boleh menulis apa pun. */
    suspend fun prepare(call: ToolCall, ctx: AssistantContext): PrepareResult

    /** Menjalankan. Hanya dipanggil oleh [Assistant.confirm]. Data dibaca ulang dari [ctx] yang baru. */
    suspend fun commit(call: ToolCall, ctx: AssistantContext): ToolReply
}

sealed interface PrepareResult {
    data class Ready(val preview: ToolPreview) : PrepareResult
    data class Invalid(val problem: Problem, val detail: UserMsg? = null) : PrepareResult
}

/** Daftar kemampuan. Nama harus unik dan jenis tool harus cocok dengan [Risk]-nya. */
class ToolRegistry(tools: List<Tool>) {
    val tools: List<Tool> = tools.toList()

    init {
        val names = this.tools.map { it.spec.name }
        require(names.size == names.toSet().size) { "Nama tool harus unik: $names" }
        for (tool in this.tools) {
            val spec = tool.spec
            require(NAME_PATTERN.matches(spec.name)) { "Nama tool harus snake_case: ${spec.name}" }
            when (tool) {
                is QueryTool -> require(spec.risk == Risk.READ) { "QueryTool harus Risk.READ: ${spec.name}" }
                is ActionTool -> require(spec.risk != Risk.READ) { "ActionTool tidak boleh Risk.READ: ${spec.name}" }
            }
        }
    }

    val specs: List<ToolSpec> get() = tools.map { it.spec }

    fun find(name: String): Tool? = tools.firstOrNull { it.spec.name == name }

    private companion object {
        val NAME_PATTERN = Regex("[a-z][a-z0-9_]*")
    }
}
