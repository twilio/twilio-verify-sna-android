/*
 * Copyright (c) 2022 Twilio Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.twilio.verify_sna

import com.google.common.truth.Truth.assertThat
import com.twilio.verify_sna.common.EMULATOR_DETECTED_REASON
import com.twilio.verify_sna.common.TwilioVerifySnaException
import com.twilio.verify_sna.domain.requestmanager.RequestManager
import com.twilio.verify_sna.domain.twilioverifysna.ConcreteTwilioVerifySna
import com.twilio.verify_sna.hardware.EmulatorDetectionHelper
import com.twilio.verify_sna.networking.NetworkRequestResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TwilioVerifySnaTest {

  private val requestManager: RequestManager = mockk()
  private val emulatorDetectionHelper: EmulatorDetectionHelper = mockk()
  private lateinit var twilioVerifySna: TwilioVerifySna

  @Before
  fun setUp() {
    every { emulatorDetectionHelper() } returns false
    twilioVerifySna = ConcreteTwilioVerifySna(requestManager, emulatorDetectionHelper)
  }

  @Test
  fun `Process invalid Url`() {
    runBlocking {
      val url = "invalidurl"

      val processUrlResult = withContext(Dispatchers.IO) {
        twilioVerifySna.processUrl(url)
      }

      val actualResult = processUrlResult as? ProcessUrlResult.Fail
      Assert.assertNotNull(actualResult)
      Assert.assertTrue(
        actualResult?.twilioVerifySnaException is TwilioVerifySnaException.InvalidUrlException
      )
    }
  }

  @Test
  fun `Process an Url returns Success result`() {
    runBlocking {
      val networkRequestResult = NetworkRequestResult(
        200, "ErrorCode=0&ErrorDescription=Success&Carrier=VZW"
      )
      val url = "https://www.test.com"

      coEvery { requestManager.processUrl(url) } returns networkRequestResult

      val result = withContext(Dispatchers.IO) {
        twilioVerifySna.processUrl(url)
      }

      assertThat(result).isEqualTo(ProcessUrlResult.Success(networkRequestResult))
    }
  }

  @Test
  fun `Process an Url throws a verify Sna exception`() {
    runBlocking {
      val twilioVerifySnaException: TwilioVerifySnaException =
        TwilioVerifySnaException.NetworkRequestTimeoutException
      val url = "https://www.test.com"

      coEvery { requestManager.processUrl(url) } throws twilioVerifySnaException

      val processUrlResult = withContext(Dispatchers.IO) {
        twilioVerifySna.processUrl(url)
      }

      val actualResult = processUrlResult as? ProcessUrlResult.Fail
      Assert.assertNotNull(actualResult)
      assertThat(
        actualResult?.twilioVerifySnaException
      ).isEqualTo(twilioVerifySnaException)
    }
  }

  @Test
  fun `Process an Url throws an unexpected exception`() {
    runBlocking {
      val exception = Exception()
      val url = "https://www.test.com"

      coEvery { requestManager.processUrl(url) } throws exception

      val processUrlResult = withContext(Dispatchers.IO) {
        twilioVerifySna.processUrl(url)
      }

      val actualResult = processUrlResult as? ProcessUrlResult.Fail
      Assert.assertNotNull(actualResult)
      Assert.assertTrue(
        actualResult?.twilioVerifySnaException is TwilioVerifySnaException.UnexpectedException
      )
    }
  }

  @Test
  fun `Process on main thread not permitted`() {
    runBlocking {
      val url = "https://www.test.com"

      val processUrlResult = twilioVerifySna.processUrl(url)

      val actualResult = processUrlResult as? ProcessUrlResult.Fail
      Assert.assertNotNull(actualResult)
      Assert.assertTrue(
        actualResult?.twilioVerifySnaException is TwilioVerifySnaException.RunInMainThreadException
      )
    }
  }

  @Test
  fun `The request receives an empty response`() {
    runBlocking {
      val url = "https://www.test.com"

      coEvery { requestManager.processUrl(url) } throws TwilioVerifySnaException.NoResultFromUrl("")

      val processUrlResult = withContext(Dispatchers.IO) {
        twilioVerifySna.processUrl(url)
      }

      val actualResult = processUrlResult as? ProcessUrlResult.Fail
      Assert.assertNotNull(actualResult)
      Assert.assertTrue(
        actualResult?.twilioVerifySnaException is TwilioVerifySnaException.NoResultFromUrl
      )
    }
  }

  @Test
  fun `The request gets invalid response`() {
    runBlocking {
      val url = "https://www.test.com"

      coEvery { requestManager.processUrl(url) } returns NetworkRequestResult(
        200, "ErrorCode=10&ErrorDescription=Failed&Carrier=VZW"
      )

      val processUrlResult = withContext(Dispatchers.IO) {
        twilioVerifySna.processUrl(url)
      }

      val actualResult = processUrlResult as? ProcessUrlResult.Fail
      Assert.assertNotNull(actualResult)
      Assert.assertTrue(
        actualResult?.twilioVerifySnaException is TwilioVerifySnaException.NoResultFromUrl
      )
    }
  }

  @Test
  fun `Process an Url on an emulator fails before performing the request`() {
    runBlocking {
      val url = "https://www.test.com"
      every { emulatorDetectionHelper() } returns true

      val processUrlResult = withContext(Dispatchers.IO) {
        twilioVerifySna.processUrl(url)
      }

      val actualResult = processUrlResult as? ProcessUrlResult.Fail
      Assert.assertNotNull(actualResult)
      assertThat(actualResult?.twilioVerifySnaException)
        .isEqualTo(TwilioVerifySnaException.CellularNetworkNotAvailable(EMULATOR_DETECTED_REASON))
      assertThat(actualResult?.twilioVerifySnaException?.message).contains("Emulator detected")
      coVerify(exactly = 0) { requestManager.processUrl(any()) }
    }
  }

  @Test
  fun `Process an Url on a physical device performs the request`() {
    runBlocking {
      val url = "https://www.test.com"
      val networkRequestResult = NetworkRequestResult(
        200, "ErrorCode=0&ErrorDescription=Success&Carrier=VZW"
      )
      coEvery { requestManager.processUrl(url) } returns networkRequestResult

      val result = withContext(Dispatchers.IO) {
        twilioVerifySna.processUrl(url)
      }

      assertThat(result).isEqualTo(ProcessUrlResult.Success(networkRequestResult))
      verify(exactly = 1) { emulatorDetectionHelper() }
      coVerify(exactly = 1) { requestManager.processUrl(url) }
    }
  }

  @Test
  fun `An invalid Url is reported before the emulator check`() {
    runBlocking {
      every { emulatorDetectionHelper() } returns true

      val processUrlResult = withContext(Dispatchers.IO) {
        twilioVerifySna.processUrl("invalidurl")
      }

      val actualResult = processUrlResult as? ProcessUrlResult.Fail
      assertThat(actualResult?.twilioVerifySnaException)
        .isEqualTo(TwilioVerifySnaException.InvalidUrlException)
      verify(exactly = 0) { emulatorDetectionHelper() }
    }
  }

  @Test
  fun `Running on the main thread is reported before the emulator check`() {
    runBlocking {
      every { emulatorDetectionHelper() } returns true

      val processUrlResult = twilioVerifySna.processUrl("https://www.test.com")

      val actualResult = processUrlResult as? ProcessUrlResult.Fail
      assertThat(actualResult?.twilioVerifySnaException)
        .isEqualTo(TwilioVerifySnaException.RunInMainThreadException)
      verify(exactly = 0) { emulatorDetectionHelper() }
    }
  }

  @Test
  fun `isAvailable is true when not an emulator and cellular is available`() {
    every { requestManager.checkCellularAvailability() } returns null

    assertThat(twilioVerifySna.isAvailable()).isTrue()
  }

  @Test
  fun `isAvailable is false on an emulator without checking the request manager`() {
    every { emulatorDetectionHelper() } returns true

    assertThat(twilioVerifySna.isAvailable()).isFalse()
    verify(exactly = 0) { requestManager.checkCellularAvailability() }
  }

  @Test
  fun `isAvailable is false when the request manager reports cellular unavailable`() {
    every { requestManager.checkCellularAvailability() } returns
      TwilioVerifySnaException.CellularNetworkNotAvailable("Mobile data is disabled")

    assertThat(twilioVerifySna.isAvailable()).isFalse()
  }

  @Test
  fun `isAvailable can be called on the main thread`() {
    every { requestManager.checkCellularAvailability() } returns null

    assertThat(twilioVerifySna.isAvailable()).isTrue()
  }
}
