# Benchmark Results

Comparison of scanning a text for a keyword list with a naive `word1|word2|...` alternation vs the
trie-optimized pattern produced by `RegexpTrie` ([kotlinx-benchmark](https://github.com/Kotlin/kotlinx-benchmark)).
A third variant recompiles the trie pattern with every character-class range expanded back to its
flat form (`[ぁ-ぃ]` → `[ぁあぃ]`), isolating what range compression itself buys on each engine.
Raw JSON reports live in [`results/`](results/); the Apple M4 tables below come from
[`results/2026-08-07-latin1-flat/`](results/2026-08-07-latin1-flat/).

## Environment

- Date: 2026-08-07
- Machine: Apple M4, 32 GB RAM, macOS 26.6 (AC power, no background load; jvm/js and
  wasmJs/macosArm64 come from two consecutive same-config runs)
- JDK: Eclipse Adoptium (Temurin) 17.0.17
- Kotlin: 2.4.10, kotlinx-benchmark 0.4.17 (JMH 1.37 on JVM)
- Config: 5 warmups + 5 iterations × 1 s, average time (ms/op), lower is better

## Setup

Deterministic (fixed seed): a vocabulary of `wordCount` keywords from one of three generators,
and a scanned text of 1,000 vocabulary words (keywords and non-keywords) joined with spaces.
`findAll(text).count()` is measured. The naive alternation is built longest-first so both regexes
prefer the longest keyword (like the trie pattern's greedy quantifiers) and do the same work. See
[`RegexpTrieBenchmark.kt`](src/commonMain/kotlin/dev/hsbrysk/regexptrie/benchmark/RegexpTrieBenchmark.kt).

- **syllable** — pseudo-words of 2–5 syllables, which naturally share prefixes like real
  dictionaries do. Character classes stay small; ranges never fire.
- **ids** — blocks of 50 sequential ids (`user123`..`user172`). Classes saturate
  (`[0123456789]`), but they are ASCII, so range compression intentionally leaves them flat
  (below U+0100 an enumerated class compiles to `java.util.regex`'s bitmap, which beats a range).
- **kanaIds** — the same sequential blocks with the number written in base-50 "kana digits"
  (contiguous code points from U+3041), the region where ranges do fire; this is the vocabulary
  that exercises the ranged-vs-flat comparison.

### Pattern length (deterministic, platform-independent)

| vocabulary | wordCount | generated | with ranges expanded flat | reduction |
|---|---:|---:|---:|---:|
| syllable | 100 / 1000 | 803 / 7,293 | same (no ranges fire) | 0% |
| ids | 100 / 1000 | 178 / 1,762 | same (ASCII stays flat by design) | 0% |
| kanaIds | 100 | 49 | 137 | **−64%** |
| kanaIds | 1000 | 455 | 1,335 | **−66%** |

## Results

### findAll: naive alternation vs RegexpTrie (ms/op)

syllable vocabulary:

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.032 ± 0.070 | 0.238 ± 0.013 | **4.3×** |
| jvm | 1000 | 9.353 ± 0.042 | 0.421 ± 0.015 | **22.2×** |
| js (Node) | 100 | 0.029 ± 0.000 | 0.028 ± 0.000 | **1.1×** |
| js (Node) | 1000 | 0.038 ± 0.000 | 0.038 ± 0.000 | **1.0×** |
| wasmJs (Node) | 100 | 5.574 ± 0.015 | 0.464 ± 0.002 | **12.0×** |
| wasmJs (Node) | 1000 | 56.682 ± 0.435 | 0.823 ± 0.005 | **68.9×** |
| macosArm64 | 100 | 3.951 ± 0.005 | 0.548 ± 0.000 | **7.2×** |
| macosArm64 | 1000 | 38.416 ± 0.212 | 0.947 ± 0.001 | **40.6×** |

ids vocabulary:

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.306 ± 0.356 | 0.068 ± 0.001 | **19.3×** |
| jvm | 1000 | 11.527 ± 0.216 | 0.218 ± 0.004 | **52.8×** |
| js (Node) | 100 | 0.023 ± 0.000 | 0.022 ± 0.000 | **1.0×** |
| js (Node) | 1000 | 0.034 ± 0.002 | 0.031 ± 0.000 | **1.1×** |
| wasmJs (Node) | 100 | 5.996 ± 0.013 | 0.200 ± 0.002 | **30.0×** |
| wasmJs (Node) | 1000 | 75.788 ± 5.974 | 1.005 ± 0.001 | **75.4×** |
| macosArm64 | 100 | 4.027 ± 0.034 | 0.161 ± 0.002 | **25.1×** |
| macosArm64 | 1000 | 42.436 ± 0.151 | 0.785 ± 0.002 | **54.1×** |

kanaIds vocabulary:

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.281 ± 0.231 | 0.062 ± 0.002 | **20.8×** |
| jvm | 1000 | 6.851 ± 0.350 | 0.193 ± 0.006 | **35.5×** |
| js (Node) | 100 | 0.025 ± 0.000 | 0.024 ± 0.000 | **1.0×** |
| js (Node) | 1000 | 0.025 ± 0.000 | 0.025 ± 0.001 | **1.0×** |
| wasmJs (Node) | 100 | 5.675 ± 0.010 | 0.182 ± 0.001 | **31.3×** |
| wasmJs (Node) | 1000 | 69.448 ± 0.467 | 0.915 ± 0.001 | **75.9×** |
| macosArm64 | 100 | 3.708 ± 0.026 | 0.142 ± 0.000 | **26.1×** |
| macosArm64 | 1000 | 38.110 ± 0.255 | 0.664 ± 0.001 | **57.4×** |

### Range compression: ranged vs flat character classes (ms/op, kanaIds vocabulary)

Ranges only fire on kanaIds; on syllable and ids both variants compile the identical pattern, so
those rows are omitted. The last row is a pinned re-run (10 warmups + 10 iterations, only these
two benchmarks) for a tighter JVM comparison.

| Target | wordCount | ranged (`[ぁ-ん]`-style) | flat |
|---|---:|---:|---:|
| jvm | 100 | 0.062 ± 0.002 | 0.099 ± 0.005 |
| jvm | 1000 | 0.193 ± 0.006 | 0.242 ± 0.023 |
| js (Node) | 100 | 0.024 ± 0.000 | 0.025 ± 0.000 |
| js (Node) | 1000 | 0.025 ± 0.001 | 0.025 ± 0.000 |
| wasmJs (Node) | 100 | 0.182 ± 0.001 | 0.180 ± 0.001 |
| wasmJs (Node) | 1000 | 0.915 ± 0.001 | 0.914 ± 0.001 |
| macosArm64 | 100 | 0.142 ± 0.000 | 0.142 ± 0.000 |
| macosArm64 | 1000 | 0.664 ± 0.001 | 0.661 ± 0.000 |
| jvm (pinned) | 1000 | **0.180 ± 0.001** | **0.216 ± 0.003** |

### Pattern build cost: `RegexpTrie(words).toRegexString()` (ms/op)

| Target | syllable 100 | syllable 1000 | ids 100 | ids 1000 | kanaIds 100 | kanaIds 1000 |
|---|---:|---:|---:|---:|---:|---:|
| jvm | 0.039 ± 0.002 | 0.380 ± 0.022 | 0.012 ± 0.000 | 0.109 ± 0.000 | 0.011 ± 0.000 | 0.113 ± 0.002 |
| js (Node) | 0.139 ± 0.012 | 1.557 ± 0.014 | 0.044 ± 0.000 | 0.458 ± 0.022 | 0.043 ± 0.001 | 0.388 ± 0.003 |
| wasmJs (Node) | 0.113 ± 0.000 | 1.098 ± 0.004 | 0.032 ± 0.000 | 0.299 ± 0.003 | 0.029 ± 0.000 | 0.278 ± 0.000 |
| macosArm64 | 0.137 ± 0.000 | 1.886 ± 0.002 | 0.036 ± 0.000 | 0.350 ± 0.000 | 0.032 ± 0.000 | 0.298 ± 0.001 |

## Observations

- The trie-optimized pattern is dramatically faster on backtracking engines: **~22× on the JVM,
  ~41× on Kotlin/Native and ~69× on Wasm** for a 1,000-word syllable list, and further ahead on
  the id vocabularies (JVM ~53×, Native ~54–57×, Wasm ~75×) where prefixes are longer and leaf
  classes denser. On **Kotlin/JS** the difference stays within noise (V8's Irregexp already
  optimizes plain alternations aggressively).
- **Ranges are restricted to code points above U+00FF, and the split pays off on both sides.**
  Below U+0100 `java.util.regex` compiles an enumerated class to a bitmap with O(1) membership
  tests, while a range becomes comparisons: under the previous revision the ranged `[0-9]`
  classes made JVM ids scans ~25% slower than flat (0.543 vs 0.435 ms/op on the Linux runner),
  and keeping ASCII flat recovered exactly that (ids trie now matches its flat variant). Above U+00FF the enumeration falls back to a
  linear union chain, and there the range form wins: **~17% faster on the JVM** in the pinned
  kanaIds comparison (0.180 vs 0.216 ms/op), identical (±1%) on Native, Wasm and JS.
- Range compression also shrinks the pattern string: **−66%** on kanaIds, where nearly every
  class collapses to a kana range. On ASCII vocabularies the output is flat by design, and on
  dictionary-like vocabularies ranges never fire.
- Building the pattern costs well under 2 ms even for 1,000 words on every platform, so it
  amortizes immediately; still, build once and reuse the `Regex`.

## Linux x64 (GitHub Actions ubuntu-latest)

Measured on a GitHub Actions runner via the manual `benchmark.yml` workflow because `linuxX64`
cannot run on the Apple Silicon development machine (jvm/js/wasmJs are re-run on the same runner
for a self-consistent set). Absolute times are **not comparable** to the Apple M4 tables above —
shared runners are slower and noisier — but the within-run ratios are the point.
Raw JSON: [`results/2026-08-07-linux-ci/`](results/2026-08-07-linux-ci/).

Environment: AMD EPYC 7763 (4 vCPU), 16 GB RAM, ubuntu-latest (ubuntu24 image 20260720.247.2),
2026-08-07; otherwise identical config.

### findAll: naive alternation vs RegexpTrie (ms/op)

syllable vocabulary:

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.979 ± 0.012 | 0.431 ± 0.015 | **4.6×** |
| jvm | 1000 | 19.623 ± 0.181 | 0.870 ± 0.016 | **22.6×** |
| js (Node) | 100 | 0.067 ± 0.002 | 0.069 ± 0.002 | **1.0×** |
| js (Node) | 1000 | 0.099 ± 0.000 | 0.101 ± 0.001 | **1.0×** |
| wasmJs (Node) | 100 | 13.363 ± 0.062 | 1.041 ± 0.001 | **12.8×** |
| wasmJs (Node) | 1000 | 137.953 ± 5.805 | 1.780 ± 0.004 | **77.5×** |
| linuxX64 | 100 | 8.915 ± 0.013 | 1.255 ± 0.006 | **7.1×** |
| linuxX64 | 1000 | 85.076 ± 0.119 | 2.170 ± 0.009 | **39.2×** |

ids vocabulary:

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.899 ± 0.014 | 0.135 ± 0.003 | **14.1×** |
| jvm | 1000 | 20.380 ± 0.150 | 0.436 ± 0.002 | **46.7×** |
| js (Node) | 100 | 0.042 ± 0.000 | 0.043 ± 0.000 | **1.0×** |
| js (Node) | 1000 | 0.059 ± 0.000 | 0.064 ± 0.000 | **0.9×** |
| wasmJs (Node) | 100 | 14.577 ± 0.145 | 0.442 ± 0.001 | **33.0×** |
| wasmJs (Node) | 1000 | 152.763 ± 0.110 | 2.131 ± 0.014 | **71.7×** |
| linuxX64 | 100 | 9.337 ± 0.079 | 0.349 ± 0.001 | **26.7×** |
| linuxX64 | 1000 | 95.975 ± 0.084 | 1.841 ± 0.002 | **52.1×** |

kanaIds vocabulary:

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.994 ± 0.028 | 0.126 ± 0.002 | **15.8×** |
| jvm | 1000 | 22.595 ± 0.226 | 0.409 ± 0.002 | **55.2×** |
| js (Node) | 100 | 0.044 ± 0.000 | 0.055 ± 0.000 | **0.8×** |
| js (Node) | 1000 | 0.053 ± 0.000 | 0.052 ± 0.000 | **1.0×** |
| wasmJs (Node) | 100 | 13.406 ± 0.027 | 0.391 ± 0.000 | **34.3×** |
| wasmJs (Node) | 1000 | 138.596 ± 0.180 | 1.895 ± 0.005 | **73.1×** |
| linuxX64 | 100 | 8.267 ± 0.014 | 0.313 ± 0.001 | **26.4×** |
| linuxX64 | 1000 | 86.334 ± 0.127 | 1.628 ± 0.009 | **53.0×** |

### Range compression: ranged vs flat character classes (ms/op, kanaIds vocabulary)

| Target | wordCount | ranged | flat |
|---|---:|---:|---:|
| jvm | 100 | 0.126 ± 0.002 | 0.175 ± 0.001 |
| jvm | 1000 | 0.409 ± 0.002 | 0.476 ± 0.005 |
| js (Node) | 100 | 0.055 ± 0.000 | 0.045 ± 0.000 |
| js (Node) | 1000 | 0.052 ± 0.000 | 0.058 ± 0.000 |
| wasmJs (Node) | 100 | 0.391 ± 0.000 | 0.402 ± 0.004 |
| wasmJs (Node) | 1000 | 1.895 ± 0.005 | 1.883 ± 0.001 |
| linuxX64 | 100 | 0.313 ± 0.001 | 0.313 ± 0.001 |
| linuxX64 | 1000 | 1.628 ± 0.009 | 1.676 ± 0.010 |

The same picture as on Apple M4: on the JVM the kana ranges are **~14–28% faster** than flat
enumeration, on Native/Wasm the two are within ~1–3%, and on JS the differences flip direction
at the sub-0.1 ms scale (noise). The ids trie also confirms the ASCII side of the cutoff:
0.436 ms/op with flat classes vs 0.543 under the previous ranged revision (~20% recovered).

## Reproducing

```bash
# All benchmark targets runnable on the current host
./gradlew :benchmark:benchmark

# Individual targets
./gradlew :benchmark:jvmBenchmark :benchmark:jsBenchmark :benchmark:wasmJsBenchmark :benchmark:macosArm64Benchmark
```

JSON reports are written to `benchmark/build/reports/benchmarks/main/<timestamp>/`. Benchmarks
should run on AC power with no other load on the machine — battery power alone makes everything
~2× slower.

The Linux x64 numbers come from the manual `benchmark.yml` workflow
(`gh workflow run benchmark.yml`), which uploads the JSON reports plus runner info as an
artifact.
