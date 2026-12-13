# Kitewatch: Architecture & Security

How the app is put together, why it's built this way, how your credentials are protected, and what every file does.

**Contents**
1. [Big picture](#1-big-picture)
2. [Modules](#2-modules)
3. [Key flows](#3-key-flows)
4. [Watch UI design](#4-watch-ui-design)
5. [Performance decisions](#5-performance-decisions)
6. [Security](#6-security)
7. [Code map: every file explained](#7-code-map-every-file-explained)
8. [Limitations & roadmap](#8-limitations--roadmap)

---

## 1. Big picture

Three parties are involved: the **phone app**, the **watch app**, and **Zerodha's Kite Connect API**. There is **no server of our own**.

```
                    ┌──────────────────────────────┐
                    │   Zerodha Kite Connect API   │
                    │  kite.zerodha.com  (login)   │
                    │  api.kite.trade    (data)    │
                    └───────▲──────────────▲───────┘
            ① login page    │              │ ④ GET /portfolio/holdings
            ② POST /session │              │    (HTTPS, every refresh)
               /token       │              │
┌───────────────────────────┴───┐      ┌───┴───────────────────────────┐
│ PHONE  (mobile/)              │      │ WATCH  (wear/)                │
│                               │      │                               │
│ • API key + secret, encrypted │ ③    │ • Session, encrypted          │
│ • Daily login (WebView)       │─────▶│ • Holdings cache (JSON file)  │
│ • Creates access token        │ Data │ • Holdings UI                 │
│ • Pushes session to watch     │ Layer│ • Refresh on open / on tap    │
└───────────────────────────────┘      └───────────────────────────────┘
```

1. The phone opens Kite's real login page; you log in with password + 2FA.
2. Kite hands back a one-time `request_token`. The phone exchanges it for an `access_token`, proving it owns the app by sending a SHA-256 checksum, never the secret itself.
3. The phone sends the **session** (API key + access token + user info) to the watch over the **Wearable Data Layer**, Google Play services' encrypted phone↔watch channel.
4. The watch calls Kite directly for holdings. Its traffic travels via the phone's Bluetooth connection, or the watch's own Wi-Fi/LTE. The phone app doesn't need to be running.

**Why the watch fetches its own data** instead of the phone pushing numbers: it's simpler, it keeps working even if Android kills the phone app, and only the small session ever crosses the Data Layer.

---

## 2. Modules

The Gradle project has three modules:

| Module | Type | Purpose | Depends on |
|---|---|---|---|
| `kite` | Android library | Everything both apps share: API client, models, encrypted storage, money formatting, app icon. | kotlinx.serialization, coroutines |
| `mobile` | Phone app | Credential setup, daily login, session sync. | `kite`, Compose Material 3, Play services Wearable |
| `wear` | Watch app | Holdings display, cache, session receiver. | `kite`, Compose for Wear OS Material 3, Play services Wearable |

Both apps share the **same application ID** (`com.mukheshv.kitewatch`). That's a hard requirement: the Data Layer only connects a phone app and watch app with the same ID **and** the same signing certificate.

---

## 3. Key flows

### 3.1 First-time setup (phone)

```
User pastes API key + secret ─▶ SecretStore("creds") encrypts each with AES-256-GCM
                                (key lives in Android Keystore) ─▶ SharedPreferences
```

### 3.2 Daily login (phone)

```
[Log in to Kite]
   │
   ▼
LoginActivity: WebView loads https://kite.zerodha.com/connect/login?v=3&api_key=…
   │  user enters ID + password + TOTP on Zerodha's own page
   ▼
Kite redirects to http://127.0.0.1/kite?request_token=XYZ&status=success
   │  WebViewClient intercepts this URL before any request is made, extracts request_token
   ▼
MainActivity.exchange()
   │  checksum = SHA-256(api_key + request_token + api_secret)       ← computed on device
   │  POST https://api.kite.trade/session/token  {api_key, request_token, checksum}
   ▼
KiteSession(apiKey, accessToken, userId, userName, loginAt)
   │  saved encrypted (SessionStore) and pushed to the watch (Data Layer, path /kite/session)
   ▼
"● Connected" + "Synced to watch"
```

### 3.3 Session delivery (phone → watch)

- The phone writes a **DataItem** at `/kite/session` containing the session JSON, marked *urgent* so it's delivered immediately rather than batched.
- A `sentAt` timestamp is included so that **Resend** always counts as a change and re-triggers delivery.
- On the watch, `SessionListenerService` is woken by Play services (`DATA_CHANGED`), stores the session encrypted, and tells `HoldingsRepo` to refresh.
- **Fallback:** if the watch has no stored session (e.g. app freshly installed), `HoldingsRepo` asks the Data Layer directly for the last DataItem at `/kite/session`.
- **Logout:** "Forget API key" pushes an empty session, which clears it on the watch.

### 3.4 Showing holdings (watch, cache-first)

```
App opens (onResume)
   │
   ├─▶ 1. Read holdings.json from disk (once per process) ─▶ draw immediately
   │
   └─▶ 2. Is cached data older than 60 s?  no ─▶ done
                     │ yes
                     ▼
          Load session ─▶ missing?  ─▶ "Log in on phone"
                     │  ─▶ expired? ─▶ "Session expired · log in on phone"   (no network call wasted)
                     ▼
          GET /portfolio/holdings  (Authorization: token api_key:access_token)
                     │
          Portfolio.of(holdings): filter zero-qty, sort by value, compute totals ONCE
                     │
          Update UI state ─▶ write holdings.json atomically (temp file + rename)
```

Errors never wipe the screen: the last good data stays visible and only the status line changes (`Offline · 14:31`, `Session expired…`).

### 3.5 Session expiry

Kite access tokens are valid until **6:00 AM IST the next day**. `KiteSession.isExpired()` computes this locally from `loginAt`, so both apps know the session is dead **without** making a failing network call. If Kite rejects a token early anyway (HTTP 403 / `TokenException`), the watch shows the same "log in on phone" state.

---

## 4. Watch UI design

The watch screen is one scrolling list (`TransformingLazyColumn`, which supports the rotating bezel), with a fixed overlay.

| Element | Logic |
|---|---|
| **Bezel ring** | 3 dp circle at the screen edge, drawn over the whole scaffold so it doesn't scroll. Colour = sign of **today's** P&L; hidden when flat or before data loads. |
| **Session label** | Weekend → `LAST SESSION`; before 9:15 → `OPENS 9:15` if the day figure is ₹0, otherwise `LAST SESSION`; after 15:30 → `TODAY · CLOSED`; otherwise `TODAY`. |
| **Day P&L** | `Σ qty × day_change` across holdings. Auto-sized 44 → 22 sp so long figures still fit one line. |
| **Day %** | Day P&L ÷ previous-close value. |
| **Session blocks** | 7 blocks = trading hours 9, 10, 11, 12, 1, 2, 3 o'clock. 0 filled before the bell, one per hour started, all filled after close/weekends. Static, recomputed only on redraw. |
| **Total** | Overall P&L and % (`current − invested`), lakh/crore short form. |
| **Invested** | `Σ qty × average_price`. |
| **Colours** | Green gain, red loss, **grey for flat** (|value| < ₹0.50), so ₹0 never reads as a gain. |
| **Holding rows** | Symbol + day %, then `qty × last price` + P&L. Sorted by current value, largest first. Quantity = settled + T1 shares. |

The phone UI is a separate, deliberately light theme: white background, Kite orange (`#F4511E`) accent, cards with hairline borders. It always stays light regardless of system dark mode.

---

## 5. Performance decisions

The goal is "opens instantly, never stutters", even at the cost of features.

| Decision | Why |
|---|---|
| **Native Kotlin + Compose** | No cross-platform runtime (Flutter engine, JS bridge) to boot. |
| **Cache-first rendering** | Network over the phone's Bluetooth takes 0.3–2 s. Showing cached data first makes that latency invisible. |
| **60-second staleness window** | Reopening the app quickly doesn't refetch. |
| **Totals computed once per fetch** | `Portfolio` precomputes sums at construction (`@Transient` fields), so scrolling never recalculates. |
| **Stable list keys** (`exchange:symbol`) | Compose reuses rows across refreshes instead of rebuilding them. |
| **`HttpURLConnection`, connections kept alive** | Android's built-in client (backed by OkHttp internally): no extra library, and TLS connections are reused between calls. Gzip is automatic. |
| **kotlinx.serialization** | JSON parsing code generated at compile time, with no reflection at startup. |
| **No database, no DI framework** | One JSON file is faster to read than opening a database; skipping DI keeps startup lean. |
| **R8 full shrinking in release** | Watch APK ≈ 2 MB; less code to load means faster cold start. |
| **No animations/timers** in custom drawing | Ring and session blocks draw only when the screen redraws, so they cost nothing between frames. |
| **Session expiry checked locally** | No wasted radio use on a token known to be dead. |

**Battery:** the expensive parts on a watch are screen-on time and the radio. The app fetches only when opened or when you tap Refresh. It has no ambient (always-on) mode; when the screen times out the watch returns to its watch face.

---

## 6. Security

### 6.1 What's sensitive

| Secret | Power if stolen | Lifetime | Where it lives |
|---|---|---|---|
| **API secret** | Combined with a fresh login, can mint access tokens for *your* app. | Until you regenerate it on developers.kite.trade | **Phone only**, encrypted |
| **Access token** | Can call Kite APIs as you **for the rest of the day**, including orders if the caller has your whitelisted static IP. | Until 6:00 AM IST next day | Phone + watch, encrypted; in transit over the Data Layer |
| **API key** | Public identifier; useless alone. | Permanent | Phone + watch |
| Kite password / TOTP | Full account access. | n/a | **Never touched by the app.** Typed only into Zerodha's own login page. |

### 6.2 Protections in place

- **Encryption at rest.** `SecretStore` encrypts each value with **AES-256-GCM** using a key generated inside the **Android Keystore**. That key is hardware-backed on modern devices and cannot be exported, even by the app itself. Ciphertext is stored in private SharedPreferences. If the key is ever lost (e.g. data restored to a new device), decryption fails safely and the app treats you as logged out.
- **The API secret never leaves the phone.** The token exchange sends only `SHA-256(api_key + request_token + api_secret)`. The secret isn't sent to Kite, the watch, or anywhere else.
- **Your password and 2FA never touch our code.** Login happens on Zerodha's own HTTPS page inside a WebView; the app only reads the `request_token` from the final redirect.
- **The redirect is intercepted, not served.** `http://127.0.0.1/kite` is caught by `LoginActivity` before any request is made. No local server exists, and the one-time `request_token` is useless without the API secret.
- **HTTPS only** for all API traffic (`api.kite.trade`, `kite.zerodha.com`).
- **App-private phone↔watch channel.** The Wearable Data Layer is encrypted in transit and only delivers to an app with the **same package name and signing certificate**. Other apps on the watch cannot read it.
- **Backups disabled** (`android:allowBackup="false"`) on both apps, so secrets aren't copied into cloud or ADB backups.
- **Read-only by construction.** The codebase contains no order placement, modification, or cancellation calls. Even a fully compromised app couldn't trade without new code, and Kite additionally requires a registered static IP for order APIs.
- **No server, no analytics, no third-party SDKs.** Data flows only between your devices and Zerodha.
- **Daily expiry limits damage.** A leaked access token dies at 6:00 AM IST.

### 6.3 Known trade-offs (accepted for a personal app)

| Trade-off | Why it's acceptable / mitigation |
|---|---|
| The session (incl. access token) is stored by Play services as a **DataItem** on both devices until replaced. | Same trust boundary as the app's own storage; token expires daily; "Forget API key" overwrites it with an empty value. |
| Release builds (including the ones in `apk/`) are **signed with the build machine's local debug key**. | Sideloading only; not on the Play Store. The APKs contain no keys, secrets or tokens. Everything sensitive is entered at runtime. Verify downloads against `apk/SHA256SUMS`. Anyone with your computer's `~/.android/debug.keystore` could build an "update", but they'd also need physical device access with debugging on. |
| A **rooted or compromised phone** can read process memory. | Out of scope; same as any banking app. Don't root the phone you trade from. |
| Holdings cache (`holdings.json`) on the watch is **not encrypted**. | Contains portfolio figures, not credentials. It's in app-private storage, unreadable by other apps. |

### 6.4 If your phone or watch is lost

1. Go to **developers.kite.trade** → your app → **regenerate the API secret**. Any stored copy is now useless.
2. The access token expires by 6:00 AM IST anyway. For an immediate cut-off, change your Kite password and contact Zerodha support to invalidate active sessions.
3. Remove the watch from Galaxy Wearable / Find My Device as usual.

### 6.5 Rules for future changes

- Never log tokens, secrets or full API responses.
- Never commit keys, secrets or `local.properties`.
- Any future order feature must go through a **separate static-IP relay** with explicit confirmation on the device, never directly from the watch.

---

## 7. Code map: every file explained

### Root

| File | What it is / when you'd touch it |
|---|---|
| `README.md` | Overview, features, links. |
| `LICENSE` | MIT license. |
| `INSTALL.md` | Step-by-step setup for someone new to Android. |
| `ARCHITECTURE.md` | This document. |
| `settings.gradle.kts` | Declares the three modules (`kite`, `mobile`, `wear`) and where libraries are downloaded from (Google, Maven Central). |
| `build.gradle.kts` | Root build file: registers plugins (Android, Kotlin Compose, serialization) without applying them; each module opts in. |
| `gradle.properties` | Build tuning: Gradle memory, build cache, configuration cache, AndroidX switches. |
| `gradle/libs.versions.toml` | **Version catalog**: the single place every library and plugin version is pinned. Edit here to upgrade anything. |
| `gradle/gradle-daemon-jvm.properties` | Which Java version (25) runs the Gradle daemon, with download links if missing. Generated by Gradle. |
| `gradle/wrapper/gradle-wrapper.properties` | Which Gradle version (9.9.3) `./gradlew` downloads and uses. |
| `gradle/wrapper/gradle-wrapper.jar`, `gradlew`, `gradlew.bat` | The Gradle wrapper: lets anyone build without installing Gradle. Don't edit. |
| `.gitignore` | Keeps build output, IDE files and `local.properties` (machine-specific SDK path) out of git. |
| `apk/` | Prebuilt release APKs (`kitewatch-phone-v*.apk`, `kitewatch-watch-v*.apk`) plus `SHA256SUMS`, for installing without building. Generated by `scripts/package-apks.sh`. |
| `scripts/package-apks.sh` | Builds release APKs and copies them into `apk/` with versioned names and checksums. Run before committing a new version. |
| `scripts/update-screenshots.sh` | Renders the README screenshots from sample-data previews (no device needed), crops them, and copies them to `docs/screenshots/`. |
| `docs/screenshots/*.png` | The README images. Generated; don't edit by hand. |

### `kite/`: shared library

| File | What it does |
|---|---|
| `kite/build.gradle.kts` | Library module config: compile SDK, Java 17, exposes kotlinx.serialization + coroutines to both apps. |
| `.../kite/KiteApi.kt` | **The Kite Connect client.** Builds the login URL; exchanges `request_token` → `access_token` (SHA-256 checksum); fetches `/portfolio/holdings`. One generic `call()` handles headers (`X-Kite-Version: 3`, `Authorization`), JSON decoding of Kite's `{status, data}` envelope, and errors (`KiteException`, with `isSessionExpired`). Also holds `REDIRECT_URL` and the shared `Json` config. |
| `.../kite/Models.kt` | **Data shapes.** `Holding` (one stock, with derived qty/value/P&L/day P&L), `Portfolio` (list + precomputed totals; this is also the cache format), `KiteSession` (login + `isExpired()` 6 AM IST rule), and the internal response envelopes. |
| `.../kite/SecretStore.kt` | **Encrypted storage.** `SecretStore`: AES-256-GCM over SharedPreferences with an Android Keystore key. `SessionStore`: saves/loads a `KiteSession` through it, and defines the Data Layer path/key (`/kite/session`). |
| `.../kite/Format.kt` | **Money formatting** (`Fmt`): Indian digit grouping (₹1,23,456), lakh/crore short form (₹11.23L, ₹1.05Cr), signed values with a true minus sign, percentages, and the "flat" rule (< ₹0.50 → no sign, grey). |
| `kite/src/main/res/drawable/ic_launcher_foreground.xml` | App icon artwork: two-tone green kite, white spars and tail (vector). |
| `kite/src/main/res/drawable/ic_launcher_monochrome.xml` | Single-colour kite silhouette for Android's themed icons; also used (tinted white) in the phone app's header. |
| `kite/src/main/res/mipmap-anydpi/ic_launcher.xml` | Adaptive icon definition combining background + foreground + monochrome. Used by both apps. |
| `kite/src/main/res/values/ic_launcher.xml` | Icon background colour (dark navy `#0F1720`). |

### `mobile/`: phone app

| File | What it does |
|---|---|
| `mobile/build.gradle.kts` | Phone app config: app ID `com.mukheshv.kitewatch`, minSdk 30, release shrinking (R8), Compose enabled, and one lint check disabled (false positive from Play services' old Fragment dependency). |
| `mobile/proguard-rules.pro` | Extra R8 rules; empty, since the libraries ship their own. |
| `mobile/src/main/AndroidManifest.xml` | Declares internet permission, backups off, app icon/name, light theme, and the two screens (`MainActivity`, `LoginActivity`). |
| `.../mobile/MainActivity.kt` | **Controller for the phone app.** Reads/writes credentials and session, launches login, performs the token exchange, pushes the session to the watch, tracks last sync time, shows snackbars. Holds UI state as a `PhoneState`. |
| `.../mobile/PhoneScreen.kt` | **Phone UI** (Compose): header with kite logo; *Connect your Kite app* card (key/secret fields with Show/Hide); session card (Connected / Log in for today); Watch card (last synced + Resend); *Forget API key* with confirmation dialog. Includes Studio previews. |
| `.../mobile/Theme.kt` | Phone look and feel: Kite orange, white surfaces, neutral greys (stops Material's default purple tint), bolder headings. |
| `.../mobile/LoginActivity.kt` | Full-screen WebView showing Zerodha's login page; intercepts the `127.0.0.1/kite` redirect and returns the `request_token`. |
| `mobile/src/screenshotTest/.../PhoneScreenshots.kt` | Sample-data phone screens (setup, login needed, connected) for the README. Test-only. |

### `wear/`: watch app

| File | What it does |
|---|---|
| `wear/build.gradle.kts` | Watch app config: same app ID as the phone (required for sync), minSdk 30 (Wear OS 3), R8 release, Compose for Wear OS, and `profileinstaller` (applies startup optimisation profiles at install). |
| `wear/proguard-rules.pro` | Extra R8 rules; empty. |
| `wear/src/main/AndroidManifest.xml` | Marks the app as a watch app, *not standalone* (needs the phone for login), declares the main screen and the `SessionListenerService` that wakes on `/kite/session` changes. |
| `.../wear/MainActivity.kt` | Entry point: sets up the Wear Material theme and `AppScaffold` (clock at top), wires `HoldingsRepo` state to the screen, triggers a refresh on resume. |
| `.../wear/HoldingsScreen.kt` | **Watch UI** (Compose): bezel ring, summary (session label, day P&L, day %, session blocks, total, invested, status line), holding rows, Refresh button, and the market-hours helpers. Includes a round-screen preview. |
| `.../wear/HoldingsRepo.kt` | **Watch data layer:** cache-first loading, 60 s staleness rule, session lookup (local → Data Layer fallback), holdings fetch, error → status mapping, atomic cache writes. Exposes a `StateFlow<UiState>`. |
| `.../wear/SessionListenerService.kt` | Background receiver: when the phone publishes or clears the session, saves it (encrypted) and triggers a refresh. |
| `wear/src/screenshotTest/.../WearScreenshots.kt` | Sample-data watch screens (green day, red day, pre-open, holdings) rendered to PNG for the README. Test-only; never in the APK. |

### Generated / not committed

| Path | What it is |
|---|---|
| `*/build/` | Compiled output and APKs (`*/build/outputs/apk/release/*.apk`). |
| `local.properties` | Your machine's SDK path. Created by Android Studio. |
| `.gradle/`, `.kotlin/`, `.idea/` | Build and IDE caches. |

---

## 8. Limitations & roadmap

**Current limitations**
- **Holdings only.** Intraday and F&O **positions** aren't included, so day P&L won't match Kite's if you trade those.
- **Shares bought today** show day change from yesterday's close, not from your buy price.
- **No live streaming:** data is as fresh as the last refresh (free API tier has no WebSocket ticks).
- **Manual daily login** on the phone: required by Zerodha's 2FA, and intentionally not automated.
- **Kite only:** no other brokers, by choice.

**Next up**
1. **Tile + complication:** day P&L on a swipe-over card and on the watch face, served from cache, with background refresh limited to market hours (Mon–Fri 9:15–15:30 IST, ~15–30 min interval).
2. Positions, orders, funds and GTT screens.
3. Baseline profile for even faster cold start.

**Later / optional**
- Order-fill notifications (parked).
- Live prices via the paid Kite Connect plan (₹500/month).
- Order actions through a static-IP relay server, with on-watch confirmation.

---

<sub>Kitewatch · Mukhesh Kumar Vuppugandla</sub>
