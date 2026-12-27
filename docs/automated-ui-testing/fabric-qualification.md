# Fabric provider status qualification

[Issue #351](https://github.com/cTux/ae2-crafting-time/issues/351) covers two
questions left by the [four-target campaign](prepared-clients-2026-09-08.md).
Can a known tooltip pass without a reviewer, and how long do world reloads take
on the same graph? This report covers the Fabric base graph only.

## Matched campaigns

The test used commit `954f1a54dee9414cd8eca346b08204e29208186b` for both arms.
Run `scripts/run-ui-smoke-matrix.ps1 -Target 1.20.1-fabric -Scenario provider-dispatch-statuses -KeepEvidence`.
Add `-FreshWorldPerCase` for R. R loaded four marked worlds in one process
(schema 1). S kept one world with pristine fixture resets (schema 2). Both ran
`no-channel-status`, `no-target-status`, `input-blocked-status` and `locked-status`
in that order. Each sample used one fresh JVM, passed four cases, captured 18
PNGs with sidecars, required zero external controller decisions after launch
and exited with code 0. No live UI inputs or controller retries were needed.

Each cold arm started with its own clean checkout, empty Gradle home and
empty bundle cache. Gradle 8.12 used two workers with file watching and the
instrumentation agent off. The same native Ubuntu loader and assets were
already installed. Warm runs reused each arm's sealed bundle once per launch.
Both arms staged 24,619,791 bytes of bundle files each time. Total transfer
including the runner and fixtures wasn't measured. The host load column is
Windows processor load (%) sampled at launch, not an average. Host load varied,
especially at cold start. An idle gap after the second display failure let WSL
stop between runs. Gaps are outside the stopwatch.

### Samples

All durations are seconds. Each archive ID identifies the original immutable
attempt under the clients archive root. Its manifest binds the suite plan,
artifact hashes, raw results, logs and full images. The historical gates remain
`REVIEW_REQUIRED` because the catalogue at capture time had no matching contract.
The later visual checks are separate.

| Run | Archive | Load % | Setup | Load world | UI | Switch | Exit | JVM | Capture | Validate | Archive copy | Wall |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| rc | 20261227T071009492Z-c6c944ec | 46 | 234.352 | 20.236 | 41.780 | 11.557 | 1.237 | 74.809 | 2.013 | 0.862 | 0.230 | 331.955 |
| sc | 20261227T071529408Z-92becee5 | 1 | 229.341 | 20.839 | 41.899 | 1.176 | 1.639 | 65.553 | 2.016 | 0.795 | 0.223 | 318.417 |
| r1b | 20261227T071814977Z-71d872ac | 15 | 2.264 | 19.915 | 41.835 | 10.087 | 1.290 | 73.128 | 2.004 | 0.744 | 0.221 | 94.459 |
| s1 | 20261227T071940646Z-41a88c7a | 1 | 2.300 | 18.468 | 41.929 | 1.188 | 1.534 | 63.119 | 2.003 | 0.750 | 0.215 | 84.524 |
| s2 | 20261227T072106692Z-c38886e4 | 0 | 2.425 | 19.219 | 42.021 | 1.252 | 1.428 | 63.920 | 1.951 | 0.707 | 0.211 | 84.918 |
| r2 | 20261227T072240334Z-7a1000ff | 2 | 2.429 | 18.456 | 41.695 | 10.086 | 1.240 | 71.476 | 1.998 | 0.744 | 0.213 | 92.521 |
| r3b | 20261227T072459363Z-fbf4b11f | 19 | 2.235 | 20.138 | 41.913 | 10.149 | 1.179 | 73.378 | 1.981 | 0.677 | 0.214 | 98.572 |
| s3 | 20261227T072642888Z-a6787410 | 37 | 2.294 | 20.015 | 41.935 | 1.304 | 1.593 | 64.847 | 2.023 | 0.776 | 0.236 | 89.397 |
| s4 | 20261227T072826246Z-784e6930 | 18 | 2.460 | 19.641 | 41.940 | 1.215 | 1.589 | 64.386 | 2.023 | 0.741 | 0.229 | 89.213 |
| r4 | 20261227T073019166Z-155daffc | 20 | 2.201 | 20.192 | 41.866 | 10.203 | 1.310 | 73.571 | 2.013 | 0.777 | 0.249 | 98.841 |
| r5 | 20261227T073212026Z-6d6ac7c0 | 21 | 2.497 | 20.217 | 41.957 | 10.106 | 1.243 | 73.524 | 2.015 | 0.723 | 0.233 | 98.679 |
| s5 | 20261227T073355767Z-00ca004e | 39 | 2.335 | 20.183 | 41.818 | 1.222 | 1.534 | 64.757 | 2.039 | 0.707 | 0.218 | 89.582 |

Setup runs from graph start through writing the JAR hashes, including dependency
resolution and build or cache reuse. Gradle reported 230 s and 224 s for the
two cold builds. JVM time runs from process start to observed exit. The four
parts are time to first WORLD_READY, time from each WORLD_READY through case
completion, gaps to the next WORLD_READY, and final shutdown. Capture and
encoding overlap UI time. Validation and archive copy are host gate timers.
Wall is a host stopwatch around the matrix command, including planning, desktop
startup, staging, guest execution, validation, archiving and cleanup. Separate
desktop, staging, host cleanup and manual review durations weren't measured.
No host timestamp was subtracted from a guest timestamp.

### Warm medians and ranges

Median wall time fell by 9.36 seconds on this graph. Most of that difference
was between cases. Five runs per arm don't establish a tail latency or predict
how another pack will behave. Each cell shows the median and minimum–maximum.

| Phase (s) | R, reload | S, shared |
| --- | ---: | ---: |
| Setup | 2.264 (2.201–2.497) | 2.335 (2.294–2.460) |
| First world | 20.138 (18.456–20.217) | 19.641 (18.468–20.183) |
| UI | 41.866 (41.695–41.957) | 41.935 (41.818–42.021) |
| Switch | 10.106 (10.086–10.203) | 1.222 (1.188–1.304) |
| Exit | 1.243 (1.179–1.310) | 1.534 (1.428–1.593) |
| JVM | 73.378 (71.476–73.571) | 64.386 (63.119–64.847) |
| Capture | 2.004 (1.981–2.015) | 2.023 (1.951–2.039) |
| Validate | 0.744 (0.677–0.777) | 0.741 (0.707–0.776) |
| Archive copy | 0.221 (0.213–0.249) | 0.218 (0.211–0.236) |
| Wall | 98.572 (92.521–98.841) | 89.213 (84.524–89.582) |

### Excluded attempts

| Attempt | Seconds | Reason |
| --- | ---: | --- |
| `20261227T065159275Z-a434c238` | 139.699 | Gradle couldn't move temporary transform directories during the standard-group pilot. No client started. |
| `20261227T070338435Z-01c03c55` | 686.611 | Standard-group reload pilot on `d02b521a`. Eight cases passed. CPU-list rejoin opened the initial world, then the watchdog stopped the stalled client (143). The diagnostic now only accepts the provider group, which has no cross-process continuation. |
| `20261227T071609911Z-1afe897d` | 32.676 | Private X display disconnected during startup. Client exited 1 before the first case. |
| `20261227T072308999Z-07e0d976` | 27.464 | Same display failure before the first case. Client exited 1. |

Neither the pilot nor the earlier interrupted Project Infinity run enters
the comparison.

## Render identity and reviewed references

The [catalogue](../../scripts/ui-smoke-visuals.json) binds revision
`issue-351-fabric-1` to the original PNG hashes in the cold R archive and to
the SHA-256 of each [reviewed crop](../../test-fixtures/ui-smoke-visuals/).
The crops use absolute framebuffer coordinates, exact RGB and no masks.
They exclude the elapsed title, world and changing counts. The driver checks
the job, layout, tooltip and recovery independently.

- Minecraft 1.20.1, Fabric Loader 0.19.5, Java 17, AE2 15.1.0, Fabric API
  0.92.11+1.20.1, Core 1.0.3, Time and test driver 2.0.2. Base graph with
  no addon adapters. All five JAR hashes matched across samples.
- Private Ubuntu, Linux `6.18.58.1-microsoft-standard-WSL2`, 8 GiB heap,
  llvmpipe (LLVM 22.1.2, 256 bits) 4.6 (Core Profile) Mesa
  `26.2.4-1ubuntu1~26.04.1+weaselway1`, 12 software rendering threads.
- English (`en_us`), 1878 × 1062 framebuffer, scale 4, 470 × 266 GUI,
  default resources. All recorded GUI bounds fit.
- Environment `988ef11b8edb66a79ac5c6e05ca32a227ed632c9c299160437752948fcaacfd9`
- Graph `d2de6f5ee0ca322e75aae9f15f022b1c04f5646a2fac1062c73374c54d7aa7a2`
- Fixture `cf244b9668d602e6256694bf0a71f495fad2ccdfe16ab701e799fc39c09b5a8d`
- Resources `45f9e190d056351c1b7b44e2ad1331dcd8a127e26902d23d6c6016986f7f7c21`

The first five independent repeats (S cold, R1b, S1, S2, R2) matched all
three reviewed crops exactly. For the controls I changed copies of the
captured frames, updated the PNG hashes and kept the passing semantic results.
The table gives changed pixels for each rejected image.

| Tooltip region | Erased text | Clipped right edge | Wrong icon color | Moved 4 px right |
| --- | ---: | ---: | ---: | ---: |
| No target warning | 2960 | 368 | 448 | 4560 |
| Restored throughput and reset hints | 10260 | 1224 | 992 | 25952 |
| Input blocked warning | 4344 | 488 | 448 | 6296 |

A stale world ID and corrupt PNG failed for each crop. An absent contract or
unknown OS required review. The visual self-test also covers a missing PNG
reference next to a passing or mismatched region. Missing references require
review, while a changed approved file hash or visible mismatch fails.

All 216 screenshots were reviewed in contact sheets. The three selected
regions matched on all eleven subsequent captures, with zero changed pixels.
Replaying the visual checker on those eleven campaigns took 6.228 seconds.
The other 15 checkpoints in the group still require review. The separate
local evidence archive `20261227-351-fabric-controls-e19ef14d` holds the
timing receipts, review sheets, pilot evidence, controls and 12 pixel diffs.

## Fresh automatic pass

On `e19ef14d57b005c09728507678ae292befb58d38`, a new
`-Target 1.20.1-fabric -Scenario no-target-status` run passed both required
screenshots with zero changed pixels, all semantic checks, archival and cleanup.
The client exited 0 without external controller decisions. Archive
`20261227T073554735Z-b9740eeb` records the full PASS. The command took
110.808 s including a 61 s build, 0.493 s validation and 0.130 s archive copy.
This focused check is separate from the matched samples.
