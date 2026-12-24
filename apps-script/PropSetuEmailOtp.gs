/**
 * PropSetu — Free 6-Digit Email OTP Backend (Google Apps Script + Gmail)
 *
 * Cost: FREE (existing Gmail account + Google Apps Script + Firebase Auth Spark plan).
 * NO Firebase Blaze upgrade, NO Cloud Functions, NO paid email/OTP provider required.
 *
 * Security Guarantees:
 * - Zero secrets hardcoded here or in the Android app. Configure all values strictly in
 *   Apps Script -> Project Settings -> Script Properties:
 *     1. OTP_HMAC_PEPPER          (run setupOtpPepperOnce() to generate securely)
 *     2. FIREBASE_PROJECT_ID      (e.g. gen-lang-client-0268463095)
 *     3. FIREBASE_SA_EMAIL        (service account email with Firebase Auth Admin role)
 *     4. FIREBASE_SA_PRIVATE_KEY  (service account PEM private key; keep \n escaped)
 *     5. MAX_GLOBAL_DAILY_SENDS   (optional, default 80 — safely below free Gmail 100/day)
 *     6. MAX_PER_EMAIL_PER_HOUR   (optional, default 5)
 *     7. MAX_PER_DEVICE_PER_HOUR  (optional, default 8)
 *     8. ALLOWED_APP_ID           (optional shared check header note: never treat client secret as auth)
 *
 * - Generates 6-digit OTPs using multi-source UUID + HMAC-SHA256 + rejection sampling (never Math.random()).
 * - Stores ONLY salted HMAC-SHA256 hashes (never plaintext OTPs, never logs OTP codes).
 * - Uses LockService.getScriptLock() to prevent race-condition brute force and double-use.
 * - Enforces 5-minute TTL, single-use invalidation, max 5 wrong attempts, 60s resend cooldown,
 *   per-email/per-device hourly limits, global daily cap, and MailApp.getRemainingDailyQuota().
 * - Constant-time byte comparison mitigates timing side-channels.
 * - Mints a real RS256 Firebase Auth Custom Token for the EXISTING UID matching the verified email,
 *   preserving Google Sign-In linking, admin access (/admins/{uid}), and Firestore rules.
 */

var OTP_TTL_MS = 5 * 60 * 1000;          // 5 minutes
var RESEND_COOLDOWN_MS = 60 * 1000;      // 60 seconds
var MAX_WRONG_ATTEMPTS = 5;              // Lock after 5 failed attempts
var MIN_GMAIL_QUOTA_BUFFER = 5;          // Reserve 5 daily emails for safety
var DEFAULT_GLOBAL_DAILY_CAP = 80;
var DEFAULT_EMAIL_HOURLY_CAP = 5;
var DEFAULT_DEVICE_HOURLY_CAP = 8;
var HOUR_MS = 60 * 60 * 1000;
var DAY_MS = 24 * 60 * 60 * 1000;
var EMAIL_REGEX = /^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24}$/;
var OTP_REGEX = /^\d{6}$/;

/**
 * Run ONCE manually in the Apps Script editor to initialize OTP_HMAC_PEPPER safely.
 * Re-running will NOT overwrite an existing pepper unless forceReset === true.
 */
function setupOtpPepperOnce(forceReset) {
  var props = PropertiesService.getScriptProperties();
  if (props.getProperty("OTP_HMAC_PEPPER") && forceReset !== true) {
    Logger.log("OTP_HMAC_PEPPER is already configured.");
    return;
  }
  var seed = Utilities.getUuid() + ":" + Utilities.getUuid() + ":" + Date.now();
  var bytes = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, seed, Utilities.Charset.UTF_8);
  props.setProperty("OTP_HMAC_PEPPER", bytesToHex_(bytes));
  Logger.log("OTP_HMAC_PEPPER generated and stored securely in Script Properties.");
}

