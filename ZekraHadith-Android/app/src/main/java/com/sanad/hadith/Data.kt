package com.sanad.hadith

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.random.Random

/** Same normalisation as norm() in tools/narrators.py; the search index is built with it. */
object Ar {
    private val marks = Regex("[\u0610-\u061a\u064b-\u065f\u0670\u06d6-\u06ed\u0640]")
    private val other = Regex("[^\u0621-\u064a0-9]+")
    fun normalize(s: String): String {
        val b = StringBuilder()
        for (c in marks.replace(s, "")) b.append(
            when (c) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ى' -> 'ي'
                'ة' -> 'ه'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                in '٠'..'٩' -> '0' + (c - '٠')
                else -> c
            }
        )
        return other.replace(b, " ").trim()
    }

    /** every word must appear, in any order; the last letters of a word may be missing */
    fun matchQuery(s: String): String = normalize(s).split(' ').filter { it.isNotEmpty() }.joinToString(" ") { "$it*" }

    fun digits(n: Any): String = n.toString().map { if (it in '0'..'9') '٠' + (it - '0') else it }.joinToString("")
}

enum class GradeClass(val key: String, val label: String) {
    SAHIH("sahih", "صحيح"), HASAN("hasan", "حسن"), DAIF("daif", "ضعيف"), MAWDU("mawdu", "موضوع"),
    OTHER("other", "انظر الحكم"), NONE("none", "لا يوجد حكم");

    companion object { fun of(k: String) = entries.first { it.key == k } }
}

data class Book(val id: Int, val name: String, val author: String, val deathAh: Int, val gradingNote: String, val count: Int)
data class Section(val id: Int, val bookId: Int, val title: String, val count: Int)
data class Row(val id: Int, val bookName: String, val number: String, val narrator: String?, val bab: String?, val preview: String, val grade: GradeClass)
data class Grade(val grader: String, val grade: String, val cls: GradeClass, val source: String)
data class Hadith(
    val id: Int, val bookId: Int, val bookName: String, val sectionId: Int, val section: String, val bab: String?, val number: String,
    val narrator: String?, val text: String, val matnStart: Int, val note: String?, val grades: List<Grade>,
) {
    val source get() = "$bookName، $section، حديث رقم ${Ar.digits(number)}"

    fun shareText() = buildString {
        append(text).append("\n\n")
        narrator?.let { append("الراوي: ").append(it).append('\n') }
        append("المصدر: ").append(source).append('\n')
        if (grades.isEmpty()) append("الحكم: لا يوجد حكم في مصادر التطبيق")
        else grades.first().let { append("الحكم: ").append(it.grade).append(" (").append(it.grader).append(")") }
    }
}

/** The little of SQLite the app needs; implemented in Platform.kt. */
interface Cols { fun isNull(i: Int): Boolean; fun getInt(i: Int): Int; fun getString(i: Int): String }
interface Sql { fun <T> list(sql: String, args: Array<String>, map: (Cols) -> T): List<T>; fun close() }

class HadithDb(private val db: Sql) {

    private fun <T> list(sql: String, vararg a: Any, map: (Cols) -> T): List<T> = db.list(sql, Array(a.size) { a[it].toString() }, map)

    private fun Cols.str(i: Int): String? = if (isNull(i)) null else getString(i)

    val books: List<Book> by lazy {
        list("SELECT id,name,author,death_ah,grading_note,hadith_count FROM books ORDER BY id") {
            Book(it.getInt(0), it.getString(1), it.getString(2), it.getInt(3), it.getString(4), it.getInt(5))
        }
    }

    fun sections(bookId: Int) = list("SELECT id,book_id,title,hadith_count FROM sections WHERE book_id=CAST(? AS INTEGER) ORDER BY id", bookId) {
        Section(it.getInt(0), it.getInt(1), it.getString(2), it.getInt(3))
    }

    fun section(id: Int) = list("SELECT id,book_id,title,hadith_count FROM sections WHERE id=CAST(? AS INTEGER)", id) {
        Section(it.getInt(0), it.getInt(1), it.getString(2), it.getInt(3))
    }.first()

    fun idsOfSection(sectionId: Int): IntArray =
        list("SELECT id FROM hadiths WHERE section_id=CAST(? AS INTEGER) ORDER BY id", sectionId) { it.getInt(0) }.toIntArray()

    private val rowSql = "SELECT h.id,b.name,h.number_label,n.name,k.title,substr(h.text,h.matn_start+1,220),h.grade_class " +
        "FROM hadiths h JOIN books b ON b.id=h.book_id LEFT JOIN narrators n ON n.id=h.narrator_id LEFT JOIN babs k ON k.id=h.bab_id "

    private fun row(c: Cols) = Row(c.getInt(0), c.getString(1), c.getString(2), c.str(3), c.str(4), c.getString(5), GradeClass.of(c.getString(6)))

