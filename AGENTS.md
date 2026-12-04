# Paratrooper - AGENTS.md

Repo-specific contract for **Paratrooper**. Workspace rules in [../AGENTS.md](../AGENTS.md) also apply.

## Identity
- **Package ID:** `com.happypuppy.paratrooper` (`cicd/apps.json` alias: `paratrooper`)
- **Stack:** libGDX (Kotlin, JVM 17); `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`; `portrait` (`ExtendViewport(540f, 960f)`); zero `INTERNET` permission

## Architecture & Invariants
- `sim/` (`TacticalEngine`, `TacticalState`, `PureSimLoopContract`) and `ui/StartupSplashController.kt` MUST have zero `android.*` or `com.badlogic.gdx.*` imports so JVM unit tests run deterministically.
- `ui/` (`ParatrooperSprites`, `TacticalRenderer`, `TacticalHudAndModals`, `GameUiPrimitives`, `TacticalUiTokens`) and `audio/` (`AudioAndJuice`) keep `render()` allocation-free via pooled VFX and dispose all GPU/audio resources in `dispose()`.
- Preserve core gameplay invariants: 4-trooper flank breach cutscene, falling-body crush bonus, Wave 4+ Sapper rushers, Flak AoE burst, and between-wave upgrades.
- Reduced-motion compliance must honor both OS `animator_duration_scale == 0` and the in-app toggle.

## Build & Verify
See [README.md](README.md) (`emulator-5564` for `Pixel_10`). Verification script: `../scripts/paratrooper_verify.py`.
