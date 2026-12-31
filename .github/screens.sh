adb install android/app/build/outputs/apk/release/app-release.apk
adb shell settings put secure immersive_mode_confirmations confirmed
shot() { adb exec-out screencap -p > out/$1.png; }
run() { adb shell am force-stop com.godfire.game; adb shell am start -n com.godfire.game/.MainActivity $1; }
run "--es demo t3lobi"; sleep 14; shot lobi
run "--es demo t3mode"; sleep 9; shot mode
run "--es demo t3event"; sleep 9; shot event
adb logcat -d -s AndroidRuntime:E libc:F DEBUG:F > out/crash.txt