function doGet() {
  // Intentionally exposes no secrets, quotas, emails, or internal state.
  return jsonResponse_(200, {
    ok: true,
    service: "PropSetu Email OTP",
    status: "ready"
  });
}

function doPost(e) {
  var payload;
  try {
    if (!e || !e.postData || !e.postData.contents) {
      return jsonResponse_(400, { ok: false, error: "INVALID_REQUEST", message: "Request body is required." });
    }
    if (e.postData.contents.length > 4096) {
      return jsonResponse_(413, { ok: false, error: "PAYLOAD_TOO_LARGE", message: "Request payload exceeds limit." });
    }
    payload = JSON.parse(e.postData.contents);
  } catch (_) {
    return jsonResponse_(400, { ok: false, error: "INVALID_JSON", message: "Malformed JSON request." });
  }

  var action = String(payload.action || "").trim().toLowerCase();
  var email = normalizeEmail_(payload.email);
  var deviceHint = normalizeDeviceHint_(payload.deviceHint);

  if (!email || !EMAIL_REGEX.test(email)) {
    return jsonResponse_(400, {
      ok: false,
      error: "INVALID_EMAIL",
      message: "Please enter a valid email address."
    });
  }

  var lock = LockService.getScriptLock();
  try {
    lock.waitLock(10000);
  } catch (_) {
    return jsonResponse_(503, {
      ok: false,
      error: "BUSY",
      message: "Verification service is busy. Please try again in a few seconds."
    });
  }

  try {
    if (action === "request_otp") {
      return handleRequestOtp_(email, deviceHint);
    } else if (action === "verify_otp") {
      var code = String(payload.code || "").trim();
      return handleVerifyOtp_(email, code, deviceHint);
    }
    return jsonResponse_(400, { ok: false, error: "UNKNOWN_ACTION", message: "Unsupported action." });
  } finally {
    lock.releaseLock();
  }
}

