package io.github.italobnunes.heimdall.core.model

import kotlinx.serialization.Serializable

/**
 * Toda a configuração do launcher, salva como JSON.
 * Novos campos devem ter valor padrão, para que configurações antigas continuem válidas.
 */
@Serializable
data class LauncherConfig(
    val version: Int = CURRENT_VERSION,
    /** false até a primeira carga de apps preencher a categoria Favoritos. */
    val seeded: Boolean = false,
    val categories: List<Category> = Category.defaults(),
    val hiddenApps: Set<String> = emptySet(),
    /** Nome personalizado por app (chave = AppEntry.key). */
    val customLabels: Map<String, String> = emptyMap(),
    val usage: Map<String, AppUsage> = emptyMap(),
    val wallpaper: WallpaperConfig = WallpaperConfig(),
    val cards: CardStyle = CardStyle(),
    /** Personalização de cada card (chave = AppEntry.key). */
    val cardOverrides: Map<String, CardOverride> = emptyMap(),
    val clock: ClockConfig = ClockConfig(),
    val fonts: FontConfig = FontConfig(),
    val homeKey: HomeKeyConfig = HomeKeyConfig(),
    /** Categoria focada ao abrir e ao apertar Home; null = a primeira. */
    val startCategoryId: String? = null,
    /** Minutos sem uso até atenuar a tela (proteção contra burn-in); 0 = desligado. */
    val idleDimMinutes: Int = 0,
    val backup: BackupConfig = BackupConfig(),
    val parental: ParentalConfig = ParentalConfig(),
) {
    companion object {
        /** 2: categoria "Entradas". 3: nomes padrão das categorias traduzidos (nome vazio). */
        const val CURRENT_VERSION = 3
    }
}

/**
 * Controle parental. O PIN é guardado só como hash (SHA-256 com sal).
 * Vale dentro do Heimdall: não impede abrir apps por outros caminhos do sistema.
 */
@Serializable
data class ParentalConfig(
    val pinHash: String? = null,
    val pinSalt: String? = null,
    /** Apps e entradas que pedem o PIN (chaves de AppEntry). */
    val lockedApps: Set<String> = emptySet(),
    /** Pedir o PIN para abrir os ajustes e o menu dos cards. */
    val lockSettings: Boolean = false,
    /** Se ligado, os apps só ficam bloqueados entre [fromHour] e [toHour]. */
    val scheduleEnabled: Boolean = false,
    val fromHour: Int = 20,
    val toHour: Int = 7,
) {
    val hasPin: Boolean get() = pinHash != null

    /** Os apps bloqueados pedem PIN nesta hora do dia? */
    fun appsLockedAt(hour: Int): Boolean = when {
        !scheduleEnabled -> true
        fromHour == toHour -> true
        fromHour < toHour -> hour in fromHour until toHour
        else -> hour >= fromHour || hour < toHour // atravessa a meia-noite
    }
}

@Serializable
data class BackupConfig(
    /** Backup automático diário na pasta Heimdall da memória da TV. */
    val auto: Boolean = false,
    val lastAuto: Long = 0,
)

@Serializable
data class Category(
    val id: String,
    val name: String,
    val type: CategoryType,
    /** Só usado em categorias CUSTOM: ordem manual dos apps. */
    val appKeys: List<String> = emptyList(),
    val sort: CategorySort = CategorySort.DEFAULT,
    val layout: CategoryLayout = CategoryLayout.ROW,
    /** Máximo de apps exibidos; 0 = sem limite. */
    val maxItems: Int = 0,
    /** Grade: máximo de linhas; 0 = sem limite. */
    val maxRows: Int = 0,
) {
    companion object {
        const val FAVORITES_ID = "favorites"

        /** Nome vazio = nome padrão no idioma da TV (ver displayName no app). */
        fun defaults() = listOf(
            Category(FAVORITES_ID, "", CategoryType.CUSTOM),
            Category("recent", "", CategoryType.RECENT),
            Category("tv", "", CategoryType.TV_APPS),
            // Só aparece em TVs com entradas (HDMI/AV); some sozinha no Mi Stick.
            Category("inputs", "", CategoryType.INPUTS),
            Category("all", "", CategoryType.ALL_APPS),
        )

        /** Nomes padrão das versões anteriores (em português), trocados por "" na migração v3. */
        val LEGACY_DEFAULT_NAMES = setOf(
            "Favoritos", "Recentes", "Mais usados", "Apps de TV", "Todos os apps", "Entradas", "Entradas (HDMI/AV)",
        )
    }
}

