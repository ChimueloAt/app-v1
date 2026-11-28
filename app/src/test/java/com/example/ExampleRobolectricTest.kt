package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.EmergencyAlertEntity
import com.example.data.model.EmergencyType
import com.example.util.AlertShareHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
  fun `share text and deep link roundtrip preserves original location`() {
    val original =
      EmergencyAlertEntity(
        senderName = "Carlos",
        houseReference = "Casa 12",
        emergencyType = EmergencyType.MEDICAL.name,
        latitude = -33.4489,
        longitude = -70.6693,
        accuracyMeters = 14f,
        address = "Av. Libertador 123, Santiago",
        createdAtMillis = 1_700_000_000_000L,
      )

    val shareText = AlertShareHelper.buildShareText(original)
    assertTrue(shareText.contains("maps.google.com/?q=-33.448900,-70.669300"))
    assertTrue(shareText.contains("vecinosos://alerta"))

    val parsed = AlertShareHelper.parseIncomingAlertTextOrUri(shareText)
    assertNotNull(parsed)
    assertEquals("Carlos", parsed?.senderName)
    assertEquals("Casa 12", parsed?.houseReference)
    assertEquals(EmergencyType.MEDICAL.name, parsed?.emergencyType)
    assertEquals(-33.4489, parsed?.latitude ?: 0.0, 0.0001)
    assertEquals(-70.6693, parsed?.longitude ?: 0.0, 0.0001)
    assertEquals("Av. Libertador 123, Santiago", parsed?.address)
    assertTrue(parsed?.isIncomingNeighbor == true)
  }
}
