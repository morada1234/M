package ma.falsafa.game

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

data class P(val name: String, val thesis: String, val arg: String)
data class Axis(val name: String, val q: String, val frame: String, val analysis: String, val a: P, val b: P, val syn: String)

class MainActivity : Activity() {
    private lateinit var box: LinearLayout
    private var back: (() -> Unit)? = null
    private lateinit var data: Map<String, List<Axis>>
    private val prefs by lazy { getSharedPreferences("s", MODE_PRIVATE) }
    private val green = Color.parseColor("#9ED9B5")
    private val red = Color.parseColor("#F2A7A2")
    private val gold = Color.parseColor("#F2D27A")
    private val plain = Color.parseColor("#DCEBE7")

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val j = JSONObject(assets.open("data.json").bufferedReader().readText())
        fun p(a: JSONArray) = P(a.getString(0), a.getString(1), a.getString(2))
        data = j.keys().asSequence().associateWith { k ->
            val l = j.getJSONArray(k)
            (0 until l.length()).map { i ->
                val x = l.getJSONArray(i)
                Axis(x.getString(0), x.getString(1), x.getString(2), x.getString(3), p(x.getJSONArray(4)), p(x.getJSONArray(5)), x.getString(6))
            }
        }
        home()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { back?.invoke() ?: finish() }

