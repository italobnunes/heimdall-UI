package io.github.italobnunes.heimdall.core.model

/** Um app que pode ser aberto a partir do launcher. */
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    /** true se o app declara LEANBACK_LAUNCHER (app feito para TV). */
    val isTvApp: Boolean,
) {
    /** Chave estável para persistência (pacote/atividade). */
    val key: String get() = "$packageName/$activityName"
}