    fun rows(ids: List<Int>): List<Row> {
        if (ids.isEmpty()) return emptyList()
        val m = list(rowSql + "WHERE h.id IN (${ids.joinToString(",")})", map = ::row).associateBy { it.id }
        return ids.mapNotNull { m[it] }
    }

    fun hadith(id: Int): Hadith? = list(
        "SELECT h.id,h.book_id,b.name,h.section_id,s.title,k.title,h.number_label,n.name,h.text,h.matn_start,h.note FROM hadiths h JOIN books b ON b.id=h.book_id " +
            "JOIN sections s ON s.id=h.section_id LEFT JOIN narrators n ON n.id=h.narrator_id LEFT JOIN babs k ON k.id=h.bab_id WHERE h.id=CAST(? AS INTEGER)", id
    ) { c ->
        Hadith(c.getInt(0), c.getInt(1), c.getString(2), c.getInt(3), c.getString(4), c.str(5), c.getString(6), c.str(7), c.getString(8), c.getInt(9), c.str(10), grades(id))
    }.firstOrNull()

    private fun grades(id: Int) = list("SELECT grader,grade,grade_class,source FROM grades WHERE hadith_id=CAST(? AS INTEGER) ORDER BY position", id) {
        Grade(it.getString(0), it.getString(1), GradeClass.of(it.getString(2)), it.getString(3))
    }

    /**
     * A random hadith that stands on its own (named narrator, real matn). With no book chosen, the book is drawn
     * first so that Musnad Ahmad, over a third of the database, does not crowd out the others.
     */
    fun random(bookId: Int?, acceptedOnly: Boolean, except: Int? = null, rnd: Random = Random): Int? {
        val pool = if (bookId != null) listOf(bookId) else books.map { it.id }.filter { it != KUBRA }.shuffled(rnd)
        val cls = if (acceptedOnly) "AND grade_class IN ('sahih','hasan')" else ""
        for (b in pool) {
            val where = "FROM hadiths WHERE standalone=1 AND book_id=$b $cls"
            val n = list("SELECT count(*) $where") { it.getInt(0) }.first()
            if (n == 0) continue
            repeat(4) {
                val id = list("SELECT id $where LIMIT 1 OFFSET ${rnd.nextInt(n)}") { it.getInt(0) }.first()
                if (id != except) return id
            }
        }
        return null
    }

    /** ids of the hadiths holding every word of [query]; a query of digits finds that hadith number in each book */
    fun search(query: String, bookId: Int?, limit: Int = 500): List<Int> {
        val q = Ar.normalize(query)
        if (q.isEmpty()) return emptyList()
        val book = if (bookId != null) " AND book_id=$bookId" else ""
        if (q.all { it in '0'..'9' }) {
            val n = q.toIntOrNull() ?: return emptyList()
            return list("SELECT id FROM hadiths WHERE number=$n$book ORDER BY id LIMIT $limit") { it.getInt(0) }
        }
        if (q.length < 2) return emptyList()
        return list("SELECT id FROM hadiths WHERE id IN (SELECT docid FROM hadith_fts WHERE hadith_fts MATCH ?)$book ORDER BY id LIMIT $limit", Ar.matchQuery(q)) { it.getInt(0) }
    }

    fun totals(): Pair<Int, Int> = list("SELECT (SELECT count(*) FROM hadiths),(SELECT count(*) FROM hadiths WHERE narrator_id IS NULL)") { it.getInt(0) to it.getInt(1) }.first()

    fun close() = db.close()

    companion object {
        const val KUBRA = 9
        /** raise together with PRAGMA user_version in tools/build_db.py when the database changes */
        const val VERSION = 1
    }
}

/** Favourites and reading preferences, observable by the UI. */
class Prefs(private val store: Store) {
    interface Store { fun get(key: String): String?; fun put(key: String, value: String) }

    var favourites by mutableStateOf(store.get("fav").orEmpty().split(',').mapNotNull { it.toIntOrNull() })
        private set
    var textSize by mutableFloatStateOf(store.get("size")?.toFloatOrNull() ?: 21f)
        private set
    var acceptedOnly by mutableStateOf(store.get("accepted") != "false")
        private set
    var randomBook by mutableStateOf(store.get("rbook")?.toIntOrNull()?.takeIf { it > 0 })
        private set

    fun toggleFavourite(id: Int) {
        favourites = if (id in favourites) favourites - id else listOf(id) + favourites
        store.put("fav", favourites.joinToString(","))
    }
    fun resize(by: Float) { textSize = (textSize + by).coerceIn(15f, 39f); store.put("size", textSize.toString()) }
    fun chooseAccepted(v: Boolean) { acceptedOnly = v; store.put("accepted", v.toString()) }
    fun chooseBook(v: Int?) { randomBook = v; store.put("rbook", (v ?: 0).toString()) }
}
