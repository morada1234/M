package ma.falsafa.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import org.json.JSONArray
import org.json.JSONObject

data class P(val name: String, val thesis: String, val arg: String)
data class Axis(val name: String, val q: String, val frame: String, val analysis: String, val a: P, val b: P, val syn: String)
data class Route(val kind: String, val c: String = "", val x: Axis? = null)

val Ink = Color(0xFF14213D); val Saffron = Color(0xFFF4B223); val Good = Color(0xFF1E8E5A); val Bad = Color(0xFFC0433B)
val Tones = listOf(Color(0xFF0F7C68), Color(0xFF2D5BA8), Color(0xFF9B3D5C))

class MainActivity : ComponentActivity() {
    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val j = JSONObject(assets.open("data.json").bufferedReader().readText())
        fun p(a: JSONArray) = P(a.getString(0), a.getString(1), a.getString(2))
        val data = j.keys().asSequence().associateWith { k ->
            val l = j.getJSONArray(k)
            (0 until l.length()).map { l.getJSONArray(it) }.map { x ->
                Axis(x.getString(0), x.getString(1), x.getString(2), x.getString(3), p(x.getJSONArray(4)), p(x.getJSONArray(5)), x.getString(6))
            }
        }
        setContent {
            val scheme = if (isSystemInDarkTheme()) darkColorScheme(primary = Saffron, background = Color(0xFF0C1324), surface = Color(0xFF19233D))
                else lightColorScheme(primary = Ink, background = Color(0xFFF2F4F8), surface = Color.White)
            MaterialTheme(colorScheme = scheme) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { App(data) } }
            }
        }
    }
}

@Composable fun App(data: Map<String, List<Axis>>) {
    val stack = remember { mutableStateListOf(Route("home")) }
    val r = stack.last()
    fun go(n: Route) { stack.add(n) }
    fun pop() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    BackHandler(stack.size > 1) { pop() }
    val tone = Tones[data.keys.indexOf(r.c).coerceAtLeast(0) % 3]
    val prefs = LocalContext.current.getSharedPreferences("s", 0)
    key(stack.size, r) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Header(if (r.kind == "home") "رحلة المعرفة" else r.x?.name ?: r.c,
                if (r.kind == "home") "الثانية باكالوريا علوم إنسانية" else r.c, tone, if (stack.size > 1) ({ pop() }) else null)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val x = r.x
                when {
                    r.kind == "home" -> data.entries.forEachIndexed { i, e -> Tile(e.key, "${e.value.size} محاور", Tones[i % 3]) { go(Route("concept", e.key)) } }
                    r.kind == "concept" -> data.getValue(r.c).forEach { a ->
                        val best = prefs.getInt("s" + a.name, 0)
                        Tile(a.name, a.q, tone, best / 4f) { go(Route("axis", r.c, a)) }
                    }
                    x == null -> {}
                    r.kind == "axis" -> listOf("lesson" to "افهم الدرس", "cards" to "بطاقات التذكر", "match" to "اربط الفيلسوف بأطروحته",
                        "quiz" to "من صاحب الفكرة؟", "order" to "رتب مقال السؤال", "write" to "اكتب مقالك").forEachIndexed { i, (k, t) ->
                        Tile("${i + 1}. $t", null, tone) { go(Route(k, r.c, x)) }
                    }
                    r.kind == "lesson" -> {
                        Note("الإشكال", x.q, Saffron); Note(x.a.name, x.a.thesis + "\nالحجة: " + x.a.arg, tone)
                        Note(x.b.name, x.b.thesis + "\nالحجة: " + x.b.arg, tone); Note("التركيب", x.syn, Good)
                    }
                    r.kind == "cards" -> Cards(x, tone)
                    r.kind == "match" -> Match(x, data.values.flatten())
                    r.kind == "quiz" -> Quiz(x, data.values.flatten()) { prefs.edit().putInt("s" + x.name, maxOf(it, prefs.getInt("s" + x.name, 0))).apply() }
                    r.kind == "order" -> Order(x)
                    else -> Write(x)
                }
            }
        }
    }
}