function handleRequestOtp_(email, deviceHint) {
  var props = PropertiesService.getScriptProperties();
  var pepper = props.getProperty("OTP_HMAC_PEPPER");
  if (!pepper) {
    return jsonResponse_(500, {
      ok: false,
      error: "SERVER_NOT_CONFIGURED",
      message: "Email verification is not configured yet. Please use Google Sign-In."
    });
  }

  var now = Date.now();
  var emailKey = sha256Hex_("email:" + email + ":" + pepper).slice(0, 32);
  var otpPropKey = "otp_" + emailKey;

  // 1. Check Gmail daily quota safely BEFORE touching counters
  var remainingQuota = 0;
  try {
    remainingQuota = MailApp.getRemainingDailyQuota();
  } catch (_) {
    remainingQuota = 0;
  }
  if (remainingQuota <= MIN_GMAIL_QUOTA_BUFFER) {
    return jsonResponse_(429, {
      ok: false,
      error: "GMAIL_QUOTA_EXHAUSTED",
      message: "Daily email verification quota is exhausted. Please continue with Google Sign-In or try again tomorrow."
    });
  }

  // 2. Global daily cap & per-email / per-device hourly abuse limits
  var globalDailyCap = readPositiveInt_(props, "MAX_GLOBAL_DAILY_SENDS", DEFAULT_GLOBAL_DAILY_CAP);
  var emailHourlyCap = readPositiveInt_(props, "MAX_PER_EMAIL_PER_HOUR", DEFAULT_EMAIL_HOURLY_CAP);
  var deviceHourlyCap = readPositiveInt_(props, "MAX_PER_DEVICE_PER_HOUR", DEFAULT_DEVICE_HOURLY_CAP);

  var globalKey = "rl_global_day";
  var emailRateKey = "rl_em_" + emailKey;
  var deviceRateKey = deviceHint ? "rl_dv_" + sha256Hex_("dev:" + deviceHint + ":" + pepper).slice(0, 24) : null;

  if (!checkCounterWindow_(props, globalKey, globalDailyCap, DAY_MS, now, false)) {
    return jsonResponse_(429, {
      ok: false,
      error: "DAILY_LIMIT_REACHED",
      message: "Daily OTP sending limit reached. Please continue with Google Sign-In or try again later."
    });
  }
  if (!checkCounterWindow_(props, emailRateKey, emailHourlyCap, HOUR_MS, now, false)) {
    return jsonResponse_(429, {
      ok: false,
      error: "EMAIL_RATE_LIMITED",
      message: "Too many OTP requests for this email. Please wait before requesting another code."
    });
  }
  if (deviceRateKey && !checkCounterWindow_(props, deviceRateKey, deviceHourlyCap, HOUR_MS, now, false)) {
    return jsonResponse_(429, {
      ok: false,
      error: "DEVICE_RATE_LIMITED",
      message: "Too many OTP requests from this device. Please wait before trying again."
    });
  }

  // 3. Enforce 60-second resend cooldown
  var existingRaw = props.getProperty(otpPropKey);
  if (existingRaw) {
    try {
      var existing = JSON.parse(existingRaw);
      var elapsed = now - Number(existing.issuedAtMs || 0);
      if (elapsed < RESEND_COOLDOWN_MS) {
        var waitSec = Math.ceil((RESEND_COOLDOWN_MS - elapsed) / 1000);
        return jsonResponse_(429, {
          ok: false,
          error: "RESEND_COOLDOWN",
          cooldownRemainingSec: waitSec,
          message: "Please wait " + waitSec + " seconds before requesting another OTP."
        });
      }
    } catch (_) {
      // Corrupt entry will be overwritten cleanly below
    }
  }

  // 4. Generate 6-digit OTP securely (rejection sampling over HMAC-SHA256 bytes; never Math.random())
  var otpCode = generateSecureSixDigitOtp_(pepper, email, now);
  var salt = sha256Hex_(Utilities.getUuid() + ":" + now).slice(0, 32);
  var otpHash = hashOtp_(email, salt, otpCode, pepper);
  var expiresAtMs = now + OTP_TTL_MS;

  // Store ONLY hash + salt + metadata (never plaintext OTP)
  var record = {
    salt: salt,
    hash: otpHash,
    issuedAtMs: now,
    expiresAtMs: expiresAtMs,
    attempts: 0,
    used: false
  };

  // Send email FIRST; persist record + increment rate counters on successful send
  try {
    var plainBody = [
      "Your PropSetu verification code is: " + otpCode,
      "",
      "This code expires in 5 minutes and can be used only once.",
      "If you did not request this sign-in, you can safely ignore this email.",
      "",
      "Do not share this code with anyone. PropSetu staff will never ask for your OTP."
    ].join("\n");

    MailApp.sendEmail({
      to: email,
      subject: "Your PropSetu Sign-In Code (Expires in 5 minutes)",
      body: plainBody,
      name: "PropSetu Security"
    });
  } catch (mailErr) {
    var errText = String(mailErr && mailErr.message ? mailErr.message : mailErr).toLowerCase();
    if (errText.indexOf("quota") >= 0 || errText.indexOf("limit") >= 0 || errText.indexOf("too many") >= 0) {
      return jsonResponse_(429, {
        ok: false,
        error: "GMAIL_QUOTA_EXHAUSTED",
        message: "Daily Gmail sending limit reached. Please use Google Sign-In or try again tomorrow."
      });
    }
    return jsonResponse_(502, {
      ok: false,
      error: "MAIL_SEND_FAILED",
      message: "Unable to send OTP email right now. Please try Google Sign-In or retry shortly."
    });
  }

  props.setProperty(otpPropKey, JSON.stringify(record));
  checkCounterWindow_(props, globalKey, globalDailyCap, DAY_MS, now, true);
  checkCounterWindow_(props, emailRateKey, emailHourlyCap, HOUR_MS, now, true);
  if (deviceRateKey) {
    checkCounterWindow_(props, deviceRateKey, deviceHourlyCap, HOUR_MS, now, true);
  }

  // Opportunistically clean expired OTP records
  purgeExpiredOtpRecords_(props, now);

  return jsonResponse_(200, {
    ok: true,
    expiresInSec: Math.floor(OTP_TTL_MS / 1000),
    resendCooldownSec: Math.floor(RESEND_COOLDOWN_MS / 1000),
    message: "Verification code sent. Please check your inbox and spam folder."
  });
}

