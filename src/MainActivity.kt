package com.sift.assist

import android.app.Activity
import android.content.*
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.service.voice.VoiceInteractionService
import android.view.Gravity
import android.view.View
import android.widget.*

private val NATIVE = mapOf("hin" to "हिन्दी", "mar" to "मराठी", "ben" to "বাংলা", "guj" to "ગુજરાતી", "tam" to "தமிழ்",
    "tel" to "తెలుగు", "kan" to "ಕನ್ನಡ", "mal" to "മലയാളം", "pan" to "ਪੰਜਾਬੀ", "urd" to "اردو", "ara" to "العربية",
    "chi_sim" to "简体中文", "jpn" to "日本語", "kor" to "한국어", "rus" to "Русский", "fra" to "Français",
    "spa" to "Español", "deu" to "Deutsch", "ita" to "Italiano", "por" to "Português")

class MainActivity : Activity() {
    private lateinit var box: LinearLayout
    private lateinit var scroll: ScrollView
    private var languagesPage = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        installLogger(applicationContext)
        java.io.File(filesDir, "model").deleteRecursively() // old voice model
        window.statusBarColor = INK; window.navigationBarColor = INK
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(24), dp(20), dp(32)) }
        scroll = ScrollView(this).apply { addView(box); setBackgroundColor(INK) }
        scroll.setOnApplyWindowInsetsListener { v, i ->
            v.setPadding(i.systemWindowInsetLeft, i.systemWindowInsetTop, i.systemWindowInsetRight, i.systemWindowInsetBottom); i
        }
        languagesPage = state?.getBoolean("lang") ?: false
        setContentView(scroll)
    }

    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putBoolean("lang", languagesPage) }

    override fun onResume() { super.onResume(); draw() }

    override fun onBackPressed() {
        if (languagesPage) go(false) else super.onBackPressed()
    }

    private fun go(languages: Boolean) {
        languagesPage = languages
        draw()
        scroll.scrollTo(0, 0)
        box.alpha = 0f; box.translationX = dp(if (languages) 24 else -24).toFloat()
        box.animate().alpha(1f).translationX(0f).setDuration(180).start()
    }

    private fun draw() {
        box.removeAllViews()
        if (languagesPage) languages() else home()
    }

    private fun title(t: String, sub: String) {
        box.addView(text(t, 32, medium = true))
        box.addView(text(sub, 14, MUTED).apply { setPadding(0, dp(4), 0, dp(4)) })
    }

    private fun home() {
        val active = VoiceInteractionService.isActiveService(this, ComponentName(this, AssistService::class.java))
        title("Sift", "Select anything on your screen")

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = gradient(28); setPadding(dp(22), dp(22), dp(22), dp(20))
        }
        hero.addView(text(if (active) "● ACTIVE" else "○ SETUP NEEDED", 11, medium = true).apply { letterSpacing = 0.12f })
        hero.addView(text(if (active) "Hold power to start" else "Make Sift your assistant", 23, medium = true).apply { setPadding(0, dp(8), 0, dp(18)) })
        hero.addView(text(if (active) "Assistant settings" else "Set up now", 15, Color.BLACK, true).apply {
            gravity = Gravity.CENTER; background = press(shape(Color.WHITE, 23))
            setOnClickListener { startActivity(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) }
        }, LinearLayout.LayoutParams(-1, dp(46)))
        box.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })

        val chosen = LANGUAGES.filter { it.first in chosenLanguages(this) }.map { it.second }
        section("READING")
        card(row("अ", "Languages", (listOf("English") + chosen).joinToString(", "), text("›", 24, MUTED)) { go(true) })

        section("HOW TO USE")
        card(
            row("1", "Hold the power button", "Your screen freezes in place"),
            row("2", "Select text", "Tap, drag across words, or draw a box"),
            row("3", "Choose an action", "Copy, share, search, define or open"))

        section("PRIVACY AND SUPPORT")
        card(
            row("✓", "Read on your phone", "Only words you Define or search leave it"),
            row("!", "Diagnostics", "Copy the crash log", text("›", 24, MUTED)) {
                getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("log", report(this)))
                Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
            })
        box.addView(text("Turn on “Use text from screen” and “Use screenshot” in assistant settings.", 12, MUTED).apply {
            gravity = Gravity.CENTER; setPadding(dp(12), dp(22), dp(12), 0)
        })
    }

    private fun languages() {
        box.addView(text("‹  Sift", 16, ACCENT, true).apply { setPadding(0, 0, dp(24), dp(16)); setOnClickListener { go(false) } })
        title("Languages", "Other scripts are detected automatically. Pin up to three you always want.")
        val counter = text("", 12, MUTED, true)
        fun count() { counter.text = "${chosenLanguages(this).size} OF 3 SELECTED" }
        count()
        counter.setPadding(dp(8), dp(22), 0, dp(10))
        box.addView(counter)
        card(*LANGUAGES.map { (code, name) ->
            val toggle = toggle(code in chosenLanguages(this))
            row(NATIVE.getValue(code).take(1), name, NATIVE.getValue(code), toggle) {
                if (toggleLanguage(this, code)) { toggle.isChecked = code in chosenLanguages(this); count() }
                else Toast.makeText(this, "Turn one off first", Toast.LENGTH_SHORT).show()
            }
        }.toTypedArray())
    }

    private fun toggle(on: Boolean) = Switch(this).apply {
        fun pill(w: Int, h: Int) = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(h).toFloat(); setSize(dp(w), dp(h)) }
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbDrawable = android.graphics.drawable.InsetDrawable(pill(24, 24), dp(2))
        trackDrawable = pill(48, 28)
        trackTintList = ColorStateList(states, intArrayOf(ACCENT, EDGE))
        showText = false; isClickable = false; isFocusable = false
        isChecked = on
    }

    private fun section(name: String) {
        box.addView(text(name, 12, MUTED, true).apply { setPadding(dp(8), dp(26), 0, dp(10)); letterSpacing = 0.08f })
    }

    private fun card(vararg rows: View) {
        val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = shape(CARD, 22, EDGE) }
        rows.forEachIndexed { i, r ->
            if (i > 0) card.addView(View(this).apply { setBackgroundColor(EDGE) }, LinearLayout.LayoutParams(-1, 1).apply { leftMargin = dp(66) })
            card.addView(r)
        }
        box.addView(card)
    }

    private fun row(glyph: String, name: String, detail: String, end: View? = null, run: (() -> Unit)? = null): View {
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(16), dp(13), dp(16), dp(13)) }
        row.addView(text(glyph, 16, ACCENT, true).apply { gravity = Gravity.CENTER; background = shape(Color.rgb(34, 40, 70), 11) },
            LinearLayout.LayoutParams(dp(36), dp(36)))
        val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, dp(8), 0) }
        words.addView(text(name, 16, medium = true))
        words.addView(text(detail, 13, MUTED))
        row.addView(words, LinearLayout.LayoutParams(0, -2, 1f))
        if (end != null) row.addView(end)
        if (run != null) { row.background = press(shape(Color.TRANSPARENT, 22)); row.setOnClickListener { run() } }
        return row
    }
}
