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

package com.twilio.verify_sna.domain.requestmanager

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.twilio.verify_sna.common.Logger
import com.twilio.verify_sna.common.NO_ACTIVE_NETWORK_REASON
import com.twilio.verify_sna.common.TwilioVerifySnaException
import com.twilio.verify_sna.networking.IsMobileDataEnabledHelper
import com.twilio.verify_sna.networking.NetworkRequestResult
import com.twilio.verify_sna.networking.RequestNetworkWithRetryHelper
import com.twilio.verify_sna.networking.VerifySnaNetworkCallbackProvider
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration.Companion.milliseconds

const val NETWORK_TIMEOUT_MS = 30_000L

interface RequestManager {

  suspend fun processUrl(url: String, timeout:Long = NETWORK_TIMEOUT_MS): NetworkRequestResult

  /**
   * Cheap, local check of the preconditions for using the cellular network.
   * @return null when they are met, otherwise the reason why they are not.
   */
  fun checkCellularAvailability(): TwilioVerifySnaException.CellularNetworkNotAvailable?
}

class ConcreteRequestManager(
  private val context: Context,
  private val isMobileDataEnabledHelper: IsMobileDataEnabledHelper,
  private val verifySnaNetworkCallbackProvider: VerifySnaNetworkCallbackProvider,
  private val requestNetworkWithRetryHelper: RequestNetworkWithRetryHelper
) : RequestManager {

  override suspend fun processUrl(
    url: String,
    timeout: Long
  ): NetworkRequestResult {
    return try {
      withTimeout(timeout.milliseconds) {
        suspendCancellableCoroutine { continuation ->
          val connectivityManager = getConnectivityManager()
          val unavailable = checkCellularAvailability()
          if (connectivityManager == null || unavailable != null) {
            continuation.resumeWithException(
              unavailable ?: TwilioVerifySnaException.CellularNetworkNotAvailable(NO_ACTIVE_NETWORK_REASON)
            )
            return@suspendCancellableCoroutine
          }
          establishCellularConnection(connectivityManager, url, continuation)
        }
      }
    } catch (timeout: TimeoutCancellationException) {
      Logger.log("Timed out after ${NETWORK_TIMEOUT_MS}ms waiting for the cellular network request")
      throw TwilioVerifySnaException.NetworkRequestTimeoutException
    }
  }

  override fun checkCellularAvailability(): TwilioVerifySnaException.CellularNetworkNotAvailable? {
    if (getConnectivityManager() == null) {
      Logger.log("ConnectivityManager not available")
      return TwilioVerifySnaException.CellularNetworkNotAvailable(NO_ACTIVE_NETWORK_REASON)
    }
    if (!isMobileDataEnabledHelper()) {
      Logger.log("Mobile data is disabled")
      return TwilioVerifySnaException.CellularNetworkNotAvailable("Mobile data is disabled")
    }
    Logger.log("Mobile data is enabled")
    return null
  }

  private fun getConnectivityManager() =
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

  private fun establishCellularConnection(
    connectivityManager: ConnectivityManager,
    url: String,
    continuation: CancellableContinuation<NetworkRequestResult>
  ) {
    val networkRequestBuilder = NetworkRequest.Builder()
      .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
      .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)

    val networkRequest = networkRequestBuilder.build()
    val networkCallback = verifySnaNetworkCallbackProvider.provide(
      url,
      continuation,
      connectivityManager
    )

    continuation.invokeOnCancellation {
      Logger.log("Cellular network request cancelled")
      try {
        connectivityManager.unregisterNetworkCallback(networkCallback)
      } catch (e: IllegalArgumentException) {
      }
    }

    Logger.log("Requesting cellular network")
    requestNetworkWithRetryHelper(
      connectivityManager,
      networkRequest,
      networkCallback
    ) { requestNetworkException ->
      // Both attempts failed, so the callback was never registered and nothing else will resume
      // the continuation. Surface the cause instead of letting the caller wait out the timeout.
      Logger.log("Requesting cellular network failed after retry: $requestNetworkException")
      continuation.resumeWithException(
        TwilioVerifySnaException.NetworkRequestException(requestNetworkException)
      )
    }
  }
}
