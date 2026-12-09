# Compose Performance Audit — 2026-12-09 — app

## Environment
- Compose UI: `androidx.compose:compose-bom:2024.09.03`
- Compose Compiler: Kotlin Compose plugin `2.0.20` (Strong Skipping ON)
- Kotlin: `2.0.20`
- AGP: `8.5.2`
- Device: `realme RMX3171` / Android 14 (API 34), `Pipeline=Skia (Vulkan)`

## Baseline (Phase 1)
- Release variant (`com.shado.localai.release`) with R8 full mode (`isMinifyEnabled = true`, `isShrinkResources = true`, `proguard-android-optimize.txt`): **1.8 MB** APK (down from **16 MB** debug)
- Cold startup median (`TotalTime`, 9 valid runs): **783 ms** (`500–1855 ms`)
- Scroll/Animation `FrameTimingMetric` (`dumpsys gfxinfo`, 42 frames): **P50 `26 ms` / P90 `44 ms` / P95 `93 ms` / P99 `101 ms`** (`6` janky frames, `14.29%`)
- Baseline Profile present: no

## Diagnosis (Phase 2)
- Restartable-not-skippable composables: **0** (103 skippable / 188 restartable with Strong Skipping ON)
- Unstable classes: **8** (`ChatMessage`, `Conversation`, `ChatViewModel`, `ApiMessage`, `ToolDaemon`, `ToolExecutor`, `MdSegment.Table`, `MdSegment.ImageRow`; 18 `knownUnstableArguments`)
- Top hotspots (ranked by frequency × cost):
  1. `ThreeDotsCrossingLoader` (`ChatScreen.kt`): read `transition.animateFloat(...)` in Composition instead of Draw phase (`Canvas`), triggering 60fps recomposition + 3 `FloatArray` allocations per frame while streaming/thinking.
  2. `TopAppBar` title (`ChatScreen.kt`): read `chevronRotation` (`animateFloatAsState`) in Composition instead of inside `.graphicsLayer { rotationZ = ... }`.
  3. `ChatScreen` root (`ChatScreen.kt`): `LaunchedEffect(listState.isScrollInProgress, listState.canScrollForward)` read `LazyListState` scroll flags in Composition, recomposing the root screen on scroll state changes.
  4. `ChatMessage`, `ToolLogEntry`, `MdSegment.Table`, `MdSegment.ImageRow`: inferred unstable due to `kotlin.collections.List` properties, forcing reference-only equality instead of structural `equals()`.

## Fixes applied (Phase 3)
| Skill | Change | Files | Commit |
| ----- | ------ | ----- | ------ |
| `recomposition/deferring-state-reads` | Defer `ThreeDotsCrossingLoader` (`uState.value`) & `chevronRotationState.value` to Draw/`graphicsLayer` phase; reuse `FloatArray`s | `app/src/main/java/com/shado/localai/ui/ChatScreen.kt` | `ddc4bd4` |
| `side-effects/collecting-flows-safely` | Move `listState.isScrollInProgress`/`canScrollForward` into `snapshotFlow` + `distinctUntilChanged()` | `app/src/main/java/com/shado/localai/ui/ChatScreen.kt` | `baa358d` |
| `stability/stabilizing-compose-types` | Mark `ChatMessage`, `ToolLogEntry`, `MdSegment.Table`, `MdSegment.ImageRow` `@Immutable` | `ChatStorage.kt`, `MarkdownText.kt` | `927964f` |

## Verification (Phase 4)
- R8 release build (`gradle assembleRelease --max-workers=1`) OOMed on the 3.7 GB RAM device during `:app:minifyReleaseWithR8`, so post-fix device `FrameTimingMetric` and full clean Compose Compiler metrics are pending a desktop/CI release build.
- Baseline Profile regenerated: no (no Macrobenchmark module yet)
- CI stability gate active: no

## Open items / follow-ups
- Run `gradle assembleRelease` on a machine with ≥4 GB free JVM heap to capture Phase 4 `FrameTimingMetric` P50/P90/P99 deltas and full `compose_compiler` reports.
- Optionally add a Baseline Profile Generator module and `stabilityCheck` CI gate.
