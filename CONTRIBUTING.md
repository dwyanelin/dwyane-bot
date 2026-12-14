# Contributing to Dwyane Bot

Thank you for your interest in contributing to Dwyane Bot!

## Local Pre-Commit Guardrail (Enable Once Per Clone)
```bash
git config core.hooksPath .githooks
```

## Development Workflow (Repository Root)
```bash
./gradlew ktlintFormat
./gradlew ktlintCheck detekt :core:domain:test :core:domain:koverVerify :app:testGithubDebugUnitTest :app:testPlayDebugUnitTest :app:lintGithubDebug :app:assembleGithubDebug :app:bundlePlayRelease
```

## Engineering Standards
- Follow **Conventional Commits** (`feat:`, `fix:`, `docs:`, `test:`, `ci:`, `refactor:`).
- Keep `:core:domain` strictly free of Android SDK dependencies (`import android.*` is forbidden).
- Maintain zero Kotlin compiler warnings (`-Werror`), `ktlint` Android style, Detekt zero-issue compliance, and `:core:domain` Kover coverage (`>= 90%` Line, `>= 75%` Branch on business logic).
- Every new NLU intent rule, workflow recipe, or external adapter must include deterministic JUnit4 unit tests in `core/domain/src/test` or `app/src/test`.