function handleVerifyOtp_(email, code, deviceHint) {
  if (!OTP_REGEX.test(code)) {
    return jsonResponse_(400, {
      ok: false,
      error: "INVALID_CODE_FORMAT",
      message: "Enter the 6-digit numeric code."
    });
  }

  var props = PropertiesService.getScriptProperties();
  var pepper = props.getProperty("OTP_HMAC_PEPPER");
  if (!pepper) {
    return jsonResponse_(500, { ok: false, error: "SERVER_NOT_CONFIGURED", message: "Server configuration missing." });
  }

  var now = Date.now();
  var emailKey = sha256Hex_("email:" + email + ":" + pepper).slice(0, 32);
  var otpPropKey = "otp_" + emailKey;
  var verifyRlKey = "rl_vf_" + emailKey;

  if (!checkCounterWindow_(props, verifyRlKey, 15, HOUR_MS, now, true)) {
    return jsonResponse_(429, {
      ok: false,
      error: "VERIFY_RATE_LIMITED",
      message: "Too many verification attempts. Please try again later."
    });
  }

  var raw = props.getProperty(otpPropKey);
  if (!raw) {
    return jsonResponse_(400, {
      ok: false,
      error: "OTP_NOT_FOUND",
      message: "No active OTP found for this email. Request a new code."
    });
  }

  var record;
  try {
    record = JSON.parse(raw);
  } catch (_) {
    props.deleteProperty(otpPropKey);
    return jsonResponse_(400, { ok: false, error: "OTP_INVALIDATED", message: "Request a new code." });
  }

  if (record.used === true) {
    props.deleteProperty(otpPropKey);
    return jsonResponse_(400, {
      ok: false,
      error: "OTP_ALREADY_USED",
      message: "This OTP has already been used. Request a new code."
    });
  }

  if (now > Number(record.expiresAtMs || 0)) {
    props.deleteProperty(otpPropKey);
    return jsonResponse_(400, {
      ok: false,
      error: "OTP_EXPIRED",
      message: "This OTP has expired (5-minute limit). Request a new code."
    });
  }

  var attempts = Number(record.attempts || 0);
  if (attempts >= MAX_WRONG_ATTEMPTS) {
    props.deleteProperty(otpPropKey);
    return jsonResponse_(429, {
      ok: false,
      error: "MAX_ATTEMPTS_EXCEEDED",
      message: "Maximum 5 incorrect attempts reached. Request a new code."
    });
  }

  var candidateHash = hashOtp_(email, String(record.salt || ""), code, pepper);
  var matches = constantTimeEquals_(candidateHash, String(record.hash || ""));

  if (!matches) {
    attempts += 1;
    if (attempts >= MAX_WRONG_ATTEMPTS) {
      props.deleteProperty(otpPropKey);
      return jsonResponse_(429, {
        ok: false,
        error: "MAX_ATTEMPTS_EXCEEDED",
        attemptsRemaining: 0,
        message: "Too many incorrect codes. This OTP is now locked — please request a new code."
      });
    }
    record.attempts = attempts;
    props.setProperty(otpPropKey, JSON.stringify(record));
    return jsonResponse_(401, {
      ok: false,
      error: "OTP_MISMATCH",
      attemptsRemaining: MAX_WRONG_ATTEMPTS - attempts,
      message: "Incorrect code. " + (MAX_WRONG_ATTEMPTS - attempts) + " attempt(s) remaining."
    });
  }

  // ATOMIC ONE-TIME USE: invalidate & delete stored hash BEFORE minting token
  record.used = true;
  props.deleteProperty(otpPropKey);

  // Resolve existing Firebase Auth UID for this email & mint real RS256 Custom Token
  try {
    var tokenResult = resolveUidAndMintFirebaseCustomToken_(props, email);
    return jsonResponse_(200, {
      ok: true,
      customToken: tokenResult.customToken,
      emailVerified: true,
      linkedExistingAccount: tokenResult.linkedExistingAccount,
      message: "Email verified successfully."
    });
  } catch (authErr) {
    return jsonResponse_(500, {
      ok: false,
      error: "FIREBASE_TOKEN_ERROR",
      message: "OTP verified, but Firebase Auth token minting failed. Verify Service Account Script Properties."
    });
  }
}

