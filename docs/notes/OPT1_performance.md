# OPT1: performance after M18, before M6

Date: 2026-10-31 (America/Sao_Paulo). No subagents. One production diagnose/change/verify cycle; further changes require broader runtime evidence. Status: partial performance investigation, with two verified allocation fixes. This is not an FPS improvement claim.

## Build and scope

Baseline HEAD: `ccdbcd40a41f77290ec1ce65463bba6f00813493`, **plus the pre-existing dirty working tree**, including the latest M18 runtime/foam changes. A clean checkout of that commit alone is not this baseline. Before changing code, saved `build/opt1-initial-status.txt`, `build/opt1-initial.patch`, source SHA-256 manifest `build/opt1-initial-hashes.json`, and compiled classes `build/opt1-baseline-classes`. The patch excludes untracked files; retain the original workspace/untracked sources too. These local evidence files and world copies are ignored by Git. Only OPT1 changes are committed.

Read `CONTEXT.md`, `PROGRESS.md`, M18 findings/implementation/runtime follow-up and QA, and existing M9/M13/M14 performance/visual checklists before changes. The latest runtime note records limited shader/foam checks, not a completed performance baseline. Earlier M18 instructions about a coastal wave surface or near-only shore foam are historical: actual local code zeroes the separate coastal height/derivatives/velocity/activity, retains geometry for shore foam/return currents, and samples shore foam in all three mesh rings.

Actual code inspection:

| Component | Enabled behavior / cost / decision |
| --- | --- |
| `OceanRenderer` | Near 1-block, middle 4-block and far 16-block grids; existing octave LOD/seam morphs, biome grid refresh on movement/10 frames, light/water sampling, water/base-foam/storm/whitecap passes. Near height already uses caller-owned inverse-mapping storage. No renderer or shader changes. |
| `GerstnerOcean`, `LevelWaveMixin` | Shared surface math; scalar height and grid foam can still perform full inverse/sample/vector work. Fluid hook has a thread-local recursion guard and repeated environment/height queries. No math or sampling frequency changes. |
| `FoamField`, wakes | 64x64 update every ocean frame, advection/mixing and full damped foam sampling. Scrolling allocates another 64x64 grid. Internal `WakeManager`/`WakeGenerator` displacement is disabled; active wakes come from Wakes Reforged. No wake-quality reduction. Particle spawn methods exist but are not called by the current renderer. |
| `OceanEnvironment` | Synchronous shoreline miss computation, legacy chunk/refraction/enclosure caches and repeated four-corner enclosure lookup. Sodium reflection was attempted on incompatible receiver types. Fixed dispatch only; cache keys, caps, TTL, eviction, invalidation and synchronization unchanged. |
| `WaterEnclosureDetector`, M18 preparation | Cardinal rays and bounded cluster proofs; M18 prepares at most four terrain/two derived chunks per tick with bounded per-world queues. Repeated cluster direction-array allocation was measured. Hoisted only the constant directions; all search limits/order/results unchanged. |
| Currents/surge | Player/boat paths repeatedly query surface/environment, coastal refraction, return and macro flow. Server force ownership unchanged; no force or tick-rate tuning. |
| `SableSubLevelHandler` | Live reflective hull integration; per-point damped samples and current queries, hull cache and idle-current gates. No representative ship run performed. |
| `AeronauticsHydrodynamicsHandler` | Multiple scalar/normal/flow queries per submerged point, but references found only in the standalone example and tests, not the live Sable event path. No speculative optimization of this helper. |
| `SableClientWakeHelper` | Live Wakes integration, cached perimeter rescans/signature checks, swept trails and particle surface following. No representative vessel profile; unchanged. |

## Setup

