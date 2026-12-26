package com.sanad.hadith

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Gutter = 16.dp
/** longest comfortable line on a wide window; phones never reach it */
private val Measure = 760.dp

@Composable
private fun ScrollList(content: LazyListScope.() -> Unit, padding: PaddingValues, gap: Dp = 0.dp) {
    val state = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state, padding, verticalArrangement = Arrangement.spacedBy(gap), content = content)
        Scrollbar(state)
    }
}

@Composable
private fun ScrollPage(modifier: Modifier = Modifier, state: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) =
    Box(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxSize().verticalScroll(state), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = Measure).fillMaxWidth().padding(Gutter + 4.dp, 8.dp, Gutter + 4.dp, 24.dp), content = content)
        }
        Scrollbar(state)
    }

private suspend fun <T> io(f: () -> T): T = withContext(Dispatchers.IO) { f() }

/** loads off the main thread; null until ready */
@Composable
private fun <T> loaded(vararg keys: Any?, f: () -> T): T? = produceState<T?>(null, *keys) { value = io(f) }.value

@Composable
private fun TopBar(title: String, back: (() -> Unit)? = null, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) IconButton(back) { Icon(Icons.Back, "رجوع") } else Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

@Composable
fun BooksScreen(db: HadithDb, open: (Int) -> Unit, random: () -> Unit, about: () -> Unit) = Column {
    TopBar("ذكرى الحديث", subtitle = "${Ar.digits(db.books.sumOf { it.count })} حديثًا في ${Ar.digits(db.books.size)} كتب") {
        IconButton(about) { Icon(Icons.Info, "عن المصادر والأحكام") }
    }
    ScrollList(padding = PaddingValues(Gutter, 4.dp, Gutter, 24.dp), gap = 8.dp, content = {
        item {
            Button(random, Modifier.fillMaxWidth().padding(bottom = 8.dp).heightIn(min = 60.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Shuffle, null); Spacer(Modifier.width(10.dp)); Text("حديث عشوائي", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        items(db.books, key = { it.id }) { b ->
            Surface({ open(b.id) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.padding(16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, fontFamily = Naskh, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("${b.author} (ت ${Ar.digits(b.deathAh)} هـ)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Ar.digits(b.count), color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { contentDescription = "${b.count} حديث" })
                }
            }
        }
    })
}

@Composable
fun SectionsScreen(db: HadithDb, bookId: Int, back: () -> Unit, open: (Int) -> Unit) = Column {
    val book = remember { db.books.first { it.id == bookId } }
    TopBar(book.name, back, book.gradingNote)
    val s = loaded(bookId) { db.sections(bookId) } ?: return@Column
    ScrollList(padding = PaddingValues(bottom = 24.dp), content = {
        items(s, key = { it.id }) { x ->
            Row(Modifier.fillMaxWidth().clickable { open(x.id) }.heightIn(min = 54.dp).padding(horizontal = Gutter + 4.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(x.title, Modifier.weight(1f), fontFamily = Naskh, fontSize = 18.sp)
                Spacer(Modifier.width(12.dp))
                Text(Ar.digits(x.count), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(Modifier.padding(horizontal = Gutter + 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    })
}

@Composable
fun GradeBadge(g: GradeClass, text: String = g.label) {
    val (fg, bg) = g.colors()
    Text(text, Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(8.dp, 2.dp), color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
}

/** Rows are fetched 40 at a time as they scroll into view; a chapter can hold ten thousand hadiths. */
@Composable
private fun HadithList(db: HadithDb, ids: List<Int>, showBook: Boolean, selected: Int?, open: (Int) -> Unit) {
    val pages = remember(ids) { mutableStateMapOf<Int, List<Row>>() }
    ScrollList(padding = PaddingValues(Gutter, 4.dp, Gutter, 24.dp), gap = 8.dp, content = {
        items(ids.size, key = { ids[it] }) { i ->
            val p = i / 40
            LaunchedEffect(p, ids) { if (p !in pages) pages[p] = io { db.rows(ids.subList(p * 40, minOf(ids.size, p * 40 + 40))) } }
            val r = pages[p]?.getOrNull(i % 40)
            if (r == null) { Spacer(Modifier.height(130.dp)); return@items }
            val previous = if (i % 40 > 0) pages[p]!![i % 40 - 1].bab else null
            Column {
                if (!showBook && r.bab != null && r.bab != previous)
                    Text(r.bab, Modifier.padding(4.dp, 14.dp, 4.dp, 8.dp).semantics { heading() }, fontFamily = Naskh, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 4, overflow = TextOverflow.Ellipsis)
                Surface({ open(r.id) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = if (r.id == selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.padding(14.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (showBook) "${r.bookName} ${Ar.digits(r.number)}" else Ar.digits(r.number), Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            GradeBadge(r.grade)
                        }
                        Text(r.preview, fontFamily = Naskh, fontSize = 18.sp, lineHeight = 30.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        if (r.narrator != null) Text(r.narrator, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    })
}

@Composable
fun SectionScreen(db: HadithDb, sectionId: Int, back: () -> Unit, selected: Int? = null, open: (Int) -> Unit) = Column {
    val data = loaded(sectionId) { db.section(sectionId) to db.idsOfSection(sectionId).asList() } ?: return@Column
    TopBar(data.first.title, back, db.books.first { it.id == data.first.bookId }.name)
    HadithList(db, data.second, false, selected, open)
}

@Composable
private fun HadithActions(h: Hadith, prefs: Prefs) {
    val fav = h.id in prefs.favourites
    IconButton({ prefs.toggleFavourite(h.id) }) {
        Icon(if (fav) Icons.Star else Icons.StarOutline, if (fav) "إزالة من المفضلة" else "إضافة إلى المفضلة", tint = if (fav) MaterialTheme.colorScheme.secondary else LocalContentColor.current)
    }
    val copy = rememberCopy()
    val share = rememberShare()
    var copied by remember(h.id) { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1500); copied = false } }
    IconButton({ copy(h.shareText()); copied = true }) { Icon(if (copied) Icons.Check else Icons.Copy, if (copied) "نُسخ الحديث" else "نسخ") }
    if (share != null) IconButton({ share(h.shareText()) }) { Icon(Icons.Share, "مشاركة") }
}

@Composable
private fun Fact(label: String, value: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(label, Modifier.width(56.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
    Text(value, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium)
}

private fun sourceNote(s: String) = when (s) {
    "mujtaba" -> "الحكم منقول من الرواية المطابقة في السنن الصغرى (المجتبى)"
    else -> null
}

/** The hadith with its narrator, source and gradings. The chain is quieter than the matn. */
@Composable
fun HadithBody(h: Hadith, prefs: Prefs) = Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    SelectionContainer {
        Text(
            buildAnnotatedString {
                if (h.matnStart > 0) {
                    withStyle(SpanStyle(color = quiet, fontSize = (prefs.textSize * .84f).sp)) { append(h.text.substring(0, h.matnStart)) }
                    append(h.text.substring(h.matnStart))
                } else append(h.text)
            },
            fontFamily = Naskh, fontSize = prefs.textSize.sp, lineHeight = (prefs.textSize * 1.75f).sp,
        )
    }
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Fact("الراوي", h.narrator ?: "لم يُحدَّد آليًا، انظر السند")
            Fact("المصدر", "${h.bookName}، حديث رقم ${Ar.digits(h.number)}")
            Fact("الكتاب", h.section)
            if (h.bab != null) Fact("الباب", h.bab)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("حكم المحدّثين", color = quiet, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
            if (h.grades.isEmpty()) Text("لا يوجد حكم على هذا الحديث في مصادر التطبيق.", fontSize = 16.sp)
            h.grades.forEach { g ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(g.grader, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        GradeBadge(g.cls)
                    }
                    if (g.grade != g.cls.label) Text(g.grade, fontSize = 15.sp, lineHeight = 24.sp)
                    sourceNote(g.source)?.let { Text(it, fontSize = 13.sp, color = quiet) }
                }
            }
        }
    }
    if (h.note != null) SelectionContainer { Text(h.note, fontSize = 15.sp, lineHeight = 26.sp, color = quiet) }
}

@Composable
private fun TextSizeButtons(prefs: Prefs) {
    TextButton({ prefs.resize(-2f) }, Modifier.widthIn(min = 44.dp).semantics { contentDescription = "تصغير الخط" }, contentPadding = PaddingValues(4.dp)) { Text("أ−", fontSize = 16.sp) }
    TextButton({ prefs.resize(2f) }, Modifier.widthIn(min = 44.dp).semantics { contentDescription = "تكبير الخط" }, contentPadding = PaddingValues(4.dp)) { Text("أ+", fontSize = 20.sp) }
}

/** Swipe to move through the chapter. */
@Composable
fun HadithScreen(db: HadithDb, prefs: Prefs, id: Int, back: (() -> Unit)?, shown: (Int) -> Unit = {}) {
    val ids = loaded(id) { db.hadith(id)?.let { db.idsOfSection(it.sectionId) } } ?: return
    val pager = rememberPagerState(ids.indexOf(id).coerceAtLeast(0)) { ids.size }
    LaunchedEffect(pager.settledPage) { shown(ids[pager.settledPage]) }
    val current = loaded(ids[pager.currentPage]) { db.hadith(ids[pager.currentPage]) }
    Column {
        TopBar(current?.bookName ?: "", back, current?.let { "حديث ${Ar.digits(it.number)}" }) {
            current?.let { HadithActions(it, prefs) }
        }
        HorizontalPager(pager, Modifier.weight(1f), key = { ids[it] }) { p ->
            val h = loaded(ids[p]) { db.hadith(ids[p]) }
            ScrollPage(Modifier.fillMaxHeight()) { if (h != null) HadithBody(h, prefs) }
        }
        val scope = rememberCoroutineScope()
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton({ scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }, enabled = pager.currentPage > 0) { Text("الحديث السابق") }
            Row { TextSizeButtons(prefs) }
            TextButton({ scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, enabled = pager.currentPage < ids.size - 1) { Text("الحديث التالي") }
        }
    }
}

@Composable
private fun BookChips(db: HadithDb, selected: Int?, books: List<Book> = db.books, choose: (Int?) -> Unit) =
    ChipRow(Modifier.fillMaxWidth().padding(horizontal = Gutter)) {
        FilterChip(selected == null, { choose(null) }, { Text("كل الكتب") })
        books.forEach { b -> FilterChip(selected == b.id, { choose(b.id) }, { Text(b.name) }) }
    }

@Composable
fun RandomScreen(db: HadithDb, prefs: Prefs) {
    var id by rememberSaveable { mutableStateOf<Int?>(null) }
    var none by rememberSaveable { mutableStateOf(false) }
    var hadith by remember { mutableStateOf<Hadith?>(null) }
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    suspend fun draw() {
        val n = io { db.random(prefs.randomBook, prefs.acceptedOnly, id) }
        none = n == null
        id = n
        hadith = n?.let { io { db.hadith(it) } }
        scroll.scrollTo(0)
    }
    LaunchedEffect(Unit) { val k = id; if (k == null) draw() else hadith = io { db.hadith(k) } }
    Column {
        TopBar("حديث عشوائي") { hadith?.let { HadithActions(it, prefs) } }
        BookChips(db, prefs.randomBook) { prefs.chooseBook(it); scope.launch { draw() } }
        Row(Modifier.fillMaxWidth().clickable { prefs.chooseAccepted(!prefs.acceptedOnly); scope.launch { draw() } }.padding(horizontal = Gutter + 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("الصحيح والحسن فقط", Modifier.weight(1f), fontSize = 15.sp)
            TextSizeButtons(prefs)
            Spacer(Modifier.width(8.dp))
            Switch(prefs.acceptedOnly, null)
        }
        ScrollPage(Modifier.weight(1f), scroll) {
            if (none) Text("لا يوجد حديث بهذا الاختيار. جرّب كتابًا آخر.")
            hadith?.let { HadithBody(it, prefs) }
        }
        Button({ scope.launch { draw() } }, Modifier.fillMaxWidth().padding(Gutter, 8.dp).heightIn(min = 56.dp), shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Shuffle, null); Spacer(Modifier.width(10.dp)); Text("حديث آخر", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SearchScreen(db: HadithDb, selected: Int? = null, open: (Int) -> Unit) = Column {
    var q by rememberSaveable { mutableStateOf("") }
    var book by rememberSaveable { mutableStateOf<Int?>(null) }
    var result by remember { mutableStateOf<List<Int>?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(q, book) {
        if (Ar.normalize(q).isEmpty()) { result = null; return@LaunchedEffect }
        if (result != null) delay(250)
        result = io { db.search(q, book) }
    }
    TopBar("البحث")
    OutlinedTextField(
        q, { q = it }, Modifier.fillMaxWidth().padding(horizontal = Gutter), singleLine = true, shape = RoundedCornerShape(14.dp),
        label = { Text("كلمات من الحديث أو رقمه") }, leadingIcon = { Icon(Icons.Search, null) },
        trailingIcon = { if (q.isNotEmpty()) IconButton({ q = "" }) { Icon(Icons.Close, "مسح") } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
    )
    Spacer(Modifier.height(8.dp))
    BookChips(db, book) { book = it }
    val r = result
    when {
        r == null -> Text("يمكنك الكتابة بدون تشكيل، مثل: إنما الأعمال بالنيات", Modifier.padding(Gutter + 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        r.isEmpty() -> Text("لا توجد نتائج. جرّب كلمات أقل أو اختر «كل الكتب».", Modifier.padding(Gutter + 4.dp))
        else -> {
            Text(if (r.size >= 500) "أول ٥٠٠ نتيجة. أضف كلمة لتضييق البحث." else "عدد النتائج: ${Ar.digits(r.size)}", Modifier.padding(Gutter + 4.dp, 6.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HadithList(db, r, true, selected, open)
        }
    }
}

@Composable
fun FavouritesScreen(db: HadithDb, prefs: Prefs, selected: Int? = null, open: (Int) -> Unit) = Column {
    TopBar("المفضلة")
    if (prefs.favourites.isEmpty()) Text("لم تضف أحاديث بعد. افتح أي حديث واضغط على النجمة ليظهر هنا.", Modifier.padding(Gutter + 4.dp))
    else HadithList(db, prefs.favourites, true, selected, open)
}

@Composable
fun AboutScreen(db: HadithDb, back: () -> Unit) = Column {
    TopBar("المصادر والأحكام", back)
    val t = loaded { db.totals() } ?: return@Column
    ScrollPage { Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        val p = @Composable { s: String -> Text(s, fontSize = 16.sp, lineHeight = 28.sp) }
        val head = @Composable { s: String -> Text(s, Modifier.padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
        head("النصوص")
        p("النصوص من ملفات المكتبة الشاملة ونسخة صحيح البخاري الرقمية. أما سنن النسائي (المجتبى) فمن مشروع hadith-api المفتوح، وهو الذي قورنت به بقية الكتب عدا مسند أحمد.")
        head("الأحكام")
        db.books.forEach { b -> Column { Text(b.name, fontWeight = FontWeight.Bold, fontSize = 16.sp); Text(b.gradingNote, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
        p("لون الشارة تلخيص آلي لأول حكم مذكور، والمعتمد هو نص الحكم نفسه تحت اسم المحدّث.")
        head("الراوي")
        p("استُخرج اسم الراوي الأعلى من السند آليًا، وقد يقع فيه خطأ. لم يُحدَّد الراوي في ${Ar.digits(t.second)} من ${Ar.digits(t.first)} حديثًا.")
        head("تنبيه")
        p("هذه نسخة رقمية قد يقع فيها سهو في النص أو الحكم. ارجع إلى المصدر المطبوع أو إلى أهل العلم قبل الاستدلال أو النشر.")
    } }
}
