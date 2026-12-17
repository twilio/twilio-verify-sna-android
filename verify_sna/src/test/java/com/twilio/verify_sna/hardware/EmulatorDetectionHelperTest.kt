package com.twilio.verify_sna.hardware

import android.os.Build
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class EmulatorDetectionHelperTest {

  private val buildFields = listOf(
    "BRAND", "DEVICE", "FINGERPRINT", "HARDWARE", "MODEL", "MANUFACTURER", "PRODUCT"
  )
  private val originalValues = mutableMapOf<String, String>()

  private val helper = EmulatorDetectionHelperImpl()

  @Before
  fun setUp() {
    buildFields.forEach { originalValues[it] = ReflectionHelpers.getStaticField<String>(Build::class.java, it) }
    // Start from a real physical device so each test only flips the field under test.
    setBuild(
      "BRAND" to "google",
      "DEVICE" to "oriole",
      "FINGERPRINT" to "google/oriole/oriole:13/TQ3A.230805.001/10316531:user/release-keys",
      "HARDWARE" to "oriole",
      "MODEL" to "Pixel 6",
      "MANUFACTURER" to "Google",
      "PRODUCT" to "oriole"
    )
  }

  @After
  fun tearDown() {
    originalValues.forEach { (field, value) ->
      ReflectionHelpers.setStaticField(Build::class.java, field, value)
    }
  }

  private fun setBuild(vararg values: Pair<String, String>) {
    values.forEach { (field, value) ->
      ReflectionHelpers.setStaticField(Build::class.java, field, value)
    }
  }

  @Test
  fun `Returns false on a physical device`() {
    assertThat(helper()).isFalse()
  }

  @Test
  fun `Returns true when brand and device both start with generic`() {
    setBuild("BRAND" to "generic_x86", "DEVICE" to "generic_x86")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns false when only the brand starts with generic`() {
    setBuild("BRAND" to "generic")

    assertThat(helper()).isFalse()
  }

  @Test
  fun `Returns false when only the device starts with generic`() {
    setBuild("DEVICE" to "generic_x86")

    assertThat(helper()).isFalse()
  }

  @Test
  fun `Returns true when fingerprint starts with generic`() {
    setBuild("FINGERPRINT" to "generic/sdk_gphone_x86/generic_x86:11/RSR1.201211.001/1:userdebug/dev-keys")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when fingerprint starts with unknown`() {
    setBuild("FINGERPRINT" to "unknown/sdk_phone/generic:10/QSR1/1:eng/test-keys")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when hardware is goldfish`() {
    setBuild("HARDWARE" to "goldfish")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when hardware is ranchu`() {
    setBuild("HARDWARE" to "ranchu")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when model contains google_sdk`() {
    setBuild("MODEL" to "google_sdk")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when model contains Emulator`() {
    setBuild("MODEL" to "Android Emulator")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when model is Android SDK built for x86`() {
    setBuild("MODEL" to "Android SDK built for x86")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when manufacturer is Genymotion`() {
    setBuild("MANUFACTURER" to "Genymotion")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when product contains sdk_google`() {
    setBuild("PRODUCT" to "sdk_google_phone_x86")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when product contains google_sdk`() {
    setBuild("PRODUCT" to "google_sdk")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when product contains sdk`() {
    setBuild("PRODUCT" to "sdk_gphone64_arm64")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when product contains vbox86p`() {
    setBuild("PRODUCT" to "vbox86p")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when product contains emulator`() {
    setBuild("PRODUCT" to "emulator64_x86_64")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Returns true when product contains simulator`() {
    setBuild("PRODUCT" to "simulator")

    assertThat(helper()).isTrue()
  }

  @Test
  fun `Matching is case sensitive`() {
    setBuild("MODEL" to "emulator", "HARDWARE" to "GOLDFISH")

    assertThat(helper()).isFalse()
  }
}
