# 🍒 CherrygramNB

<p align="center">
  <img src="TMessagesProj_App/src/main/res/mipmap-xxxhdpi/ic_launcher.png" width="128" height="128" alt="CherrygramNB Logo"/>
</p>

<h3 align="center">Clean, Fast & Independent Telegram Client</h3>

<p align="center">
  <a href="https://t.me/CherrygramNB"><img src="https://img.shields.io/badge/Channel-%40CherrygramNB-blue?style=flat&logo=telegram" alt="Telegram Channel"></a>
  <a href="https://t.me/cherrygramnbchat"><img src="https://img.shields.io/badge/Chat-%40cherrygramnbchat-blue?style=flat&logo=telegram" alt="Telegram Chat"></a>
  <a href="https://ko-fi.com/pon4ikisdonut"><img src="https://img.shields.io/badge/Support-Ko--fi-ff5f5f?style=flat&logo=ko-fi" alt="Ko-fi"></a>
  <a href="https://github.com/pon4ikisdonut/CherrygramNB"><img src="https://img.shields.io/badge/Source-GitHub-black?style=flat&logo=github" alt="GitHub"></a>
</p>

---

## 📖 About

**CherrygramNB** is an independent Android client based on [Cherrygram 11.7.0](https://github.com/arsLan4k1390/Cherrygram) and **Telegram 13.4.6**.

CherrygramNB is completely decoupled from Google Play Store restrictions, removes all invasive monetization bloat, includes native developer tools, and bypasses artificial restrictions.

* **Fork Maintainer:** [@pon4ikisdonut](https://t.me/pon4ikisdonut)
* **Official Channel:** [@CherrygramNB](https://t.me/CherrygramNB)
* **Community Chat:** [@cherrygramnbchat](https://t.me/cherrygramnbchat)

---

## ⚡ Features & Enhancements

### 1. 🛠️ Developer Tools (DevTools)
* **Raw JSON Inspector:** Dedicated button in the message context menu to view raw `TLRPC.Message` JSON and fields in real time.
* **Quick Copy ID:** Display user, group, and channel IDs directly in profile headers with instant one-click copy to clipboard.
* **Bot Token Manager:** Built-in bot authorization (`TL_auth_importBotAuthorization`) allowing you to log in directly via Bot Token from `@BotFather` to test and debug bots from your phone.

### 2. 🛡️ Hardcore Filtering & Anti-Spam
* **Regex Channel Filters:** Locally filter out advertisements, cryptocurrency shills, and casino spam from your channel feed using custom regular expressions.
* **Auto-Mute Unknowns:** Automatically archive and mute private chats from non-contacts.

### 3. 🧹 De-bloat & Clean UI
* **Total Stories Removal:** Toggle to hide the top stories bar and colored rings around user avatars across dialogs and profiles.
* **No Sponsored Messages:** Completely neutralizes and removes Telegram sponsored/ad messages from channels.
* **Minimal Attachment Menu:** Option to declutter the attachment bottom sheet to only essential actions.
* **Zero Bloat:** SafeStars and SafePay mechanisms completely excised.

### 4. 🔓 Content & Restrictions Bypass
* **Copy Protection Bypass (No-Quote):** Copy text, save media, and forward messages even in channels and groups where copy protection (`noforwards`) is enforced.
* **Screenshot & Screen Recording Freedom:** Neutralizes `FLAG_SECURE` window locks.
* **Local Voice-to-Text:** Free voice message transcription using Android's on-device speech recognizer without requiring Telegram Premium.
* **Anti-Delete Messages** keeps a translucent copy of deleted messages, with a deletion indicator.
* **Local hiding** lets you cover messages, media, quotes and profiles with a spoiler, or hide a user completely on this device.

### 5. 🔒 Privacy & Security
* **Streamer Mode:** One-tap toggle that blurs/masks your phone number, username, and avatar in the drawer and settings for safe streaming and screenshot sharing.
* **Hidden Chats:** Hide sensitive dialogues with PIN/passcode access.
* **Fake Device Profile:** Spoof device model and client metadata in active sessions.
* **Anti-Tamper Protection:** Neutralized upstream anti-tamper crashes, remote kick triggers, and forced session wipes.

### 6. 🎨 Interface & Ergonomics
* **Message preview** with a scrollable iOS-style action menu and reactions on compatible phones.
* **Profile music** shows the cover, track, artist, duration and playback controls above the personal channel.
* **Community badges** are separate from Telegram verification. A purple client logo marks [developers](https://femboy.pp.ua/adm.txt) and a pink logo marks [supporters](https://femboy.pp.ua/prem.txt). The client caches both public lists locally. Developer status takes priority if an ID occurs in both.
* **Enhanced Tabs & Navigation:** Toggleable bottom navigation bar (Main Tabs) and bottom folder tabs with proper z-ordering, smooth gestures, and optional "Always show folder tabs" mode.
* **Dynamic Material You:** System wallpaper accent color harmony across icons, buttons, and switches.
* **Custom Typography:** Full support for loading external `.ttf` and `.otf` fonts.
* **Fixed Header & Nicknames:** Guaranteed proper rendering of forwarded author headers and contact nicknames without displacement glitches.

### 7. 🚀 Productivity & Updates
* **Independent In-App Updater:** Autonomous background APK updater pulling releases and betas directly from [@CherrygramNB](https://t.me/CherrygramNB) with version intelligence.
* **Smart Quote Auto-Responder:** Automatically responds to incoming live direct messages with real quote replies and smart cooldowns (never triggers on historical messages).
* **Canned Responses:** Pre-configured quick-reply snippets in the message input bar.
* **Unlimited Multi-Account:** Expanded account limit supporting up to 20 active profiles simultaneously.

---

## 🏗️ Fast Compilation Guide

### Requirements
* **OS:** Linux or Windows with **WSL2 (Ubuntu 22.04)**
* **Android SDK:** Platform 36, Build-Tools 36.0.0, NDK 27.2.12479018, CMake 3.22.1
* **Java:** OpenJDK 17

### Environment Configuration (`.env`)
Create a `.env` file in the project root:
```bash
CHERRYGRAM_KEY_PASSWORD=your_keystore_password
TELEGRAM_BOT_TOKEN=your_bot_token
TELEGRAM_CHAT_ID=-1004391377976
TG_APP_ID=your_api_id
TG_APP_HASH=your_api_hash
```

### ⚡ Accelerated Single-ABI Build (~3–5 minutes)
Building all 4 ABIs (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`) sequentially takes ~25–40 minutes.
For development or testing on modern Android phones, build **`arm64-v8a` only**:

```bash
# In WSL:
cd /mnt/e/prjects/CherrygramNB
./build_and_publish.sh beta arm64-v8a

# Or from Windows:
build_and_publish.bat beta arm64-v8a
```

### 📦 Full Universal Release Build
```bash
./build_and_publish.sh release
```

Built APKs are output to `TMessagesProj_App/build/outputs/apk/afat/release/`.

---

## 🤖 Telegram Bot Publisher

CherrygramNB includes an automated publisher (`scripts/bot_publisher.py`):
* Uses **Telethon MTProto** to bypass Telegram Bot API's 50MB file size restriction (supporting files up to 2GB).
* Automatically uploads signed APKs to [@CherrygramNB](https://t.me/CherrygramNB).
* Posts `#updateRelease` / `#updateBeta` metadata posts enabling client in-app auto-updates.

---

## 🚀 GitHub Actions CI/CD Autobuild

CherrygramNB features fully automated builds on GitHub Actions (`.github/workflows/build.yml`):
* **Automatic Triggers:** Builds on push to `main`, release tags (`v*`), and PRs.
* **Manual Dispatch:** Supports triggering builds from GitHub Actions UI with custom options (`release` / `beta`, target ABI, and Telegram publishing toggle).
* **Artifact Upload:** Built APKs are automatically uploaded to workflow artifacts. Pull requests also run unit tests for the hiding rules and badge lists before building the APK.
* **Optional Secrets:**
  * `KEYSTORE_BASE64`: Base64-encoded release keystore (`cherrygramnb.jks`). If not set, a CI test keystore is generated automatically.
  * `CHERRYGRAM_KEY_PASSWORD`: Keystore and key password.
  * `TELEGRAM_BOT_TOKEN`: Bot token for channel publishing.
  * `TELEGRAM_CHAT_ID`: Channel/chat ID (defaults to `@CherrygramNB` / `-1004391377976`).
  * `TG_APP_ID` & `TG_APP_HASH`: Telegram API credentials (defaults to built-in app credentials).

---

## License and credits

Cherrygram is licensed under the [GNU General Public License v3.0 or later](LICENSE), with [additional terms](ADDITIONAL_TERMS.md) about attribution and the use of the Cherrygram name, logos and app icons. Third-party components retain their own licenses.

* [Telegram for Android](https://github.com/DrKLO/Telegram)
* [Cherrygram by arsLan4k1390](https://github.com/arsLan4k1390/Cherrygram)
* [Catogram](https://github.com/Catogram/Catogram) and [Nekogram](https://gitlab.com/Nekogram/Nekogram)
* [exteraGram](https://github.com/exteraSquad/exteraGram) and [OwlGram](https://github.com/OwlGramDev/OwlGram)
* [Telegraher](https://github.com/nikitasius/Telegraher) and [Telegram Monet](https://github.com/c3r5b8/Telegram-Monet)
