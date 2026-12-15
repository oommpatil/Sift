package com.sift.assist

import android.content.*
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.view.*
import android.util.Patterns
import android.view.inputmethod.EditorInfo
import android.widget.*
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.util.concurrent.Executors
import android.text.Html
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

class Word(val text: String, val box: Rect, val newLine: Boolean)

class Session(context: Context) : VoiceInteractionSession(context) {
    private lateinit var query: EditText
    private lateinit var canvas: Page
    private lateinit var actions: LinearLayout
    private lateinit var dock: LinearLayout
    private lateinit var status: TextView
    private val engines = HashMap<String, TessBaseAPI>()
    private val worker = Executors.newSingleThreadExecutor()
    private var visible = false
    private var scanning = false
    private lateinit var openButton: TextView
    private lateinit var defineButton: TextView
    private lateinit var root: FrameLayout
    private var popup: View? = null
    private var turn = 0
    private var shot: Bitmap? = null
    private var words = listOf<Word>()
    private val picked = sortedSetOf<Int>()

    private fun dp(v: Int) = context.dp(v)

    // The frozen screenshot with selectable words on top.
    inner class Page(c: Context) : View(c) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val at = IntArray(2)
        private var downX = 0f
        private var downY = 0f
        private var anchor = -1
        private var moved = false
        private var lasso: RectF? = null

        override fun onDraw(c: Canvas) {
            val image = shot ?: return
            getLocationOnScreen(at)
            c.translate(-at[0].toFloat(), -at[1].toFloat())
            c.drawBitmap(image, 0f, 0f, null)
            c.drawColor(0x33000000)
            words.forEachIndexed { i, w ->
                paint.color = if (i in picked) 0x660A84FF else 0x1FFFFFFF
                val r = RectF(w.box).apply { inset(-dp(2).toFloat(), -dp(2).toFloat()) }
                c.drawRoundRect(r, dp(4).toFloat(), dp(4).toFloat(), paint)
            }
            if (scanning) {
                val band = height * 0.3f
                val top = (System.currentTimeMillis() % 1100) / 1100f * (height + band) - band + at[1]
                paint.shader = LinearGradient(0f, top, 0f, top + band, intArrayOf(0, 0x556E8BFF, 0), null, Shader.TileMode.CLAMP)
                c.drawRect(0f, top, image.width.toFloat(), top + band, paint)
                paint.shader = null
                postInvalidateOnAnimation()
            }
            if (picked.isNotEmpty()) {
                paint.color = ACCENT
                for (h in handles()) {
                    c.drawRect(h.x - dp(1), h.y - dp(14), h.x + dp(1), h.y, paint)
                    c.drawCircle(h.x, h.y + dp(8), dp(9).toFloat(), paint)
                }
            }
            lasso?.let {
                paint.color = ACCENT; paint.style = Paint.Style.STROKE; paint.strokeWidth = dp(2).toFloat()
                c.drawRoundRect(it, dp(12).toFloat(), dp(12).toFloat(), paint)
                paint.style = Paint.Style.FILL
            }
        }

        private fun handles(): List<PointF> {
            val a = words[picked.first()].box
            val b = words[picked.last()].box
            return listOf(PointF(a.left.toFloat(), a.bottom.toFloat()), PointF(b.right.toFloat(), b.bottom.toFloat()))
        }

        private fun nearest(x: Float, y: Float) = words.indices.minByOrNull {
            val r = words[it].box
            val dx = maxOf(r.left - x, 0f, x - r.right)
            val dy = maxOf(r.top - y, 0f, y - r.bottom)
            dx * dx + dy * dy * 9
        } ?: -1

        private var handle = false
        var touching = false

