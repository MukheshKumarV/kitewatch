# Kitewatch

**Your Zerodha Kite portfolio on your wrist.** A fast, read-only Wear OS app that shows today's P&L and your holdings at a glance, plus a small companion phone app that handles the daily Kite login.

Runs on any Wear OS 3+ watch paired with an Android phone.

---

## Screenshots

<sub>Rendered from made-up sample data, not a real portfolio. Regenerate with `./scripts/update-screenshots.sh`.</sub>

**Watch** (Galaxy Watch 8, 44 mm)

| Green day | Red day | Before market open | Holdings (scrolled) |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/watch-green-day.png" width="200"> | <img src="docs/screenshots/watch-red-day.png" width="200"> | <img src="docs/screenshots/watch-pre-open.png" width="200"> | <img src="docs/screenshots/watch-holdings.png" width="200"> |
| Ring + numbers green; 3 of 7 session blocks filled at 11:40 | Ring and day P&L red while the overall total stays green | `OPENS 9:15`, flat ₹0 in grey, no ring, empty blocks | Bezel/scroll through every stock |

**Phone**

| First run | Daily login | Connected |
|:---:|:---:|:---:|
| <img src="docs/screenshots/phone-setup.png" width="240"> | <img src="docs/screenshots/phone-login-needed.png" width="240"> | <img src="docs/screenshots/phone-connected.png" width="240"> |
| Paste API key + secret once | One tap each morning | Session valid till 6 AM, synced to watch |

---

## What it does

**On the watch**

| Screen area | What you see |
|---|---|
| Bezel ring | A thin ring around the screen edge: **green** if you're up today, **red** if down, hidden when flat. Stays fixed while you scroll. |
| Session label | `TODAY`, `TODAY · CLOSED`, `OPENS 9:15` or `LAST SESSION`, so the day figure always has context. |
| Day P&L (hero) | Today's profit/loss in large text that auto-fits the round screen, with the day % below it. |
| Session blocks | 7 small blocks, one per trading hour (9 → 3 o'clock), that fill as the market day progresses. |
| Totals | Overall P&L with % (`Total +₹1.23L · +12.30%`) and amount invested, in lakh/crore short form. |
| Freshness | `Updated 14:31`, or `Updating…`, `Offline`, `Log in on phone`. |
| Holdings list | Scroll down (or turn the bezel): each stock's symbol, day change %, quantity × last price, and P&L. |

**On the phone**

- One-time setup: paste your Kite Connect **API key** and **API secret** (stored encrypted).
- Daily: tap **Log in to Kite**, complete Zerodha's login + 2FA, and the session is sent to the watch automatically.
- Shows who's logged in, until when the session is valid, and when the watch was last synced.

**What it deliberately does *not* do (yet):** place or modify orders, stream live ticks, show charts or a watchlist. See [Roadmap](#roadmap).

---

## Why it's built this way

- **Speed over features.** Native Kotlin, Jetpack Compose for Wear OS, no third-party libraries beyond AndroidX, Google Play services and kotlinx.serialization. The watch shows the last-known data instantly from a local cache and refreshes in the background, so you never stare at a spinner.
- **Free API tier.** Uses Zerodha's free *Kite Connect Personal* plan. That plan has no streaming market data, but the holdings endpoint already includes last price and day change, which is all a glance needs.
- **Read-only by design.** No order code exists in the app. Placing orders via API also requires a registered static IP (exchange rule since April 2026), which a phone or watch can't provide.
- **Login stays on the phone.** Kite's login needs a browser and 2FA. That's not something to do on a 1.5" screen, and it's not something to automate.

---

## Getting started

⚡ **Just want to use it?** Grab the ready-made APKs from the [`apk/`](apk/) folder and follow **[Easy setup](INSTALL.md#-easy-setup-prebuilt-apks)**. No Android Studio needed, about 20 minutes.

👉 **[INSTALL.md](INSTALL.md)** covers both paths step by step, assuming no prior Android experience: Easy setup with the prebuilt APKs, or building from source with Android Studio.

👉 **[ARCHITECTURE.md](ARCHITECTURE.md)** explains how the pieces fit together, the security model, performance decisions, and what every file in the repo does.

---

## Project layout

```
kitewatch/
├── kite/      Shared library: Kite API client, data models, encrypted storage, ₹ formatting, app icon
├── mobile/    Phone app: credential setup, daily Kite login, syncs the session to the watch
├── wear/      Watch app: holdings screen, local cache, receives the session from the phone
├── apk/       Prebuilt release APKs (phone + watch) with SHA-256 checksums
├── scripts/   package-apks.sh (refresh apk/), update-screenshots.sh (refresh README images)
├── docs/      README screenshots
├── README.md, INSTALL.md, ARCHITECTURE.md
└── Gradle build files (settings.gradle.kts, build.gradle.kts, gradle/)
```

## Tech stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.4 |
| Watch UI | Compose for Wear OS (Material 3) |
| Phone UI | Jetpack Compose (Material 3), light theme with Kite orange |
| Networking | Platform `HttpURLConnection` (no OkHttp/Retrofit) |
| JSON | kotlinx.serialization (compile-time, no reflection) |
| Phone ↔ watch | Wearable Data Layer API (Google Play services) |
| Secrets at rest | AES-256-GCM with a key held in Android Keystore |
| Build | Gradle 9.9, Android Gradle Plugin 9.5, compileSdk 37.2, minSdk 30 |

---

## Roadmap

- **Next:** watch **tile** (swipe-over card) and **complication** (day P&L on the watch face), with background refresh limited to market hours.
- Positions (intraday / F&O) alongside holdings, plus orders, funds and GTT screens.
- Order-fill notifications *(parked)*.
- Later, optionally: live prices via the paid Kite Connect plan, and order actions via a static-IP relay.

---

## License

[MIT](LICENSE). Free to use, modify and share; provided as-is with no warranty.

## Disclaimer

Personal project for personal use. Not affiliated with, endorsed by, or supported by Zerodha. "Kite" and "Zerodha" are trademarks of Zerodha Broking Ltd. Figures shown are for convenience only, so always confirm in the official Kite app before acting on them. Nothing here is investment advice.

---

<sub>Kitewatch · Mukhesh Kumar Vuppugandla</sub>
