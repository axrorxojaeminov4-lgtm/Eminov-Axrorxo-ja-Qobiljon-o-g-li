package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import com.example.data.model.UserSettings
import com.example.util.ImportExportParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("LexiMaster", appName)
  }

  @Test
  fun `backup json preserves settings`() {
    val settings = UserSettings(
      themeMode = ThemeMode.DARK,
      language = AppLanguage.UZ,
      dailyGoal = 30,
      autoSpeakInStudy = true
    )
    val json = ImportExportParser.exportBackupJson(emptyList(), emptyList(), emptyList(), emptyList(), settings)
    val payload = ImportExportParser.parseBackupJson(json)
    assertNotNull(payload?.settings)
    assertEquals(ThemeMode.DARK, payload?.settings?.themeMode)
    assertEquals(AppLanguage.UZ, payload?.settings?.language)
    assertEquals(30, payload?.settings?.dailyGoal)
    assertEquals(true, payload?.settings?.autoSpeakInStudy)
  }
}
