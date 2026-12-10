package io.github.italobnunes.heimdall.core.model

/** Um item de "Ver a seguir" publicado por um app no sistema (TvContract.WatchNextPrograms). */
data class WatchNextProgram(
    val id: Long,
    val packageName: String,
    val title: String,
    /** Ex.: "T2:E5 · Nome do episódio". */
    val subtitle: String?,
    /** Miniatura 16:9 (ou o pôster, se o app não enviar miniatura): content:// ou https://. */
    val imageUri: String?,
    /** Intent (formato intent:) que abre o conteúdo direto no app. */
    val intentUri: String?,
    /** 0..1, ou null se o app não informa o progresso. */
    val progress: Float?,
    val type: WatchNextType,
    val lastEngagement: Long,
)

enum class WatchNextType { CONTINUE, NEXT, NEW, WATCHLIST }
