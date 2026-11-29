package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.CloudEmergencyRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("VecinoSOS", appName)
  }

  @Test
  fun `neighborhood code sanitization produces valid firestore document id`() {
    assertEquals("VEC-4821", CloudEmergencyRepository.sanitizeCode(" vec-4821! "))
    val generated = CloudEmergencyRepository.generateDefaultCode()
    assertTrue(generated.matches(Regex("^VEC-[A-Z2-9]{5}$")))
  }
}