| Item | Recorded value |
| --- | --- |
| OS / CPU / RAM | Windows 11 Pro; Ryzen 5 5600G, 6 cores/12 logical processors; 16 GB installed (16,140,924 KiB OS-visible) |
| GPU / driver | Integrated AMD Radeon Graphics, OpenGL 4.6.0 Core Profile Context 26.5.2.260413; Windows driver 31.0.21925.1001; Parsec virtual display also present |
| Java / Gradle | Temurin 21.0.12.1+1, `C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`; wrapper Gradle 9.6.0 |
| Game / mod | Minecraft 1.21.1, NeoForge 21.1.244, Sable Seas 0.0.5 (development class directories) |
| Mod jars | Sable 2.0.5, companion 1.6.0, Create 6.0.10, Aeronautics bundled 1.3.2, aero_cam_sync 1.4.0, Wakes 1.4.1, Sodium 0.8.13, Iris 1.8.14-beta.1 |
| Shaders | Iris loaded, shaders **off**, selected inactive pack `superDuperVanilla (1).zip`; no shader-on comparison |
| Display | Framebuffer 854x480, windowed; VSync on, max FPS 120; Fancy graphics. Window screenshots are DPI-scaled, not the framebuffer resolution. |
| Game heap | No explicit `-Xms`/`-Xmx` in the launch; debug report maximum approximately 3,942 MiB. Isolated benchmark heap is explicitly 256 MiB instead. |
| Quality | HIGH: near 24, mid 64, nominal far 384, foam distance 128 blocks, far octave limit 6; actual far coverage capped by render distance 8 chunks (128 blocks). Simulation distance 8. |
| Foam | Textured foam/whitecaps on; whitecap density 1, quantity 3, concentration 0.1, separation 3 (pre-existing user settings). Other foam settings default on fresh client/server. |
| Physics | Default eight-octave spectrum, normal wave settings; currents on; surge on/1.0, coastal refraction on/radius 35. No settings changed for the optimization. |
| World | Copies of existing `Sable Seas Coastal QA`, seed **-6506535705703011547**, Overworld, sea level 63; original world untouched |
| Camera | Creative, stationary above the same sandy curved inlet; saved position (-34.51078434081622, 68, 53.257861683144924), saved yaw 149.84983825683594, pitch 47.300018310546875. No camera input during captures. |

Config hashes recorded locally: client TOML `5FEAB6F31A67FEE158D208610B247CEDF1B28A3D9FBB0AA6A75D3DDAEA458A1F`; common TOML `2F162C918AE948D7183326049912DD528B59B64D29576860DE6946213861500E`. No configuration edits were made.

## Evidence and prioritization

Initial unmodified-client JFR diagnosis (`build/opt1-before-clean.jfr`, 60-second requested recording) found 1,183 render-thread execution samples: 525 included the ocean renderer, 254 `FoamField.update`, 246 `getFoamFactor`, 77 scalar `getWaveHeight`. Of 1,123 server-thread samples, 318 included M18 preparation, 229 its field build and 64 cluster search. These are **overlapping inclusive samples**, not exclusive CPU percentages or wall-clock frame costs.

Allocation stacks showed `Class.cast -> cannotCastMsg -> StringBuilder` and exception stack creation beneath `OceanEnvironment.getBiomeSafely`. Source inspection confirmed that its Sodium `LevelSlice` MethodHandle was invoked on ordinary levels/readers before the existing fallback. Other large sampled allocation sites were `EnclosureMath.hasConnectedCluster` (especially the per-call `int[][]` directions) and full wave samples/vectors. Sampled allocation weights are estimates; use the thread allocation counter rates below for throughput.

Selected the small receiver guard and immutable direction reuse before lower-priority height/foam rewrites. A wrong-type receiver now bypasses the impossible Sodium invocation and follows the same original fallback. Valid slices still use the same handle and `catch (Throwable)` behavior. Direction arrays are private, initialized once, read only, and contain the same four neighbors in the same order. No new cache, persistent profiling, dependency, global scratch buffer, terrain reuse or approximation was introduced.

## Isolated before/after experiment

`tools/performance/opt1.gradle` is an **opt-in init script**, not a build dependency or production hook. `Opt1Benchmark.java` runs on the test runtime classpath, without bootstrapping Minecraft. Three fresh JVMs per variant, interleaved before/after; 256 MiB fixed heap; eight default wave octaves; 100,000 warm-up operations per case, then 20 batches of 10,000 operations. Coordinates, tick/partial tick and operations are fixed in the source. Thread allocation uses JDK `ThreadMXBean`; GC uses management counters. The scroll case invokes the private method reflectively with pre-boxed arguments and includes reflection overhead. Nothing in this experiment measures FPS, GPU time, server ticks or full cache misses.

| Coast-cluster-nine | Before | After |
| --- | --- | --- |
| Fork 1 median / batch p95 (ns/op) | 255.35 / 514.97 | 296.75 / 375.43 |
| Fork 2 median / batch p95 (ns/op) | 372.14 / 485.25 | 328.78 / 475.86 |
| Fork 3 median / batch p95 (ns/op) | 298.71 / 360.08 | 255.95 / 293.90 |
| Allocations in each fork (bytes/op) | 1,201.50 | 1,073.50 |

The verified saving is **128 bytes per nontrivial search**, about **10.65%** in this nine-cell case. CPU distributions overlap, and fork 1 regressed in median latency; **no reliable CPU-time improvement is claimed**. The remaining HashSet, boxed keys, deque and node storage still allocate. Each measured 200,000-search window had one GC, with approximately 1-2 ms collection time; no GC-count reduction established for this case.