/**
 * Resolves the verified email to an EXISTING Firebase Auth UID (if one exists) via the
 * free Identity Toolkit Admin REST API, or creates a new email-verified user if none exists,
 * then signs an RS256 Firebase Custom Token using the Service Account private key stored
 * strictly in Script Properties.
 *
 * Works 100% on the Firebase Spark (FREE) plan — zero Blaze upgrade required.
 */
function resolveUidAndMintFirebaseCustomToken_(props, verifiedEmail) {
  var projectId = props.getProperty("FIREBASE_PROJECT_ID");
  var saEmail = props.getProperty("FIREBASE_SA_EMAIL");
  var rawKey = props.getProperty("FIREBASE_SA_PRIVATE_KEY");
  if (!projectId || !saEmail || !rawKey) {
    throw new Error("Missing FIREBASE_PROJECT_ID / FIREBASE_SA_EMAIL / FIREBASE_SA_PRIVATE_KEY in Script Properties.");
  }
  var privateKeyPem = rawKey.replace(/\\n/g, "\n");

  // 1. Obtain short-lived Google OAuth2 access token with identitytoolkit scope
  var accessToken = getServiceAccountAccessToken_(
    saEmail,
    privateKeyPem,
    "https://www.googleapis.com/auth/identitytoolkit"
  );

  // 2. Look up existing Firebase Auth user by email to preserve UID & admin/Firestore ownership
  var lookupUrl = "https://identitytoolkit.googleapis.com/v1/projects/" + encodeURIComponent(projectId) + "/accounts:lookup";
  var lookupRes = UrlFetchApp.fetch(lookupUrl, {
    method: "post",
    contentType: "application/json",
    headers: { Authorization: "Bearer " + accessToken },
    payload: JSON.stringify({ email: [verifiedEmail] }),
    muteHttpExceptions: true
  });
  var lookupData = JSON.parse(lookupRes.getContentText() || "{}");
  var uid = null;
  var linkedExisting = false;

  if (lookupRes.getResponseCode() === 200 && lookupData.users && lookupData.users.length > 0) {
    uid = lookupData.users[0].localId;
    linkedExisting = true;
    // Mark emailVerified = true on existing account if not already set
    if (!lookupData.users[0].emailVerified) {
      UrlFetchApp.fetch(
        "https://identitytoolkit.googleapis.com/v1/projects/" + encodeURIComponent(projectId) + "/accounts:update",
        {
          method: "post",
          contentType: "application/json",
          headers: { Authorization: "Bearer " + accessToken },
          payload: JSON.stringify({ localId: uid, emailVerified: true }),
          muteHttpExceptions: true
        }
      );
    }
  } else {
    // 3. Create new verified Firebase Auth user if none exists yet
    var createUrl = "https://identitytoolkit.googleapis.com/v1/projects/" + encodeURIComponent(projectId) + "/accounts";
    var createRes = UrlFetchApp.fetch(createUrl, {
      method: "post",
      contentType: "application/json",
      headers: { Authorization: "Bearer " + accessToken },
      payload: JSON.stringify({
        email: verifiedEmail,
        emailVerified: true
      }),
      muteHttpExceptions: true
    });
    if (createRes.getResponseCode() !== 200) {
      throw new Error("Identity Toolkit create user failed: HTTP " + createRes.getResponseCode());
    }
    var createData = JSON.parse(createRes.getContentText() || "{}");
    uid = createData.localId;
  }

  if (!uid) {
    throw new Error("Failed to resolve Firebase Auth UID.");
  }

  // 4. Mint RS256 Firebase Custom Token valid for 1 hour (standard Firebase Auth format)
  var iat = Math.floor(Date.now() / 1000);
  var header = { alg: "RS256", typ: "JWT" };
  var claims = {
    iss: saEmail,
    sub: saEmail,
    aud: "https://identitytoolkit.googleapis.com/google.identity.identitytoolkit.v1.IdentityToolkit",
    iat: iat,
    exp: iat + 3600,
    uid: uid,
    claims: {
      email_otp_verified: true
    }
  };
  var customToken = signJwtRs256_(header, claims, privateKeyPem);
  return { customToken: customToken, linkedExistingAccount: linkedExisting };
}

