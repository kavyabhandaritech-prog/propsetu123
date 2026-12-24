# PropSetu Free 6-Digit Email OTP — Deployment Guide (Google Apps Script + Gmail)

**Cost:** ₹0 (uses your existing Gmail account, Google Apps Script, and Firebase Auth **Spark** plan — no Blaze upgrade, no Cloud Functions, no paid email provider).

## Architecture (Why It Is Trustworthy)
1. **Android App (`AuthScreen`):** Sends `{ action: "request_otp", email, deviceHint }` over HTTPS to your deployed Apps Script Web App URL. It contains **zero** Gmail credentials, **zero** OTP secrets, and **zero** service account keys.
2. **Google Apps Script Backend (`PropSetuEmailOtp.gs`):**
   - Checks `MailApp.getRemainingDailyQuota()`, global daily cap (default 80/day), per-email hourly cap (5/hr), per-device hourly cap (8/hr), and 60s resend cooldown inside `LockService.getScriptLock()`.
   - Generates a uniform 6-digit code via HMAC-SHA256 over multi-UUID entropy with modulo-bias rejection sampling (never `Math.random()`).
   - Stores **only** a salted HMAC-SHA256 hash in Script Properties with 5-minute TTL, `attempts = 0`, and `used = false`. Plaintext OTPs are never stored or logged.
   - Sends the code via your Gmail account (`MailApp.sendEmail`).
3. **Verification + Firebase Auth Trust:**
   - Android sends `{ action: "verify_otp", email, code, deviceHint }` to Apps Script.
   - Inside `LockService`, Apps Script enforces expiry (5 min), single-use, max 5 wrong attempts, and constant-time hash comparison.
   - Immediately deletes the OTP hash on success (cannot be replayed).
   - Calls Firebase Identity Toolkit REST API (`accounts:lookup`) using a **Service Account stored solely in Script Properties** to resolve the **exact existing Firebase Auth UID** for that verified email (preserving Google Sign-In linking, `/admins/{uid}`, and all Firestore data).
   - Mints a signed **RS256 Firebase Custom Token** (valid 1 hour, **free on Spark plan**).
4. **Android App Completes Sign-In:** Calls `Firebase.auth.signInWithCustomToken(customToken)`. Firebase Authentication cryptographically verifies the server signature before granting a session. Client-side OTP checks are never trusted.

---

## Step-by-Step Deployment

### 1. Create a Minimal Firebase Service Account Key
1. Open **Google Cloud Console → IAM & Admin → Service Accounts** for project `gen-lang-client-0268463095`.
2. Create a dedicated service account named `propsetu-otp-signer`.
3. Grant **only** the role: **Firebase Authentication Admin** (`roles/firebaseauth.admin`).
4. Under **Keys → Add Key → Create new key → JSON**, download it to a private folder on your computer.
5. **Never** commit this JSON file, upload it to GitHub, or place it in the Android project.

### 2. Create the Apps Script Project
1. Go to [script.google.com](https://script.google.com) while signed into `kavyabhandaritech@gmail.com`.
2. Click **New project**, name it `PropSetu Email OTP`.
3. Replace `Code.gs` contents with `/apps-script/PropSetuEmailOtp.gs`.
4. Click **Save**.

### 3. Configure Script Properties (Server-Only Secrets)
Open **Project Settings (gear icon) → Script Properties → Add script property**:
- `FIREBASE_PROJECT_ID` = `gen-lang-client-0268463095`
- `FIREBASE_SA_EMAIL` = `client_email` value from the downloaded JSON
- `FIREBASE_SA_PRIVATE_KEY` = `private_key` value from the downloaded JSON (keep literal `\n` escapes)
- *(Optional)* `MAX_GLOBAL_DAILY_SENDS` = `80` (safe margin under personal Gmail's 100 emails/day free limit)
- *(Optional)* `MAX_PER_EMAIL_PER_HOUR` = `5`
- *(Optional)* `MAX_PER_DEVICE_PER_HOUR` = `8`

Then in the Apps Script editor dropdown, select `setupOtpPepperOnce` and click **Run** once to generate and store `OTP_HMAC_PEPPER` securely.

### 4. Authorization Settings
When running `setupOtpPepperOnce` or deploying, Google will ask you to authorize:
- Send email as you (`https://www.googleapis.com/auth/script.send_mail` — least-privilege `MailApp`)
- Connect to an external service (`UrlFetchApp` for Identity Toolkit & OAuth token exchange)
- Manage Script Properties (`PropertiesService`)

Click **Review permissions → Choose your Gmail account → Advanced → Go to PropSetu Email OTP → Allow**.

### 5. Deploy as Web App
1. Click **Deploy → New deployment**.
2. Select type: **Web app**.
3. Set:
   - **Description:** `PropSetu OTP v1`
   - **Execute as:** **Me** (`kavyabhandaritech@gmail.com`)
   - **Who has access:** **Anyone** (required so signed-out Android users can request an OTP — no secrets are exposed because every check runs server-side inside `LockService`!).
4. Click **Deploy** and copy the resulting `https://script.google.com/macros/s/.../exec` URL.
5. Delete the downloaded Service Account JSON file from your computer once verified.

### 6. Connect the Android App (No Secrets!)
Set only the **non-secret** Web App URL in AI Studio Secrets / `.env` as:
```
EMAIL_OTP_ENDPOINT_URL=https://script.google.com/macros/s/<YOUR_DEPLOYMENT_ID>/exec
```
Only the URL goes into the app — never Gmail passwords, peppers, or service account keys.

### 7. Important Limits & Safeguards
- Personal Gmail accounts allow **~100 emails/day** (`MailApp.getRemainingDailyQuota()`). When quota drops to ≤ 5 remaining, the script cleanly returns `GMAIL_QUOTA_EXHAUSTED` and directs users to **Continue with Google** (which has no daily email cap).
- Google Apps Script Web Apps return HTTP 200 on the outer transport; clients inspect `body.ok` and `body.httpStatus`.
- Delete or rotate `propsetu-otp-signer` key immediately if you ever suspect exposure.
