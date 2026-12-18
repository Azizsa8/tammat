# ADR-0001: Native apps, xtool for iPhone

Status: Accepted (2026-12-18)

## Decision
- iPhone: native SwiftUI, Swift Package Manager project, built and installed with xtool
  (works on Windows through WSL, Linux and macOS).
- Android: native Kotlin + Jetpack Compose.
- Professional portals: web app (desktop-first), stack decided in ADR-0002.
- Shared: OpenAPI contracts and one design-token source generated per platform.

## Why
- Users here trust an app from the App Store / Google Play; a bookmarked web app reads as amateur.
- Native gives the best feel, camera control, offline storage and background upload.
- xtool lets the team build and install the iPhone app without a Mac.

## Consequences
- Two app codebases. Business rules live in each app's Core module, both driven by the same
  contract tests in `packages/contracts` so behaviour cannot drift.
- xtool documents development installs, not App Store upload. Release builds and App Store /
  TestFlight upload run on a macOS GitHub Actions runner (see `.github/workflows/ios.yml`).
- Store accounts needed before release: Apple Developer Program ($99/year), Google Play Console ($25 once).
