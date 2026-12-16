# Changelog

All notable changes to EcoVision are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added
- Admin voucher management: edit and delete (soft delete synced to all devices) with confirmation dialog.
- Automatic retry of accounts that failed to sync to the cloud (`retryUnsyncedProfiles`), run on every login.
- KYC submission now creates the profile in the cloud if the original signup never synced, so requests appear in the Admin desk.

### Changed
- Voucher creation now reports real cloud-sync status and shows an error popup instead of silently succeeding.
- Voucher card: taller image (140dp), taller card (300dp), compact overlay label, minimum title height.
- Notification and theme-toggle header buttons no longer use circular backgrounds.
- Agent home Pickups and Godown cards share a fixed height.
- Documentation restructured and standardised.

### Fixed
- Admin-created vouchers not visible to users due to unreported sync failures and stale cached copies overriding deletions.
- User accounts and verification requests missing from the Admin dashboard.

### Known Gaps
- Step-by-step post-onboarding verification flow (KYC is still a single form in Profile).
- UI refresh with Compose equivalents of uiverse.io-style components, animations and responsive layouts.
- Changes require a full Gradle build and device test before release.
