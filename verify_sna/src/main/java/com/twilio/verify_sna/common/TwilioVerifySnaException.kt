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

package com.twilio.verify_sna.common

const val EMULATOR_DETECTED_REASON = "Emulator detected"
const val NO_ACTIVE_NETWORK_REASON = "No active network"

sealed class TwilioVerifySnaException(
  description: String,
  technicalError: String? = null,
  cause: Exception? = null
) : Exception(
  """
    $description
    TechnicalError: ${technicalError ?: "Undefined"}
  """.trimIndent(),
  cause
) {
  object InvalidUrlException : TwilioVerifySnaException(
    description = "Invalid URL, please check the format.",
    technicalError = "Unable to convert the URL string to an URL object."
  )

  data class CellularNetworkNotAvailable(private val knownReason: String? = null) :
    TwilioVerifySnaException(
      description = if (knownReason == null) {
        "Cellular network not available."
      } else {
        "Cellular network not available. Reason: $knownReason"
      },
      technicalError = "ConnectivityManager established that a cellular network is not available, running on an emulator or a device with no sim card is no supported."
    )

  data class NoResultFromUrl(private val result: String) : TwilioVerifySnaException(
    description = "Unable to get a valid result from the requested URL ($result).",
    technicalError = "Unable to get a redirection path or a result path from the URL, probably the SNAURL is corrupted (or maybe expired)."
  )

  data class NetworkRequestException(private val exception: Exception) : TwilioVerifySnaException(
    description = "Networking error, cause: ${exception.message}",
    cause = exception
  )

  object NetworkRequestTimeoutException : TwilioVerifySnaException(
    description = "The network request timed out.",
    technicalError = "The cellular network did not become available within the timeout window."
  )

  object RunInMainThreadException : TwilioVerifySnaException(
    description = "Can't run inside main thread."
  )

  data class UnexpectedException(
    private val exception: Exception
  ) : TwilioVerifySnaException(
    description = "Unexpected error happened: ${exception.message}."
  )
}
