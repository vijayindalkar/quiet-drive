# Optional vehicle speed

Quiet Drive can request speed from a compatible OBD-II adapter while **Home** is visible. Speed is off until you choose an adapter. The car’s speedometer remains the reference. This display can lag or lose its connection. Complete the setup and checks while parked.

## Check compatibility first

- The vehicle must support [OBD-II service 01, PID 0D](https://www.csselectronics.com/pages/obd2-pid-table-on-board-diagnostics-j1979). Support varies by vehicle. We have not verified this WagonR.
- The adapter must identify itself as an ELM327 and support authenticated [Bluetooth Classic serial communication](https://developer.android.com/reference/android/bluetooth/BluetoothDevice#createRfcommSocketToServiceRecord(java.util.UUID)). BLE-only, USB and Wi-Fi adapters use different interfaces.
- The adapter must be visible in the stereo’s **Android Bluetooth settings**. A separate vendor module can play iPhone music even when Android apps have no access to serial Bluetooth. The existing photos do not establish an OBD link. Confirm these capabilities with the installer before buying hardware.

## Try it while parked

1. Follow the adapter maker’s instructions to connect your trusted reader to the diagnostic port. Close any other app using that reader.
2. Open **Settings → Vehicle speed → Bluetooth settings**. Pair the reader with the stereo. If asked on Android 12 or later, grant [Nearby devices](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions).
3. Back in **Vehicle speed**, choose the reader and tap **Use adapter**. Other paired devices can appear here. Only select the OBD reader. If two devices have the same name, rename the reader in Android first.
4. Home allows up to 20 seconds to connect and receive a value. A valid stationary reading is **0 km/h**. Missing, invalid or conflicting data clears the number. After two seconds without a fresh reading, Quiet Drive drops the connection. Returning to Home retries. Turn off **Automatic slide** in Settings if Home keeps switching to Bluetooth.
5. Check that iPhone audio and calls still work while the reader is connected. To stop using the reader, choose **Settings → Vehicle speed → Turn off and forget**. This removes the app’s saved adapter address. To unpair the device as well, use Android Bluetooth settings. Check the adapter maker’s guidance on unplugging it when parked. Some adapters can [keep a vehicle bus awake independently](https://www.elmelectronics.com/wp-content/uploads/2017/04/ELM327L_DSB.pdf#page=35).

## Data and implementation

The app lists [already paired devices](https://developer.android.com/develop/connectivity/bluetooth/find-bluetooth-devices). It stores the chosen Bluetooth address locally for reconnecting. The reader does not scan, use GPS, access the internet or log speed history. Leaving Home or pausing the app [closes the socket](https://developer.android.com/reference/android/bluetooth/BluetoothSocket).

[ObdSpeed.java](src/in/quietdrive/home/ObdSpeed.java) identifies the adapter with `ATI`, restores its default session settings with `ATD`, then turns off response headers with `ATH0`. See the [Elm Electronics command guide](https://www.elmelectronics.com/wp-content/uploads/2017/04/ELM327L_DSB.pdf). Its only vehicle request is `01 0D` for current speed, with a half-second pause between samples. A complete positive reply carries one byte in km/h. It never clears fault codes or configures a vehicle controller.

[Tests](qa/ObdSpeedTest.java) cover simulated serial data, permission denial, cancellation and stale readings. The actual adapter, stereo, car and simultaneous iPhone audio still need a parked compatibility check.
