# Paratrooper - AGENTS.md

Repo-specific contract for **Paratrooper**. Workspace rules in [../AGENTS.md](../AGENTS.md) also apply.

## Identity
- **Package ID:** `com.happypuppy.paratrooper` (`cicd/apps.json` alias: `paratrooper`)
- **Stack:** libGDX `1.14.2` (Kotlin), multi-module `:core` + `:app` (JVM 17, `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`) + `:ios` (MobiVM/RoboVM); `portrait` (`ExtendViewport(540f, 960f)`); zero `INTERNET` permission

## Architecture & Invariants
- `core/src/main/kotlin/com/happypuppy/paratrooper/sim/` (`TacticalEngine`, `TacticalState`, `PureSimLoopContract`) and `ui/StartupSplashController.kt` MUST have zero `android.*` or `com.badlogic.gdx.*` imports so JVM unit tests run deterministically.
- `ui/` (`ParatrooperSprites`, `TacticalRenderer`, `TacticalHudAndModals`, `GameUiPrimitives`, `TacticalUiTokens`) and `audio/` (`AudioAndJuice`) keep `render()` allocation-free via pooled VFX and dispose all GPU/audio resources in `dispose()`.
- Preserve core gameplay invariants: 4-trooper flank breach cutscene, falling-body crush bonus, Wave 4+ Sapper rushers, Flak AoE burst, and between-wave upgrades.
- Reduced-motion compliance must honor both OS `animator_duration_scale == 0` and the in-app toggle.

## Build & Verify
See [README.md](README.md) (`emulator-5564` for `Pixel_10`). Verification script: `../scripts/paratrooper_verify.py`.

## Agent Execution & Workflow
- Follow [../AGENTS.md](../AGENTS.md) (`games/AGENTS.md`) and `/Users/guy/dev/android/AGENTS.md` for orchestration, model floors, one-at-a-time prompting, icons-over-text controls, and feature/bug/release workflows.
