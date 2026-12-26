package com.sanad.hadith

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import java.io.File

// Everything that touches Android itself; the other files are plain Compose and Kotlin.

/** Android's serif fallback for Arabic is Noto Naskh, the reading face; the interface keeps the default. */
val Naskh: FontFamily = FontFamily.Serif
val UiType = Typography()

@Composable fun BoxScope.Scrollbar(state: LazyListState) {}
@Composable fun BoxScope.Scrollbar(state: ScrollState) {}

@Composable
fun ChipRow(modifier: Modifier, content: @Composable () -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()).then(modifier), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }

@Composable
fun rememberCopy(): (String) -> Unit {
    val ctx = LocalContext.current
    return { text ->
        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("حديث", text))
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(ctx, "نُسخ الحديث", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun rememberShare(): ((String) -> Unit)? {
    val ctx = LocalContext.current
    return { text -> ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)) }
}

private class AndroidSql(private val db: SQLiteDatabase) : Sql {
    private class Row(val c: Cursor) : Cols {
        override fun isNull(i: Int) = c.isNull(i)
        override fun getInt(i: Int) = c.getInt(i)
        override fun getString(i: Int): String = c.getString(i)
    }
    override fun <T> list(sql: String, args: Array<String>, map: (Cols) -> T): List<T> =
        db.rawQuery(sql, args).use { c -> val r = Row(c); ArrayList<T>(c.count).apply { while (c.moveToNext()) add(map(r)) } }
    override fun close() = db.close()
}

fun openHadithDb(f: File) = HadithDb(AndroidSql(SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)))

@Volatile private var instance: HadithDb? = null
private val lock = Any()

/** Copies the packaged database on first run; call off the main thread. */
fun hadithDb(ctx: Context): HadithDb = instance ?: synchronized(lock) {
    instance ?: run {
        val app = ctx.applicationContext
        val f = app.getDatabasePath("hadith-v${HadithDb.VERSION}.db")
        if (!f.exists()) {
            val dir = f.parentFile!!.apply { mkdirs() }
            dir.listFiles { x -> x.name.startsWith("hadith-v") }?.forEach { it.delete() }
            val tmp = File(dir, "hadith-v${HadithDb.VERSION}.part")
            app.assets.open("hadith.db").use { i -> tmp.outputStream().use { o -> i.copyTo(o, 1 shl 16); o.fd.sync() } }
            check(tmp.renameTo(f)) { "تعذر حفظ قاعدة البيانات" }
        }
        openHadithDb(f)
    }.also { instance = it }
}

fun androidPrefs(ctx: Context): Prefs {
    val p = ctx.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    return Prefs(object : Prefs.Store {
        override fun get(key: String) = p.all[key]?.toString() // version 1.0 stored numbers and booleans
        override fun put(key: String, value: String) = p.edit().putString(key, value).apply()
    })
}
