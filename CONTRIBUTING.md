# Contributing to Dwyane Bot

Thank you for your interest in contributing to Dwyane Bot!

## Development Workflow

### Web App (`web/`)
```bash
cd web
npm ci
npm run lint
npm run typecheck
npm test
npm run build
```

### Android App (`android/`)
```bash
cd android
./gradlew detekt lintDebug testDebugUnitTest assembleDebug
```

## Engineering Standards
- Follow **Conventional Commits** (`feat:`, `fix:`, `docs:`, `test:`, `ci:`, `refactor:`).
- Maintain strict typing (`strict: true` in TypeScript; explicit null-safety and immutable `StateFlow` in Kotlin).
- Every new NLU intent rule or dispatcher behavior must include unit tests in both `android/app/src/test` and `web/src/__tests__`.
