# shufflekb

Android keyboard (`InputMethodService`) in Kotlin that shuffles key groups on every tap using `SecureRandom`.

> [!CAUTION]
> This app was AI assisted for the boilerplate part.


## Compile APK

Install JDK 17, Gradle, and Android command line tools (`sdkmanager`), run:

```bash
export ANDROID_HOME="$HOME/android-sdk"
export GRADLE_USER_HOME="$HOME/.gradle-temp"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

sdkmanager --sdk_root="$ANDROID_HOME" "platform-tools" "platforms;android-36" "build-tools;36.0.0"
gradle assembleRelease

```

Output APK path: `app/build/outputs/apk/release/app-release.apk`

## Enable Keyboard

1. Install `app/build/outputs/apk/release/app-release.apk` on your phone via opening the APK file.
2. Enable it in your phone keyboard settings under Manage keyboards.
3. Tap any text field and switch to Shuffle Keyboard by long-pressing the spacebar.
