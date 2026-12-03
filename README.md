# ESHRA CHEM LAB — Android starter

Arabic-first Android starter for the virtual chemistry lab.

## Current scope
- Android app shell with Arabic RTL screens.
- Supabase email/password sign-up and sign-in using the project's URL and publishable key.
- Home, experiment catalogue placeholders, periodic-table/library/plans sections.
- GitHub Actions workflow that builds a debug APK and publishes it as an artifact.

## Important status
This is the first runnable foundation, not the finished chemistry simulator or subscription product yet.
The experiment cards are illustrative UI only. They do not perform a chemical simulation and do not consume a free experiment.
Do not present them as validated laboratory procedures. The app is for digital educational simulation only.

## GitHub build
Push the contents of this folder to the repository's `main` branch.
Open **Actions** → **Build ESHRA CHEM LAB APK** → latest run → **Artifacts** → download `eshra-chem-lab-debug-apk`.

## Supabase
The client contains only the Supabase project URL and publishable key. Never put `service_role` or secret keys in an APK.
Enable email/password sign-in in Supabase Auth. Confirm-email settings determine whether sign-up returns a session immediately.

## Before production
- Apply and test the follow-up SQL security migration.
- Fix/verify owner account and RLS policies.
- Implement server-authoritative plan entitlements and payment verification.
- Implement experiment execution RPC and atomic usage counting.
- Add teacher class/group features and an actual simulation engine.
- Add privacy policy, terms, data deletion, signed release builds and store compliance.
