package com.sanad.hadith

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HadithDbTest : DbChecks(openHadithDb(File("build/db/hadith.db")))
