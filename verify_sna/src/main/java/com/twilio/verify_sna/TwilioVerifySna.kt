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

import android.content.Context
import com.twilio.verify_sna.domain.requestmanager.ConcreteRequestManager
import com.twilio.verify_sna.domain.requestmanager.NETWORK_TIMEOUT_MS
import com.twilio.verify_sna.domain.requestmanager.RequestManager
import com.twilio.verify_sna.domain.twilioverifysna.ConcreteTwilioVerifySna
import com.twilio.verify_sna.hardware.EmulatorDetectionHelperImpl
import com.twilio.verify_sna.networking.ConcreteNetworkRequestProvider
import com.twilio.verify_sna.networking.RequestNetworkWithRetryHelperImpl
import com.twilio.verify_sna.networking.IsMobileDataEnabledHelperImpl
import com.twilio.verify_sna.networking.VerifySnaNetworkCallbackProviderImpl

/**
 * Describes the available operations to process  SNA verification
 */
interface TwilioVerifySna {

  /**
   * Check that SNA can run on this device by checking
   * network capabilities and the devices is not an
   * emulator
   */
  fun isAvailable(): Boolean

  /**
   * Consume the required SNA URL using cellular network
   * @param snaUrl Silent phone number authentication URL
   * @param timeout Time in milliseconds to wait for the network request to complete
   */
  suspend fun processUrl(snaUrl: String, timeout: Long = NETWORK_TIMEOUT_MS): ProcessUrlResult

  class Builder(
    context: Context
  ) {

    private var requestManager: RequestManager = ConcreteRequestManager(
      context,
      IsMobileDataEnabledHelperImpl(context),
      VerifySnaNetworkCallbackProviderImpl(
        ConcreteNetworkRequestProvider()
      ),
      RequestNetworkWithRetryHelperImpl()
    )

    internal fun requestManager(
      requestManager: RequestManager
    ) = apply { this.requestManager = requestManager }

    /**
     * Builds an instance of TwilioVerifySna
     */
    fun build(): TwilioVerifySna {
      return ConcreteTwilioVerifySna(
        requestManager,
        EmulatorDetectionHelperImpl()
        )
    }
  }
}
