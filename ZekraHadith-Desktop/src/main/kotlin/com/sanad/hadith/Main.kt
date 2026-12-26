package com.sanad.hadith

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension
import java.io.File

private val tabs = listOf(
    Triple("books", "الكتب", Icons.Book), Triple("random", "عشوائي", Icons.Shuffle),
    Triple("search", "البحث", Icons.Search), Triple("fav", "المفضلة", Icons.Star),
)

/** Where the user is: a tab, the path inside the books tab, and the hadith open beside the list. */
class Nav {
    var tab by mutableStateOf("books")
    var books by mutableStateOf(listOf("books"))
    /** the counter lets the same hadith be opened again after paging away from it */
    var opened by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    var shown by mutableStateOf<Int?>(null)

    fun open(id: Int) { opened = id to (opened?.second ?: 0) + 1; shown = id }
    fun back() { if (tab == "books" && books.size > 1) books = books.dropLast(1) }
}

@Composable
fun DesktopApp(db: HadithDb, prefs: Prefs, nav: Nav = remember { Nav() }) = Row(Modifier.fillMaxSize()) {
    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Spacer(Modifier.height(8.dp))
        tabs.forEach { (r, label, icon) ->
            NavigationRailItem(nav.tab == r, { if (nav.tab == r && r == "books") nav.books = listOf("books"); nav.tab = r }, { Icon(icon, null) }, label = { Text(label) })
        }
    }
    val holder = rememberSaveableStateHolder()
    if (nav.tab == "random") { holder.SaveableStateProvider("random") { RandomScreen(db, prefs) }; return@Row }
    val route = if (nav.tab == "books") nav.books.last() else nav.tab
    Box(Modifier.width(420.dp).fillMaxHeight()) {
        holder.SaveableStateProvider(route) {
            val arg = route.substringAfter(':', "0").toInt()
            when (route.substringBefore(':')) {
                "books" -> BooksScreen(db, { nav.books += "book:$it" }, { nav.tab = "random" }, { nav.books += "about" })
                "book" -> SectionsScreen(db, arg, nav::back) { nav.books += "sec:$it" }
                "sec" -> SectionScreen(db, arg, nav::back, nav.shown, nav::open)
                "about" -> AboutScreen(db, nav::back)
                "search" -> SearchScreen(db, nav.shown, nav::open)
                "fav" -> FavouritesScreen(db, prefs, nav.shown, nav::open)
            }
        }
    }
    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Box(Modifier.weight(1f).fillMaxHeight()) {
        val o = nav.opened
        if (o != null) key(o) { HadithScreen(db, prefs, o.first, null) { nav.shown = it } }
        else Text("اختر حديثًا من القائمة ليظهر هنا", Modifier.align(Alignment.Center).padding(32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** beside the installed program, or in build/ when run from Gradle */
private fun database() = File(System.getProperty("compose.application.resources.dir") ?: "build/appResources/common", "hadith.db")

fun main() {
    val db = runCatching { openHadithDb(database()).also { it.books } }
    val prefs = Prefs(FileStore(settingsFile()))
    val nav = Nav()
    val icon = Nav::class.java.getResourceAsStream("/icon.png")!!.use { BitmapPainter(loadImageBitmap(it)) }
    application {
        Window(
            ::exitApplication, rememberWindowState(size = DpSize(1180.dp, 780.dp), position = WindowPosition(Alignment.Center)), title = "ذكرى الحديث", icon = icon,
            onPreviewKeyEvent = {
                if (it.type != KeyEventType.KeyDown) false
                else if (it.isCtrlPressed && it.key == Key.F) { nav.tab = "search"; true }
                else if (it.isCtrlPressed && it.key == Key.R) { nav.tab = "random"; true }
                else if (it.key == Key.Escape) { nav.back(); true }
                else false
            },
        ) {
            window.minimumSize = Dimension(900, 600)
            HadithTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    db.onSuccess { DesktopApp(it, prefs, nav) }.onFailure {
                        Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) { Text("تعذر فتح قاعدة الأحاديث. أعد تثبيت البرنامج.\n${it.message}", textAlign = TextAlign.Center) }
                    }
                }
            }
        }
    }
}
