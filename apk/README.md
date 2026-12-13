# Prebuilt APKs

Ready-to-install release builds, so you don't need Android Studio.

| File | Install on | Size |
|---|---|---|
| `kitewatch-phone-v0.1.apk` | Android phone (Android 11+) | ~2.4 MB |
| `kitewatch-watch-v0.1.apk` | Wear OS watch (Wear OS 3+) | ~2.1 MB |
| `SHA256SUMS` | Checksums to verify the files | |

**How to install:** follow [Easy setup in INSTALL.md](../INSTALL.md#-easy-setup-prebuilt-apks).

**Good to know**
- Install **both** apps from this folder. The phone and watch only connect when both come from the same source.
- The APKs contain **no keys, secrets or personal data**. You enter your own Kite Connect API key and secret in the phone app after installing.
- Verify a download (optional): `shasum -a 256 -c SHA256SUMS` (macOS/Linux) or `certutil -hashfile <file> SHA256` (Windows) and compare.
- Maintainers: refresh this folder with `./scripts/package-apks.sh` after changing the code.
