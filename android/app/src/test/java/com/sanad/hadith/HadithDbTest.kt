package com.sanad.hadith

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HadithDbTest {
    private val db = HadithDb.open(File("build/db/hadith.db"))

    @Test fun searchIgnoresDiacriticsAndSpelling() {
        val r = db.search("إِنَّمَا الأَعْمَالُ بِالنِّيَّاتِ", 1).map { db.hadith(it)!! }
        val h = r.first { it.number == "1" }
        assertEquals("عمر بن الخطاب", h.narrator)
        assertEquals("البخاري", h.grades.first().grader)
        assertEquals(db.search("انما الاعمال بالنيات", 1), r.map { it.id })
    }

    @Test fun searchByNumberAcceptsArabicDigits() {
        assertEquals(db.search("1987", 4), db.search("١٩٨٧", 4))
        assertEquals("أبو ذر الغفاري", db.hadith(db.search("١٩٨٧", 4).first())!!.narrator)
    }

    @Test fun hostileOrEmptySearchIsHarmless() {
        for (q in listOf("", " ", "\"", "*", "a OR b", "' OR 1=1 --", "()", "-", "ا")) db.search(q, null)
    }

    @Test fun randomAlwaysHasNarratorSourceAndGrade() {
        val rnd = Random(4)
        val seen = HashSet<Int>()
        repeat(300) {
            val h = db.hadith(db.random(null, true, null, rnd)!!)!!
            assertNotNull(h.narrator); assertTrue(h.grades.isNotEmpty()); assertTrue(h.matnStart in 1 until h.text.length)
            assertTrue(h.grades.first().cls in listOf(GradeClass.SAHIH, GradeClass.HASAN))
            seen += h.bookId
        }
        assertEquals((1..8).toSet(), seen)
    }

    @Test fun randomHonoursBookAndDoesNotRepeat() {
        var last: Int? = null
        repeat(50) { val id = db.random(6, false, last)!!; assertNotEquals(last, id); assertEquals(6, db.hadith(id)!!.bookId); last = id }
    }

    @Test fun everySectionListsItsHadiths() {
        for (b in db.books) assertEquals(b.count, db.sections(b.id).sumOf { it.count })
        val s = db.sections(8).maxBy { it.count }
        assertEquals(s.count, db.idsOfSection(s.id).size)
    }
}
