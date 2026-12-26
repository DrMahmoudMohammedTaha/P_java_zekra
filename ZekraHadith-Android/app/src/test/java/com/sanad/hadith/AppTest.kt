package com.sanad.hadith

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.activity.ComponentActivity
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Drives the real screens over the real database; screenshots go to build/shots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ar-w400dp-h860dp-xhdpi")
class AppTest {
    @get:Rule val c = createAndroidComposeRule<ComponentActivity>()
    private val db = openHadithDb(File("build/db/hadith.db"))

    private fun shot(n: String) {
        c.waitForIdle()
        File("build/shots").apply { mkdirs() }.resolve("$n.png").outputStream().use { c.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 90, it) }
    }
    private fun waitText(s: String) = c.waitUntil(20_000) { c.onAllNodesWithText(s, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Before fun start() { c.setContent { HadithTheme { App(db, androidPrefs(c.activity)) } } }

    @Test fun browse() {
        waitText("صحيح البخاري"); shot("1-books")
        c.onNodeWithText("سنن الترمذي").performClick(); waitText("الطهارة"); shot("2-sections")
        c.onAllNodesWithText("الطهارة", substring = true)[0].performClick(); waitText("لا تقبل صلاة بغير طهور و"); shot("3-list")
        c.onAllNodesWithText("لا تقبل صلاة بغير طهور و", substring = true)[0].performClick(); waitText("حكم المحدّثين"); shot("4-hadith")
        c.onNodeWithText("الحديث التالي").performClick(); waitText("حديث ٢")
        c.onNodeWithContentDescription("إضافة إلى المفضلة").performClick()
        c.onNodeWithText("المفضلة").performClick(); waitText("سنن الترمذي ٢"); shot("5-favourites")
    }

    @Test fun random() {
        c.onNodeWithText("حديث عشوائي").performClick(); waitText("الراوي"); waitText("المصدر"); waitText("حكم المحدّثين"); shot("6-random")
        c.onNodeWithText("حديث آخر").performClick(); waitText("الراوي")
        c.onNodeWithText("سنن أبي داود").performScrollTo().performClick(); waitText("سنن أبي داود، حديث رقم"); shot("7-random-abudawud")
    }

    @Test @Config(sdk = [34], qualifiers = "ar-w400dp-h860dp-night-xhdpi") fun searchDark() {
        c.onNodeWithText("البحث").performClick(); shot("8-search-empty")
        c.onNode(hasSetTextAction()).performTextInput("الدين النصيحة"); waitText("عدد النتائج"); waitText("صحيح مسلم ٥٥"); shot("9-search")
        c.onAllNodesWithText("صحيح مسلم ٥٥")[0].performClick(); waitText("تميم الداري"); shot("10-dark-hadith")
    }

    @Test @Config(sdk = [34], qualifiers = "ar-w320dp-h600dp-xhdpi", fontScale = 1.5f) fun smallScreenLargeText() {
        waitText("صحيح البخاري"); shot("11-small-books")
        c.onNodeWithText("حديث عشوائي").performClick(); waitText("الراوي"); shot("12-small-random")
        c.onNodeWithText("الكتب").performClick(); c.onNodeWithContentDescription("عن المصادر والأحكام").performClick(); waitText("تنبيه"); shot("13-about")
    }
}
