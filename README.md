<div align="center">
  <img src="site/favicon.svg" width="104" height="104" alt="KeepBy app icon">
  <h1>KeepBy</h1>
  <p><strong>Turn a receipt, screenshot or PDF into a deadline you can act on.</strong></p>
  <p>
    <a href="keepby-android/README.md#version-200-6"><img src="https://img.shields.io/badge/version-2.0.0-2456D6" alt="Version 2.0.0"></a>
    <img src="https://img.shields.io/badge/Android-7.0%2B-26344D?logo=android&logoColor=white" alt="Android 7.0 and later">
    <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-26344D?logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose">
  </p>
  <p>
    <a href="https://keepbyapp.vercel.app/">Website</a> ·
    <a href="#run-the-android-app">Quick start</a> ·
    <a href="keepby-android/docs/02_HIGH_LEVEL_DESIGN.md">Architecture</a> ·
    <a href="https://keepbyapp.vercel.app/privacy.html">Privacy</a> ·
    <a href="https://github.com/arsh342/keepby/issues">Report an issue</a>
  </p>
</div>

KeepBy tracks return windows, warranties, bills, subscriptions and events on Android. Share a receipt with KeepBy, check the suggested date and save it. When the reminder arrives, snooze it or mark it done from the notification.

<p align="center">
  <a href="site/home.png"><img src="site/home.png" width="29%" alt="Home shows five deadlines over the next seven days"></a>
  &nbsp;
  <a href="site/vault.png"><img src="site/vault.png" width="29%" alt="Vault groups searchable purchases by category"></a>
  &nbsp;
  <a href="site/monthly.png"><img src="site/monthly.png" width="29%" alt="Insights compares scheduled bills and subscriptions by month"></a>
</p>

## From receipt to reminder

- **Capture.** Scan a paper receipt, import an image or PDF, or type a deadline with Quick add. KeepBy reads text on your device and flags possible duplicates.
- **Review.** Check whether a suggested date came from the receipt, a retailer rule or your defaults. Adjust it before saving.
- **Plan.** See the next seven days on Home, compare scheduled costs in Insights or add a resizable Today, Payments or Next 7 days widget.
- **Find proof.** Search the Vault for a purchase and export a claim PDF when you need to contact the seller.
- **Automate.** Choose a folder to watch or share files from another app. In-app reminders and automatic export to a calendar you choose have separate controls.

The main screens and widgets support **English, Hindi and Spanish**. On Android 13 or later, choose KeepBy’s language in Android settings. Earlier versions follow the device language. Some messages remain in English. Changing the interface language leaves text recognition unchanged.

## Privacy and storage

KeepBy works without an account. Documents and saved records stay in app storage by default. You can lock the Vault with your device credentials and create an [encrypted backup](keepby-android/README.md#vault-backup-and-restore).

Calendar export can send event details to your calendar provider. The app also uses network access for services including retailer rules, ads and consent. See the [privacy policy](https://keepbyapp.vercel.app/privacy.html) for details.

## Run the Android app

Open [keepby-android](keepby-android/) in Android Studio or set `ANDROID_HOME` for command-line builds. Install Android SDK Platform 37.2 and NDK 30.0.16248370. Gradle uses Java 25 and produces Java 17 bytecode.

```sh
cd keepby-android
./gradlew assembleDebug testDebugUnitTest lintDebug
```

Use `gradlew.bat` on Windows. The APK is in `app/build/outputs/apk/debug/`. The debug package, `com.arsh.keepby.debug`, can coexist with the Play version and uses Google test ads.

With a device or emulator connected, run the following from the Android project directory.

```sh
./gradlew installDebug
./gradlew connectedDebugAndroidTest
```

## Explore the repository

| Area | Start here |
| --- | --- |
| Android app | [Source](keepby-android/app/src/main/java/com/arsh/keepby/) · [Android guide](keepby-android/README.md) |
| Architecture | [System overview](keepby-android/docs/02_HIGH_LEVEL_DESIGN.md) · [Diagrams](keepby-android/docs/04_DIAGRAMS.md) |
| Document recognition | [Parser rules](keepby-android/docs/05_OCR_PARSER_SPEC.md) · [Test fixtures](keepby-android/app/src/test/resources/fixtures/) |
| Interface | [Design language](keepby-android/docs/07_DESIGN_LANGUAGE.md) · [Widgets](keepby-android/app/src/main/java/com/arsh/keepby/widget/) |
| Testing and distribution | [Test plan](keepby-android/docs/08_TEST_PLAN_AND_RELEASE_ROADMAP.md) · [Play and AdMob checklist](keepby-android/docs/06_ADMOB_AND_PLAY_COMPLIANCE.md) |
| Website | [Static site](site/) · [Privacy policy](site/privacy.html) · [Retailer rules](site/retailers.json) |

<details>
<summary><strong>Preview the website locally</strong></summary>

From the repository root, run the following command and open [localhost:8000](http://localhost:8000/).

```sh
python3 -m http.server 8000 --bind 127.0.0.1 --directory site
```

Vercel serves `site/` directly without a build step.

</details>

## Contributing

Run the Android checks above before opening a pull request. Include the Android version and steps to reproduce a bug. Use synthetic receipts and remove personal details from screenshots and logs. Keep the Gradle wrapper, test fixtures and Room schema history in version control.

Release builds use sample ads when ad configuration is absent. See the [configuration template](keepby-android/local.properties.example) for local settings. Keep production configuration, signing keys, passwords and Vault exports out of Git. The [public AdMob publisher record](site/app-ads.txt) is intentional.
