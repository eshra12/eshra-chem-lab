# ESHRA CHEM LAB — Full starter package

Arabic-first Android virtual chemistry lab + Supabase backend schema + owner web dashboard.

## What's included
- Android Kotlin / Jetpack Compose app: sign-up/sign-in, home, live experiment catalogue from Supabase, server-side experiment execution, experiment history, subscription plans, periodic-element starter guide, teacher group create/join.
- Supabase SQL: profiles and protected roles, student/teacher/owner access, plans, subscriptions, experiments and reactions, history, offers, promo codes, teacher groups and assignments, RLS, secure RPC for two lifetime free experiment runs, sample plans and sample virtual simulations.
- `admin/index.html`: owner-only browser dashboard for user roles, manual subscription activation, plan prices/durations/limits, experiments, offers, promo codes, teacher groups and usage stats.
- GitHub Actions: Android debug APK build and GitHub Pages deployment of the admin dashboard.

## Important truth about this release
This is a broad functional foundation, not a finished accredited chemistry simulator or production payment platform. The reaction display is a safe educational model based on stored summary/observation JSON; it is not a physics/chemistry engine and is not a lab procedure. The periodic guide in the app is a starter subset, not all 118 detailed element records. Teacher groups can be created/joined; assignment grading, quizzes, advanced student analytics, and teacher-authored reaction-step editor still need their full UI implementation. Payments are verified externally and subscriptions are activated manually by the owner; no payment gateway is connected. Test SQL and app on a non-production Supabase project before real users.

## 1. Apply Supabase SQL
1. Open Supabase project → SQL Editor → New query.
2. Paste all of `supabase/001_complete_setup.sql` and run it once.
3. In the app, create your account using your owner email.
4. In Supabase SQL Editor, promote that exact account:

```sql
update public.profiles set role='owner' where email='YOUR_OWNER_EMAIL';
```

5. Sign out/in in the app. The owner dashboard checks `profiles.role = 'owner'`.

Never put the `service_role` key or database password in Android, JavaScript, GitHub, or this repository. The configured publishable key is intended for public clients; RLS is the security boundary.

## 2. Build Android APK
Push project contents to `main`. Open GitHub → Actions → `Build ESHRA CHEM LAB APK` → latest successful run → Artifacts → `eshra-chem-lab-debug-apk`.

## 3. Publish owner dashboard
1. Push the `.github/workflows/pages.yml` file and `admin/index.html`.
2. In GitHub repository Settings → Pages, set Source to **GitHub Actions**.
3. After workflow success, open the published Pages URL. The dashboard requires owner login and Supabase RLS.

## 4. Owner operations
- Update user roles from Users.
- Activate a subscription only after checking payment externally. Enter the user's UUID from `profiles`.
- Plan price, duration, free limits and active state are edited in Plans.
- Experiments, offers and promo codes are managed in their tabs.
- Teacher plan activation assigns the `teacher` profile role.

## Security / production checklist
- Review and test every RLS policy before opening registrations.
- Add email verification and password reset UX, legal/privacy pages, deletion requests, rate limits and monitoring.
- Connect a payment provider and verify webhooks server-side before auto-activating subscriptions.
- Add a full 118-element database seed, complete teacher assignments/quizzes/gradebook, and a proper visual simulation engine.
- Create a signed release build and test on multiple Android versions before distribution.
