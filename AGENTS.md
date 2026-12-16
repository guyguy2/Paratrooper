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

## Agent Execution

- Use subagents (`invoke_subagent`, `run_workflow`, `/swarm`) and/or Rex panes running separate `agy` instances (`rex split` / `rex window new ... -- agy -i "..."` or `agy -p "..."`) as needed when parallelism, context isolation, or a live monitorable session makes sense. Skip delegation for trivial edits; isolate concurrent writers via `workspace: "share"` or `git worktree add`, and follow `/Users/guy/dev/android/AGENTS.md` (Section 4) and `android-orchestration`.
- Prompt the user **one decision or action at a time** (multiple choice via `ask_question` when available, with `(Recommended)` first and a brief reason; see `/Users/guy/dev/android/AGENTS.md` Section 5).
- **UI Controls:** Prefer clear, recognizable icons over text labels in buttons, toolbars, and compact controls whenever the meaning is obvious (pair icon-only controls with localized `contentDescription`, tooltips where helpful, and `>= 48.dp` touch targets; keep concise text only when an icon alone would be ambiguous).
