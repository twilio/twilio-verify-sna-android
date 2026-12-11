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

package com.twilio.verify_sna.domain.twilioverifysna

import android.os.Looper
import android.util.Patterns
import com.twilio.verify_sna.ProcessUrlResult
import com.twilio.verify_sna.TwilioVerifySna
import com.twilio.verify_sna.common.EMULATOR_DETECTED_REASON
import com.twilio.verify_sna.common.Logger
import com.twilio.verify_sna.common.TwilioVerifySnaException
import com.twilio.verify_sna.domain.requestmanager.RequestManager
import com.twilio.verify_sna.hardware.EmulatorDetectionHelper

/**
 * Constant used for validating the SNA URL results, this may change if the provider changes the implementation.
 */
private const val SUCCESS_PATH = "ErrorCode=0&ErrorDescription=Success"

class ConcreteTwilioVerifySna(
  private val requestManager: RequestManager,
  private val emulatorDetectionHelper: EmulatorDetectionHelper
) : TwilioVerifySna {

  override fun isAvailable(): Boolean {
    val unavailable = checkAvailability()
    Logger.log("SNA availability: ${unavailable?.message ?: "available"}")
    return unavailable == null
  }

  private fun checkAvailability(): TwilioVerifySnaException.CellularNetworkNotAvailable? {
    if (emulatorDetectionHelper()) {
      return TwilioVerifySnaException.CellularNetworkNotAvailable(EMULATOR_DETECTED_REASON)
    }
    return requestManager.checkCellularAvailability()
  }

  override suspend fun processUrl(snaUrl: String, timeout: Long): ProcessUrlResult {
    Logger.log("Processing SNA URL: $snaUrl")
    return try {
      if (!Patterns.WEB_URL.matcher(snaUrl).matches()) {
        throw TwilioVerifySnaException.InvalidUrlException
      }
      if (Looper.myLooper() == Looper.getMainLooper()) {
        throw TwilioVerifySnaException.RunInMainThreadException
      }
      if (emulatorDetectionHelper()) {
        throw TwilioVerifySnaException.CellularNetworkNotAvailable(
          EMULATOR_DETECTED_REASON
        )
      }
      val snaResponse = requestManager.processUrl(snaUrl, timeout)
      if (isMessageValid(snaResponse.message)) {
        Logger.log("SNA URL processed successfully")
        return ProcessUrlResult.Success(snaResponse)
      }
      throw TwilioVerifySnaException.NoResultFromUrl(snaResponse.message.toString())
    } catch (twilioVerifySnaException: TwilioVerifySnaException) {
      Logger.log("Processing SNA URL failed: ${twilioVerifySnaException.message}")
      ProcessUrlResult.Fail(twilioVerifySnaException)
    } catch (exception: Exception) {
      Logger.log("Processing SNA URL failed with unexpected error: $exception")
      ProcessUrlResult.Fail(TwilioVerifySnaException.UnexpectedException(exception))
    }
  }

  private fun isMessageValid(message: String?): Boolean {
    message ?: return false
    return message.contains(SUCCESS_PATH)
  }
}