    private fun page(title: String, b: (() -> Unit)?) {
        back = b
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 32, 32, 64); layoutDirection = View.LAYOUT_DIRECTION_RTL }
        setContentView(ScrollView(this).apply { addView(box) })
        if (b != null) btn("رجوع") { b() }
        text(title, 24f)
    }
    private fun text(s: String, size: Float = 18f, to: LinearLayout = box) = TextView(this).also {
        it.text = s; it.textSize = size; it.setPadding(8, 20, 8, 20); it.textDirection = View.TEXT_DIRECTION_RTL; to.addView(it)
    }
    private fun tint(v: View, c: Int) { v.backgroundTintList = ColorStateList.valueOf(c) }
    private fun btn(s: String, to: LinearLayout = box, f: (Button) -> Unit) = Button(this).also { b ->
        b.text = s; b.isAllCaps = false; b.textSize = 17f; tint(b, plain); b.setOnClickListener { f(b) }; to.addView(b)
    }
    private fun flash(b: Button) { tint(b, red); b.postDelayed({ tint(b, plain) }, 600) }

    private fun home() {
        page("رحلة المعرفة", null); text("اختر المفهوم")
        data.keys.forEach { c -> btn(c) { concept(c) } }
    }
    private fun concept(c: String) {
        page(c, ::home); text("اختر المحور")
        data.getValue(c).forEach { x ->
            val best = prefs.getInt("s" + x.name, -1)
            btn(x.name + if (best < 0) "" else " (أفضل نتيجة $best/4)") { axis(c, x) }
        }
    }
    private fun axis(c: String, x: Axis) {
        page(x.name) { concept(c) }
        val b = { axis(c, x) }
        btn("1. افهم الدرس") { lesson(x, b) }
        btn("2. بطاقات التذكر") {
            cards((listOf(x.a, x.b).flatMap { listOf("ما أطروحة ${it.name}؟" to it.thesis, "ما حجة ${it.name}؟" to it.arg) } +
                listOf("ما إشكال المحور؟" to x.q, "كيف نركب؟" to x.syn)).shuffled(), b)
        }
        btn("3. اربط الفيلسوف بأطروحته") { match(x, b) }
        btn("4. من صاحب الفكرة؟") {
            quiz(x, listOf(x.a, x.b).flatMap { listOf(it.thesis to it.name, it.arg to it.name) }.shuffled(), 0, 0, b)
        }
        btn("5. رتب مقال السؤال") { order(x, b) }
        btn("6. اكتب مقالك") { write(x, b) }
    }
    private fun lesson(x: Axis, b: () -> Unit) {
        page(x.name, b); text("الإشكال: ${x.q}")
        listOf(x.a, x.b).forEach { text("${it.name}: ${it.thesis}.\nالحجة: ${it.arg}.") }
        text("التركيب: ${x.syn}")
    }
    private fun cards(q: List<Pair<String, String>>, b: () -> Unit) {
        page("بطاقات (${q.size} متبقية)", b)
        if (q.isEmpty()) { text("أحسنت، تذكرت كل البطاقات"); return }
        text(q[0].first, 21f)
        btn("أجب في ذهنك ثم اكشف") {
            it.visibility = View.GONE; text(q[0].second)
            btn("تذكرتها") { cards(q.drop(1), b) }
            btn("أعدها لاحقا") { cards(q.drop(1) + q[0], b) }
        }
    }
    private fun match(x: Axis, b: () -> Unit) {
        page("اضغط اسما ثم أطروحته", b)
        val others = data.values.flatten().flatMap { listOf(it.a, it.b) }
            .filter { it.name != x.a.name && it.name != x.b.name }.shuffled().distinctBy { it.name }.take(2)
        val set = (listOf(x.a, x.b) + others).shuffled()
        val row = LinearLayout(this); box.addView(row)
        fun col() = LinearLayout(this).also { it.orientation = LinearLayout.VERTICAL; row.addView(it, LinearLayout.LayoutParams(0, -2, 1f)) }
        val names = col(); val theses = col()
        var sel: Pair<P, Button>? = null
        var done = 0
        set.forEach { p -> btn(p.name, names) { v -> sel?.let { tint(it.second, plain) }; tint(v, gold); sel = p to v } }
        set.shuffled().forEach { p ->
            btn(p.thesis, theses) { v ->
                val s = sel ?: return@btn
                if (s.first == p) {
                    listOf(v, s.second).forEach { tint(it, green); it.isEnabled = false }
                    sel = null
                    if (++done == set.size) text("ممتاز، ربطت الجميع")
                } else flash(v)
            }
        }
    }
    private fun quiz(x: Axis, q: List<Pair<String, String>>, i: Int, score: Int, b: () -> Unit) {
        page("من صاحب الفكرة؟", b)
        if (i == q.size) {
            if (score > prefs.getInt("s" + x.name, -1)) prefs.edit().putInt("s" + x.name, score).apply()
            text("نتيجتك $score/${q.size}"); btn("أعد المحاولة") { quiz(x, q.shuffled(), 0, 0, b) }; return
        }
        val (t, a) = q[i]; text(t, 20f)
        val wrong = data.values.flatten().flatMap { listOf(it.a.name, it.b.name) }.distinct().filter { it != a }.shuffled().take(3)
        val all = mutableListOf<Button>()
        var answered = false
        (wrong + a).shuffled().forEach { n ->
            all.add(btn(n) { v ->
                if (!answered) {
                    answered = true
                    if (n != a) tint(v, red)
                    all.first { it.text.toString() == a }.let { tint(it, green) }
                    btn("التالي") { quiz(x, q, i + 1, score + if (n == a) 1 else 0, b) }
                }
            })
        }
    }
    private fun essay(x: Axis) = listOf(
        "المقدمة (الفهم)" to "${x.frame}. وفي هذا السياق يندرج السؤال ضمن محور «${x.name}»، وهو يثير الإشكال التالي: ${x.q} وما الأطروحات الممكنة للإجابة عنه؟ وما حدودها؟",
        "التحليل" to "يقتضي تحليل السؤال الوقوف عند مفاهيمه: ${x.analysis}. ومن الأجوبة الممكنة أطروحة ${x.a.name} التي مفادها: ${x.a.thesis}. وحجته في ذلك: ${x.a.arg}.",
        "المناقشة" to "تبرز قيمة هذا الموقف في إضاءته جانبا أساسيا من الإشكال، غير أنه لا يستوفيه كله. ولإغناء النقاش نستحضر موقف ${x.b.name}، ومفاده: ${x.b.thesis}. وحجته: ${x.b.arg}. وتكشف المقارنة بين الموقفين حدود كل منهما إذا أخذ بمفرده.",
        "التركيب" to "نستخلص من التحليل والمناقشة الخلاصة التالية: ${x.syn}. وفي تقديري يظل هذا الرأي وجيها لأنه يستحضر تعقد الإشكال، مع بقاء السؤال مفتوحا أمام مزيد من البحث."
    )
    private fun order(x: Axis, b: () -> Unit) {
        page("رتب فقرات المقال", b)
        val e = essay(x); var n = 0
        val out = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; box.addView(out)
        e.shuffled().forEach { p ->
            btn(p.second) { v ->
                if (p == e[n]) {
                    text("${p.first}: ${p.second}", to = out); v.visibility = View.GONE
                    if (++n == e.size) text("ترتيب صحيح")
                } else flash(v)
            }
        }
    }
    private fun write(x: Axis, b: () -> Unit) {
        page(x.q, b); text("اكتب مقالك أولا ثم قارن. يحفظ ما تكتبه تلقائيا.")
        val hints = listOf("تأطير، إشكال، أسئلة", "المفاهيم، الأطروحة، الحجج، مثال", "قيمة الأطروحة وحدودها، موقف آخر", "خلاصة ورأي معلل")
        essay(x).forEachIndexed { i, p ->
            text(p.first)
            val key = "w" + x.name + i
            box.addView(EditText(this).apply {
                minLines = 5; hint = hints[i]; setText(prefs.getString(key, ""))
                addTextChangedListener(object : TextWatcher {
                    override fun afterTextChanged(s: Editable?) { prefs.edit().putString(key, s.toString()).apply() }
                    override fun beforeTextChanged(s: CharSequence?, a: Int, c: Int, d: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, c: Int, d: Int) {}
                })
            })
        }
        btn("اعرض النموذج وقيّم نفسك") { v ->
            v.isEnabled = false
            essay(x).forEach { text("${it.first}: ${it.second}") }
            text("ضع علامة على ما حققته:")
            var total = 0
            lateinit var result: TextView
            listOf("الفهم" to 4, "التحليل" to 5, "المناقشة" to 5, "التركيب" to 3, "الجوانب الشكلية" to 3).forEach { (n, pts) ->
                box.addView(CheckBox(this).apply {
                    text = "$n ($pts نقط)"
                    setOnCheckedChangeListener { _, on -> total += if (on) pts else -pts; result.text = "تقديرك الذاتي: $total/20" }
                })
            }
            result = text("تقديرك الذاتي: 0/20", 22f)
        }
    }
}
