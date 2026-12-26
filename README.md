# KeepBy

KeepBy turns receipts, screenshots and PDF invoices into reminders for returns, warranties, bills and events. The Android app reads documents on the device and keeps saved records locally.

[Website](https://keepbyapp.vercel.app/) · [Privacy policy](https://keepbyapp.vercel.app/privacy.html) · [Android guide](keepby-android/README.md) · [Design and engineering notes](keepby-android/docs/)

## Languages and widgets

The main screens and widgets support English, Hindi and Spanish. On Android 13 and later, select KeepBy in Android’s app language settings. Earlier versions follow the device language. Some messages remain in English. Interface translations do not change document recognition.

Choose Next 7 days, Today or Payments in the launcher. Resize to a single row or column for a rounded summary, or expand the weekly widget to show the month. Available space, text size and launcher support determine which controls fit.

## Run the Android app

Open `keepby-android/` in Android Studio. The project uses a Java 25 Gradle daemon, Java 17 bytecode, Android SDK Platform 37.2 and NDK 30.0.16248370. The minimum device API is 24. Set `ANDROID_HOME` for command-line builds or let Android Studio configure the SDK location.

```sh
cd keepby-android
./gradlew assembleDebug testDebugUnitTest lintDebug
```

Use `gradlew.bat` on Windows. The debug APK is in `app/build/outputs/apk/debug/`. Its package is `com.arsh.keepby.debug`, so it can coexist with the Play build. With an emulator or test device connected, run `./gradlew connectedDebugAndroidTest`.

Debug builds always use Google test ads. A checkout without ad configuration also builds release artifacts with sample ads. For a production build, review the [release guide](keepby-android/docs/06_ADMOB_AND_PLAY_COMPLIANCE.md) and [configuration template](keepby-android/local.properties.example). Keep signing keys, passwords and production configuration out of Git. The public publisher record in `site/app-ads.txt` is intentional.

## Preview the website

From the repository root, run `python3 -m http.server 8000 --bind 127.0.0.1 --directory site` and open [localhost:8000](http://localhost:8000/). The site has no build step. Use `site/` as the Vercel root. It also contains the privacy policy, retailer rules and AdMob publisher record.

## Contributing

Keep the Gradle wrapper, test fixtures and Room schema history in version control. Run the checks above before proposing Android changes. Use synthetic receipts for tests and exclude personal screenshots, vault exports and signing material from pull requests.
