# Benchmark Results

Comparison of scanning a text for a keyword list with a naive `word1|word2|...` alternation vs the
trie-optimized pattern produced by `RegexpTrie` ([kotlinx-benchmark](https://github.com/Kotlin/kotlinx-benchmark)).
Raw JSON reports live in [`results/`](results/).

## Environment

- Date: 2026-08-06
- Machine: Apple M4, 32 GB RAM, macOS 26.6
- JDK: Eclipse Adoptium (Temurin) 17.0.17
- Kotlin: 2.4.10, kotlinx-benchmark 0.4.17 (JMH 1.37 on JVM)
- Config: 5 warmups + 5 iterations × 1 s, average time (ms/op), lower is better

## Setup

Deterministic (fixed seed): a vocabulary of syllable-based pseudo-words (2–5 syllables, so words
naturally share prefixes like real dictionaries), of which `wordCount` words become the keyword
list. The scanned text is 1,000 vocabulary words joined with spaces. `findAll(text).count()` is
measured. The naive alternation is built longest-first so both regexes prefer the longest keyword
(like the trie pattern's greedy quantifiers) and do the same work. See
[`RegexpTrieBenchmark.kt`](src/commonMain/kotlin/dev/hsbrysk/regexptrie/benchmark/RegexpTrieBenchmark.kt).

## Results

### findAll: naive alternation vs RegexpTrie (ms/op)

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.023 ± 0.016 | 0.207 ± 0.001 | **4.9×** |
| jvm | 1000 | 9.747 ± 0.033 | 0.379 ± 0.002 | **25.7×** |
| js (Node) | 100 | 0.027 ± 0.000 | 0.023 ± 0.000 | **1.1×** |
| js (Node) | 1000 | 0.035 ± 0.000 | 0.032 ± 0.000 | **1.1×** |
| wasmJs (Node) | 100 | 5.567 ± 0.015 | 0.494 ± 0.001 | **11.3×** |
| wasmJs (Node) | 1000 | 72.037 ± 1.126 | 0.838 ± 0.003 | **85.9×** |
| macosArm64 | 100 | 4.028 ± 0.012 | 0.547 ± 0.001 | **7.4×** |
| macosArm64 | 1000 | 38.413 ± 0.190 | 0.944 ± 0.001 | **40.7×** |

### Pattern build cost: `RegexpTrie.of(words).toRegexString()` (ms/op)

| Target | wordCount = 100 | wordCount = 1000 |
|---|---:|---:|
| jvm | 0.039 ± 0.001 | 0.375 ± 0.003 |
| js (Node) | 0.119 ± 0.001 | 1.449 ± 0.004 |
| wasmJs (Node) | 0.111 ± 0.000 | 1.137 ± 0.011 |
| macosArm64 | 0.133 ± 0.000 | 1.810 ± 0.003 |

## Observations

- The trie-optimized pattern is dramatically faster on backtracking engines: **~26× on the JVM,
  ~41× on Kotlin/Native and ~86× on Wasm** for a 1,000-word list — and the gap widens as the word
  list grows, since the naive alternation re-tries every alternative at each position.
- On **Kotlin/JS** the speedup is marginal (~1.1×): Kotlin/JS delegates to V8's Irregexp engine,
  which already optimizes plain alternations very aggressively (Boyer-Moore-style skipping and
  quick checks compiled to machine code). The trie pattern is still never slower.
- Building the pattern costs well under 2 ms even for 1,000 words on every platform, so it
  amortizes immediately; still, build once and reuse the `Regex`.

## Linux x64 (GitHub Actions ubuntu-latest)

`linuxX64` cannot run on the Apple Silicon development machine, so it is measured on a GitHub
Actions runner via the manual `benchmark.yml` workflow (jvm/js/wasmJs are re-run on the same
runner for a self-consistent set). Absolute times are **not comparable** to the Apple M4 tables
above — shared runners are slower and noisier — but the within-run ratios are the point and they
confirm the same picture. Raw JSON: [`results/2026-08-07-linux-ci/`](results/2026-08-07-linux-ci/).

Environment: AMD EPYC 7763 (4 vCPU), 16 GB RAM, ubuntu-latest (ubuntu24 image 20260720.247.2),
2026-08-07; otherwise identical config.

### findAll: naive alternation vs RegexpTrie (ms/op)

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.903 ± 0.012 | 0.482 ± 0.023 | **3.9×** |
| jvm | 1000 | 19.245 ± 0.111 | 0.845 ± 0.021 | **23×** |
| js (Node) | 100 | 0.094 ± 0.006 | 0.053 ± 0.001 | **1.8×** |
| js (Node) | 1000 | 0.113 ± 0.033 | 0.089 ± 0.000 | **1.3×** |
| wasmJs (Node) | 100 | 13.655 ± 0.009 | 1.110 ± 0.002 | **12×** |
| wasmJs (Node) | 1000 | 132.205 ± 4.250 | 1.908 ± 0.024 | **69×** |
| linuxX64 | 100 | 11.861 ± 0.028 | 1.324 ± 0.012 | **9.0×** |
| linuxX64 | 1000 | 112.981 ± 0.171 | 2.261 ± 0.007 | **50×** |

### Pattern build cost (ms/op)

| Target | wordCount = 100 | wordCount = 1000 |
|---|---:|---:|
| jvm | 0.076 ± 0.001 | 0.782 ± 0.008 |
| js (Node) | 0.369 ± 0.033 | 4.188 ± 0.409 |
| wasmJs (Node) | 0.228 ± 0.001 | 2.136 ± 0.015 |
| linuxX64 | 0.290 ± 0.011 | 4.663 ± 0.099 |

Linux/Native behaves like macOS/Native: **~50× at 1,000 words** for the trie-optimized pattern.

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
