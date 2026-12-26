package com.sanad.hadith

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { HadithTheme { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Loader() } } }
    }
}

@Composable
private fun Loader() {
    val ctx = LocalContext.current
    var db by remember { mutableStateOf<HadithDb?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val prefs = remember { androidPrefs(ctx) }
    LaunchedEffect(attempt) {
        error = null
        try {
            db = withContext(Dispatchers.IO) { hadithDb(ctx).also { it.books } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: e.toString()
        }
    }
    db?.let { App(it, prefs); return }
    Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (error == null) {
                CircularProgressIndicator()
                Text("يجري تجهيز الأحاديث لأول مرة", textAlign = TextAlign.Center)
            } else {
                Text("لم تكتمل تهيئة الأحاديث. تأكد من وجود ١٥٠ ميجابايت خالية ثم أعد المحاولة.", textAlign = TextAlign.Center)
                Text(error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button({ attempt++ }) { Text("إعادة المحاولة") }
            }
        }
    }
}

private val tabs = listOf(
    Triple("books", "الكتب", Icons.Book), Triple("random", "عشوائي", Icons.Shuffle),
    Triple("search", "البحث", Icons.Search), Triple("fav", "المفضلة", Icons.Star),
)

/** Routes are short strings ("sec:30002") kept in a saveable back stack. */
@Composable
fun App(db: HadithDb, prefs: Prefs) {
    var stack by rememberSaveable { mutableStateOf(arrayListOf("books")) }
    val holder = rememberSaveableStateHolder()
    val route = stack.last()
    val go: (String) -> Unit = { stack = ArrayList(stack + it) }
    val back: () -> Unit = {
        if (stack.size > 1) {
            holder.removeState(stack.last())
            stack = ArrayList(stack.dropLast(1))
        }
    }
    val tab: (String) -> Unit = { t -> if (stack != listOf(t)) stack = if (t == "books") arrayListOf(t) else arrayListOf("books", t) }
    BackHandler(stack.size > 1) { back() }
    val current = stack.last { r -> tabs.any { it.first == r } }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEach { (r, label, icon) ->
                    NavigationBarItem(selected = current == r, onClick = { tab(r) }, icon = { Icon(icon, null) }, label = { Text(label) })
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
            holder.SaveableStateProvider(route) {
                val arg = route.substringAfter(':', "0").toInt()
                when (route.substringBefore(':')) {
                    "books" -> BooksScreen(db, { go("book:$it") }, { tab("random") }, { go("about") })
                    "book" -> SectionsScreen(db, arg, back) { go("sec:$it") }
                    "sec" -> SectionScreen(db, arg, back) { go("h:$it") }
                    "h" -> HadithScreen(db, prefs, arg, back)
                    "random" -> RandomScreen(db, prefs)
                    "search" -> SearchScreen(db) { go("h:$it") }
                    "fav" -> FavouritesScreen(db, prefs) { go("h:$it") }
                    "about" -> AboutScreen(db, back)
                }
            }
        }
    }
}