function getServiceAccountAccessToken_(saEmail, privateKeyPem, scope) {
  var iat = Math.floor(Date.now() / 1000);
  var assertion = signJwtRs256_(
    { alg: "RS256", typ: "JWT" },
    {
      iss: saEmail,
      scope: scope,
      aud: "https://oauth2.googleapis.com/token",
      iat: iat,
      exp: iat + 3600
    },
    privateKeyPem
  );
  var res = UrlFetchApp.fetch("https://oauth2.googleapis.com/token", {
    method: "post",
    payload: {
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: assertion
    },
    muteHttpExceptions: true
  });
  if (res.getResponseCode() !== 200) {
    throw new Error("Service account OAuth exchange failed: HTTP " + res.getResponseCode());
  }
  var parsed = JSON.parse(res.getContentText() || "{}");
  if (!parsed.access_token) {
    throw new Error("Missing access_token from OAuth response.");
  }
  return parsed.access_token;
}

function signJwtRs256_(headerObj, payloadObj, privateKeyPem) {
  var encHeader = base64UrlEncode_(JSON.stringify(headerObj));
  var encPayload = base64UrlEncode_(JSON.stringify(payloadObj));
  var signingInput = encHeader + "." + encPayload;
  var sigBytes = Utilities.computeRsaSha256Signature(signingInput, privateKeyPem);
  return signingInput + "." + base64UrlEncodeBytes_(sigBytes);
}

/**
 * Generates a uniform 6-digit OTP using HMAC-SHA256 over multi-source UUID entropy
 * with modulo-bias rejection sampling (strictly avoids Math.random()).
 */
function generateSecureSixDigitOtp_(pepper, email, nowMs) {
  for (var attempt = 0; attempt < 16; attempt++) {
    var entropy = Utilities.getUuid() + "|" + Utilities.getUuid() + "|" + Utilities.getUuid() + "|" + email + "|" + nowMs + "|" + attempt;
    var digest = Utilities.computeHmacSha256Signature(entropy, pepper, Utilities.Charset.UTF_8);
    // Unsigned 32-bit integer from first 4 bytes
    var value = ((digest[0] & 0xFF) << 24) |
      ((digest[1] & 0xFF) << 16) |
      ((digest[2] & 0xFF) << 8) |
      (digest[3] & 0xFF);
    var unsigned = value >>> 0;
    // Rejection threshold: largest multiple of 1,000,000 <= 2^32
    if (unsigned < 4294000000) {
      var code = unsigned % 1000000;
      return String(code).padStart(6, "0");
    }
  }
  throw new Error("Unable to generate OTP entropy.");
}

