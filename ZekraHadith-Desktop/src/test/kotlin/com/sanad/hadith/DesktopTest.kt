package com.sanad.hadith

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.*
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

private val dbFile = File("build/appResources/common/hadith.db")

class HadithDbTest : DbChecks(openHadithDb(dbFile))

/** Drives the real window content over the real database; screenshots go to build/shots. */
@OptIn(ExperimentalTestApi::class)
class DesktopTest {
    private val settings = File(Files.createTempDirectory("hadith").toFile(), "s.properties")

    private fun app(w: Int = 1180, h: Int = 780, f: DesktopComposeUiTest.() -> Unit) = runDesktopComposeUiTest(w, h) {
        val db = openHadithDb(dbFile)
        setContent { HadithTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { DesktopApp(db, Prefs(FileStore(settings))) } } }
        f()
    }
    private fun DesktopComposeUiTest.shot(n: String) {
        waitForIdle()
        val png = Image.makeFromBitmap(captureToImage().asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File("build/shots").apply { mkdirs() }.resolve("$n.png").writeBytes(png)
    }
    private fun DesktopComposeUiTest.waitText(s: String) = waitUntil(s, 20_000) { onAllNodesWithText(s, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test fun browse() = app {
        waitText("صحيح البخاري"); shot("1-books")
        onNodeWithText("سنن الترمذي").performClick(); waitText("أبواب الطهارة")
        onNodeWithText("أبواب الطهارة").performClick(); waitText("لا تقبل صلاة بغير طهور و")
        onAllNodesWithText("لا تقبل صلاة بغير طهور و", substring = true)[0].performClick(); waitText("حكم المحدّثين"); shot("2-reader")
        onNodeWithText("الحديث التالي").performClick(); waitText("سنن الترمذي، حديث رقم ٢"); waitText("حديث ٢")
        onNodeWithContentDescription("إضافة إلى المفضلة").performClick()
        onNodeWithText("المفضلة").performClick(); waitText("سنن الترمذي ٢"); shot("3-favourites")
        assertEquals(1, Prefs(FileStore(settings)).favourites.size)
    }

    @Test fun random() = app {
        onNodeWithText("عشوائي").performClick(); waitText("الراوي"); waitText("المصدر"); waitText("حكم المحدّثين"); shot("4-random")
        onNodeWithText("موطأ مالك").performClick(); waitText("موطأ مالك، حديث رقم")
        onNodeWithText("حديث آخر").performClick(); waitText("موطأ مالك، حديث رقم")
    }

    @Test fun searchSmallWindow() = app(900, 600) {
        onNodeWithText("البحث").performClick()
        onNode(hasSetTextAction()).performTextInput("الدين النصيحة"); waitText("صحيح مسلم ٥٥")
        onNodeWithText("صحيح مسلم ٥٥").performClick(); waitText("تميم الداري"); waitText("حكم المحدّثين"); shot("5-search-small")
    }
}
