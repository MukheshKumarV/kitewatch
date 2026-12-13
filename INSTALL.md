# Installing Kitewatch

This guide assumes **no prior Android development experience**. Each step says what you're doing and why.

> **Before you start:** every install needs **your own** Zerodha account and **your own** Kite Connect developer app. There's no shared key and no server.

## Choose your path

| | ⚡ **Easy setup** (recommended) | 🛠 **Build from source** |
|---|---|---|
| **What** | Install the ready-made APKs from the [`apk/`](apk/) folder | Build the apps yourself with Android Studio |
| **Needs** | Phone + watch; a computer only for the watch step (or a helper app) | Computer with ~15 GB free, Android Studio |
| **Time** | ~20 minutes | ~1–1.5 hours the first time |
| **Go to** | [Easy setup](#-easy-setup-prebuilt-apks) | [Step 1](#step-1-create-your-kite-connect-app-free) onwards |

---

## ⚡ Easy setup (prebuilt APKs)

The [`apk/`](apk/) folder has both apps ready to install:

| File | Install on |
|---|---|
| `kitewatch-phone-v<version>.apk` | Your Android phone |
| `kitewatch-watch-v<version>.apk` | Your Wear OS watch |
| `SHA256SUMS` | Optional: checksums to verify the downloads weren't corrupted |

### E1. Create your Kite Connect app

Do **[Step 1](#step-1-create-your-kite-connect-app-free)** below (5 minutes), then come back. You need the API key and secret.

### E2. Install the phone app

1. On your **phone**, open this repository on GitHub in the browser (sign in if it's private) → `apk/` → tap `kitewatch-phone-v….apk` → **Download** (the "View raw" / download button).
2. Open the downloaded file (from the notification or the **Files** app).
3. Android asks to allow installs from this source: tap **Settings** → turn on **Allow from this source** → go back.
4. Tap **Install**. If Google Play Protect warns about an unknown app, tap **More details → Install anyway**. It's flagged only because it isn't from the Play Store.
5. **Kitewatch** appears in your app drawer.

### E3. Install the watch app

Watches have no browser or file manager, so the APK has to be "pushed" to the watch. Pick **one** way:

**Way A: from a computer, with only the small `adb` tool (no Android Studio)**

1. Download **SDK Platform-Tools** (~10 MB) for your OS from https://developer.android.com/tools/releases/platform-tools and unzip it. Inside is the `adb` program.
2. Download `kitewatch-watch-v….apk` from the `apk/` folder onto the computer.
3. On the watch: turn on **Developer options**, connect to the **same Wi-Fi** as the computer, enable **Wireless debugging**, then **Pair new device**. These are [Steps 6a–6d](#step-6-install-on-your-watch); use `./adb` from inside the unzipped `platform-tools` folder (Windows: `adb.exe`).
4. Install:

   ```bash
   ./adb -s <watch-ip:port> install kitewatch-watch-v0.1.apk
   ```

5. Turn **Wireless debugging** off again on the watch.

**Way B: from the phone, with a helper app (no computer at all)**

Apps on the Play Store such as **"Wear Installer 2"** or **"Bugjaeger"** can push an APK from your phone to your watch over Wi-Fi. They're third-party apps, not part of this project, so use them at your own discretion. The general flow:

1. On the watch: enable **Developer options → ADB debugging → Wireless debugging** (watch on the same Wi-Fi as the phone).
2. In the helper app, enter the watch's IP address/port (and the pairing code if asked).
3. Choose the downloaded `kitewatch-watch-v….apk` and install.
4. Turn **Wireless debugging** off on the watch afterwards.

### E4. First run

Continue with **[Step 8: First run](#step-8-first-run)** (paste key + secret, log in, open **Kite** on the watch).

> **Important:** the phone and watch apps only talk to each other when both come from the **same source** (same signing key). Install **both** from the `apk/` folder, or **both** from your own build, never one of each. If you switch later, uninstall both apps first.

---

# 🛠 Build from source

The rest of this guide builds the apps yourself. Skip it if you used Easy setup (except Step 1 and Step 8).

## What you need

| Item | Details |
|---|---|
| **Zerodha account** | An active trading account with Kite login + 2FA (TOTP) set up. |
| **Android phone** | Android 11 or newer. |
| **Wear OS watch** | Wear OS 3 or newer (Galaxy Watch 4 and later, Pixel Watch, etc.), already paired with that phone through the Galaxy Wearable / Pixel Watch app. |
| **Computer** | macOS, Windows or Linux with ~15 GB free disk space. Steps below show macOS; Windows/Linux differences are noted. |
| **Same Wi-Fi** | The computer and the watch must be on the same Wi-Fi network for installing on the watch. |
| **USB cable** | To connect the phone to the computer. |

---

## Step 1: Create your Kite Connect app (free)

Zerodha requires every API user to register an "app". This gives you an **API key** (public identifier) and **API secret** (password for your app).

1. Go to **https://developers.kite.trade/signup** and create a developer account (email + verification). This is separate from your trading login.
2. Log in and click **Create new app**.
3. Fill the form:

   | Field | Value |
   |---|---|
   | **Type** | **Personal** (free). *Not* "Connect", which is the paid market-data plan. |
   | **App name** | Anything, e.g. `kitewatch` |
   | **Zerodha Client ID** | Your Kite user ID (e.g. `AB1234`) |
   | **Redirect URL** | `http://127.0.0.1/kite` (exactly this; the phone app listens for it) |
   | **Postback URL** | Leave **blank** |
   | **IP Whitelist** | Leave **blank** (only needed for placing orders, which this app never does) |
   | **Description** | Anything |

4. Save. The app page now shows your **API key** and **API secret**.

> 🔒 Treat the API secret like a password. Don't paste it into chats, emails, code or git. You'll paste it into the phone app once, in Step 8.

---

## Step 2: Install Android Studio

Android Studio is Google's official tool for building Android apps. It bundles everything needed: the Java runtime, the Android SDK, and the device tools.

1. Download from **https://developer.android.com/studio**.
   - Mac with Apple chip (M1/M2/M3/M4): choose **Mac (Apple chip)**. Intel Mac: **Mac (Intel)**.
   - Windows: the `.exe` installer. Linux: the `.tar.gz`.
2. Install it:
   - **macOS:** open the `.dmg`, drag **Android Studio** into **Applications**, then open it (click **Open** if macOS warns it's from the internet).
   - **Windows:** run the installer with default options.
3. In the first-run wizard choose **Standard** setup, accept the licences, and let it download components (2–4 GB).

### 2a. Install the required SDK platform

The project compiles against **Android API 37.2**, which isn't installed by default.

1. On Android Studio's welcome screen: **More Actions → SDK Manager**.
2. **SDK Platforms** tab → tick **Show Package Details** (bottom right) → under the newest Android version tick **Android SDK Platform 37.2**.
3. **SDK Tools** tab → make sure **Android SDK Build-Tools**, **Android SDK Platform-Tools** and **Android Emulator** are ticked.
4. Click **Apply** and wait for the download.

### 2b. Make the command-line tools available

The guide uses a few terminal commands (`adb`, `./gradlew`). This step makes them work from any terminal window.

**macOS** (zsh): open **Terminal** and paste:

```bash
cat >> ~/.zshrc <<'EOF'
export ANDROID_HOME="$HOME/Library/Android/sdk"
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH:$ANDROID_HOME/platform-tools"
EOF
source ~/.zshrc
adb version && java -version
```

Both commands should print a version. If they do, you're set.

**Windows** (PowerShell, one-time):

```powershell
setx ANDROID_HOME "$env:LOCALAPPDATA\Android\Sdk"
setx JAVA_HOME "C:\Program Files\Android\Android Studio\jbr"
setx PATH "$env:PATH;$env:LOCALAPPDATA\Android\Sdk\platform-tools"
```

Close and reopen PowerShell, then run `adb version`.

---

## Step 3: Get the code

```bash
git clone https://github.com/<owner>/kitewatch.git
cd kitewatch
```

No git? On the GitHub page use **Code → Download ZIP** and unzip it. (The repository is private; you need access from the owner.)

---

## Step 4: Build the apps

You'll produce two install files (APKs): one for the phone, one for the watch.

### Option A: Terminal (simplest)

From the `kitewatch` folder:

```bash
./gradlew assembleRelease
```

(Windows: `gradlew.bat assembleRelease`)

The first build downloads Gradle and libraries and takes 3–10 minutes. Later builds take seconds. When it prints **BUILD SUCCESSFUL**, the APKs are at:

```
mobile/build/outputs/apk/release/mobile-release.apk   ← phone
wear/build/outputs/apk/release/wear-release.apk       ← watch
```

### Option B: Android Studio

1. **File → Open** → select the `kitewatch` folder → **Trust project**.
2. Wait for the "Gradle sync" progress bar at the bottom to finish. If Studio offers to **upgrade the Android Gradle Plugin**, choose **don't upgrade/remind later**; versions are pinned on purpose.
3. **Build → Generate App Bundles or APKs → Generate APKs**. Studio builds *debug* versions, which are 2–5× slower on the watch. For daily use, prefer Option A's release build.

> **Why "release"?** Release builds are optimised and shrunk (≈2 MB on the watch). They're signed with your computer's local debug key, which is fine for personal sideloading. Always build phone and watch APKs **on the same computer**: the two apps only talk to each other if they're signed with the same key.

---

## Step 5: Install on your phone

### 5a. Turn on Developer options + USB debugging (one time)

1. Phone **Settings → About phone** → tap **Build number** 7 times (enter your PIN if asked). You'll see "You are now a developer".
   - On OnePlus/Oppo: *Settings → About device → Version → Build number*. On Samsung: *Settings → About phone → Software information → Build number*.
2. **Settings → System → Developer options** → turn on **USB debugging**.

### 5b. Install

1. Connect the phone with the USB cable. On the phone, tap **Allow** on the "Allow USB debugging?" prompt (tick "Always allow from this computer").
2. In the terminal:

   ```bash
   adb devices
   ```

   Your phone should be listed with the word `device`. If it says `unauthorized`, check the phone for the prompt.
3. Install:

   ```bash
   adb install -r mobile/build/outputs/apk/release/mobile-release.apk
   ```

   `Success` means done. You'll find **Kitewatch** in your app drawer.

---

## Step 6: Install on your watch

Watches don't have USB data, so we connect over Wi-Fi.

### 6a. Turn on Developer options (one time)

Watch **Settings → About watch → Software information** → tap **Software version** 5 times until "Developer mode turned on" appears.

(Other watches: look under *Settings → System → About* for **Build number** or **Software version** and tap it 7 times.)

### 6b. Connect the watch to Wi-Fi

**Settings → Connections → Wi-Fi** → join the **same network as your computer**. Watches drop Wi-Fi when the phone is nearby via Bluetooth. If the watch keeps falling off Wi-Fi, temporarily turn off Bluetooth on the phone.

### 6c. Turn on wireless debugging

**Settings → Developer options** → turn on **ADB debugging**, then **Wireless debugging**. The Wireless debugging screen shows an address like `192.168.1.42:41235`. This is the **connect address**.

### 6d. Pair the computer with the watch (one time)

1. On the watch, in Wireless debugging, tap **Pair new device**. It shows a **6-digit code** and a **pairing address** (different port from 6c).
2. On the computer:

   ```bash
   adb pair 192.168.1.42:37099        # use the PAIRING address; type the 6-digit code when asked
   adb connect 192.168.1.42:41235     # use the CONNECT address from 6c
   adb devices                        # the watch should now be listed
   ```

### 6e. Install

With both phone and watch connected, `adb` needs to know which device you mean, so pass `-s` with the watch's address:

```bash
adb -s 192.168.1.42:41235 install -r wear/build/outputs/apk/release/wear-release.apk
```

`Success` → the app appears as **Kite** in the watch's app list.

---

## Step 7: Turn debugging off again

The apps keep working without it.

- **Watch:** turn off **Wireless debugging**. It noticeably drains the battery.
- **Phone:** turn off **USB debugging**. Some banking/UPI apps refuse to open while it's on.

To install updates later, turn them back on. The watch remembers the pairing; you only need `adb connect` with the new port (it changes each time), not `adb pair` again.

---

## Step 8: First run

1. Open **Kitewatch** on the phone.
2. **Paste** (don't type) your **API key** and **API secret** from Step 1, then tap **Save**.
   - Easiest: open developers.kite.trade in the phone's browser, long-press to copy each value.
   - Typing a 32-character secret by hand almost always causes an "invalid checksum" error.
3. Tap **Log in to Kite**. Zerodha's normal login page opens: enter your user ID, password and 2FA code.
4. You're returned to Kitewatch showing **● Connected** and **Synced to watch**.
5. Open **Kite** on the watch. Your day P&L and holdings appear within a few seconds.

---

## Daily use

- **Zerodha ends every API session at 6:00 AM each day.** Each morning, open Kitewatch on the phone and tap **Log in to Kite**. The new session goes to the watch automatically.
- If the watch says **"Session expired · log in on phone"**, that's this: log in on the phone.
- The watch refreshes when you open the app (if data is over a minute old) or when you tap **Refresh** at the bottom of the list.

---

## Updating to a new version

```bash
git pull
./gradlew assembleRelease
adb install -r mobile/build/outputs/apk/release/mobile-release.apk
adb -s <watch-address> install -r wear/build/outputs/apk/release/wear-release.apk
```

`-r` replaces the app and keeps your saved key and login.

---

## Troubleshooting

| Symptom | Cause → Fix |
|---|---|
| **"Login failed: Invalid checksum"** on the phone | The saved API secret is wrong (typo, truncated, or regenerated since). Tap **Forget API key & log out**, then paste key + secret again. |
| Watch shows **"Log in on phone"** after logging in | The watch didn't receive the session. On the phone tap **Resend** in the Watch card. Make sure the watch is connected to the phone (Galaxy Wearable app). |
| Watch shows **"Offline"** | The watch has no internet path. Check Bluetooth to the phone, or Wi-Fi/LTE on the watch. |
| Phone says **"App not installed"** | An app with the same ID but a different signature is already installed (e.g. your own build). Uninstall the existing **Kitewatch** first. |
| `adb devices` shows `unauthorized` | Accept the "Allow USB debugging?" prompt on the phone. Unplug/replug if it doesn't appear. |
| `adb pair` times out | Watch isn't on Wi-Fi, or the network blocks device-to-device traffic (common on office/guest Wi-Fi). Use a phone hotspot that both the computer and watch join. |
| `adb connect` fails after it worked before | The connect port changes whenever wireless debugging restarts. Read the current one from the watch. |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | The installed app came from a different source (the `apk/` folder vs your own build, or another computer), so the signing key differs. Uninstall first (`adb uninstall com.mukheshv.kitewatch`, add `-s <device>` as needed), then install. You'll need to log in again. |
| Phone ↔ watch never sync | Both APKs must come from the **same build machine** (same signing key) and have the same app ID. Rebuild both on one computer and reinstall both. |
| Build: `Failed to find Platform SDK ... 37.2` | Redo Step 2a. |
| Build: timeout downloading `gradle-9.9.3-bin.zip` | Common on corporate networks that block Java from GitHub. Download the zip in a browser from `https://services.gradle.org/distributions/gradle-9.9.3-bin.zip`, then in `gradle/wrapper/gradle-wrapper.properties` set `distributionUrl=file\:/full/path/to/gradle-9.9.3-bin.zip` (don't commit that change). |
| Android Studio shows red errors but the terminal build works | **File → Sync Project with Gradle Files**; if still red, **File → Invalidate Caches → Invalidate and Restart**. |
| Kite login page is blank or loops | Check the Redirect URL in your Kite developer app is exactly `http://127.0.0.1/kite`. |

---

## Uninstalling

- Phone: long-press **Kitewatch** → Uninstall. Watch: long-press **Kite** → Uninstall.
- Optionally delete the app at developers.kite.trade to revoke its key and secret.
