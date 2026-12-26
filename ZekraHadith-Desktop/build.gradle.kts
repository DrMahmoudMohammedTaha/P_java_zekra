import java.util.zip.GZIPInputStream
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
    id("org.jetbrains.compose") version "1.13.0"
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.xerial:sqlite-jdbc:3.55.0.0")
    testImplementation(compose.desktop.uiTestJUnit4)
}

// unpacked from data/hadith.db.gz (a copy of HadithDatabase/hadith.db.gz) and installed beside the program
val unpackDb = tasks.register("unpackDb") {
    val gz = file("data/hadith.db.gz")
    val out = file("build/appResources/common/hadith.db")
    inputs.file(gz)
    outputs.file(out)
    doLast { GZIPInputStream(gz.inputStream()).use { i -> out.outputStream().use { i.copyTo(it) } } }
}
tasks.configureEach { if (name == "prepareAppResources" || name == "test") dependsOn(unpackDb) }
tasks.test { maxHeapSize = "2g"; testLogging { events("passed", "failed"); setExceptionFormat("full") } }

compose.desktop.application {
    mainClass = "com.sanad.hadith.MainKt"
    nativeDistributions {
        targetFormats(TargetFormat.Msi)
        packageName = "ZekraHadith"
        packageVersion = "1.0.0"
        description = "Zekra Hadith"
        vendor = "Zekra"
        modules("java.sql")
        appResourcesRootDir.set(layout.buildDirectory.dir("appResources"))
        windows {
            iconFile.set(file("icons/icon.ico"))
            perUserInstall = true
            menu = true
            shortcut = true
            dirChooser = true
            upgradeUuid = "6f0f2b52-3d7e-4b0e-9a55-5c1f4f6f9b21"
        }
    }
    buildTypes.release.proguard.isEnabled = false
}