Unchanged reference cases expose remaining opportunities, not delivered improvements: scalar full height 264 bytes/query; scalar fast height 232 bytes/query; caller-buffer near height, limited-height and analytic crest foam 0 measured bytes/query; grid scroll **17,680 bytes/shift**, roughly 9.4-11.4 microseconds/op across batches. All six runs had the same final scroll checksum (not a wave-parity assertion). The unchanged scroll case triggered 22-23 GCs per 200,000 shifts under this deliberately small heap. This is not its in-game GC frequency.

Raw per-fork output: `build/opt1-{before,after}-benchmark-{1,2,3}.txt`.

## Runtime comparison

Controlled scene: separate pristine world copies `run/saves/OPT1 Before` and `run/saves/OPT1 After`, with identical local-only `opt1` datapacks. On world load, the pack executes `time set noon`, `gamerule doDaylightCycle false`, `gamerule doWeatherCycle false`, `weather clear 1000000`. It changes no mod settings, entity simulation frequency, mesh resolution or foam density. Keep the saved camera stationary, warm up approximately 148 seconds after login, then run `/jfr start`, record at least 120 seconds and `/jfr stop`. Analyze the same 110-second interval from start+10 s to start+120 s in both files, excluding recording startup. No F3+L during these captures. Record actual JFR duration and rolling tick sample count rather than assuming exactly 120 seconds.

Controlled runtime order was **after, then before**. To run the original code without reverting source/user changes, saved current compiled classes in `build/opt1-after-classes`, substituted only `OceanEnvironment.class` and `EnclosureMath.class` from the initial compiled snapshot, and launched `./gradlew runClient -x compileJava --no-daemon`. The original class hashes were verified. Restore both after classes before the final compile/test check; this is an experiment in ignored build outputs, not a source change or release workflow. Saved world data confirmed the after run retained exactly the original player position/rotation, dry weather and locked noon. The original world's `level.dat` remained unchanged (SHA-256 `22329978CF8CF8D179183A4BB37328CB2A7DF0438D3A408FEB669F028BAD56F4`).

| Compiled class SHA-256 | Before | After |
| --- | --- | --- |
| `OceanEnvironment` | `AC679DBC33EB3D1A8868A5D9E7FEAE9D50AC1CF2B626E6F5C05F3CC1B93B0372` | `D17108798CC542570C4E7D45586524A66AC14EC47331DA7B9FAEB84A98E09257` |
| `EnclosureMath` | `F28C6FABAFC87B33A09226D315E2642991E709A437AF46CC0BB02533A41C9E3F` | `EEC4267FCCE15B57986C36D1AAEF4A06E6980C429852EA6CBEA9A4124DCE199E` |

This is a single curved-coast viewpoint, not the full scenario matrix. Natural entity movement, JIT/GC state and wave phase still vary; repeat independent world copies and reverse run order before attributing global performance changes. JFR startup produced a roughly two-second overload warning in both builds; the ten-second exclusion avoids treating that transient as steady-state performance.

| Controlled coast, fixed 110-second analysis window | Before | After |
| --- | --- | --- |
| JFR under `run/debug/` | `client-2026-10-31-190856.jfr` | `client-2026-10-31-190134.jfr` |
| Full file duration (`jfr summary`) | 149 s | 130 s |
| Warm-up from login to recording-start log | 157.211 s | 147.873 s |
| Exact UTC analysis interval [from, until) | 22:09:07.741 to 22:10:57.741 | 22:01:45.614 to 22:03:35.614 |
| Render-thread allocation throughput | **193.504 MB/s** | **106.691 MB/s** |
| Server-thread allocation throughput | **61.711 MB/s** | **58.607 MB/s** |
| Thread-counter coverage within the window | 104.149 s | 109.175 s |
| Rolling-average server tick sample count | 100 | 101 |
| Median of rolling-average tick samples | 12.089 ms | 12.407 ms |
| p95 of rolling-average tick samples (nearest rank) | 15.614 ms | 16.545 ms |
| p99 of rolling-average tick samples (nearest rank) | 20.618 ms | 19.351 ms |
| GC pause events starting within the window | 70 | 52 |
| Total GC pause time | 1,251.835 ms | 847.971 ms |
| Render / server execution samples | 2,027 / 1,735 | 5,295 / 1,820 |

