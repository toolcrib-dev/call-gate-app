# Call Gate

An Android call screening app. Your contacts ring, the area codes you turn on ring, and every other call is blocked, including hidden numbers. It needs Android 10 or later and has no internet permission.

The stats screen shows blocked calls by day, week, month and area code, plus a few fun facts. Everything stays on the phone. For calls that ring, only the time and the reason are kept, not the number (for an allowed area code, the area code too).

If the app can't read contacts, or something goes wrong during a call, the phone rings.

## Build

On Ubuntu (Android Studio isn't needed):

```
sudo apt install openjdk-21-jdk aapt apksigner zipalign dalvik-exchange
curl -LO https://repo1.maven.org/maven2/org/robolectric/android-all/10-robolectric-5803371/android-all-10-robolectric-5803371.jar
FRAMEWORK=android-all-10-robolectric-5803371.jar KEYSTORE=callgate.jks KEYSTORE_PASS=... ./build.sh
```

This runs the rule tests and writes `CallGate.apk`. The signing key is kept outside this repository. An update only installs over the existing app if it is signed with the same key. Raise `versionCode` in `AndroidManifest.xml` for each update.

## Install

1. On the phone, download `CallGate.apk` from [this link](https://github.com/toolcrib-dev/call-gate-app/raw/main/download/CallGate.apk), open it and allow the install. On a Samsung, you may need to turn off Settings > Security and privacy > Auto Blocker first.
2. Turn off any other call blocker.
3. Open Call Gate and tap the two setup buttons.

## Code

- `src/com/callgate/app/Rules.java`: decides which calls ring
- `src/com/callgate/app/ScreeningService.java`: receives each call from Android
- `src/com/callgate/app/Contacts.java`: looks up contacts, with or without +1
- `src/com/callgate/app/MainActivity.java`: the main screen
- `src/com/callgate/app/StatsActivity.java`: the stats screen, with `BarsView.java` for its chart
- `src/com/callgate/app/Stats.java`: works out the stats
- `src/com/callgate/app/Places.java`: area code to state or country, based on data from Google's [libphonenumber](https://github.com/google/libphonenumber) (Apache License 2.0)
- `src/com/callgate/app/Store.java`: settings and call history
- `test/`: rule and stats tests, run by `build.sh`
- `test/emulator-call.sh`: places a fake call on an Android emulator
