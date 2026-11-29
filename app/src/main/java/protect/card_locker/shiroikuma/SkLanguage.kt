package protect.card_locker.shiroikuma

import android.app.Activity
import android.app.Application
import android.app.LocaleManager
import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.icu.util.ULocale
import android.os.Build
import android.os.LocaleList
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.os.LocaleListCompat
import androidx.preference.PreferenceManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.xmlpull.v1.XmlPullParser
import protect.card_locker.R
import protect.card_locker.Utils
import java.util.Locale

/**
 * shiroikuma-nekokan fork — the app's language: the first section of the UI page.
 *
 * - The languages offered are the short list of res/xml/locales_config.xml: Japanese and
 *   English, then the languages translated to four fifths or more, one row per language.
 *   Upstream's own dropdown in Settings is filtered through the same list, and the system's
 *   per-app language screen reads the same file.
 * - There is one stored value: upstream's own language preference, in upstream's format
 *   (`el-rGR`), which upstream applies to every activity. It travels in the App settings
 *   export.
 * - The choice is asserted again at every start: EMUI does not keep the system's per-app
 *   locale across a sideload update.
 * - Below Android 13 AppCompat wraps activities only, so the application's own resources —
 *   read by the widget, notifications and toasts — are given the language here.
 */
object SkLanguage {
    // Always on top of the picker, outside the box that scrolls, in this order.
    private const val PINNED_JAPANESE = "ja"
    private const val PINNED_ENGLISH = "en"

    /** One language; [value] is what upstream's preference stores. */
    private class Entry(val value: String) {
        val locale: Locale = Utils.stringToLocale(value)

        private val language: String = locale.toLanguageTag().substringBefore('-')

        // A language declared without a country shows the flag, the country and the tag of its
        // likely country; what is stored and applied stays the declared value. Portuguese is
        // Portugal's, against the likely-country table.
        val country: String = locale.country.ifEmpty {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                ULocale.addLikelySubtags(ULocale.forLocale(locale)).country
            } else {
                ""
            }
        }

        val name: String
            get() {
                val own = locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
                // The two Chinese rows differ by script.
                return when (country) {
                    "CN" -> "$own (简体)"
                    "TW" -> "$own (繁體)"
                    else -> own
                }
            }

        val countryName: String
            get() = if (country.isEmpty()) "" else Locale("", country).getDisplayCountry(locale)