Observed render allocation throughput fell **44.86%**, server allocation **5.03%**, and aggregate GC pause time **32.26%** in this pair. Throughput is normalized by each thread counter's actual covered time, not by the entire 110 seconds. These are single-run observations with natural simulation/phase and GC differences, not a guarantee for other scenes. They do **not** establish a frame-time or FPS gain. The server median **regressed by 0.318 ms** and p95 **by 0.931 ms**, while sample p99 improved by 1.267 ms; there is no consistent tick-time improvement. Sampling counts cannot substitute for CPU milliseconds or rendered-frame counts.

Within-run variability, using adjacent 55-second halves (not independent repetitions):

| Half-window observation | Before first / second | After first / second |
| --- | --- | --- |
| Render allocated MB/s | 198.062 / 186.156 | 105.460 / 107.435 |
| Server allocated MB/s | 60.301 / 64.131 | 59.074 / 59.122 |
| Median rolling-average server tick, ms | 11.672 / 12.536 | 12.531 / 12.277 |
| p95 rolling-average server tick, ms | 18.579 / 15.558 | 17.466 / 15.039 |
| GC pause total, ms | 111.771 / 1,140.065 | 108.294 / 739.677 |

The large difference between half-window GC totals illustrates the limited confidence of a single pair. Quantiles are unstable with about 50 rolling samples per half: the before second-half p99 is its 48.626 ms maximum, whereas the full 100-sample p99 excludes that one outlier. Do not call these individual tick tails or TPS measurements.

The before allocation stacks again show incompatible MethodHandle casts, exception backtraces and error-message construction beneath `getBiomeSafely`. Those exception stacks no longer appear among the largest after allocation stacks; small biome-lookup allocations remain. Sampled allocation weight attributed to the biome lookup is 11,802,627,264 bytes before versus 2,071,704 after (estimated weights, **not exact allocated bytes**). Valid-Sodium and ordinary-level paths still load/render the scene. Remaining after-profile allocation stacks are principally full foam/wave samples/vectors and cluster collections. Full reports: `build/opt1-controlled-{before,after}-summary.txt`; half-window reports: `build/opt1-{before,after}-half{1,2}.txt`.

The initial F3+L capture (`run/debug/profiling/2026-10-31_18_49_30-Sable Seas Coastal QA-1_21_1.zip`) is **excluded from performance comparisons**: its client profiler recorded six ticks in 12.301 seconds, severe profiler-induced slowdown. Its GPU-utilization samples and client tick timings cannot establish ordinary frame-time percentiles or GPU render cost. A debug HUD observation around 18 FPS is only a snapshot, not a benchmark. Raw frame-time median/p95/p99/1% lows, GPU pass timings and achieved TPS have not been captured reliably.

An earlier uncontrolled nighttime `/jfr` recording has 59 rolling-average server-tick samples (median 12.939, p95 16.756, p99 17.595 ms), render allocations 195.435 MB/s, server 64.795 MB/s over 54.428 s of thread-counter coverage. It is diagnostic only; do **not** compare it as a matched daytime baseline. The generated Minecraft report's duration can include old metadata timestamps, and its GC duration includes concurrent collection work; use `jfr summary` for recording duration and `jdk.GCPhasePause` for pauses.

## Verification, limits and repeat instructions

- Baseline Java 21 `./gradlew compileJava test --no-daemon`: successful; tests executed, compile up to date.
- Changed Java 21 `./gradlew compileJava test -I tools/performance/opt1.gradle opt1Benchmark -Popt1BaselineClasses=build/opt1-baseline-classes --no-daemon`: successful, **184 tests / 30 suites, zero failures/errors**. Main/test sources compiled and tests executed.
- New tests cover independent non-Sodium biome fallback, neutral missing inputs, exact cardinal visit order/early exit, repeated different coast queries and 64 concurrent independent positive/negative clusters. Existing wave/parity, coast/coverage/queue, enclosure, currents/surge, foam, Iris, wake and Sable helper tests remain green. The test classpath omits Sodium jars: the live Sodium profile above supplies additional evidence for MethodHandle receiver dispatch.
- After closing the baseline client and restoring both current class files, final `./gradlew compileJava test --no-daemon`: **BUILD SUCCESSFUL**, all tasks up to date. The earlier fresh 184-test execution is the test result, not a claim that this final command reran tests. Restored after-class hashes match the table above.
- No wave math, caches, mesh/foam quality, distances, force authority, shader passes or simulation frequency changed. The original dirty `EnclosureMath.coastalAmplitude` addition is preserved and excluded from OPT1's commit.
- In-game visual check is limited to successful loading and the stationary inlet with Sodium/Iris loaded, shaders off. Shader-on, transitions, underwater views, terrain edits, dedicated multiplayer and representative ships are **not run**.

