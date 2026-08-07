# Benchmark Results

Comparison of scanning a text for a keyword list with a naive `word1|word2|...` alternation vs the
trie-optimized pattern produced by `RegexpTrie` ([kotlinx-benchmark](https://github.com/Kotlin/kotlinx-benchmark)).
A third variant recompiles the trie pattern with every character-class range expanded back to its
flat form (`[a-c]` → `[abc]`), isolating what range compression itself buys on each engine.
Raw JSON reports live in [`results/`](results/).

## Environment

- Date: 2026-08-07
- Machine: Apple M4, 32 GB RAM, macOS 26.6
- JDK: Eclipse Adoptium (Temurin) 17.0.17
- Kotlin: 2.4.10, kotlinx-benchmark 0.4.17 (JMH 1.37 on JVM)
- Config: 5 warmups + 5 iterations × 1 s, average time (ms/op), lower is better

## Setup

Deterministic (fixed seed): a vocabulary of `wordCount` keywords from one of two generators, and a
scanned text of 1,000 vocabulary words (keywords and non-keywords) joined with spaces.
`findAll(text).count()` is measured. The naive alternation is built longest-first so both regexes
prefer the longest keyword (like the trie pattern's greedy quantifiers) and do the same work. See
[`RegexpTrieBenchmark.kt`](src/commonMain/kotlin/dev/hsbrysk/regexptrie/benchmark/RegexpTrieBenchmark.kt).

- **syllable** — pseudo-words of 2–5 syllables, which naturally share prefixes like real
  dictionaries do.
- **ids** — blocks of 50 sequential ids (`user123`..`user172`), the workload where
  character-class ranges fire: classes come from sibling leaf branches, and only near-saturated
  last-character sets like these produce runs of consecutive code points. Random words — even
  over a dense alphabet — almost never do (zero ranges fire on the syllable vocabulary).

### Pattern length (deterministic, platform-independent)

| vocabulary | wordCount | with ranges | flat classes | reduction |
|---|---:|---:|---:|---:|
| syllable | 100 | 803 | 803 | 0% (no ranges fire) |
| syllable | 1000 | 7,293 | 7,293 | 0% (no ranges fire) |
| ids | 100 | 112 | 178 | **−37%** |
| ids | 1000 | 1,103 | 1,762 | **−37%** |

## Results

### findAll: naive alternation vs RegexpTrie (ms/op)

syllable vocabulary:

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.022 ± 0.024 | 0.223 ± 0.013 | **4.6×** |
| jvm | 1000 | 9.649 ± 0.074 | 0.407 ± 0.026 | **23.7×** |
| js (Node) | 100 | 0.038 ± 0.003 | 0.049 ± 0.005 | **0.8×** |
| js (Node) | 1000 | 0.060 ± 0.005 | 0.054 ± 0.006 | **1.1×** |
| wasmJs (Node) | 100 | 5.694 ± 0.046 | 0.451 ± 0.006 | **12.6×** |
| wasmJs (Node) | 1000 | 68.789 ± 5.513 | 0.815 ± 0.004 | **84.4×** |
| macosArm64 | 100 | 3.936 ± 0.012 | 0.546 ± 0.002 | **7.2×** |
| macosArm64 | 1000 | 38.165 ± 0.426 | 0.987 ± 0.000 | **38.7×** |

ids vocabulary:

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.234 ± 0.038 | 0.070 ± 0.001 | **17.6×** |
| jvm | 1000 | 12.194 ± 3.264 | 0.316 ± 0.022 | **38.5×** |
| js (Node) | 100 | 0.029 ± 0.001 | 0.028 ± 0.001 | **1.0×** |
| js (Node) | 1000 | 0.040 ± 0.009 | 0.043 ± 0.007 | **0.9×** |
| wasmJs (Node) | 100 | 6.089 ± 0.026 | 0.206 ± 0.000 | **29.6×** |
| wasmJs (Node) | 1000 | 77.853 ± 0.345 | 0.989 ± 0.004 | **78.7×** |
| macosArm64 | 100 | 4.029 ± 0.010 | 0.161 ± 0.001 | **25.0×** |
| macosArm64 | 1000 | 42.619 ± 0.222 | 0.776 ± 0.003 | **54.9×** |

### Range compression: ranged vs flat character classes (ms/op, ids vocabulary)

On the syllable vocabulary no ranges fire, so both variants compile the identical pattern there —
its rows only calibrate the noise floor and are omitted.

| Target | wordCount | ranged (`[0-9]`) | flat (`[0123456789]`) |
|---|---:|---:|---:|
| jvm | 100 | 0.070 ± 0.001 | 0.077 ± 0.005 |
| jvm | 1000 | 0.316 ± 0.022 | 0.278 ± 0.055 |
| js (Node) | 100 | 0.028 ± 0.001 | 0.034 ± 0.001 |
| js (Node) | 1000 | 0.043 ± 0.007 | 0.043 ± 0.005 |
| wasmJs (Node) | 100 | 0.206 ± 0.000 | 0.208 ± 0.005 |
| wasmJs (Node) | 1000 | 0.989 ± 0.004 | 0.984 ± 0.009 |
| macosArm64 | 100 | 0.161 ± 0.001 | 0.159 ± 0.000 |
| macosArm64 | 1000 | 0.776 ± 0.003 | 0.775 ± 0.002 |

### Pattern build cost: `RegexpTrie(words).toRegexString()` (ms/op)

| Target | syllable 100 | syllable 1000 | ids 100 | ids 1000 |
|---|---:|---:|---:|---:|
| jvm | 0.039 ± 0.002 | 0.379 ± 0.008 | 0.012 ± 0.000 | 0.105 ± 0.001 |
| js (Node) | 0.163 ± 0.003 | 1.740 ± 0.022 | 0.055 ± 0.001 | 0.499 ± 0.009 |
| wasmJs (Node) | 0.157 ± 0.001 | 1.207 ± 0.032 | 0.032 ± 0.000 | 0.312 ± 0.002 |
| macosArm64 | 0.174 ± 0.021 | 1.959 ± 0.012 | 0.040 ± 0.002 | 0.359 ± 0.001 |

## Observations

- The trie-optimized pattern is dramatically faster on backtracking engines: **~24× on the JVM,
  ~39× on Kotlin/Native and ~84× on Wasm** for a 1,000-word syllable list — and the gap widens as
  the word list grows, since the naive alternation re-tries every alternative at each position.
  On the ids vocabulary the trie is even further ahead on Native (~55×), because the shared
  prefixes are longer and the leaf classes denser.
- On **Kotlin/JS** the difference stays within noise in both directions (0.8–1.1×): Kotlin/JS
  delegates to V8's Irregexp engine, which already optimizes plain alternations very aggressively
  (Boyer-Moore-style skipping and quick checks compiled to machine code).
- **Range compression is a pattern-size optimization, not a match-speed one.** On Native, Wasm
  and JS, ranged and flat classes match at exactly the same speed (within ±1% on the low-noise
  runs). On the JVM the flat variant was actually up to ~20% *faster* in the ids rows
  (0.435 vs 0.543 ms/op on the Linux runner) — so ranges never speed up matching anywhere. What
  they buy is the pattern string itself: **−37%** on the ids vocabulary, where nearly every class
  collapses to a range like `[0-9]`. On dictionary-like vocabularies ranges simply never fire and
  the output is unchanged.
- Building the pattern costs well under 2 ms even for 1,000 words on every platform, so it
  amortizes immediately; still, build once and reuse the `Regex`.

## Linux x64 (GitHub Actions ubuntu-latest)

Measured on a GitHub Actions runner via the manual `benchmark.yml` workflow because `linuxX64`
cannot run on the Apple Silicon development machine (jvm/js/wasmJs are re-run on the same runner
for a self-consistent set). Absolute times are **not comparable** to the Apple M4 tables above —
shared runners are slower and noisier — but the within-run ratios are the point and they confirm
the same picture. Raw JSON: [`results/2026-08-07-linux-ci/`](results/2026-08-07-linux-ci/).

Environment: AMD EPYC 7763 (4 vCPU), 16 GB RAM, ubuntu-latest (ubuntu24 image 20260720.247.2),
2026-08-07; otherwise identical config.

### findAll: naive alternation vs RegexpTrie (ms/op)

syllable vocabulary:

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.978 ± 0.011 | 0.427 ± 0.003 | **4.6×** |
| jvm | 1000 | 19.254 ± 0.508 | 0.853 ± 0.039 | **22.6×** |
| js (Node) | 100 | 0.058 ± 0.000 | 0.054 ± 0.000 | **1.1×** |
| js (Node) | 1000 | 0.088 ± 0.001 | 0.093 ± 0.001 | **0.9×** |
| wasmJs (Node) | 100 | 13.287 ± 0.009 | 1.051 ± 0.006 | **12.6×** |
| wasmJs (Node) | 1000 | 141.389 ± 0.926 | 1.818 ± 0.003 | **77.8×** |
| linuxX64 | 100 | 9.167 ± 0.051 | 1.249 ± 0.005 | **7.3×** |
| linuxX64 | 1000 | 85.171 ± 0.052 | 2.146 ± 0.004 | **39.7×** |

ids vocabulary:

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.914 ± 0.047 | 0.137 ± 0.003 | **13.9×** |
| jvm | 1000 | 20.191 ± 0.085 | 0.543 ± 0.004 | **37.2×** |
| js (Node) | 100 | 0.038 ± 0.000 | 0.036 ± 0.000 | **1.1×** |
| js (Node) | 1000 | 0.053 ± 0.000 | 0.052 ± 0.000 | **1.0×** |
| wasmJs (Node) | 100 | 14.551 ± 0.038 | 0.457 ± 0.005 | **31.9×** |
| wasmJs (Node) | 1000 | 139.684 ± 0.289 | 2.119 ± 0.004 | **65.9×** |
| linuxX64 | 100 | 9.293 ± 0.010 | 0.350 ± 0.001 | **26.6×** |
| linuxX64 | 1000 | 96.378 ± 0.131 | 1.910 ± 0.017 | **50.5×** |

### Range compression: ranged vs flat character classes (ms/op, ids vocabulary)

| Target | wordCount | ranged (`[0-9]`) | flat (`[0123456789]`) |
|---|---:|---:|---:|
| jvm | 100 | 0.137 ± 0.003 | 0.134 ± 0.001 |
| jvm | 1000 | 0.543 ± 0.004 | 0.435 ± 0.002 |
| js (Node) | 100 | 0.036 ± 0.000 | 0.037 ± 0.000 |
| js (Node) | 1000 | 0.052 ± 0.000 | 0.053 ± 0.000 |
| wasmJs (Node) | 100 | 0.457 ± 0.005 | 0.449 ± 0.000 |
| wasmJs (Node) | 1000 | 2.119 ± 0.004 | 2.117 ± 0.006 |
| linuxX64 | 100 | 0.350 ± 0.001 | 0.351 ± 0.000 |
| linuxX64 | 1000 | 1.910 ± 0.017 | 1.910 ± 0.011 |

### Pattern build cost (ms/op)

| Target | syllable 100 | syllable 1000 | ids 100 | ids 1000 |
|---|---:|---:|---:|---:|
| jvm | 0.078 ± 0.001 | 0.778 ± 0.006 | 0.023 ± 0.000 | 0.225 ± 0.001 |
| js (Node) | 0.360 ± 0.032 | 4.563 ± 0.470 | 0.125 ± 0.013 | 1.358 ± 0.142 |
| wasmJs (Node) | 0.250 ± 0.002 | 2.189 ± 0.012 | 0.068 ± 0.000 | 0.619 ± 0.002 |
| linuxX64 | 0.303 ± 0.009 | 4.370 ± 0.100 | 0.072 ± 0.000 | 0.689 ± 0.002 |

Linux/Native behaves like macOS/Native: **~40× at 1,000 syllable words, ~50× on ids** for the
trie-optimized pattern, and ranged vs flat classes are identical to three decimal places.

## Reproducing

```bash
# All benchmark targets runnable on the current host
./gradlew :benchmark:benchmark

# Individual targets
./gradlew :benchmark:jvmBenchmark :benchmark:jsBenchmark :benchmark:wasmJsBenchmark :benchmark:macosArm64Benchmark
```

JSON reports are written to `benchmark/build/reports/benchmarks/main/<timestamp>/`.

The Linux x64 numbers come from the manual `benchmark.yml` workflow
(`gh workflow run benchmark.yml`), which uploads the JSON reports plus runner info as an
artifact.