        val shownTag: String
            get() = if (country.isEmpty()) language else "$language-$country"
    }

    private fun prefs(context: Context) = PreferenceManager.getDefaultSharedPreferences(context)

    /** The stored value, empty for the system's language. */
    fun value(context: Context): String =
        prefs(context).getString(context.getString(R.string.settings_key_locale), "") ?: ""

    /** The values of the listed languages, in the order of the declaration. */
    private fun listed(context: Context): List<String> {
        val tags = mutableListOf<String>()
        val parser = context.resources.getXml(R.xml.locales_config)
        try {
            while (true) {
                when (parser.next()) {
                    XmlPullParser.END_DOCUMENT -> break
                    XmlPullParser.START_TAG -> if (parser.name == "locale") {
                        parser.getAttributeValue(
                            "http://schemas.android.com/apk/res/android", "name",
                        )?.let { tags += it }
                    }
                }
            }
        } finally {
            parser.close()
        }
        // Upstream writes its values the way resource directories are named (el-rGR).
        val values = context.resources.getStringArray(R.array.locale_values)
            .filter { it.isNotEmpty() }.associateBy { it.replace("-r", "-") }
        return tags.mapNotNull { values[it] ?: values[it.substringBefore('-')] }.distinct()
    }

    /**
     * What upstream's dropdown in Settings offers: the system's language, the listed ones, and
     * a language chosen earlier that is no longer listed — it stays in force until another is
     * picked.
     */
    @JvmStatic
    fun offeredValues(context: Context): Array<CharSequence> {
        val listed = listed(context)
        val current = value(context)
        return (listOf("") + listed + listOfNotNull(current.takeIf { it.isNotEmpty() && it !in listed }))
            .toTypedArray()
    }

    /** The name of the language in force, for the row on the UI page. */
    fun currentName(context: Context): String {
        val current = value(context)
        return if (current.isEmpty()) context.getString(R.string.sk_language_system) else Entry(current).name
    }

    private fun set(activity: Activity, value: String) {
        prefs(activity).edit()
            .putString(activity.getString(R.string.settings_key_locale), value).apply()
        applyToApplication(activity.application)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            // Upstream applies the language itself there, when the activity is built.
            activity.recreate()
            return
        }
        AppCompatDelegate.setApplicationLocales(
            if (value.isEmpty()) LocaleListCompat.getEmptyLocaleList()
            else LocaleListCompat.create(Utils.stringToLocale(value)),
        )
    }

    /** At application start: put the stored language back in force where the system lost it. */
    @JvmStatic
    fun reassert(application: Application) {
        val stored = value(application)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // No AppCompat delegate is alive yet, so the system's own service is asked.
            val manager = application.getSystemService(LocaleManager::class.java) ?: return
            val system = manager.applicationLocales
            if (system.isEmpty) {
                if (stored.isNotEmpty()) {
                    manager.applicationLocales = LocaleList(Utils.stringToLocale(stored))
                }
            } else {
                // Set since through the system's own screen: that is the choice now.
                val values = application.resources.getStringArray(R.array.locale_values)
                    .filter { it.isNotEmpty() }
                val best = Utils.getBestMatchLocale(values.map { Utils.stringToLocale(it) }, system[0])
                val value = values.firstOrNull { Utils.stringToLocale(it) == best }
                if (value != null && value != stored) {
                    prefs(application).edit()
                        .putString(application.getString(R.string.settings_key_locale), value).apply()
                }
            }
            return
        }
        applyToApplication(application)
        application.registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                applyToApplication(application)
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() {}
        })
    }

    // Android 7 to 12 only: from 13 on the system gives the application its language.
    @Suppress("DEPRECATION")
    private fun applyToApplication(application: Application) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.N
        ) {
            return
        }
        val stored = value(application)
        val resources = application.resources
        val wanted = if (stored.isEmpty()) {
            Resources.getSystem().configuration.locales
        } else {
            LocaleList(Utils.stringToLocale(stored))
        }
        if (resources.configuration.locales == wanted) {
            return
        }
        val configuration = Configuration(resources.configuration)
        configuration.setLocales(wanted)
        resources.updateConfiguration(configuration, resources.displayMetrics)
    }

    /**
     * The picker: 日本語 and English as two pills that never scroll, under them one framed box
     * that scrolls by itself — "System default" first, then the other languages by their own
     * name — and a Cancel pill below. Choosing applies at once.
     */
    fun showPicker(activity: Activity) {
        val density = activity.resources.displayMetrics.density
        fun dp(value: Float) = Math.round(value * density)
        val current = value(activity)
        val listed = listed(activity)
        val pinned = listOf(PINNED_JAPANESE, PINNED_ENGLISH).filter { it in listed }
        // A language chosen earlier that is no longer listed stays in force and is shown.
        val others = (listed - pinned.toSet() +
            listOfNotNull(current.takeIf { it.isNotEmpty() && it !in listed }))
            .map { Entry(it) }.sortedWith(compareBy({ it.name.lowercase(it.locale) }, { it.value }))

        lateinit var dialog: AlertDialog
        fun choose(value: String) {
            dialog.dismiss()
            if (value != current) {
                set(activity, value)
            }
        }

        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16f), dp(8f), dp(16f), 0)
        }
        for (value in pinned) {
            content.addView(
                row(activity, Entry(value), value == current, pill = true) { choose(value) },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { bottomMargin = dp(6f) },
            )
        }

        val rows = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(6f), dp(6f), dp(6f), dp(6f))
        }
        var currentRow: View? = null
        // "System default" has no flag, no country and no tag: the app follows the phone.
        val entries: List<Entry?> = listOf<Entry?>(null) + others
        entries.forEachIndexed { index, entry ->
            val value = entry?.value ?: ""
            val isCurrent = value == current
            val previousIsCurrent = index > 0 && (entries[index - 1]?.value ?: "") == current
            // A hairline between two rows, but none touching the current one's pill.
            if (index > 0 && !isCurrent && !previousIsCurrent) {
                rows.addView(
                    View(activity).apply {
                        setBackgroundColor(SkTheme.color(activity, SkSlot.MENU_DIVIDER))
                    },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                        marginStart = dp(10f)
                        marginEnd = dp(10f)
                    },
                )
            }
            val view = row(activity, entry, isCurrent, pill = isCurrent) { choose(value) }
            if (isCurrent) {
                currentRow = view
            }
            rows.addView(view)
        }
        val scroll = ScrollView(activity).apply {
            addView(rows)
            isVerticalScrollBarEnabled = false
        }
        content.addView(
            LinearLayout(activity).apply {
                background = SkPill.panel(activity, ground = Color.TRANSPARENT)
                addView(
                    scroll,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
                    ),
                )
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(4f)
            },
        )

        dialog = MaterialAlertDialogBuilder(activity)
            .setCustomTitle(title(activity))
            .setView(content)
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.show()
        // Open with the current row in view.
        currentRow?.let { view -> scroll.post { scroll.scrollTo(0, maxOf(0, view.top - dp(48f))) } }
    }

    // The dialog's title: the globe in the section's own colour, then the words.
    private fun title(activity: Activity) = TextView(activity).apply {
        val density = resources.displayMetrics.density
        setText(R.string.sk_section_language)
        textSize = 20f
        setTextColor(SkTheme.color(activity, SkSlot.DIALOG_TITLE))
        gravity = Gravity.CENTER_VERTICAL
        setPadding(
            Math.round(22 * density), Math.round(20 * density), Math.round(22 * density),
            Math.round(6 * density),
        )
        SkRows.icon(this, R.drawable.sk_ic_globe, SkTheme.color(activity, SkSectionColor.WORDS))
    }

    // One language: selection mark, flag, its name in its own language over its country in
    // dim gold, and its tag at the right. A null entry is "System default", with the globe.
    private fun row(
        activity: Activity,
        entry: Entry?,
        isCurrent: Boolean,
        pill: Boolean,
        onClick: () -> Unit,
    ): View {
        val density = activity.resources.displayMetrics.density
        fun dp(value: Float) = Math.round(value * density)
        val text = SkTheme.color(activity, SkSlot.DIALOG_TEXT)
        val note = SkTheme.color(activity, SkSlot.NOTE)
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14f), dp(7f), dp(16f), dp(7f))
            background = if (pill) {
                SkPill.background(
                    density, SkTheme.color(activity, SkSlot.PILL_FRAME),
                    SkTheme.color(activity, SkSlot.PILL_GROUND), isCurrent,
                )
            } else {
                RippleDrawable(
                    ColorStateList.valueOf(SkTheme.color(activity, SkSlot.LIST_PRESSED)),
                    null, ColorDrawable(Color.WHITE),
                )
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        row.addView(
            View(activity).apply { background = mark(activity, isCurrent) },
            LinearLayout.LayoutParams(dp(18f), dp(18f)),
        )
        val flag = entry?.country?.takeIf { it.isNotEmpty() }?.let {
            activity.resources.getIdentifier(
                "sk_flag_" + it.lowercase(Locale.ROOT), "drawable", activity.packageName,
            )
        }?.takeIf { it != 0 } ?: R.drawable.sk_flag_globe
        row.addView(
            ImageView(activity).apply {
                setImageDrawable(AppCompatResources.getDrawable(activity, flag))
            },
            LinearLayout.LayoutParams(dp(27f), dp(25.5f)).apply {
                marginStart = dp(12f)
                marginEnd = dp(12f)
            },
        )
        val names = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        names.addView(
            TextView(activity).apply {
                this.text = entry?.name ?: activity.getString(R.string.sk_language_system)
                textSize = 16f
                setTextColor(text)
                if (isCurrent) setTypeface(typeface, Typeface.BOLD)
            },
        )
        entry?.countryName?.takeIf { it.isNotEmpty() }?.let { country ->
            names.addView(
                TextView(activity).apply {
                    this.text = country
                    textSize = 12f
                    setTextColor(note)
                },
            )
        }
        row.addView(names, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (entry != null) {
            row.addView(
                TextView(activity).apply {
                    this.text = entry.shownTag
                    textSize = 12f
                    typeface = Typeface.MONOSPACE
                    setTextColor(note)
                    // The tag column is at the right also for a right-to-left language.
                    textDirection = View.TEXT_DIRECTION_LTR
                },
            )
        }
        return row
    }

    // A radio ring: the mark-on colour with a dot on the current row, the dim one elsewhere.
    private fun mark(context: Context, on: Boolean): LayerDrawable {
        val density = context.resources.displayMetrics.density
        val color = SkTheme.color(context, if (on) SkSlot.MARK_ON else SkSlot.MARK_OFF)
        val ring = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.TRANSPARENT)
            setStroke(Math.round(2 * density), color)
        }
        val dot = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (on) color else Color.TRANSPARENT)
        }
        return LayerDrawable(arrayOf(ring, dot)).apply {
            val inset = Math.round(5 * density)
            setLayerInset(1, inset, inset, inset, inset)
        }
    }
}
