<div align="center">

# Bonbast Widget · نرخ لحظه‌ای

**Live Iranian free-market rates on your Android home screen: currencies, gold and coins from [bonbast.com](https://bonbast.com).**

[![Build](https://github.com/PaRHaM-M0/Bonbast-Widget/actions/workflows/build.yml/badge.svg)](https://github.com/PaRHaM-M0/Bonbast-Widget/actions/workflows/build.yml)
[![Latest release](https://img.shields.io/github/v/release/PaRHaM-M0/Bonbast-Widget?sort=semver&label=release)](https://github.com/PaRHaM-M0/Bonbast-Widget/releases/latest)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![No dependencies](https://img.shields.io/badge/dependencies-none-blue)
[![SemVer](https://img.shields.io/badge/versioning-SemVer-informational)](https://semver.org)

**English** · [فارسی](README.fa.md) · [Changelog](CHANGELOG.md) · [Download APK](https://github.com/PaRHaM-M0/Bonbast-Widget/releases/latest/download/BonbastWidget.apk)

</div>

---

## Features

| | |
| --- | --- |
| 🌐 **Two languages** | Persian or English (or the phone's language), chosen in the app. The widget follows it, including direction: right-to-left in Persian, left-to-right in English. In English the widget shows codes like `USD`. |
| 💱 **Up to 10 items** | Pick from everything Bonbast publishes: 28 currencies, 18K gold (gram), mithqal, ounce, Emami, Bahar Azadi, ½ and ¼ Azadi, Gerami coins and bitcoin. Reorder them in the app. |
| 📐 **Any size** | Resize freely like any system widget, from 1×1 up to the whole screen; **2×2 by default**. The layout adapts during the resize itself (see [below](#widget-sizes)). |
| 🔠 **Text size** | Small, default, large, extra large, huge. |
| ⏱ **Update interval** | 15 min, 30 min, 1 h, 2 h, 4 h, 12 h or 24 h, and every 30 s while the app is open. Tap ↻ for an instant update. |
| 🔋 **Battery friendly** | Updates only while the screen is on and never wakes the phone ([how](#how-live-updates-work)). |
| ▲▼ **Trends** | Green ▲ / red ▼ for the last change; the app also shows its size, the buy price and Bonbast's update time (Tehran). |
| 🪶 **Tiny and private** | No libraries, no ads, no trackers, no account. The APK is about 30 KB. |

## Install

1. On the phone, open **[BonbastWidget.apk](https://github.com/PaRHaM-M0/Bonbast-Widget/releases/latest/download/BonbastWidget.apk)**. The link always gives the latest release.
2. Open the downloaded file. If Android asks, allow installing apps from your browser.
3. Open **Live Rates / نرخ لحظه‌ای** and tap **Add widget to home screen**.
   Or: long-press the home screen → Widgets → *Live Rates*.

New versions install over the old one. You don't need to uninstall, and your settings are kept.

## Widget sizes

The widget is placed as **2×2** and can be resized to any size from **1×1** up. It decides at every
size what fits best, using the real font metrics:

| Size | What it shows |
| --- | --- |
| 1×1 | The first item: label above, price below; the price shrinks to fit |
| 2×1 | One or two rows without the status line |
| **2×2** | **Three rows** (flag or short name + price + trend) and the status line with ↻ |
| 4×2 | Two or three columns, so all 10 items fit |
| 4×4 and larger | All items, one column, flag + full name + exact price |

Rules, in order: show as many selected items as possible (in your order); keep prices exact and
shorten only the rows that need it (`26.4M`, Persian `۲۶٫۴م`); use the longest label that fits
(flag + name → name → short name → flag); reduce the chosen text size by at most 15%, and only if
that shows more items.

On **Android 12+**, the widget gives the launcher layouts for up to 16 sizes (its exact current size
plus a grid of breakpoints), and the launcher switches between them *during* the resize, with no
round-trip to the app. On Android 8–11 the widget is redrawn right after each resize.

## Settings

| Setting | Options | Default |
| --- | --- | --- |
| Language | Persian, English, phone language | Persian |
| Widget items | Up to 10, ordered | US dollar, Canadian dollar, 18K gold |
| Widget text size | Small, default, large, extra large, huge | Default |
| Update interval | 15 min, 30 min, 1 h, 2 h, 4 h, 12 h, 24 h | 15 min |
| Persian digits | On / off (follows the language when it changes) | On |

The app's name in the launcher follows the phone's language (Android limitation); everything inside
the app and on the widget follows the in-app language.

## How live updates work

The widget framework's own update period (`updatePeriodMillis`) wakes the phone and cannot follow
an in-app setting, so it is disabled. Instead, the app uses a repeating **non-wakeup** alarm
(`AlarmManager.ELAPSED_REALTIME`):

- While the screen is on, the widget updates at the chosen interval.
- While the screen is off, nothing runs and the phone is never woken up.
- When the screen turns on, an overdue update runs immediately.

Adding the widget, rebooting or updating the app only downloads prices when they are older than the
interval. Bonbast itself updates about every 30 seconds.

> Some phones (Xiaomi, Samsung, Huawei…) stop background work aggressively. If updates stop, turn
> off battery optimization for the app.

## Data source

Bonbast has no free public API (the official one is paid). Its home page embeds a short-lived token
(`param: "hash,salt,date"`), and the page's JavaScript posts it to `POST /json` every 30 seconds. The
app does exactly the same:

1. `GET https://www.bonbast.com/`: extract the token and keep the session cookies.
2. `POST /json` with `param=<token>` and the `X-Requested-With`, `Origin` and `Referer` headers.
3. If the response contains `reset` (token expired), get a fresh token and retry, within a time budget.
4. Cache the token for 5 minutes, so most updates are a **single** request.

Response keys (same as [SamadiPour/bonbast](https://github.com/SamadiPour/bonbast)): currencies use
`usd1`/`usd2` (sell/buy); coins `emami1`/`emami12`; single prices `gol18`, `mithqal`, `ounce`
(USD), `bitcoin` (USD). Some currencies are quoted per 10 (AMD, JPY) or 100 (IQD) units, which
the app shows in the name. Prices are in **Toman**.

> According to [reports](https://github.com/MohKardan/TallaEgg/issues/305), bonbast.com may not
> open from inside Iran without a VPN. Outside Iran it works normally.

## Build from source

Requirements: JDK 17 and the Android SDK (API 35).

```bash
./gradlew testDebugUnitTest assembleRelease
# → app/build/outputs/apk/release/app-release.apk
```

Every push and pull request is built by GitHub Actions ([`build.yml`](.github/workflows/build.yml)):
unit tests, a signed APK (downloadable from the run as an artifact), signature verification and a
test report.

### Signing key

Android only installs an update when it is signed with the **same key** as the installed version, so
this personal app's dedicated key lives in `signing/release.p12` and every build is signed the same
way. To keep a private key instead, create a PKCS12 keystore and add these repository secrets (they
take precedence; uninstall once after switching keys):

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | The keystore file, base64-encoded |
| `KEYSTORE_PASSWORD` | Keystore and key password |
| `KEY_ALIAS` | Key alias |

## Versioning and releases

The project follows [Semantic Versioning](https://semver.org): `MAJOR.MINOR.PATCH`.

| Change | Bump | Example |
| --- | --- | --- |
| Incompatible change: removed option, changed behaviour, reset settings | MAJOR | 2.4.1 → 3.0.0 |
| New feature, backwards compatible | MINOR | 2.4.1 → 2.5.0 |
| Bug fix | PATCH | 2.4.1 → 2.4.2 |

- **Single source of truth:** `VERSION_NAME` in [`gradle.properties`](gradle.properties).
- **versionCode** = `MAJOR × 10000 + MINOR × 100 + PATCH` (2.0.0 → 20000), so every release installs
  as an update.
- **Test builds** (branches and pull requests) are named `X.Y.Z-dev.<run>`, a SemVer pre-release.
- Every change is recorded in [`CHANGELOG.md`](CHANGELOG.md) ([Keep a Changelog](https://keepachangelog.com)).

**To release:** add the changes under `## [Unreleased]` → rename that heading to
`## [X.Y.Z] - YYYY-MM-DD` → set `VERSION_NAME=X.Y.Z` → merge to `main`. CI checks that the changelog
section exists, then publishes the GitHub Release **`vX.Y.Z`** with the signed APK and that section
as release notes. The download link above automatically points to it.

## Project structure

```
app/src/main/java/com/parham/bonbastwidget/
├── BonbastClient.java        Token + cookies, POST /json, retries
├── Catalog.java              Everything Bonbast publishes: keys, units, English/Persian names
├── Prices.java               Price snapshot, JSON parsing and storage (reads v1 data too)
├── PriceStore.java           Cached prices, trends, refresh status, error codes
├── Settings.java             Language, items, text size, interval, digits (+ migration)
├── Lang.java                 In-app language, independent of the system language
├── Format.java               Grouping, Persian digits, compact numbers, dollar prices
├── PriceRepository.java      Background refresh (manual / live / if-stale), redraws widgets
├── WidgetPlanner.java        Pure layout logic: rows, columns, label form, compact prices
├── WidgetRenderer.java       RemoteViews for every size (Android 12+ responsive map)
├── PriceWidgetProvider.java  Widget lifecycle, resize, refresh actions
├── UpdateScheduler.java      Non-wakeup repeating alarm
├── BootReceiver.java         Re-arms the alarm after reboot or update
└── MainActivity.java         Prices and settings screen
app/src/test/…                Unit tests (parsing, catalog, formatting, settings, layout)
```

## Credits

- [SamadiPour/bonbast](https://github.com/SamadiPour/bonbast) (MIT): request flow, catalog, test fixtures
- [Amrzas/bonbast-api](https://github.com/Amrzas/bonbast-api), [ReturnFI/Bonbast-API-Scraper](https://github.com/ReturnFI/Bonbast-API-Scraper),
  [itsamirhn/Bonbast-API](https://github.com/itsamirhn/Bonbast-API), [BaseMax/bonbast-api](https://github.com/BaseMax/bonbast-api): token and cookie handling
- Android documentation: app widgets, responsive layouts, `goAsync()`, `AlarmManager`

## Disclaimer

Prices belong to bonbast.com. This is an unofficial app for personal use, not affiliated with
Bonbast, and is provided as is, without warranty. Do not rely on it for financial decisions.
