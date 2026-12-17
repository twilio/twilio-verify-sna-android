# Twilio Verify SNA

[![ktlint](https://img.shields.io/badge/code%20style-%E2%9D%A4-FF4081.svg)](https://ktlint.github.io/)
[![License](https://img.shields.io/badge/License-Apache%202-blue.svg?logo=law)](https://github.com/twilio/twilio-verify-sna-android/blob/main/LICENSE)

## Table of Contents
- [About](#About)
- [Dependencies](#Dependencies)
- [Requirements](#Requirements)
- [Documentation](#Documentation)
- [Installation](#Installation)
- [Usage](#Usage)
- [Running the Sample App](#SampleApp)
- [Running the Sample Backend](#SampleBackend)
- [Using the Sample App](#UsingSampleApp)
- [Logger](#Logger)
- [Errors](#Errors)
- [Contributing](#Contributing)
- [License](#License)

<a name='About'></a>
## About
Twilio Silent Network Auth will protect you against account takeovers (ATOs) that target your user's phone number by streamlining your methods for verifying mobile number possession. Instead of sending one-time passcodes (OTPs) that can be stolen or forcing users to implement complicated app-based solutions, Twilio Silent Network Auth will verify mobile number possession directly on the device by using its built-in connectivity to the mobile operators’ wireless network.

This SDK will help you with process the SNA URL's provided by our `Verify services` to silently validate a phone number.

See <a href="https://www.twilio.com/docs/verify/sna/tech-overview">Technical Overview</a>

See <a href="https://www.twilio.com/docs/verify/sna">Silent Network Auth Overview</a>

<a name='Dependencies'></a>
## Dependencies
None

<a name='Requirements'></a>
## Requirements
* Android Studio Dolphin | 2021.3.1 or higher
* Java 8
* Android SDK 21 or higher
* Gradle 7.2
* Kotlin 1.6

<a name='Documentation'></a>
## Documentation
Offical documentation will be added via Twilio docs once this project gets released.

<a name='Installation'></a>
## Installation

Ensure that Maven Central is listed in the repositories to look for project dependencies:
```
repositories {
    mavenCentral()
}
```
Then, add the dependency to your app-level `build.gradle` file:
```
implementation("com.twilio:twilio-verify-sna-android:<latest_version>")
```
Check the latest version [here](https://mvnrepository.com/artifact/com.twilio/twilio-verify-sna-android).

The SDK declares the permissions it needs, so no manifest changes are required in your app. These
are merged into your app at build time:

| Permission | Used for |
|------------|----------|
| `ACCESS_NETWORK_STATE` | Reading whether mobile data is enabled. |
| `CHANGE_NETWORK_STATE` | Requesting the cellular network used to process the SNA URL. |
| `INTERNET`             | Performing the request over that cellular network. |

None of these is a [dangerous permission](https://developer.android.com/guide/topics/permissions/overview#dangerous_permissions), so they are granted at install time with no runtime prompt.

<a name='Usage'></a>
## Usage
1. Import the SDK dependencies:
```kotlin
import com.twilio.verify_sna.ProcessUrlResult
import com.twilio.verify_sna.TwilioVerifySna
```
2. Instantiate the SDK:
```kotlin
private val twilioVerifySna = TwilioVerifySna
  .Builder(applicationContext)
  .build()
```
3. Check cellular connectivity availability before attempting an SNA authentication (optional):
```kotlin
if (twilioVerifySna.isAvailable()) {
  // Proceed with SNA URL processing
} else {
  // Handle the case where cellular connectivity is unavailable
}
```
4. Process the SNA URL:
```kotlin
// Processing requires running out of Main thread
coroutineScope.launch(Dispatchers.IO) {
  val result = invokeSnaSdk(snaUrl)
  when(result) {
    is ProcessUrlResult.Success -> {
      // Handle success scenario
    }
    is ProcessUrlResult.Fail -> {
      // Handle error scenario
    }
  }
}
```
Alternatively, process the SNA URL with timeout:
```kotlin
val result = invokeSnaSdk(snaUrl, timeout = 5000L)
```

5. Full implementation demonstration:
```kotlin
class LoginActivity : AppCompatActivity() {
  private val twilioVerifySna: TwilioVerifySna by lazy {
    TwilioVerifySna
      .Builder(applicationContext)
      .build()
  }

  fun verifySnaUrl(snaUrl: String) {
    if (!twilioVerifySna.isAvailable()) {
      // SNA is not available on this device
      return
    }
    lifecycleScope.launch {
      val result = withContext(Dispatchers.IO) {
        // Consume SNA URL using the SDK
        twilioVerifySna.processUrl(snaUrl)
      }
      when (result) {
        is Success -> {
          // Handle success scenario
        }

        is Fail -> {
          // Handle error scenario
        }
      }
    }
  }
}
```

<a name='SampleApp'></a>
## Running the Sample App
For running the demo you will need to create a sample backend, this backend will communicate with the `Twilio Verify Services` and provide to the client a `SNA URL` that this SDK will use to validate across the carrier cellular network.

**Important note:**

The demo app needs to run on a real device with a working SIM-CARD and internet connection (provided by the sim-card, not Wi-Fi).

Currently it's not possible to test the functionality using a virtual device.

**To run the sample app:**

1. Clone the repo.
2. Open it in Android Studio.
3. Select `sample` in the run/debug configuration selector.
4. Connect or prepare your test device with developer options enabled.
5. Click Run button.

<a name='SampleBackend'></a>
## Running the Sample Backend

* Configure a [Verify Service](https://console.twilio.com/us1/develop/verify/services).
* Go to: [Verify SNA Sample Backend](https://www.twilio.com/code-exchange/verify-sna) 
* Use the `Quick Deploy to Twilio` option
  * You should log in to your Twilio account.
  * Enter the `Account Sid`, `Auth Token`, `Verify Service Sid`, `Sync Service Sid` and `Sync Map Sid` you created above.
    * Create `Sync Map Sid` by clicking on the Service > Maps tab and click the `Create new Sync Map` button in the top right. Once created, copy the Sid.
  * Deploy the application.
  * Press `Go to live application`.
  * You will see the start page. You can check for SNA transactions there, using the `Fetch transactions` button.
  * Copy the url and remove `index.html`, e.g. `verify-sna-xxxx.twil.io`. This will be the `sample backend URL` to use in the sample app.

<a name='UsingSampleApp'></a>
## Using the Sample App
**To validate a phone number:**

- Set the phone number.
- Set the country code, e.g. 1
- Set your [sample backend URL](#running-the-sample-backend).
- Submit the form by using the CTA button.

**Expected behavior:**
The app will ask the network carrier if the provided phone number is the same used on the network request, if the phone number is correct, then the app will redirect to a success screen.

**Logs:**
Tap `Logs` on the main screen to see what the SDK and the sample app logged during the latest verification. Use `Copy` to copy them, for example to attach to a support request.

<a name='Logger'></a>
## Logger
The SDK keeps an in-memory log of what it did while processing an SNA URL: the cellular network request, the HTTP request, redirects, the response and any error. Only the latest 500 entries are kept.

```kotlin
// Clear the logs before starting a new verification
Logger.startNewSession()

val result = twilioVerifySna.processUrl(snaUrl)

// Read the logs, e.g. to show them in a debug screen
val logs: String = Logger.getText()
```

Each entry has the format `<timestamp> [<file>:<line>]: <message>`. Logs can include the SNA URL and the carrier's response, so avoid sending them anywhere you wouldn't send those.

<a name='Errors'></a>
## Errors
| Name                        | Description                                          | Technical cause                                                                                                                  |
|-----------------------------|------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------|
| InvalidUrlException         | Invalid url, please check the format.                | Unable to convert the url string to an URL struct.                                                                               |
| CellularNetworkNotAvailable | Cellular network not available. Reason: `<reason>` (the reason is omitted when unknown). | The SDK found that a cellular connection can't be used, so no request was made. Known reasons: `Emulator detected` (emulators aren't supported), `No active network` (the system connectivity service is unavailable) and `Mobile data is disabled`. Also check that the device has a SIM card and is not a Wi-Fi-only tablet. |
| NoResultFromUrl             | Unable to get a valid result from the requested URL. | Unable to get a redirection path or a result path from the url, probably the SNA URL is corrupted (or maybe expired)             |
| NetworkRequestException     | Error processing the network request.                | An error was thrown in the network layer, check the inner exception property for more details.                                   |
| NetworkRequestTimeoutException | The network request timed out.                    | The cellular network did not become available within the timeout window, e.g. no cellular coverage or the network never validated. |
| RunInMainThreadException    | The SDK detected it was running in the main thread.  | The SDK is performing long-time tasks that can freeze or stop the app, it's required to run the SDK in a background thread.      |
| UnexpectedException         | An unknown error was thrown.                         | Check the inner exception for more details.                                                                                      |

<a name='Contributing'></a>
## Contributing
This project welcomes contributions. Please check out our [Contributing guide](./CONTRIBUTING.md) to learn more on how to get started.

<a name='License'></a>
## License
[Apache © Twilio Inc.](./LICENSE)