@Serializable
enum class CategoryType {
    CUSTOM,
    RECENT,
    MOST_USED,
    TV_APPS,
    ALL_APPS,
    INPUTS,
}

@Serializable
enum class CategorySort {
    /** Manual nas personalizadas; a ordem natural nas automáticas. */
    DEFAULT,
    NAME,
    RECENT,
    MOST_USED,
    RANDOM,
}

@Serializable
enum class CategoryLayout { ROW, GRID }

@Serializable
data class AppUsage(val launchCount: Int = 0, val lastLaunched: Long = 0)

@Serializable
data class WallpaperConfig(
    val type: WallpaperType = WallpaperType.GRADIENT,
    /** Cor ARGB para COLOR; índice do degradê para GRADIENT. */
    val color: Long = 0xFF0B1020,
    val gradientIndex: Int = 0,
    /** Caminho da cópia local da imagem (dentro do armazenamento do app). */
    val imagePath: String? = null,
    /** Pasta lida no lugar para o slideshow (interno ou pendrive). */
    val folderPath: String? = null,
    val slideshowIntervalSec: Int = 300,
    val slideshowOrder: SlideshowOrder = SlideshowOrder.SHUFFLE,
    val transition: WallpaperTransition = WallpaperTransition.FADE,
    val scaleMode: WallpaperScale = WallpaperScale.CROP,
    /** Escurecimento sobre o wallpaper, 0.0 a 0.9. */
    val dim: Float = 0.35f,
    /** 0.0 = preto e branco, 1.0 = cores originais. */
    val saturation: Float = 1f,
    val blur: Boolean = false,
)

@Serializable
enum class WallpaperType {
    COLOR,
    GRADIENT,
    IMAGE,
    SLIDESHOW,
}

@Serializable
enum class SlideshowOrder { SHUFFLE, NAME }

@Serializable
enum class WallpaperTransition { FADE, NONE }

@Serializable
enum class WallpaperScale { CROP, FIT, STRETCH }

@Serializable
data class CardStyle(
    val shape: CardShape = CardShape.BANNER,
    val size: CardSize = CardSize.MEDIUM,
    val cornerRadius: Int = 12,
    val labelMode: LabelMode = LabelMode.FOCUSED,
    /** Pacote de ícones aplicado a todos os apps (nome do pacote), ou null. */
    val iconPack: String? = null,
    /** Como um ícone quadrado aparece num card 16:9. */
    val iconInBanner: IconInBanner = IconInBanner.ICON_AND_NAME,
    val background: CardBackground = CardBackground.DEFAULT,
    /** Espaço entre os cards, em dp. */
    val spacing: Int = 22,
    /** Opacidade do fundo do card, 0.0 a 1.0. */
    val opacity: Float = 1f,
    /** Zoom do card focado (1.0 = sem zoom). */
    val focusScale: Float = 1.1f,
    val focusBorder: Boolean = true,
    val focusGlow: Boolean = false,
)

@Serializable
enum class CardShape { BANNER, ICON }

@Serializable
enum class IconInBanner {
    ICON_AND_NAME,
    CENTER,
    FILL,
}

@Serializable
enum class CardBackground { DEFAULT, DYNAMIC }

/** Personalização de um card. Campos nulos usam o estilo global. */
@Serializable
data class CardOverride(
    /** Cópia local da imagem escolhida (PNG, JPG, WebP). */
    val imagePath: String? = null,
    /** Ícone escolhido num pacote de ícones. */
    val packIcon: PackIcon? = null,
    /** Formato só deste card (mistura banners e ícones na mesma fileira). */
    val shape: CardShape? = null,
) {
    val isEmpty: Boolean get() = imagePath == null && packIcon == null && shape == null
}

@Serializable
data class PackIcon(val pack: String, val drawable: String)

@Serializable
enum class CardSize { SMALL, MEDIUM, LARGE }

@Serializable
enum class LabelMode { ALWAYS, FOCUSED, NEVER }

@Serializable
data class ClockConfig(
    val format: ClockFormat = ClockFormat.SYSTEM,
    val showDate: Boolean = true,
)

@Serializable
enum class ClockFormat { SYSTEM, H24, H12 }

@Serializable
data class HomeKeyConfig(
    /** Interceptar a tecla Home pelo serviço de acessibilidade. */
    val interceptKey: Boolean = true,
    /** Reabrir o Heimdall quando o launcher de fábrica aparecer. */
    val replaceStockLauncher: Boolean = true,
    /** Abrir o Heimdall ao ligar a TV e ao sair do standby. */
    val openOnWake: Boolean = true,
)
