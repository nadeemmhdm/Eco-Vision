# Contributing to EcoVision

## Workflow
1. Fork the repository and create a feature branch: `git checkout -b feature/short-description`.
2. Keep commits focused and use clear, imperative messages (for example, `Add voucher edit dialog`).
3. Run `./gradlew assembleDebug` and test the affected role flows (Admin, User, Agent, Company) before opening a pull request.
4. Open a pull request against `main` describing the change, screenshots for UI work, and test steps.

## Code Style
- Kotlin official style; Jetpack Compose with Material 3.
- Reuse components in `ui/components/CommonComponents.kt` before creating new ones.
- Network and data access belongs in `data/SupabaseClient.kt`; never call the API directly from screens.

## Security
- Do not commit credentials or personal data. Report vulnerabilities privately to the maintainers.
