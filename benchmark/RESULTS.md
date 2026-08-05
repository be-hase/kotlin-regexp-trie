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

## Reproducing

```bash
# All benchmark targets runnable on the current host
./gradlew :benchmark:benchmark

# Individual targets
./gradlew :benchmark:jvmBenchmark :benchmark:jsBenchmark :benchmark:wasmJsBenchmark :benchmark:macosArm64Benchmark
```

JSON reports are written to `benchmark/build/reports/benchmarks/main/<timestamp>/`.
