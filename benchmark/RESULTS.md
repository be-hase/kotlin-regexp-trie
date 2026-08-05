# Benchmark Results

Comparison of scanning a text for a keyword list with a naive `word1|word2|...` alternation vs the
trie-optimized pattern produced by `RegexpTrie` ([kotlinx-benchmark](https://github.com/Kotlin/kotlinx-benchmark)).
Raw JSON reports live in [`results/`](results/).

## Environment

- Date: 2026-08-05
- Machine: Apple M4, 32 GB RAM, macOS 26.6
- JDK: Eclipse Adoptium (Temurin) 17.0.17
- Kotlin: 2.4.10, kotlinx-benchmark 0.4.17 (JMH 1.37 on JVM)
- Config: 5 warmups + 5 iterations × 1 s, average time (ms/op), lower is better

## Setup

Deterministic (fixed seed): a vocabulary of syllable-based pseudo-words (2–5 syllables, so words
naturally share prefixes like real dictionaries), of which `wordCount` words become the keyword
list. The scanned text is 1,000 vocabulary words joined with spaces. `findAll(text).count()` is
measured. See [`RegexpTrieBenchmark.kt`](src/commonMain/kotlin/dev/hsbrysk/regexptrie/benchmark/RegexpTrieBenchmark.kt).

## Results

### findAll: naive alternation vs RegexpTrie (ms/op)

| Target | wordCount | naive alternation | RegexpTrie | speedup |
|---|---:|---:|---:|---:|
| jvm | 100 | 1.039 ± 0.029 | 0.210 ± 0.001 | **5.0×** |
| jvm | 1000 | 10.529 ± 2.492 | 0.386 ± 0.022 | **27.3×** |
| js (Node) | 100 | 0.028 ± 0.001 | 0.023 ± 0.000 | **1.2×** |
| js (Node) | 1000 | 0.059 ± 0.008 | 0.033 ± 0.001 | **1.8×** |
| wasmJs (Node) | 100 | 5.692 ± 0.133 | 0.446 ± 0.014 | **12.8×** |
| wasmJs (Node) | 1000 | 73.334 ± 0.271 | 0.791 ± 0.001 | **92.7×** |
| macosArm64 | 100 | 4.506 ± 0.061 | 0.554 ± 0.007 | **8.1×** |
| macosArm64 | 1000 | 51.205 ± 1.032 | 0.943 ± 0.004 | **54.3×** |

### Pattern build cost: `RegexpTrie.of(words).toRegexString()` (ms/op)

| Target | wordCount = 100 | wordCount = 1000 |
|---|---:|---:|
| jvm | 0.034 ± 0.001 | 0.431 ± 0.021 |
| js (Node) | 0.134 ± 0.006 | 1.512 ± 0.151 |
| wasmJs (Node) | 0.100 ± 0.001 | 1.069 ± 0.030 |
| macosArm64 | 0.114 ± 0.002 | 1.734 ± 0.190 |

## Observations

- The trie-optimized pattern is dramatically faster on backtracking engines: **~27× on the JVM,
  ~54× on Kotlin/Native and ~93× on Wasm** for a 1,000-word list — and the gap widens as the word
  list grows, since the naive alternation re-tries every alternative at each position.
- On **Kotlin/JS** the speedup is modest (~1.2–1.8×): V8's Irregexp engine already optimizes plain
  alternations very aggressively. The trie pattern is still never slower.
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
