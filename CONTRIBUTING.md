# Contributing to Dwyane Bot

Thank you for your interest in contributing to Dwyane Bot!

## Local Pre-Commit Guardrail (Enable Once Per Clone)
```bash
git config core.hooksPath .githooks
```

## Development Workflow (`android/`)
```bash
cd android
./gradlew detekt lintDebug testDebugUnitTest assembleDebug
```

## Engineering Standards
- Follow **Conventional Commits** (`feat:`, `fix:`, `docs:`, `test:`, `ci:`, `refactor:`).
- Maintain strict null-safety, immutable `StateFlow`, and clean domain boundaries in Kotlin.
- Every new NLU intent rule, workflow recipe, or external adapter must include deterministic JUnit4 unit tests in `android/app/src/test`.
