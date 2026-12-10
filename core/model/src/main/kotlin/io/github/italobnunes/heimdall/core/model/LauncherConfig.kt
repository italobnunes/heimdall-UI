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
        /**
         * 2: categoria "Entradas". 3: nomes padrão das categorias traduzidos (nome vazio).
         * 4: fileira "Ver a seguir" e nova ordem (Favoritos, Apps de TV, Ver a seguir…).
         * 5: fileira "Configuração" (atalhos) e "Todos os apps" oculta (virou um atalho).
         * 6: fileira "Aplicativos" (instalar APK).
         * 7: fileiras "Sistema" (acessibilidade) e "Sobre".
         */
        const val CURRENT_VERSION = 7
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
    /**
     * CUSTOM: os apps da categoria, na ordem manual.
     * Apps de TV, Todos os apps e Entradas: ordem manual (apps fora da lista vêm depois, por nome).
     */
    val appKeys: List<String> = emptyList(),
    val sort: CategorySort = CategorySort.DEFAULT,
    val layout: CategoryLayout = CategoryLayout.ROW,
    /** Máximo de apps exibidos; 0 = sem limite. */
    val maxItems: Int = 0,
    /** Grade: máximo de linhas; 0 = sem limite. */
    val maxRows: Int = 0,
    /** Oculta na tela inicial (continua nos ajustes, com suas configurações). */
    val hidden: Boolean = false,
) {
    companion object {
        const val FAVORITES_ID = "favorites"
        const val TV_APPS_ID = "tv"
        const val WATCH_NEXT_ID = "watch_next"
        const val SHORTCUTS_ID = "shortcuts"
        const val APP_TOOLS_ID = "app_tools"
        const val SYSTEM_ID = "system"
        const val ABOUT_ID = "about"

        /** Nome vazio = nome padrão no idioma da TV (ver displayName no app). */
        fun defaults() = listOf(
            Category(FAVORITES_ID, "", CategoryType.CUSTOM),
            Category(TV_APPS_ID, "", CategoryType.TV_APPS),
            Category(WATCH_NEXT_ID, "", CategoryType.WATCH_NEXT),
            Category(SHORTCUTS_ID, "", CategoryType.SHORTCUTS),
            Category(APP_TOOLS_ID, "", CategoryType.APP_TOOLS),
            Category(SYSTEM_ID, "", CategoryType.SYSTEM),
            Category("recent", "", CategoryType.RECENT),
            // Só aparece em TVs com entradas (HDMI/AV); some sozinha no Mi Stick.
            Category("inputs", "", CategoryType.INPUTS),
            // Oculta: os apps todos ficam no atalho "Todos os aplicativos" da fileira Configuração.
            Category("all", "", CategoryType.ALL_APPS, hidden = true),
            Category(ABOUT_ID, "", CategoryType.ABOUT),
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
    /** "Ver a seguir": conteúdo que os apps publicam no sistema (continuar assistindo, próximo episódio…). */
    WATCH_NEXT,
    /** "Configuração": atalhos para todos os apps, categorias, ajustes do Heimdall e do Android. */
    SHORTCUTS,
    /** "Aplicativos": ferramentas de apps (instalar APK da memória da TV). */
    APP_TOOLS,
    /** "Sistema": atalhos para telas do Android (acessibilidade). */
    SYSTEM,
    /** "Sobre": informações do Heimdall e do aparelho. */
    ABOUT,
}

/** Atalhos fixos das fileiras de ferramentas. */
enum class HomeShortcut {
    ALL_APPS,
    CATEGORIES,
    LAUNCHER_SETTINGS,
    ANDROID_SETTINGS,
    INSTALL_APK,
    ACCESSIBILITY,
    ABOUT_HEIMDALL,
    ABOUT_DEVICE,
    WHATS_NEW,
}

/** Atalhos de uma categoria de ferramentas, na ordem em que aparecem; null nas categorias de apps. */
val CategoryType.shortcuts: List<HomeShortcut>?
    get() = when (this) {
        CategoryType.SHORTCUTS -> listOf(
            HomeShortcut.ALL_APPS,
            HomeShortcut.CATEGORIES,
            HomeShortcut.LAUNCHER_SETTINGS,
            HomeShortcut.ANDROID_SETTINGS,
        )
        CategoryType.APP_TOOLS -> listOf(HomeShortcut.INSTALL_APK)
        CategoryType.SYSTEM -> listOf(HomeShortcut.ACCESSIBILITY)
        CategoryType.ABOUT -> listOf(HomeShortcut.ABOUT_HEIMDALL, HomeShortcut.WHATS_NEW, HomeShortcut.ABOUT_DEVICE)
        else -> null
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

/** Categorias cujos apps podem ser reordenados à mão (com a ordenação Padrão). */
val CategoryType.manualOrder: Boolean
    get() = this == CategoryType.CUSTOM || this == CategoryType.TV_APPS ||
        this == CategoryType.ALL_APPS || this == CategoryType.INPUTS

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
