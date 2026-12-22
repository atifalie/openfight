# OpenFight · Android playtest 0.7

[Install the APK](https://github.com/atifalie/openfight/raw/refs/heads/main/downloads/OpenFight.apk) · [Download the optional printable badges](https://github.com/atifalie/openfight/raw/refs/heads/main/downloads/pulse-tag/Badges.html)

Android 8 or later, landscape. The test APK updates OpenFight 0.5, 0.4, 0.3, 0.2 and Pulse Tag 0.1. The original Pulse Arena project at repository root is a separate app.

## Play

In landscape, tap **AIM** to toggle the sight. For press-and-hold aiming, tap **× → Armory / Settings → Aim Button** and select **Hold**. The choice persists. Use a second finger for **FIRE**. Releasing one control leaves the other active.

Tap **L** or **R** to lean the weapon, hands and optic together. Tap the active side again to center. The red dot remains aligned to the camera. Lean changes the weapon pose only. Your phone determines what the camera can see.

Open **Graphics** to choose Low, Medium, High or Ultra. The HUD reports camera callbacks (CAM) and weapon frames (3D) separately. The game requests up to 60 FPS where supported. Power saver and thermal limits target 30 FPS. A sustained camera rate below 24 FPS can trigger a lower preview resolution. Actual rates depend on lighting and device support.

Tap **RELOAD** or the ammo counter to change magazines. Empty magazines reload automatically. Kestrel, Wasp and Hammer have separate models, sights, firing sounds, recoil and reload motions. The bolt, casing, support hand and magazine animate independently. The sight has no digital zoom.

Grant camera permission on launch to enter Live Range. Aim at a red or blue object and hold FIRE. The counter shows hits and shots. Tap **1v1 Duel** for Wi-Fi play or **Drones** for the camera campaign. Tap × for the hangar. If access was denied, enable Camera in Android app settings and tap Open Camera. The training yard is optional in mission settings.

- **Campaign** has five sectors. Clear two drone waves and beat the boss to advance. Later bosses move faster and call reinforcements. Finish Last Signal to complete the campaign.
- **Survival** keeps adding waves until you run out of health. Best scores, unlocked sectors, kills, purchases and credits persist on this device. Each destroyed drone earns 10 credits. Leaving mid-round keeps kills and credits, but ends that run.
- **Armory** has three weapons, damage and armor upgrades, touch or gyro aiming, effects and music settings. Hold a drone to track it by touch or aim the phone and hold FIRE with gyro. Tap the ammo counter to reload early. EMP freezes all enemies for 2.7 seconds and recharges in 12 seconds. The white pause control is at top left.
- **View** swaps the training yard for a live rear-camera overlay. Stay in one place, clear of traffic and stairs. Gyro uses relative rotation and can drift. There is no spatial mapping, cover detection or tracking of people.
- **Wi-Fi Duel** is a separate first-to-ten mode. Use the same version, target setting and trusted Wi-Fi network on both phones. Allow camera access. Host selects Host, guest selects Join and types the host’s private IPv4 address. No Internet server is required. Wear the corresponding badge or a plain bright red shirt for the host and blue for the guest. Center the opponent’s badge or shirt and tap when green. The same weapon rules apply to both players regardless of campaign upgrades.

## Limitations

Only the two-player duel uses networking. Images are processed on device. TCP 37829 carries a mode handshake, heartbeat, hit requests and scores. The host keeps score and accepts the first connection. No accounts, encryption or anti-cheat. Avoid public networks. Client isolation on guest Wi-Fi can prevent pairing. To reconnect, rehost. A similarly colored object can trigger a shirt hit. Badge mode checks a specific pattern, so print upright, keep flat and use even light. Copies of a badge also work. No real-phone performance guarantee.

## Build and test

From this directory use JDK 21, Android SDK platform 36, build tools 36.0.0 and zip. Set JAVA_HOME and ANDROID_HOME. Run `bash test.sh` for deterministic JVM checks, then `bash build.sh` for `build/OpenFight.apk`. The script creates a local test keystore, excluded from Git. Locally built versions signed with another key require uninstalling the previous build, which clears local progress. For public release use a secure production signing workflow. Music and effects are included. Regenerate optionally with Python, NumPy and ffmpeg via `mkdir -p build && python3 score.py`.

## Renderer

Each weapon uses a four-material texture atlas for steel, leather, ripstop and canvas. The flash follows the muzzle through recoil and lean. A separate short marker appears at the recorded hit point. Shirt and range hits use a small central sample from the latest preview frame. There is no world-space impact tracking.

Each indexed mesh starts with two little-endian unsigned 32-bit counts (vertices and indices), followed by vertex data and unsigned 16-bit indices. The vertex layout uses 11 floats per vertex for position, normal, color, animated part ID and material. Regenerate with Python and NumPy via `python3 mesh.py`. The OpenGL ES renderer runs on its own thread and only queues the newest pose. The camera, targets, transparent weapon layer and touch controls are composited on the phone.

## Training yard previews

Simulated Android interface with the same mesh and shaders rendered offscreen via Mesa GLES. Physical phone tests remain pending.

![Carbine](screens/game.png)
![Red-dot sight](screens/aim.png)
![Reload](screens/reload.png)
