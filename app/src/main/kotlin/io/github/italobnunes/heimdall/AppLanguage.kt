package io.github.italobnunes.heimdall

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import java.util.Locale

/**
 * Idioma do app: o da TV (padrão), português ou inglês.
 * Fica em SharedPreferences (e não no JSON da configuração) porque precisa ser lido de forma síncrona,
 * antes da primeira tela, em attachBaseContext. O Android 9 não tem idioma por app no sistema.
 */
object AppLanguage {
    const val SYSTEM = ""
    val CHOICES = listOf(SYSTEM, "pt", "en")

    private const val PREFS = "heimdall_language"
    private const val KEY = "language"

    fun get(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, SYSTEM) ?: SYSTEM

    /** Contexto com o idioma escolhido aplicado (usar em attachBaseContext). */
    fun wrap(base: Context): Context {
        val tag = get(base)
        if (tag == SYSTEM) return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
        return base.createConfigurationContext(config)
    }

    /** Salva o idioma e reinicia o app, para que todas as telas e serviços usem o novo idioma. */
    fun set(activity: Activity, tag: String) {
        if (tag == get(activity)) return
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()
        val restart = Intent(activity, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        activity.startActivity(restart)
        Runtime.getRuntime().exit(0)
    }
}
