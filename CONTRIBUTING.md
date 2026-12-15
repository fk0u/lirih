# Contributing to Lirih

Thanks for helping. Lirih holds people's private notes, so we move carefully. Small, well-tested changes get merged fastest.

## Before you start

- Security bug? Stop here and follow [SECURITY.md](SECURITY.md).
- Bigger change (new feature, protocol change, new dependency)? Open an issue first so we can agree on the approach.
- Protocol or crypto changes need a written proposal in `spec/proposals/` and new test vectors before any code.

## Ground rules for crypto code

- Use libsodium's high-level APIs. No hand-rolled primitives, no new crypto libraries.
- Every format change bumps `v`, `suite` or `schema` and keeps the old decoder.
- Golden test vectors in `spec/test-vectors/` are frozen. CI must keep reading every old version.
- Never log, print or send note content, titles, keys, PINs, PIN length or real vault/device IDs. Not in tests, not in crash reports.

## Development

```bash
# core + vectorgen (Kotlin Multiplatform)
./gradlew spotlessCheck :packages:lirih_core:jvmTest :tools:vectorgen:test

# app (Compose Multiplatform: Desktop + Android)
./gradlew :apps:lirih_app:composeApp:desktopTest :apps:lirih_app:desktopApp:compileKotlin :apps:lirih_app:androidApp:assembleDebug

# server (Node 26 LTS, TypeScript strict)
cd server && npm ci && npm run format:check && npm run lint && npm run typecheck && npm test

# full stack
cd deploy && docker compose up
```

## Pull requests

- One topic per PR, with a clear "before / after" in the description.
- Add or update tests. Protocol changes need malicious-server tests too.
- Keep dependencies pinned. Explain every new one in the PR.
- Use [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`, `docs:`, `spec:`).
- By contributing you agree your work is licensed under AGPL-3.0-only.

## Code of conduct

Everyone here follows our [Code of Conduct](CODE_OF_CONDUCT.md).