To repeat isolated measurements in PowerShell from the project root:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot'
# Before source edits, retain the full local workspace and baseline compiled classes.
Copy-Item -LiteralPath build/classes/java/main -Destination build/opt1-baseline-classes -Recurse
./gradlew compileJava test --no-daemon
./gradlew -I tools/performance/opt1.gradle opt1Benchmark -Popt1BaselineClasses=build/opt1-baseline-classes --no-daemon
./gradlew -I tools/performance/opt1.gradle opt1Benchmark --no-daemon
# Repeat these two benchmark commands in three fresh processes per variant.
& "$env:JAVA_HOME\bin\jfr.exe" summary run/debug/<recording>.jfr
& "$env:JAVA_HOME\bin\java.exe" tools/performance/Opt1JfrSummary.java run/debug/<recording>.jfr
# Optional exact UTC analysis window, inclusive start/exclusive end:
& "$env:JAVA_HOME\bin\java.exe" tools/performance/Opt1JfrSummary.java run/debug/<recording>.jfr <from-UTC-ISO8601> <until-UTC-ISO8601>
```

The example `<recording>` is a placeholder for an actual filename. Preserve each output rather than overwriting a run. `Opt1JfrSummary` reports rolling-average tick sample percentiles, per-thread allocated MB/s, sampled inclusive CPU stacks and allocation weights, and total GC pause milliseconds. Rolling-average sample p99 is **not individual server-tick p99**; batch benchmark p95 is **not frame p95**. MB/s is decimal; bytes/op is allocated bytes on the measuring thread.

Manual measurement/QA matrix (pending unless explicitly marked):

| Scenario | Reproducible procedure | Required evidence/checks |
| --- | --- | --- |
| Static curved coast | Use the exact world/camera/setup above; warm up 60 s, record at least 60 s; three independent copies each variant, alternate order | Current recorded scene; repeat variability, frame timestamps, tick samples, allocation/GC, CPU/GPU |
| Open ocean | Locate deep ocean in the same seed, record its exact coordinates and yaw/pitch; save a pristine copy. Stationary horizon plus a 120-second straight route, same endpoints/speed both builds; 60-second warm-up | Frame median/p95/p99 or defined 1% low, water-pass GPU time, raw route and final position; not run |
| Complex coast / enclosures | Starting at the recorded inlet, save a route through curved shore, bay, narrow passage and dry obstruction; record exact waypoint coordinates and travel durations before testing. Repeat 120 s after 60 s warm-up | Cold/partial/expired cache cases, backlog/UNKNOWN recovery, block edits, ring boundaries, no chunk generation caused by queries; not run |
| Dense foam / wakes | Same saved route, `/sableseas preset stormy`, `/weather thunder`, same synchronized foam settings, boats/Wakes sources and counts both variants. Warm up 60 s, record 120 s | Base/storm/whitecap overdraw, alpha/sorting, GC, wake-source counts; not run |
| Swimming / vanilla boats | Save swimmer and boat routes along the same 120-block coast segment; record endpoints and input duration. Include idle and powered movement, both travel directions; 60 s warm-up, 120 s captures | Surface parity, currents/surge/return applied once, no vertical launches, server tick/allocations; not run |
| Sable vessels | Save one reproducible hull and a multi-ship fleet; record block/hull-point counts, propulsion, loaded chunks, idle/airborne/submerged states. Same route and 120 s captures after 60 s warm-up | Hull-point scaling, cache rebuilds, water contact, native wakes, authority and powered/idle current gates; not run |
| Compatibility / multiplayer | Repeat the coast and vessel routes with shaders off/on (record exact pack/version), supported Sodium/Iris combinations, dedicated server and two clients; reconnect, unload/load, terrain edit and low view distance | Visual parity, packet arrival/UNKNOWN transitions, cache invalidation/world isolation and server authority; not run |

Use an existing frame timestamp/GPU profiler for the pending captures, without F3+L's heavy instrumentation; none was added as a dependency here. Calculate quantiles from raw per-frame intervals, state the quantile method, include run lengths/counts and report each repetition. Do not calculate a real FPS gain from this isolated harness or from execution-sample proportions.

Remaining bottlenecks: full wave sampling inside the 4,096-cell frame foam update, costly bounded M18 candidate/build work, cluster collection allocation, legacy synchronous shoreline/refraction misses, repeated enclosure/current/surface queries, fluid-hook/world-access overhead, and possible translucent foam overdraw. GPU bottlenecks, ship scaling, cache miss/expiry distributions and multiplayer contention remain unquantified. Existing dimension-keyed legacy cache isolation/invalidation concerns from M18 notes are not resolved by these changes. Further reuse or cache redesign requires correctness and runtime evidence.