@Composable fun Header(title: String, sub: String, tone: Color, back: (() -> Unit)?) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)).background(Brush.linearGradient(listOf(Ink, tone)))) {
        Canvas(Modifier.matchParentSize()) {
            val side = 90.dp.toPx(); val c = Offset(side / 2, size.height / 2)
            for (deg in listOf(0f, 45f)) rotate(deg, c) { drawRect(Saffron.copy(alpha = .28f), c - Offset(side / 2, side / 2), androidx.compose.ui.geometry.Size(side, side)) }
        }
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp)) {
            if (back != null) TextButton(onClick = back) { Text("رجوع", color = Saffron, fontSize = 16.sp) }
            Text(title, color = Color.White, fontSize = 28.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold)
            Text(sub, color = Color.White.copy(alpha = .8f), fontSize = 14.sp)
        }
    }
}

@Composable fun Tile(title: String, sub: String?, tone: Color, progress: Float? = null, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surface)
        .border(2.dp, tone, RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(18.dp)) {
        Text(title, fontSize = 20.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
        if (sub != null) Text(sub, fontSize = 15.sp, lineHeight = 24.sp)
        if (progress != null) LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth().padding(top = 10.dp), color = tone)
    }
}

@Composable fun Note(label: String, body: String, tone: Color) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).animateContentSize().padding(16.dp)) {
        Text(label, color = tone, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(body, fontSize = 17.sp, lineHeight = 30.sp)
    }
}

@Composable fun Cards(x: Axis, tone: Color) {
    var q by remember { mutableStateOf((listOf(x.a, x.b).flatMap { listOf("ما أطروحة ${it.name}؟" to it.thesis, "ما حجة ${it.name}؟" to it.arg) } + ("ما إشكال المحور؟" to x.q)).shuffled()) }
    var open by remember { mutableStateOf(false) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "flip")
    if (q.isEmpty()) { Note("أحسنت", "تذكرت كل البطاقات", Good); return }
    Text("المتبقي: ${q.size}")
    Box(Modifier.fillMaxWidth().heightIn(min = 260.dp).graphicsLayer { rotationY = turn; cameraDistance = 16 * density }
        .clip(RoundedCornerShape(24.dp)).background(if (turn > 90f) Ink else tone).clickable { open = !open }.padding(24.dp), Alignment.Center) {
        Text(if (turn > 90f) q[0].second else q[0].first, Modifier.graphicsLayer { if (turn > 90f) rotationY = 180f }, color = Color.White, fontSize = 22.sp, lineHeight = 36.sp)
    }
    Text("أجب في ذهنك ثم المس البطاقة")
    if (open) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button({ open = false; q = q.drop(1) }, Modifier.weight(1f)) { Text("تذكرتها") }
        OutlinedButton({ open = false; q = q.drop(1) + q[0] }, Modifier.weight(1f)) { Text("أعدها لاحقا") }
    }
}

@Composable fun Choice(text: String, color: Color?, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(color ?: MaterialTheme.colorScheme.surface).clickable(onClick = onClick).padding(14.dp)) {
        Text(text, color = if (color != null) Color.White else MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, lineHeight = 26.sp)
    }
}

@Composable fun Match(x: Axis, all: List<Axis>) {
    val set = remember { listOf(x.a, x.b) + all.flatMap { listOf(it.a, it.b) }.filter { it.name != x.a.name && it.name != x.b.name }.shuffled().distinctBy { it.name }.take(2) }
    val names = remember { set.shuffled() }; val theses = remember { set.shuffled() }
    var sel by remember { mutableStateOf<P?>(null) }
    var done by remember { mutableStateOf(setOf<P>()) }
    var msg by remember { mutableStateOf("اختر اسما ثم أطروحته") }
    Text(msg)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            names.forEach { p -> Choice(p.name, if (p in done) Good else if (sel == p) Tones[1] else null) { if (p !in done) sel = p } }
        }
        Column(Modifier.weight(1.6f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            theses.forEach { p -> Choice(p.thesis, if (p in done) Good else null) {
                if (sel == p) { done = done + p; sel = null; msg = if (done.size == set.size) "ممتاز، ربطت الجميع" else "صحيح" }
                else if (sel != null) msg = "ليست هذه، حاول مرة أخرى"
            } }
        }
    }
}

