package io.github.italobnunes.heimdall

import io.github.italobnunes.heimdall.core.model.TextElement

/** Informações da versão instalada, exibidas nos Ajustes. */
data class BuildConfigInfo(val versionName: String)

/** Telas do launcher; a pilha de navegação fica na MainActivity. */
sealed interface Screen {
    data object Home : Screen
    /** Grade com todos os apps instalados (atalho da fileira "Configuração"). */
    data object AllApps : Screen
    /** "Instalar aplicativos de terceiros" e o seletor de APK. */
    data object ApkInstaller : Screen
    data object ApkPicker : Screen
    /** Fileira "Sobre". */
    data object AboutHeimdall : Screen
    data object AboutDevice : Screen
    /** "Novidades desta versão" (CHANGELOG). */
    data object Changelog : Screen
    data object Settings : Screen
    data object Categories : Screen
    data class CategoryEdit(val categoryId: String) : Screen
    data class CategoryApps(val categoryId: String) : Screen
    data object Backup : Screen
    data class BackupExport(val themeOnly: Boolean) : Screen
    data object BackupImportPicker : Screen
    data object Wallpaper : Screen
    data object WallpaperImagePicker : Screen
    data object WallpaperFolderPicker : Screen
    data object Cards : Screen
    data class CardEditor(val appKey: String) : Screen
    data class CardImagePicker(val appKey: String) : Screen
    data class IconPicker(val appKey: String, val pack: String) : Screen
    data object Fonts : Screen
    data class FontElementEditor(val element: TextElement) : Screen
    /** Escolha de fonte; element null = fonte da interface. */
    data class FontPicker(val element: TextElement?) : Screen
    data object FontManager : Screen
    data object FontImportPicker : Screen
    data object Clock : Screen
    data object HiddenApps : Screen
    data object HomeButton : Screen
    data object Parental : Screen
    data object LockedApps : Screen
}
