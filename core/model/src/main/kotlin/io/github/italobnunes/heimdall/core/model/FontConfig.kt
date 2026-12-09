package io.github.italobnunes.heimdall.core.model

import kotlinx.serialization.Serializable

/**
 * Fontes do launcher: uma fonte para toda a interface e um estilo próprio
 * para cada texto da tela inicial.
 *
 * Fontes são referenciadas por id: "system:<nome>" (fontes do Android)
 * ou "file:<arquivo>" (TTF/OTF importado para a pasta privada do app).
 */
@Serializable
data class FontConfig(
    /** Fonte dos menus, ajustes e de todo texto sem estilo próprio. */
    val uiFont: String = SYSTEM_DEFAULT,
    /** Tamanho de todos os textos (1.0 = padrão). */
    val uiScale: Float = 1f,
    val clock: TextStyleSpec = TextStyleSpec(),
    val date: TextStyleSpec = TextStyleSpec(),
    val categoryTitle: TextStyleSpec = TextStyleSpec(),
    val cardLabel: TextStyleSpec = TextStyleSpec(),
) {
    operator fun get(element: TextElement): TextStyleSpec = when (element) {
        TextElement.CLOCK -> clock
        TextElement.DATE -> date
        TextElement.CATEGORY_TITLE -> categoryTitle
        TextElement.CARD_LABEL -> cardLabel
    }

    fun with(element: TextElement, spec: TextStyleSpec): FontConfig = when (element) {
        TextElement.CLOCK -> copy(clock = spec)
        TextElement.DATE -> copy(date = spec)
        TextElement.CATEGORY_TITLE -> copy(categoryTitle = spec)
        TextElement.CARD_LABEL -> copy(cardLabel = spec)
    }

    /** Todas as fontes em uso (para carregar antes de desenhar). */
    fun fontIds(): Set<String> = buildSet {
        add(uiFont)
        TextElement.entries.forEach { element -> get(element).font?.let(::add) }
    }

    /** Remove as referências a uma fonte excluída (os textos voltam ao padrão). */
    fun withoutFont(id: String): FontConfig {
        var result = if (uiFont == id) copy(uiFont = SYSTEM_DEFAULT) else this
        TextElement.entries.forEach { element ->
            val spec = result[element]
            if (spec.font == id) result = result.with(element, spec.copy(font = null))
        }
        return result
    }

    companion object {
        const val SYSTEM_DEFAULT = "system:default"
        const val FILE_PREFIX = "file:"
    }
}

/** Textos da tela inicial que têm estilo próprio. */
@Serializable
enum class TextElement(val label: String) {
    CLOCK("Relógio"),
    DATE("Data"),
    CATEGORY_TITLE("Títulos das categorias"),
    CARD_LABEL("Nomes dos apps"),
}

/** Estilo de um texto. Os valores padrão reproduzem a aparência original. */
@Serializable
data class TextStyleSpec(
    /** null = usa a fonte da interface. */
    val font: String? = null,
    /** Multiplica o tamanho padrão do elemento. */
    val scale: Float = 1f,
    val weight: FontWeightChoice = FontWeightChoice.DEFAULT,
    val italic: Boolean = false,
    /** Cor ARGB; null = cor padrão (branco). */
    val color: Long? = null,
    val shadow: TextShadow = TextShadow.SOFT,
    /** Espaçamento extra entre letras, em em (fração do tamanho da fonte). */
    val letterSpacing: Float = 0f,
    val uppercase: Boolean = false,
) {
    val isDefault: Boolean get() = this == TextStyleSpec()
}

@Serializable
enum class FontWeightChoice(val label: String, val value: Int?) {
    DEFAULT("Padrão", null),
    LIGHT("Fino", 300),
    NORMAL("Normal", 400),
    MEDIUM("Médio", 500),
    BOLD("Negrito", 700),
    BLACK("Extra-negrito", 900),
}

@Serializable
enum class TextShadow(val label: String) { NONE("Nenhuma"), SOFT("Suave"), STRONG("Forte") }
