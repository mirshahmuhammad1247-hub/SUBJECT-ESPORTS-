# Subject Esports — Setup & Deployment Guide

> **Disclaimer**: Subject Esports is an unofficial Free Fire esports community app. It is not affiliated with, endorsed by, or sponsored by Garena or Free Fire.

---

## 1. Firebase Console Checklist
Project ID: `gen-lang-client-0624600676`  
Named Firestore Database ID: `ai-studio-android-subjecte-3dbaa4aa-d52f-49de-93a7-bdcc7978da57`

1. **Authentication**:
   - Ensure **Google** Sign-In provider is enabled under Firebase Console → Authentication → Sign-in method.
   - Add your Play App Signing / Release keystore SHA-1 and SHA-256 fingerprints under Project Settings → Android app (`com.aistudio.subjectesports.kxmpzq`) before building a release AAB.
2. **Firebase Cloud Messaging (FCM)**:
   - Confirm Cloud Messaging API (V1) is enabled in Google Cloud / Firebase Console so device push notifications work for `main_gc`, `daily_scrims`, and targeted user alerts.
3. **Firebase App Check & AI Logic**:
   - Register your release signing certificate SHA-256 with App Check (Play Integrity / reCAPTCHA) in Firebase Console when moving to production.
4. **Admin Bootstrap**:
   - Signing in with Google using `mirshahmuhammad1247@gmail.com` automatically grants Admin role.
   - To promote another user later, open Firestore Database (`ai-studio-android-subjecte-3dbaa4aa-d52f-49de-93a7-bdcc7978da57`) → `users/{uid}` and set `role: "admin"`, or use `AdminRepository.setUserRole`.

---

## 2. Free-Tier Daily Scrims Auto-Post (GitHub Actions Cron)
Because Firebase Scheduled Functions require the Blaze pay-as-you-go plan, **Subject Esports** includes a completely free GitHub Actions scheduler (`/.github/workflows/daily-scrims.yml` + `/backend/scheduler/daily_scrims.mjs`):

1. Push this repository to GitHub (private or public).
2. In Firebase Console → Project Settings → **Service Accounts**, click **Generate new private key** to download the JSON credentials.
3. In your GitHub repo → **Settings → Secrets and variables → Actions**, create a new repository secret:
   - Name: `FIREBASE_SERVICE_ACCOUNT_JSON`
   - Value: Paste the full JSON contents of the service account key.
4. The workflow runs automatically every 15 minutes (`*/15 * * * *`), checks `schedules/dailyScrimsMain` in your named Firestore database, converts to the configured IANA timezone (default `Asia/Karachi`), and when active + within the scheduled window:
   - Posts the Daily Scrims announcement to `announcements` (`Main GC`)
   - Creates an in-app notification in `notifications`
   - Broadcasts an FCM push notification to the `daily_scrims` topic
   - Records an audit log in `scrimLogs`
5. You can also test immediately from GitHub → **Actions → Daily Scrims Auto-Post Scheduler → Run workflow** with `force_run = true`.

---

## 3. Free-Tier Push Relay Endpoint (Vercel Serverless — Optional for Admin-triggered FCM)
When an Admin approves/rejects a tournament registration, replies to a support ticket, or broadcasts to Main GC, the Android app writes the in-app notification directly to Firestore and optionally calls `BuildConfig.PUSH_DISPATCH_URL` to send an instant OS-level FCM push notification:

1. Deploy `/backend/push-api` to Vercel (Hobby free tier):
   ```bash
   cd backend/push-api
   npx vercel deploy --prod
   ```
2. In Vercel Project Settings → Environment Variables, set:
   - `FIREBASE_SERVICE_ACCOUNT_JSON` = your Firebase Service Account JSON
   - `FIRESTORE_DATABASE_ID` = `ai-studio-android-subjecte-3dbaa4aa-d52f-49de-93a7-bdcc7978da57`
3. Copy the deployed URL (e.g. `https://your-app.vercel.app/api/send-push`) into `PUSH_DISPATCH_URL` in `app/build.gradle.kts`.

---

## 4. Google Play Store Release & Compliance Notes
- **App Title**: `Subject Esports` (15 characters, no emojis or promotional words).
- **Disclaimer**: Include *"Unofficial Free Fire community app. Not affiliated with or endorsed by Garena or Free Fire."* in the Play Console Short & Full Store Listing descriptions.
- **Privacy Policy & Terms URLs**: Update `PRIVACY_POLICY_URL` and `TERMS_URL` in `app/build.gradle.kts` to point to your live hosted pages before Play Store submission.
- **Account Deletion**: Already built into **Profile → Delete Account & Data** (satisfies Google Play's User Data deletion policy); also list your web deletion instructions URL in Play Console Data Safety.
- **Closed Testing Requirement**: New personal Play Developer accounts require a closed test with at least **12 testers opted-in continuously for 14 days** before applying for production access.

---

## 5. Build APK Automatically on GitHub
This project includes `/.github/workflows/build-apk.yml` so you can convert the repository into an installable Android APK without installing Android Studio:

1. Unzip `SubjectEsports-final.zip` and upload/push all files (including the hidden `.github/` folder and `debug.keystore.base64`) to a GitHub repository.
2. Open the repository on GitHub and go to the **Actions** tab.
3. Wait for **Build Android APK** to finish (or click **Run workflow** manually).
4. Scroll to **Artifacts** and download **`SubjectEsports-debug-apk`**, then unzip to install `app-debug.apk`.
   - `debug.keystore.base64` is automatically decoded during the build so Google Sign-In continues matching your Firebase SHA-1 fingerprint.