        private fun hit(x: Float, y: Float): Int {
            val slop = dp(6)
            return words.indexOfFirst { x >= it.box.left - slop && x <= it.box.right + slop && y >= it.box.top - slop && y <= it.box.bottom + slop }
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val x = e.rawX
            val y = e.rawY
            touching = e.action != MotionEvent.ACTION_UP && e.action != MotionEvent.ACTION_CANCEL
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = x; downY = y; anchor = hit(x, y); moved = false; handle = false
                    if (picked.isNotEmpty()) {
                        val (a, b) = handles()
                        fun near(p: PointF) = Math.hypot((x - p.x).toDouble(), (y - p.y - dp(8)).toDouble()) < dp(24)
                        if (near(b)) { anchor = picked.first(); handle = true }
                        else if (near(a)) { anchor = picked.last(); handle = true }
                    }
                }
                MotionEvent.ACTION_MOVE -> {
                    if (Math.hypot((x - downX).toDouble(), (y - downY).toDouble()) > dp(8)) moved = true
                    if (!moved) return true
                    dock.visibility = INVISIBLE
                    if (anchor >= 0) {
                        val end = if (handle) nearest(x, y - dp(28)) else hit(x, y)
                        if (end >= 0) { picked.clear(); for (i in minOf(anchor, end)..maxOf(anchor, end)) picked.add(i) }
                    } else {
                        val r = RectF(minOf(x, downX), minOf(y, downY), maxOf(x, downX), maxOf(y, downY))
                        lasso = r
                        picked.clear()
                        words.forEachIndexed { i, w -> if (r.contains(w.box.exactCenterX(), w.box.exactCenterY())) picked.add(i) }
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (!moved && !handle) { if (anchor < 0) picked.clear() else if (!picked.remove(anchor)) picked.add(anchor) }
                    lasso = null
                    refresh()
                }
            }
            invalidate()
            return true
        }
    }

    private fun refresh() {
        dock.visibility = View.VISIBLE
        actions.visibility = if (picked.isEmpty()) View.GONE else View.VISIBLE
        openButton.visibility = if (link(selected()) != null) View.VISIBLE else View.GONE
        defineButton.visibility = if (picked.size == 1 && term().isNotEmpty()) View.VISIBLE else View.GONE
        // Move the controls to the top when they would cover the selection.
        val low = picked.isNotEmpty() && words[picked.last()].box.bottom > context.resources.displayMetrics.heightPixels * 0.7
        (dock.layoutParams as FrameLayout.LayoutParams).gravity =
            (if (low) Gravity.TOP else Gravity.BOTTOM) or Gravity.CENTER_HORIZONTAL
        dock.requestLayout()
        canvas.invalidate()
    }

    private fun term(): String {
        if (picked.size != 1) return ""
        fun part(c: Char) = c.isLetter() || c.category == CharCategory.NON_SPACING_MARK || c.category == CharCategory.COMBINING_SPACING_MARK
        return words[picked.first()].text.trim { !part(it) }.removeSuffix("'s").removeSuffix("’s")
    }

    private fun closePopup() {
        popup?.let { root.removeView(it) }
        popup = null
    }

    private fun define(word: String) {
        closePopup()
        val scrim = FrameLayout(context).apply { setBackgroundColor(0x66000000); setOnClickListener { closePopup() } }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL; isClickable = true
            background = context.shape(INK, 24, EDGE); setPadding(dp(20), dp(18), dp(20), dp(12))
        }
        card.addView(context.text(word, 22, medium = true))
        val body = context.text("Looking up…", 15).apply { setLineSpacing(0f, 1.2f); setPadding(0, dp(8), 0, dp(8)) }
        val screen = context.resources.displayMetrics
        card.addView(ScrollView(context).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
        card.addView(context.text("Wiktionary · CC BY-SA", 11, MUTED))
        card.addView(context.text("Search the web", 14, ACCENT, true).apply {
            setPadding(0, dp(12), 0, dp(6)); setOnClickListener { search("define $word") }
        })
        scrim.addView(card, FrameLayout.LayoutParams(minOf(screen.widthPixels - dp(40), dp(400)),
            minOf((screen.heightPixels * 0.6).toInt(), dp(380)), Gravity.CENTER))
        root.addView(scrim, FrameLayout.LayoutParams(-1, -1))
        popup = scrim
        Thread {
            val result = try {
                meaning(word)
            } catch (e: Exception) { "Couldn’t reach the dictionary. Check your connection." }
            body.post { body.text = result }
        }.start()
    }

    // "running" also shows what "run" means.
    private fun meaning(word: String): String {
        val own = lookup(word.lowercase()) ?: lookup(word) ?: return "No definition found."
        val form = Regex("(?im)^\\d\\. [^\n]*?\\b(?:participle|gerund|past|plural|comparative|superlative|indicative)\\b[^\n.]*? of ([a-z'-]+)")
        val base = form.find(own)?.groupValues?.get(1) ?: return own
        val root = try { lookup(base) } catch (e: Exception) { null } ?: return own
        return "FROM “${base.uppercase()}”\n\n$root\n\n——\n\n$own"
    }

    // Returns null when Wiktionary has no English entry.
    private fun lookup(word: String): String? {
        val c = URL("https://en.wiktionary.org/api/rest_v1/page/definition/" + Uri.encode(word))
            .openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "Sift/0.2 (personal Android dictionary lookup)")
        if (c.responseCode == 404) return null
        val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        val codes = json.keys().asSequence().sortedBy { if (it == "en") 0 else 1 }.toList()
        val out = StringBuilder()
        var shown = 0
        for (code in codes) {
            val entries = json.optJSONArray(code) ?: continue
            for (i in 0 until entries.length()) {
                if (shown == 4) break
                val entry = entries.getJSONObject(i)
                val list = entry.optJSONArray("definitions") ?: continue
                val senses = (0 until list.length())
                    .map { Html.fromHtml(list.getJSONObject(it).optString("definition").replace(Regex("(?s)<style.*?</style>|<(ol|ul)[ >].*?</(ol|ul)>"), ""), Html.FROM_HTML_MODE_COMPACT).toString().trim() }
                    .filter { it.isNotEmpty() }.take(3)
                if (senses.isEmpty()) continue
                if (code != "en") out.append(entry.optString("language")).append(" · ")
                out.append(entry.optString("partOfSpeech").uppercase()).append('\n')
                senses.forEachIndexed { n, t -> out.append(n + 1).append(". ").append(t).append('\n') }
                out.append('\n')
                shown++
            }
        }
        return out.toString().trim().ifEmpty { null }
    }

    private fun link(text: String): Intent? {
        val t = text.trim().trimEnd('.', ',', ';', ')')
        return when {
            Patterns.EMAIL_ADDRESS.matcher(t).matches() -> Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$t"))
            Patterns.WEB_URL.matcher(t).matches() -> Intent(Intent.ACTION_VIEW, Uri.parse(if ("://" in t) t else "https://$t"))
            Patterns.PHONE.matcher(t).matches() && t.count { it.isDigit() } >= 7 -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:$t"))
            else -> null
        }
    }

    private fun selected(): String {
        val out = StringBuilder()
        for (i in picked) {
            fun cjk(c: Char) = c in '\u3040'..'\u30ff' || c in '\u4e00'..'\u9fff'
            if (out.isNotEmpty()) {
                if (words[i].newLine) out.append("\n") else if (!(cjk(out.last()) && cjk(words[i].text.first()))) out.append(" ")
            }
            out.append(words[i].text)
        }
        return out.toString()
    }

    override fun onCreateContentView(): View {
        root = FrameLayout(context)
        canvas = Page(context)
        root.addView(canvas, FrameLayout.LayoutParams(-1, -1))
        dock = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        status = context.text("", 13).apply { background = context.shape(INK, 14); setPadding(dp(12), dp(6), dp(12), dp(6)) }
        dock.addView(status, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(8) })

        actions = LinearLayout(context).apply { background = context.shape(INK, 26, EDGE); setPadding(dp(6), 0, dp(6), 0) }
        fun action(name: String, run: () -> Unit) = actions.addView(
            context.text(name, 14, medium = true).apply {
                gravity = Gravity.CENTER; setPadding(dp(16), 0, dp(16), 0)
                background = press(context.shape(Color.TRANSPARENT, 22)); setOnClickListener { run() }
            }, LinearLayout.LayoutParams(-2, dp(48)))
        openButton = context.text("Open", 14, ACCENT, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(16), 0, dp(16), 0)
            setOnClickListener { link(selected())?.let { open(it) } }
        }
        actions.addView(openButton, LinearLayout.LayoutParams(-2, dp(48)))
        defineButton = context.text("Define", 14, ACCENT, true).apply {
            gravity = Gravity.CENTER; setPadding(dp(14), 0, dp(14), 0)
            setOnClickListener { define(term()) }
        }
        actions.addView(defineButton, LinearLayout.LayoutParams(-2, dp(48)))
        action("Copy") {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("text", selected()))
            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            hide()
        }
        action("Share") {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, selected())
            open(Intent.createChooser(send, "Share"))
        }
        action("Search") { search(selected()) }
        action("All") { picked.addAll(words.indices); refresh() }
        dock.addView(actions, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(8) })

        val bar = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL; background = context.shape(INK, 28, EDGE); setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        bar.addView(context.icon("x", 12).apply { setOnClickListener { hide() } }, LinearLayout.LayoutParams(dp(44), dp(44)))
        query = EditText(context).apply {
            hint = "Search"; setTextColor(Color.WHITE); setHintTextColor(MUTED); background = null
            textSize = 16f; setSingleLine(); imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, _, _ -> search(text.toString()); true }
        }
        bar.addView(query, LinearLayout.LayoutParams(0, -2, 1f))
        val width = minOf(context.resources.displayMetrics.widthPixels - dp(24), dp(440))
        dock.addView(bar, LinearLayout.LayoutParams(width, -2))
        root.addView(dock, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { setMargins(0, dp(48), 0, dp(32)) })
        return root
    }

    private fun open(intent: Intent) { startAssistantActivity(intent); hide() }

    private fun search(text: String) {
        if (text.isNotBlank()) open(Intent(Intent.ACTION_VIEW, Uri.parse("https://duckduckgo.com/?q=" + Uri.encode(text))))
    }

    private fun say(t: String) {
        status.text = t
        status.visibility = if (t.isEmpty()) View.GONE else View.VISIBLE
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        visible = true
        closePopup()
        val mine = ++turn
        shot = null; words = listOf(); picked.clear()
        query.setText("")
        query.hint = "Search"
        say("Reading screen…")
        refresh()
        scanning = false
        query.postDelayed({ if (mine == turn && shot == null) say("Turn on “Use screenshot” in assistant settings") }, 2500)
    }

    override fun onHandleScreenshot(screenshot: Bitmap?) {
        val image = screenshot?.copy(Bitmap.Config.ARGB_8888, false)
        if (image == null) { say("This screen blocks screenshots"); return }
        shot = image
        scanning = true
        canvas.invalidate()
        val mine = turn
        worker.execute {
            try {
                if (mine != turn) return@execute
                // English twice (normal and inverted) plus each chosen language, side by side.
                fun engine(key: String, lang: String) = engines[key] ?: newTess(lang).also { engines[key] = it }
                val inverted = engine("inverted", "eng")
                val doubtful = ArrayList<Rect>()
                var found = read(engine("eng", "eng"), image, false, 25, doubtful = doubtful)
                publish(mine, found, false)
                if (mine != turn) return@execute
                val wanted = (detect(image, doubtful) + chosenLanguages(context)).distinct().take(3)
                val chosen = wanted.map { it to engine(it, it) }
                val extra = java.util.concurrent.ConcurrentHashMap<String, List<Word>>()
                var light = listOf<Word>()
                val threads = chosen.map { (lang, api) ->
                    Thread {
                        try {
                            // Keep only what English can't read: other scripts and accented words.
                            extra[lang] = read(api, image, false, 50, true).filter { w -> w.text.any { it.isLetter() && it.code > 127 } }
                        } catch (t: Throwable) { log(context, t) }
                    }
                } + Thread { try { light = read(inverted, image, true, 50) } catch (t: Throwable) { log(context, t) } }
                threads.forEach { it.start() }
                threads.forEach { it.join() }
                for (list in extra.values) for (w in list) {
                    found = insert(found.filterNot { Rect.intersects(it.box, w.box) }, w)
                }
                for (w in light) if (found.none { Rect.intersects(it.box, w.box) }) found = insert(found, w)
                publish(mine, found, true)
            } catch (t: Throwable) {
                log(context, t)
                query.post { scanning = false; say("Text reading failed, see crash log") }
            }
        }
    }

    private fun read(api: TessBaseAPI, image: Bitmap, invert: Boolean, minimum: Int, sparse: Boolean = invert, doubtful: MutableList<Rect>? = null): List<Word> {
        val scale = 1.6f
        val big = Bitmap.createBitmap((image.width * scale).toInt(), (image.height * scale).toInt(), Bitmap.Config.ARGB_8888)
        val gray = ColorMatrix().apply { setSaturation(0f) }
        val k = if (invert) -1.3f else 1.3f
        val shift = if (invert) 293f else -38f
        gray.postConcat(ColorMatrix(floatArrayOf(k, 0f, 0f, 0f, shift, 0f, k, 0f, 0f, shift, 0f, 0f, k, 0f, shift, 0f, 0f, 0f, 1f, 0f)))
        Canvas(big).apply {
            scale(scale, scale)
            drawBitmap(image, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(gray) })
        }
        api.setPageSegMode(if (sparse) TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT else TessBaseAPI.PageSegMode.PSM_AUTO)
        api.setImage(big)
        api.utF8Text
        val out = ArrayList<Word>()
        val level = TessBaseAPI.PageIteratorLevel.RIL_WORD
        api.resultIterator?.let { it ->
            it.begin()
            var newLine = false
            do {
                if (it.isAtBeginningOf(TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE)) {
                    newLine = true
                    val line = TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE
                    if (doubtful != null && it.confidence(line) < 60) {
                        val r = it.getBoundingRect(line)
                        val box = Rect((r.left / scale).toInt(), (r.top / scale).toInt(), (r.right / scale).toInt(), (r.bottom / scale).toInt())
                        if (box.height() > dp(8) && box.width() > box.height() * 3) doubtful.add(box)
                    }
                }
                val t: String? = it.getUTF8Text(level)
                if (!t.isNullOrBlank() && it.confidence(level) > minimum && (t.length > 1 || it.confidence(level) > 60)) {
                    val r = it.getBoundingRect(level)
                    out.add(Word(t, Rect((r.left / scale).toInt(), (r.top / scale).toInt(), (r.right / scale).toInt(), (r.bottom / scale).toInt()), newLine))
                    newLine = false
                }
            } while (it.next(level))
            it.delete()
        }
        api.clear()
        big.recycle()
        return out
    }

    // Puts a word found on the second pass into reading order.
    private fun insert(list: List<Word>, w: Word): List<Word> {
        fun sameLine(a: Word) = w.box.exactCenterY() > a.box.top && w.box.exactCenterY() < a.box.bottom
        val line = list.indices.filter { sameLine(list[it]) }
        val at = if (line.isNotEmpty()) line.firstOrNull { list[it].box.left > w.box.left } ?: (line.last() + 1)
            else list.indexOfFirst { it.box.top > w.box.top }.let { if (it < 0) list.size else it }
        val out = ArrayList(list)
        out.add(at, Word(w.text, w.box, line.isEmpty()))
        if (line.isNotEmpty() && at == line.first()) {
            val next = out[at + 1]
            out[at] = Word(w.text, w.box, next.newLine)
            out[at + 1] = Word(next.text, next.box, false)
        }
        return out
    }

    private fun publish(mine: Int, found: List<Word>, done: Boolean) {
        query.post {
            if (mine != turn) return@post
            // Never renumber words under an active selection.
            if (picked.isEmpty() && !canvas.touching) words = found
            if (done) {
                scanning = false
                say(if (words.isEmpty()) "No text found" else "")
                canvas.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            }
            canvas.invalidate()
        }
    }

    // Tries every non-Latin model on a few lines English couldn't read.
    private fun detect(image: Bitmap, lines: List<Rect>): List<String> {
        val crops = lines.sortedByDescending { it.width() }.take(3).map { r ->
            val part = Bitmap.createBitmap(image, maxOf(r.left - 6, 0), maxOf(r.top - 6, 0),
                minOf(r.width() + 12, image.width - maxOf(r.left - 6, 0)), minOf(r.height() + 12, image.height - maxOf(r.top - 6, 0)))
            Bitmap.createScaledBitmap(part, part.width * 2, part.height * 2, true)
        }
        if (crops.isEmpty()) return listOf()
        val latin = setOf("fra", "spa", "deu", "ita", "por")
        val pool = Executors.newFixedThreadPool(4)
        val scores = LANGUAGES.map { it.first }.filter { it !in latin }.map { lang ->
            lang to pool.submit(java.util.concurrent.Callable {
                val api = newTess(lang)
                try {
                    api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_LINE)
                    crops.map { crop ->
                        api.setImage(crop)
                        val letters = (api.utF8Text ?: "").filter { it.isLetter() }
                        // A real match is mostly that script's own letters.
                        if (letters.length >= 3 && letters.count { it.code > 0x24F } * 10 >= letters.length * 7) api.meanConfidence() else 0
                    }
                } finally { api.recycle() }
            })
        }.map { (lang, job) -> lang to try { job.get() } catch (e: Exception) { List(crops.size) { 0 } } }
        pool.shutdown()
        return crops.indices.mapNotNull { n ->
            scores.maxByOrNull { it.second[n] }?.takeIf { it.second[n] >= 65 }?.first
        }.distinct()
    }

    private fun newTess(lang: String): TessBaseAPI {
        val file = File(context.filesDir, "tessdata/$lang.traineddata")
        if (!file.exists()) {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + "." + Thread.currentThread().id + ".tmp")
            context.assets.open("tessdata/$lang.traineddata").use { i -> tmp.outputStream().use { i.copyTo(it) } }
            tmp.renameTo(file)
        }
        val api = TessBaseAPI()
        check(api.init(context.filesDir.path, lang))
        return api
    }

    override fun onBackPressed() {
        if (popup != null) closePopup() else hide()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (visible) hide()
    }

    override fun onHide() { visible = false; scanning = false; super.onHide() }
}
