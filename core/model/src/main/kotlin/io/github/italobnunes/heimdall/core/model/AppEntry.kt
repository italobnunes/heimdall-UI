package io.github.italobnunes.heimdall.core.model

/** Um app (ou uma entrada de vídeo, como HDMI) que pode ser aberto a partir do launcher. */
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    /** true se o app declara LEANBACK_LAUNCHER (app feito para TV). */
    val isTvApp: Boolean,
    /** Id da entrada de TV (HDMI/AV) quando este card é uma entrada, e não um app. */
    val inputId: String? = null,
) {
    val isInput: Boolean get() = inputId != null

    /** Chave estável para persistência (pacote/atividade, ou o id da entrada). */
    val key: String get() = inputId?.let { "input:$it" } ?: "$packageName/$activityName"
}
