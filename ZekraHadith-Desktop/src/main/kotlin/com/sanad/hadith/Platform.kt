package com.sanad.hadith

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.defaultScrollbarStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.v2.ScrollbarAdapter
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.sql.Connection
import java.sql.ResultSet
import java.util.Properties
import org.sqlite.SQLiteConfig

// Everything that touches the desktop itself; the other files are plain Compose and Kotlin.

/** The system serif (Times New Roman on Windows) has a full Arabic naskh with diacritics. */
val Naskh: FontFamily = FontFamily.Serif
val UiType = Typography()

@Composable fun BoxScope.Scrollbar(state: LazyListState) = Bar(rememberScrollbarAdapter(state))
@Composable fun BoxScope.Scrollbar(state: ScrollState) = Bar(rememberScrollbarAdapter(state))

@Composable
private fun BoxScope.Bar(adapter: ScrollbarAdapter) = VerticalScrollbar(
    adapter, Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(2.dp),
    style = defaultScrollbarStyle().copy(unhoverColor = MaterialTheme.colorScheme.outline.copy(alpha = .45f), hoverColor = MaterialTheme.colorScheme.outline),
)

/** A mouse cannot drag a sideways row, so the chips wrap. */
@Composable
fun ChipRow(modifier: Modifier, content: @Composable () -> Unit) = FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }

@Composable
fun rememberCopy(): (String) -> Unit = { text -> Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null) }

/** no share sheet on the desktop; copying covers it */
@Composable
fun rememberShare(): ((String) -> Unit)? = null

private class JdbcSql(private val db: Connection) : Sql {
    private class Row(val r: ResultSet) : Cols {
        override fun isNull(i: Int) = r.getObject(i + 1) == null
        override fun getInt(i: Int) = r.getInt(i + 1)
        override fun getString(i: Int): String = r.getString(i + 1)
    }
    @Synchronized
    override fun <T> list(sql: String, args: Array<String>, map: (Cols) -> T): List<T> = db.prepareStatement(sql).use { s ->
        args.forEachIndexed { i, a -> s.setString(i + 1, a) }
        s.executeQuery().use { r -> val row = Row(r); ArrayList<T>().apply { while (r.next()) add(map(row)) } }
    }
    @Synchronized override fun close() = db.close()
}

fun openHadithDb(f: File): HadithDb {
    check(f.isFile) { "ملف الأحاديث غير موجود: $f" }
    return HadithDb(JdbcSql(SQLiteConfig().apply { setReadOnly(true) }.createConnection("jdbc:sqlite:${f.absolutePath}")))
}

/** Settings in one small file, replaced whole so that a crash cannot leave half of it. */
class FileStore(private val file: File) : Prefs.Store {
    private val p = Properties().apply { if (file.isFile) runCatching { file.inputStream().use { load(it) } } }
    override fun get(key: String): String? = p.getProperty(key)
    override fun put(key: String, value: String) {
        p.setProperty(key, value)
        file.absoluteFile.parentFile.mkdirs()
        val tmp = File(file.path + ".part")
        tmp.outputStream().use { p.store(it, null) }
        Files.move(tmp.toPath(), file.toPath(), REPLACE_EXISTING)
    }
}

fun settingsFile(): File {
    val home = System.getProperty("user.home")
    val os = System.getProperty("os.name")
    val dir = when {
        os.startsWith("Windows") -> System.getenv("APPDATA") ?: home
        os.startsWith("Mac") -> "$home/Library/Application Support"
        else -> System.getenv("XDG_CONFIG_HOME") ?: "$home/.config"
    }
    return File(dir, "ZekraHadith/settings.properties")
}
