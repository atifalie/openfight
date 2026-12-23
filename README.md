# OpenFight

[Download Android 0.19](https://github.com/atifalie/openfight/raw/refs/heads/main/downloads/OpenFight.apk) · [Game source, controls and build instructions](game/README.md)

For 2v2, 4v4 or Free For All, connect all phones to the same Wi-Fi and tap **× → Group match**. Share the host’s room code. AI teams use ordinary clothes. Each player scans one assigned opponent before play. Install 0.19 on every phone. [Print optional player badges](downloads/Team-Badges.html).

In **Practice room**, drag to aim and press **Fire** to shoot. In multiplayer, tap the chart to check scores.

Hold the phone in landscape and allow the rear camera. Use L and R to lean the 3D rifle, AIM for the red-dot sight and FIRE to shoot. Tap 1v1 Duel for local laser tag or Drones for solo camera play. This test release supersedes the Pulse Tag 0.1 APK. The earlier Pulse Arena experiment is preserved below.

---

# Pulse Arena

An offline Android playtest for Core Rush. Tap the glowing core during a 90-second round. Targets expire faster in each phase. Consecutive hits earn a scoring bonus. The game saves a personal best on the device.

The prototype uses an Android Canvas and Android SDK with no third-party libraries. The Unity AR layer, shared positioning and multiplayer are later milestones.

## Build

Install Android SDK Platform 36, Android SDK Build Tools 36.0.0, and a JDK (17 or newer). Set JAVA_HOME and ANDROID_SDK_ROOT to their installed locations and run:

```bash
bash build.sh
```

The script writes a debug-signed APK at build/Pulse-Arena.apk. To build to another location, pass the destination APK path as the first argument.
