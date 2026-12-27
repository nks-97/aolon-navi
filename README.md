# Aolon Navi v0.1.0
Standalone Android prototype for Aolon GTR3. Native Java 17, minSdk 24, target/compile SDK 35. Separate package `com.nks.aolonnavi`; does not modify Aolon Face Studio or the official companion app.

## What this version does
- Notification bridge: reads only Google Maps notification text, heuristically selects likely English directions, forwards them as local Aolon Navi notifications when enabled. Duplicate consecutive messages are suppressed and updates are paced at least five seconds apart. No GPS/routing engine or external backend.
- Manual phone notification: “Turn right in 200 m.” This tests whether the official Aolon app can mirror this app's notifications to the watch.
- Separate BLE diagnostic: scans for a matching advertised GTR3 name, connects using LE, discovers services, requests MTU 247, subscribes to 33F2 and 34F2 sequentially, then sends the documented read-only firmware query A1 to 33F1 and checks the response and local write callback. Disconnects after pass or failure. No watch face, reset, firmware, or unverified navigation commands.
- Copy diagnostics to clipboard; no automatic upload, account, analytics, or cloud service.

## Build APK via GitHub Actions (no local Android SDK required)
Create a new repository named AolonNavi (do not overwrite Face Studio). Extract this ZIP into a directory and commit all files including hidden `.github`. From Windows CMD in that directory, after creating the empty remote:
```
git init -b main
git add .
git commit -m "Aolon Navi v0.1.0 prototype"
git remote add origin https://github.com/YOUR-USERNAME/AolonNavi.git
git push -u origin main
```
Open repository > Actions > Build Aolon Navi APK > latest successful run > Artifacts > AolonNavi-v0.1.0-debug. Extract the artifact and install app-debug.apk on Android. Allow installation from your trusted file manager when prompted. Debug builds are for personal testing. This project includes the build workflow but an APK has not been compiled in the authoring environment.

Alternatively, Android Studio with SDK 35, Build Tools 35.0.0, Java 17 and Gradle 8.9: open the project, select a compatible local Gradle installation if prompted (no Gradle wrapper bundled), and build a debug APK. Or run `gradle --no-daemon :app:assembleDebug` from the project root.

## First watch test
1. Keep the official Aolon app running and the GTR3 connected. Enable its notification access and notification forwarding.
2. Install Aolon Navi and grant notification permission. In Aolon's app-notification settings, enable Aolon Navi if listed, or an all/other-apps option if supported. Not all companion versions support arbitrary app forwarding.
3. Press Send test. Verify the phone shows the notification and check whether the watch displays it.
4. If the watch displays the test, grant Aolon Navi notification access in Android settings, return and press Start Google Maps forwarding. Then start actual turn-by-turn navigation in Google Maps (English preferred).
5. Check at least two different directions while stationary or as a passenger, including with phone screen off. Do not interact while driving. Stop forwarding afterwards.
6. If the phone displays a test notification but the watch does not, the bridge is not validated; do not assume live navigation will work. If the manual test succeeds but live directions do not, report the actual Google Maps notification format and last-direction text from the app (omit sensitive location if desired).

## Optional direct BLE diagnostics
Stop forwarding; temporarily force-stop the Aolon companion app without unpairing. Press Scan and verify GTR3, grant permissions and wait. Expected firmware: AB503AV001161. Copy diagnostic log. Reopen official Aolon after diagnostic finishes and reconnect. Diagnostics automatically disconnect and cannot transmit a navigation payload. The requested 247 MTU is logged but not a requirement for this read-only query (unlike watch-face transfers). If multiple GTR3s are nearby, turn off other units first; the diagnostic connects to the first matching name.

## Evidence and limitations
Reference: Aolon Face Studio v0.9.8.2 Technical Handover sections 3, 4 and 10, supplied by the owner. This is a new implementation based on the documented profile, not a copied/independently reviewed Face Studio source tree. The companion APK's candidate native navigation methods are not hardware-verified for GTR3. No native navigation code is sent. No dedicated arrows or map on watch are promised. The bridge depends on Android notification access, current Maps notification content, and official Aolon forwarding. Only text visible in Maps notifications is available; ETA, exact distance and road name are not guaranteed. Background behavior, watch vibration, notification updates, and screen-off operation require hardware testing. Android system and vendor power restrictions may interrupt the listener; no foreground location service is included. English parsing is heuristic and can miss or misidentify notifications. The last direction is held in memory only; forwarding preference is stored locally. Notification access technically permits reading all notifications, but this service filters to Maps before reading content. Directions are reposted locally and may be accessible to other notification listeners. Disable forwarding and revoke notification access to stop use.

Host parser tests can be run:
```
javac -encoding UTF-8 -d test-out app/src/main/java/com/nks/aolonnavi/NavText.java tools/NavTextTest.java
java -cp test-out com.nks.aolonnavi.NavTextTest
```