function hashOtp_(email, salt, otpCode, pepper) {
  var msg = "propsetu_otp_v1|" + email + "|" + salt + "|" + otpCode;
  var sig = Utilities.computeHmacSha256Signature(msg, pepper, Utilities.Charset.UTF_8);
  return bytesToHex_(sig);
}

function sha256Hex_(input) {
  var bytes = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, input, Utilities.Charset.UTF_8);
  return bytesToHex_(bytes);
}

function constantTimeEquals_(a, b) {
  if (typeof a !== "string" || typeof b !== "string") return false;
  if (a.length !== b.length) return false;
  var diff = 0;
  for (var i = 0; i < a.length; i++) {
    diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return diff === 0;
}

function checkCounterWindow_(props, key, maxCount, windowMs, nowMs, increment) {
  var raw = props.getProperty(key);
  var count = 0;
  var resetAt = nowMs + windowMs;
  if (raw) {
    try {
      var parsed = JSON.parse(raw);
      if (nowMs < Number(parsed.resetAt || 0)) {
        count = Number(parsed.count || 0);
        resetAt = Number(parsed.resetAt);
      }
    } catch (_) {
      count = 0;
    }
  }
  if (count >= maxCount) return false;
  if (increment) {
    props.setProperty(key, JSON.stringify({ count: count + 1, resetAt: resetAt }));
  }
  return true;
}

function purgeExpiredOtpRecords_(props, nowMs) {
  try {
    var all = props.getProperties();
    var keys = Object.keys(all);
    var cleaned = 0;
    for (var i = 0; i < keys.length && cleaned < 20; i++) {
      var k = keys[i];
      if (k.indexOf("otp_") === 0) {
        try {
          var rec = JSON.parse(all[k]);
          if (nowMs > Number(rec.expiresAtMs || 0) + HOUR_MS) {
            props.deleteProperty(k);
            cleaned++;
          }
        } catch (_) {
          props.deleteProperty(k);
          cleaned++;
        }
      } else if (k.indexOf("rl_") === 0) {
        try {
          var rl = JSON.parse(all[k]);
          if (nowMs > Number(rl.resetAt || 0) + HOUR_MS) {
            props.deleteProperty(k);
            cleaned++;
          }
        } catch (_) {
          props.deleteProperty(k);
          cleaned++;
        }
      }
    }
  } catch (_) {
    // Non-fatal cleanup
  }
}

function normalizeEmail_(raw) {
  var s = String(raw || "").trim().toLowerCase();
  if (s.length > 150 || s.indexOf("\r") >= 0 || s.indexOf("\n") >= 0) return "";
  return s;
}

function normalizeDeviceHint_(raw) {
  return String(raw || "").replace(/[^a-zA-Z0-9_\-]/g, "").slice(0, 64);
}

function readPositiveInt_(props, key, fallback) {
  var v = parseInt(props.getProperty(key) || "", 10);
  return isFinite(v) && v > 0 ? v : fallback;
}

function bytesToHex_(bytes) {
  var out = [];
  for (var i = 0; i < bytes.length; i++) {
    var b = bytes[i] & 0xFF;
    out.push((b < 16 ? "0" : "") + b.toString(16));
  }
  return out.join("");
}

function base64UrlEncode_(str) {
  return Utilities.base64EncodeWebSafe(str, Utilities.Charset.UTF_8).replace(/=+$/, "");
}

function base64UrlEncodeBytes_(bytes) {
  return Utilities.base64EncodeWebSafe(bytes).replace(/=+$/, "");
}

function jsonResponse_(statusCode, obj) {
  // Apps Script Web Apps always return HTTP 200 externally; include logical statusCode in JSON body.
  var body = obj || {};
  body.httpStatus = statusCode;
  return ContentService
    .createTextOutput(JSON.stringify(body))
    .setMimeType(ContentService.MimeType.JSON);
}