@Composable fun Quiz(x: Axis, all: List<Axis>, save: (Int) -> Unit) {
    var round by remember { mutableStateOf(0) }
    val q = remember(round) { listOf(x.a, x.b).flatMap { listOf(it.thesis to it.name, it.arg to it.name) }.shuffled() }
    var i by remember(round) { mutableStateOf(0) }
    var score by remember(round) { mutableStateOf(0) }
    var picked by remember(round) { mutableStateOf<String?>(null) }
    if (i == q.size) { Note("نتيجتك", "$score من ${q.size}", Good); Button({ round++ }) { Text("أعد المحاولة") }; return }
    val (t, a) = q[i]
    val opts = remember(round, i) { (all.flatMap { listOf(it.a.name, it.b.name) }.distinct().filter { it != a }.shuffled().take(3) + a).shuffled() }
    LinearProgressIndicator(progress = { (i + 1f) / q.size }, Modifier.fillMaxWidth())
    Note("من صاحب الفكرة؟", t, Saffron)
    opts.forEach { n -> Choice(n, if (picked == null) null else if (n == a) Good else if (n == picked) Bad else null) {
        if (picked == null) { picked = n; if (n == a) score++ }
    } }
    if (picked != null) Button({ i++; picked = null; if (i == q.size) save(score) }, Modifier.fillMaxWidth()) { Text("التالي") }
}

fun essay(x: Axis) = listOf(
    "المقدمة (الفهم)" to "${x.frame}. وفي هذا السياق يندرج السؤال ضمن محور «${x.name}»، وهو يثير الإشكال التالي: ${x.q} وما الأطروحات الممكنة للإجابة عنه؟ وما حدودها؟",
    "التحليل" to "يقتضي تحليل السؤال الوقوف عند مفاهيمه: ${x.analysis}. ومن الأجوبة الممكنة أطروحة ${x.a.name} التي مفادها: ${x.a.thesis}. وحجته في ذلك: ${x.a.arg}.",
    "المناقشة" to "تبرز قيمة هذا الموقف في إضاءته جانبا أساسيا من الإشكال، غير أنه لا يستوفيه كله. ولإغناء النقاش نستحضر موقف ${x.b.name}، ومفاده: ${x.b.thesis}. وحجته: ${x.b.arg}. وتكشف المقارنة بين الموقفين حدود كل منهما إذا أخذ بمفرده.",
    "التركيب" to "نستخلص من التحليل والمناقشة الخلاصة التالية: ${x.syn}. وفي تقديري يظل هذا الرأي وجيها لأنه يستحضر تعقد الإشكال، مع بقاء السؤال مفتوحا أمام مزيد من البحث.")

@Composable fun Order(x: Axis) {
    val e = remember { essay(x) }; val mixed = remember { e.shuffled() }
    var n by remember { mutableStateOf(0) }
    var msg by remember { mutableStateOf("المس الفقرات بترتيب المنهجية") }
    Text(msg)
    e.take(n).forEach { Note(it.first, it.second, Good) }
    mixed.filter { it !in e.take(n) }.forEach { p -> Choice(p.second, null) {
        if (p == e[n]) { n++; msg = if (n == e.size) "ترتيب صحيح" else "صحيح، تابع" } else msg = "ليس هذا موضعها"
    } }
}

@Composable fun Write(x: Axis) {
    val prefs = LocalContext.current.getSharedPreferences("s", 0)
    var show by remember { mutableStateOf(false) }
    Note("السؤال", x.q, Saffron)
    essay(x).forEachIndexed { i, p ->
        var t by remember { mutableStateOf(prefs.getString("w" + x.name + i, "") ?: "") }
        OutlinedTextField(t, { t = it; prefs.edit().putString("w" + x.name + i, it).apply() }, Modifier.fillMaxWidth(), label = { Text(p.first) }, minLines = 5)
    }
    Button({ show = true }, Modifier.fillMaxWidth()) { Text("اعرض النموذج وقيّم نفسك") }
    if (show) {
        essay(x).forEach { Note(it.first, it.second, Tones[0]) }
        var total by remember { mutableStateOf(0) }
        listOf("الفهم" to 4, "التحليل" to 5, "المناقشة" to 5, "التركيب" to 3, "الجوانب الشكلية" to 3).forEach { (n, v) ->
            var on by remember { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(on, { on = it; total += if (it) v else -v }); Text("$n ($v نقط)") }
        }
        Text("تقديرك الذاتي: $total/20", fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}
