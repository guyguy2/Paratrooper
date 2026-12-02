# Paratrooper (Android / libGDX 1.14.2)

A modern night-ops tactical wave-defense reimagining of the 1982 arcade classic **Paratrooper**, built for Android in Kotlin with **libGDX 1.14.2** (~2.3 MiB release APK, 60 FPS, 16 KB ELF page aligned, `targetSdk = 36`).

## Screenshots

| Ready | Playing | Settings |
| :---: | :---: | :---: |
| <img src="docs/screenshots/ready.png" width="240" alt="Paratrooper Ready Screen" /> | <img src="docs/screenshots/playing.png" width="240" alt="Paratrooper Playing Screen" /> | <img src="docs/screenshots/settings.png" width="240" alt="Paratrooper Settings Modal" /> |

## Features

- **Touch-first tactical controls:** Hold and drag anywhere on the sky to aim and fire the twin-rail autocannon; tap the dedicated bottom-right **FLAK** button when charged for an AoE airburst.
- **Distinct enemy threats:**
  - **Transport Choppers (2 HP):** Drop 2-3 paratroopers per pass with live hull pips.
  - **Dive Jets (1 HP):** Cruise, telegraph a bunker lock-on vector, dive, and release bunker-seeking bombs.
  - **Shielded Paratroopers:** Absorb the first hit before dropping their energy shield.
  - **Wave 4+ Sapper Rushers:** Distinct red/amber-chute specialists that sprint toward the bunker upon landing for 1 Bunker HP damage (counterable with Flak or a falling-trooper crush).
- **Authentic Paratrooper rules & polish:**
  - **4-trooper breach assault cutscene:** When 4 regular paratroopers land on either flank, controls lock and the squad marches in, stacks into a human pyramid up the bunker wall, and detonates the turret.
  - **Falling-body crush:** Shooting a parachute high up so the falling trooper impacts a grounded trooper or Sapper crushes them for bonus points.
  - **Between-wave tactical upgrades:** Choose **Rapid Loader** (+20% fire rate), **Wide Flak** (+25% blast radius & -1.0s cooldown down to 3.0s), or **Bunker Repair** (+1 Bunker HP & -1 landed trooper per side).
- **16-Bit Pixel-Art Visuals & Animations:**
  - Cohesive 1990s SNES/Neo-Geo night-ops pixel-art sprites (`bg_night_city`, armored bunker, rotating twin-barrel turret, transport choppers, dive jets, paratroopers, sappers, canopies, and bunker bombs).
  - Crisp libGDX `Animation<TextureRegion>` sprite strips for spinning chopper rotors, jet afterburners, twin muzzle flashes, fireball explosions, flak airburst shockwaves, shredded parachute pops, and pulsing trooper energy shields.
- **Dark-first Material 3 inspired UI & Accessibility:**
  - Edge-to-edge night-ops display (`ExtendViewport`, zero black letterbox bars, `#0B1020` zero-flash window theme).
  - Crisp 36px anti-aliased BMFont with tabular numerals (`tnum`), WCAG 2.1 AA contrast-verified palette, and `>= 48` virtual-unit touch targets.
  - Auto-pause on background and Android Back key, reduced-motion compliance (honors both OS `animator_duration_scale == 0` and in-app toggle), optional FPS counter, and 6 synthesized Ogg Vorbis SFX wired to the Sound toggle.

## Architecture

The core simulation is 100% pure Kotlin with zero `android.*` or `com.badlogic.gdx.*` imports, running on a deterministic fixed-timestep (`1/60s`, max 4 substeps) loop with object pooling for zero-GC frames:

```text
app/src/main/
├── assets/
│   ├── fonts/          # Baked 36px Helvetica Neue BMFont (tactical_ui.fnt + .png)
│   ├── sfx/            # 6 synthesized Ogg Vorbis SFX
│   └── sprites/        # 16-bit night-city backdrop, entity sprites & 7 pixel-art FX strips
├── res/                # Zero-flash #0B1020 theme & cutout shortEdges styles
└── java/com/happypuppy/paratrooper/
    ├── AndroidLauncher.kt            # Thin Android host + edge-to-edge dark bars
    ├── ParatrooperTacticalGdxGame.kt # ApplicationAdapter, ExtendViewport, input & SFX wiring
    ├── sim/                          # 100% pure Kotlin simulation (TacticalEngine, TacticalState)
    ├── ui/                           # ParatrooperSprites, TacticalRenderer, TacticalHudAndModals, GameUiPrimitives, TacticalUiTokens
    └── audio/                        # Cooldown-throttled SFX, haptics, trauma shake, Preferences
```

## Build & Verify

Requires JDK 17+ (e.g., Android Studio JBR) and Android SDK Platform 36.

```bash
# Run pure-Kotlin simulation & UX guard unit tests + build minified release APK
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:assembleRelease
```

The `:app:copyAndroidNatives` Gradle task automatically extracts 16 KB ELF-aligned `libgdx.so` libraries (`arm64-v8a` and `x86_64`) into `app/src/main/jniLibs/` (git-ignored) before compilation.

### Install & Run on Emulator

```bash
adb -s emulator-5564 install -r app/build/outputs/apk/release/app-release.apk
adb -s emulator-5564 shell am start -W -n com.happypuppy.paratrooper/.AndroidLauncher
```

## License

[MIT](LICENSE) - HappyPuppyApps (offline-first, zero ads, zero tracking, zero data collected).
