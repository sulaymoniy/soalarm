package com.sulaymoniy.soalarm.i18n

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale

/**
 * The app's language: System, English, O'zbekcha or Русский.
 *
 * Android 13+: the per-app language API (LocaleManager, the same one AppCompatDelegate uses
 * there), so it also shows in the system's app-language settings. Older Android: the choice is
 * kept on the phone and applied to every screen through [wrap].
 *
 * [str] works anywhere (screens, services, notifications). In JVM unit tests there are no
 * resources, so it falls back to the English text from [Defaults].
 */
object L {
    const val SYSTEM = ""
    val CHOICES = listOf(SYSTEM, "en", "uz", "ru")

    @Volatile
    private var res: Resources? = null

    /** The language in use (for dates and numbers too). */
    var locale: Locale = Locale.getDefault()
        private set

    private const val PREFS = "language"
    private const val KEY = "tag"

    /** The language this process started with: texts built once (tab names, lists) are in it. */
    private var startTag: String? = null

    fun init(app: Context) {
        startTag = chosen(app)
        refresh(app)
    }

    /**
     * The language was changed outside the app (Android's per-app language settings) while the
     * app kept running: screens recreate, but texts built once stay in the old language.
     * MainActivity then restarts the app, like [set] does, when nothing is ringing or tracking.
     */
    fun changedSinceStart(context: Context): Boolean = startTag != null && chosen(context) != startTag

    /** Start the app again in a fresh process, so every text is in the current language. */
    fun restartApp(activity: Activity) {
        val start = activity.packageManager.getLaunchIntentForPackage(activity.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        activity.startActivity(start)
        activity.finishAffinity()
        Runtime.getRuntime().exit(0)
    }

    /** "" (system), "en", "uz" or "ru". */
    fun chosen(context: Context): String = if (Build.VERSION.SDK_INT >= 33) {
        context.getSystemService(LocaleManager::class.java)?.applicationLocales?.takeIf { !it.isEmpty }?.get(0)?.language ?: SYSTEM
    } else {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, SYSTEM) ?: SYSTEM
    }

    private fun localeFor(context: Context): Locale =
        chosen(context).takeIf { it.isNotEmpty() }?.let { Locale.forLanguageTag(it) } ?: Resources.getSystem().configuration.locales[0]

    fun refresh(context: Context) {
        val app = context.applicationContext ?: context
        val loc = localeFor(app)
        locale = loc
        Locale.setDefault(loc)
        val cfg = Configuration(app.resources.configuration).apply { setLocales(LocaleList(loc)) }
        res = app.createConfigurationContext(cfg).resources
    }

    /** Every Activity's attachBaseContext: apply the chosen language on Android 12 and older. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val tag = base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, SYSTEM) ?: SYSTEM
        if (tag.isEmpty()) return base
        val loc = Locale.forLanguageTag(tag)
        Locale.setDefault(loc)
        val cfg = Configuration(base.resources.configuration).apply { setLocales(LocaleList(loc)) }
        return base.createConfigurationContext(cfg)
    }

    /**
     * Switch language. The app restarts its screens so every text (including lists built
     * once) is in the new language; a run or sleep session keeps going in its service.
     */
    fun set(activity: Activity, tag: String, restartProcess: Boolean) {
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).commit()
        }
        refresh(activity)
        if (restartProcess) {
            restartApp(activity)
        } else {
            activity.recreate()
        }
    }

    fun s(@StringRes id: Int, args: Array<out Any?>): String {
        val r = res
        val pattern = (r?.getString(id) ?: Defaults.text(id) ?: return "?").withAppName(r)
        return if (args.isEmpty()) pattern else String.format(if (r != null) locale else Locale.US, pattern, *args)
    }

    /** Texts say "{app}" where the app's name goes, so it comes from one place (app_name). */
    private fun String.withAppName(r: android.content.res.Resources?): String =
        if (contains("{app}")) replace("{app}", r?.getString(com.sulaymoniy.soalarm.R.string.app_name) ?: Defaults.text(com.sulaymoniy.soalarm.R.string.app_name) ?: "") else this

    fun p(@PluralsRes id: Int, n: Int, args: Array<out Any?>): String {
        val r = res
        val pattern = (r?.getQuantityString(id, n) ?: Defaults.plural(id, n) ?: return "$n").withAppName(r)
        return String.format(if (r != null) locale else Locale.US, pattern, *args)
    }
}

/** A text in the app's language; [args] fill %1$s, %2$s… */
fun str(@StringRes id: Int, vararg args: Any?): String = L.s(id, args)

/** A counted text ("1 day", "5 days", "5 дней"); [args] fill the pattern (usually n first). */
fun plural(@PluralsRes id: Int, n: Int, vararg args: Any?): String = L.p(id, n, args)
