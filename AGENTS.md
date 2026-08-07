# AGENTS.md

This file provides guidance to coding agents (Claude Code, Codex, etc.) when working with code in this repository. It is the canonical source; tool-specific entry points such as `CLAUDE.md` point here.

## Overview

kotlin-regexp-trie is a Kotlin Multiplatform port of Perl's Regexp::Trie. It builds a trie from a set of words and generates an optimized regular expression pattern such as `(?:foo(?:bar|xar|zap?))`, avoiding the heavy backtracking of a naive `foo|bar|...` alternation. The implementation is pure common code with zero dependencies and supports every Kotlin target (JVM, JS, Wasm, all Native tiers). Sister library: [kotlin-aho-corasick](https://github.com/be-hase/kotlin-aho-corasick) (same word-list use case, but an Aho-Corasick automaton instead of a `Regex`).

## Commands

```bash
# Build everything (all targets on this host) + lint + ABI check
./gradlew check

# Fast feedback loop: JVM tests only
./gradlew :regexp-trie:jvmTest

# Tests on other platforms (macOS host can run all of these)
./gradlew :regexp-trie:jsNodeTest :regexp-trie:wasmJsNodeTest :regexp-trie:wasmWasiNodeTest
./gradlew :regexp-trie:macosArm64Test :regexp-trie:iosSimulatorArm64Test

# Run a single test class
./gradlew :regexp-trie:jvmTest --tests "dev.hsbrysk.regexptrie.RegexpTrieTest"

# Lint (ktlint + detekt; detekt covers all KMP source sets via the plain `detekt` task)
./gradlew ktlintCheck
./gradlew detekt

# Auto-format
./gradlew ktlintFormat

# Update ABI reference dumps (run after changing public API; commit regexp-trie/api/*)
./gradlew updateKotlinAbi

# Verify publish artifacts locally. Keep the default latest-SNAPSHOT version: signing is skipped
# for SNAPSHOT versions, while a release version (-PpublishVersion=X.Y.Z) requires the PGP key
# (only available in CI).
./gradlew publishToMavenLocal

# Benchmarks (kotlinx-benchmark; results are recorded in benchmark/RESULTS.md)
./gradlew :benchmark:jvmBenchmark :benchmark:jsBenchmark :benchmark:wasmJsBenchmark :benchmark:macosArm64Benchmark
```

## Module Structure

| Module | Description |
|---|---|
| `regexp-trie` | The library. Single source file `RegexpTrie.kt` in `commonMain`; tests in `commonTest` run on every target. |
| `benchmark` | kotlinx-benchmark comparisons (naive alternation vs trie pattern). Not published; declares only the targets it runs on (jvm/js/wasmJs/macosArm64/linuxX64). Results + methodology: `benchmark/RESULTS.md`, raw JSON in `benchmark/results/`. |
| `build-logic` | Convention Gradle plugins shared across modules. |

## Build Conventions

- The library module applies `conventions.preset.base` (= `conventions.kotlin` + `conventions.ktlint` + `conventions.detekt`). `conventions.kotlin` declares every KMP target; the Kotlin toolchain is Java 17 (Adoptium). `allWarningsAsErrors = true` is enforced. `benchmark` intentionally skips `conventions.kotlin` (it declares only the targets it runs on) and applies the ktlint/detekt conventions directly.
- `conventions.public-api` enables `explicitApi()` and Kotlin's built-in ABI validation (`checkKotlinAbi` runs as part of `check`; dumps live in `regexp-trie/api/`).
- Publishing uses the vanniktech maven-publish plugin (`conventions.maven-publish`). The version is resolved in `conventions.preset.base` from `-PpublishVersion` / `PUBLISH_VERSION`, defaulting to `latest-SNAPSHOT`. Releases are tag-driven (`vX.Y.Z` → `.github/workflows/publish.yml`, macOS runner because Apple targets can only be built there).
- Versions are centralized in `gradle/libs.versions.toml`; Gradle plugins used by `build-logic` are declared there as libraries under `# gradle plugins for build-logic`.

## Testing Conventions

- kotlin-test only (no assertk/MockK — they are not available on every KMP target).
- All tests live in `commonTest` so they run on every platform; this is what verifies that generated patterns behave identically across regex engines (JVM, JS RegExp, Wasm, Native).
- Pattern-output tests assert exact `toRegexString()` values; matching tests compile the pattern and assert `matches` / `containsMatchIn` behavior.

## Implementation Notes

- The trie is keyed per **code point** (edge = String of length 1 or 2), not per Char. Surrogates (paired or lone) are never merged into character classes: Unicode-aware engines (the JVM, JS with the `u` flag — which Kotlin/JS uses) match classes per code point, and a lone high + low surrogate sorted next to each other inside `[...]` would combine into a single code point. Optional surrogate pairs are wrapped in a group (`(?:😀)?`) so the pattern stays portable even to engines without Unicode mode, where `😀?` would quantify only the low surrogate.
- Escaping is done per character (never `Regex.escape`, which produces JVM-only `\Q...\E`), keeping output identical on every platform. Character classes use their own escape set (`\ ] ^ - [`).
- Inside a character class, runs of 3+ consecutive code points collapse into ranges (`[ぁ-ぃ]`) — but only when the whole run lies above U+00FF. ASCII/Latin-1 runs stay flat on purpose: below U+0100 `java.util.regex` compiles an enumerated class to a bitmap (O(1) membership), which measurably beats a range. All in-class escape targets are below U+0100, so range endpoints are never escaped and the only unescaped `-` in a class is a range hyphen.
- An empty trie produces `(?!)` (matches nothing). Output is deterministic: children are sorted at generation time.
