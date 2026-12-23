# OpenFight · Android playtest 0.19

[Install the APK](https://github.com/atifalie/openfight/raw/refs/heads/main/downloads/OpenFight.apk) · [Download the optional printable badges](https://github.com/atifalie/openfight/raw/refs/heads/main/downloads/pulse-tag/Badges.html)

Android 8 or later, landscape. The test APK updates OpenFight 0.18, 0.17, 0.16, 0.15, 0.14, 0.13, 0.12, 0.11, 0.10, 0.9, 0.8, 0.7, 0.6, 0.5, 0.4, 0.3, 0.2 and Pulse Tag 0.1. The original Pulse Arena project at repository root is a separate app.

## Hit feedback

Multiplayer shows only the confirmed damage number near the reticle. Each point counts as 10 damage. A duel also shows incoming damage in red below the reticle. Tap the chart at the top to check scores and tap again to close.

Live Range and AI Practice have a simulated 100 HP target that resets on the next hit after depletion. Drone hits show actual damage and remaining drone health.

## Armory

Tap **× → Armory**. Tap a name to see the model and stats. Tap the image to hear the shot. **Equip** saves the weapon across sessions. **Try in Range** opens Practice Room without changing your equipped weapon.

| Weapon | Category | Rounds | Drone damage | Reload |
|---|---|---:|---:|---:|
| Kestrel | Carbine | 18 | 3 | 1.61 s |
| Wasp | Compact SMG | 36 | 2 | 1.46 s |
| Hammer | Heavy rifle | 6 | 10 | 1.84 s |
| Lynx | Light pistol | 15 | 4 | 1.18 s |
| Viper | Heavy pistol | 8 | 8 | 1.42 s |

Tap once per pistol shot. Long guns support held fire. Multiplayer uses the equipped model, magazine and reload time with a shared 400 ms firing cooldown and mode-specific tag scoring. Damage values apply to drones. Use Settings to change the sight color per weapon.

## Button opacity

Go to **× → Settings → Button Opacity**. Drag the slider to preview controls from 10% to 100% of the original opacity. The setting saves automatically across modes. Reset to 100% restores the original appearance. The crosshair, scores and status messages stay visible.

## Practice Room

From Live Range, tap **× → Practice Room**. Choose a weapon and try Precision (three fixed targets), Tracking (a moving target), or the 60-second challenge. The timed target moves after a hit or a timeout. The best completed timed score stays on this device.

Start in the offline Training Yard or switch to Live Camera for virtual targets over the rear-camera view. Drag across open space to move the weapon and reticle. Press Fire to shoot, or slide on Fire while shooting. In Touch mode you can also tap a target for one shot. In Gyroscope mode, tilt to aim and drag to fine-tune. Aim slows movement for precise shots. Use Reset to restart and recenter, or Finish to see your accuracy, bullseyes and longest streak. The center scores 10, the inner ring 5 and the outer ring 2. Magazines refill automatically when empty, with unlimited reserves. No opponents, XP, credits or campaign changes.

## Multiplayer

**Joining a room** — Both Join screens accept an eight-digit duel or group code. The code selects the correct mode. You can also type the host’s private IPv4 address directly. For a direct IP, use the corresponding Join screen and match the target setting for 1v1. Free For All uses Multiplayer. OpenFight chooses a Wi-Fi IPv4 address ahead of other interfaces and routes matching connections through the Wi-Fi network.

An unsuccessful duel handshake leaves the room open for another attempt. A waiting lobby can stay in the background for up to 45 seconds while you share the code, provided Android keeps the app running. Keep both apps open during play. If the connection times out, check that the host is still waiting and both phones can talk to each other on the local network. Guest Wi-Fi isolation and VPN policies can block local connections.

Install 0.19 on every phone and connect to the same trusted Wi-Fi. Close Live Range with **×**, then select **Group match** under **Local Wi-Fi**. Choose a format and target type, tap **Host** and share the eight-digit code shown next to the host’s Wi-Fi address. Guests tap **Join with room code**. Pick a callsign in Career before joining. The host starts the round when everyone is present. Scoring waits for all cameras.

| Format | Players | Winning score | Targets |
|---|---|---|---|
| 2v2 | 4 | 20 per team | AI, team shirts or numbered badges |
| 4v4 | 8 | 40 per team | AI, team shirts or numbered badges |
| Free For All | 2–8 | 10 individually | AI or numbered badges |

**AI teams (default)** — Red and Blue are team names. Wear ordinary clothes. Choose **AI Player** and use 0.19 on every phone. After the host starts, pair up by lobby numbers (1 with 2, 3 with 4, 5 with 6, 7 with 8). Each person scans just the partner named on their screen. Center their chest, keep both shoulders and upper torso visible, tap **Scan**, and hold steady for six clear samples. Tap again if the five-second scan expires. Every player must scan within three minutes. Tap the chart at the top to see your own slot.

MoveNet locates one person at a time. The game samples the colors of six clothing regions and shares an 18-byte summary per player with the room for this match. Camera frames stay on the device. There is no face identification. Keep only the intended participant in view. Similar outfits, shadows, different phone cameras or covered clothing can prevent tags or cause mistaken matches. The HUD shows **Teammate** or **Unclear** for blocked tags. The host rejects friendly slot IDs. In AI modes a body tag earns one point and a head tag earns two. Free For All needs no team scan.

**Optional alternatives** — Tap Target to switch modes. Shirt mode checks the opposite team color and can mistake objects for shirts. For badge mode, [print the numbered badge sheet](../downloads/Team-Badges.html) and wear the assigned number flat and upright. A shirt or badge tag earns one point.

Tap the chart at the top to see the roster and tap again to return. Each personal point earns 5 XP and a win adds 50 XP. Group wins appear in Career. A disconnect during a match cancels the round. Rehost to play again.

![Multiplayer setup](screens/multiplayer.png)

## Play

**AI practice** — From Live Range, tap **1v1 Duel → AI Practice**. Keep one willing participant in view, with both shoulders visible. Center the crosshair and wait for BODY or HEAD before firing. Practice counts successful tags, one per shot.

**AI duel** — Use 0.19 on both phones. Tap the target selector until **AI Player** appears, then host on a trusted Wi-Fi network. Join with the host’s room code. A body tag scores one point and a head tag scores two, capped at ten. No colored shirt or badge is needed in this mode.

AI estimates pose within a square centered on the crosshair. It cannot tell opponents from bystanders or images of people. Use it only in a clear, private play area. Low light, cropped shoulders, multiple people and quick turns can cause incorrect tags. Camera images stay on this device. The worker skips frames while busy and ignores results older than 210 ms. If the detector is unavailable, use shirt or badge mode.

Tap **×** to leave the camera, then **View Career** at the upper right to edit your callsign, view four achievements or check the five highest solo runs on this phone. Completed solo runs earn 5 XP per drone and 50 extra for a sector victory. Completed duels earn 5 XP per tag and a 50 XP win bonus. Six ranks run from Recruit to Legend. Changing your callsign keeps your progress. In Settings, tap **Sight Color** to cycle through four colors for the selected gun.

In landscape, tap **AIM** to toggle the sight. For press-and-hold aiming, tap **× → Settings → Aim Button** and select **Hold**. The choice persists. Use a second finger for **FIRE**. Releasing one control leaves the other active.

Tap **L** or **R** to lean the weapon, hands and optic together. Tap the active side again to center. The red dot remains aligned to the camera. Lean changes the weapon pose only. Your phone determines what the camera can see.

Open **Graphics** to choose Low, Medium, High or Ultra. The HUD reports camera callbacks (CAM) and weapon frames (3D) separately. The game requests up to 60 FPS where supported. Power saver and thermal limits target 30 FPS. A sustained camera rate below 24 FPS can trigger a lower preview resolution. Actual rates depend on lighting and device support.

Tap **RELOAD** or the ammo counter to change magazines. Empty magazines reload automatically. Kestrel, Wasp, Hammer, Lynx and Viper have separate models, sights, firing sounds, recoil and reload motions. The bolt, casing, support hand and magazine animate independently. The sight has no digital zoom.

Grant camera permission on launch to enter Live Range. Aim at a red or blue object and hold FIRE. The counter shows hits and shots. Tap **1v1 Duel** for Wi-Fi play or **Drones** for the camera campaign. Tap × for the hangar. If access was denied, enable Camera in Android app settings and tap Camera range. The training yard is optional in mission settings.

- **Campaign** has five sectors. Clear two drone waves and beat the boss to advance. Later bosses move faster and call reinforcements. Finish Last Signal to complete the campaign.
- **Survival** keeps adding waves until you run out of health. Best scores, unlocked sectors, kills, purchases and credits persist on this device. Each destroyed drone earns 10 credits. Leaving mid-round keeps kills and credits, but ends that run.
- **Settings** includes damage and armor upgrades, touch or gyro aiming, effects and music settings. Hold a drone to track it by touch or aim the phone and hold FIRE with gyro. Tap the ammo counter to reload early. EMP freezes all enemies for 2.7 seconds and recharges in 12 seconds. The white pause control is at top left.
- **View** swaps the training yard for a live rear-camera overlay. Stay in one place, clear of traffic and stairs. Gyro uses relative rotation and can drift. There is no spatial mapping, cover detection or persistent player identity tracking.
- **Wi-Fi Duel** is a separate first-to-ten mode. Use the same version, target setting and trusted Wi-Fi network on both phones. Allow camera access. Host selects Host. Guest selects Join and enters the eight-digit room code, which sets the target mode. Alternatively, match the target setting manually and enter the host’s private IPv4 address. The code encodes the local address and mode. It is reusable and provides no authentication. No Internet server is required. For non-AI modes, wear the corresponding badge or a plain bright red shirt for the host and blue for the guest. Center the opponent’s badge or shirt and tap when green. The same weapon rules apply to both players regardless of campaign upgrades.

## Limitations

Camera images stay on the device. Duels use TCP 37829 and group rooms use TCP 37830. Devices exchange callsigns, readiness, heartbeats, tag claims and scores. The host checks game state, cooldowns and reported team membership, but trusts camera detections. Codes encode the private address and are reusable. No accounts, encryption or anti-cheat. Avoid public networks. Client isolation on guest Wi-Fi can prevent pairing. To reconnect, rehost. A similarly colored object can trigger a shirt hit. Badge mode checks a specific pattern, so print upright, keep flat and use even light. Copies of a badge also work. No real-phone performance guarantee.

## Model and runtime

The bundled [Google MoveNet SinglePose Lightning float16 model](https://www.kaggle.com/models/google/movenet/tfLite/singlepose-lightning-tflite-float16/1) runs through LiteRT 1.4.0. See the [MoveNet documentation](https://www.tensorflow.org/hub/tutorials/movenet) and [license notices](assets/LiteRT-LICENSE.txt). The initial build uses curl, unzip and sha256sum to fetch and verify the two Android runtime archives from Google Maven. Subsequent builds reuse the verified local cache.

## Build and test

From this directory use JDK 21, Android SDK platform 36, build tools 36.0.0 and zip. Set JAVA_HOME and ANDROID_HOME. Run `bash test.sh` for JVM and local TCP checks, then `bash build.sh` for `build/OpenFight.apk`. The script creates a local test keystore, excluded from Git. Locally built versions signed with another key require uninstalling the previous build, which clears local progress. For public release use a secure production signing workflow. Music and effects are included. Regenerate optionally with Python, NumPy and ffmpeg via `mkdir -p build && python3 score.py && python3 pistols.py`.

## Renderer

Each weapon uses a four-material texture atlas for steel, leather, ripstop and canvas. The flash follows the muzzle through recoil and lean. A separate short marker appears at the recorded hit point. Shirt and range hits use a small central sample from the latest preview frame. There is no world-space impact tracking.

Each indexed mesh starts with two little-endian unsigned 32-bit counts (vertices and indices), followed by vertex data and unsigned 16-bit indices. The vertex layout uses 11 floats per vertex for position, normal, color, animated part ID and material. Regenerate with Python and NumPy via `python3 mesh.py`. The OpenGL ES renderer runs on its own thread and only queues the newest pose. The camera, targets, transparent weapon layer and touch controls are composited on the phone.

## Training yard previews

Simulated Android interface with the same mesh and shaders rendered offscreen via Mesa GLES. Physical phone tests remain pending.

![Lobby](screens/home.png)
![Career](screens/career.png)
![Carbine](screens/game.png)
![Red-dot sight](screens/aim.png)
![Reload](screens/reload.png)
