# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).
Every version listed here is published as a GitHub Release with a signed APK; see
[Versioning and releases](README.md#versioning-and-releases).

## [Unreleased]

## [2.0.0] - 2026-12-04

### Added

- **Language setting**: Persian, English, or the phone's language. It changes the whole app and the
  widget, including direction (right-to-left for Persian, left-to-right for English). In English the
  widget shows currency codes, for example `USD` instead of `دلار آمریکا`.
- **Choose up to 10 items** for the widget from everything Bonbast publishes: 28 currencies, 18K
  gold (gram), gold mithqal, gold ounce, Emami, Bahar Azadi, half, quarter and Gerami coins, and
  bitcoin. Reorder them with ▲/▼; when the widget is too small for all of them, the first ones are shown.
- **Freely resizable widget**, from 1×1 up to the whole screen, **2×2 by default**. On Android 12+
  the widget gives the launcher layouts for many sizes, so it adapts during the resize itself.
  Depending on the space it shows one to three columns, full names, short names or flags, exact or
  shortened prices (`26.4M`), and the status line only when there is room.
- **Widget text size**: small, default, large, extra large, huge.
- **Update interval** options: 15 minutes, 30 minutes, 1, 2, 4, 12 and 24 hours.
- The app screen shows a card for every selected item (sell, buy and last change) and the app version.
- Prices of every item are cached, so a newly chosen item shows its price right away.
- Widget preview in the launcher's widget picker (Android 12+); rounded corners follow the launcher.
- English is the default resource language, Persian is a full translation (`values-fa`).
- Semantic Versioning with a single source of truth (`VERSION_NAME` in `gradle.properties`);
  `versionCode` is derived from it (`MAJOR × 10000 + MINOR × 100 + PATCH`).
- CI checks that `CHANGELOG.md` has a section for the version, publishes the `vX.Y.Z` GitHub Release
  with notes from this file, and shows a test report on every run.
- Unit tests for the catalog (checked against a real Bonbast response), number formatting,
  settings migration and the widget layout planner at sizes from 1×1 to 4×4.

### Changed

- The default update interval is 15 minutes. Saved intervals of 1 and 5 minutes become 15 minutes.
- The widget framework's own 30-minute update is disabled (`updatePeriodMillis="0"`): it woke the
  phone and ignored the chosen interval. The non-wakeup alarm now handles all updates.
- Adding the widget, rebooting or updating the app downloads prices only when they are older than
  the chosen interval.
- Error messages are stored as codes and shown in the current language.
- The release download link is now `releases/latest/download/BonbastWidget.apk`, and builds are
  named `BonbastWidget-vX.Y.Z.apk`.

### Removed

- The 1-minute and 5-minute update intervals.
- The rolling `bonbast-widget-latest` release; every version now has its own release.

### Fixed

- The "updating…" status no longer stays on the widget forever if the app is killed mid-refresh.

### Upgrade notes

- Install over version 1; no uninstall needed (same signing key, higher `versionCode`).
- Your prices, interval and digit settings are kept; the widget starts with US dollar,
  Canadian dollar and 18K gold, exactly as before.

## [1.0.0] - 2026-12-04

First release (CI builds `1.0.1` to `1.0.14`, published as the rolling `bonbast-widget-latest` release).

### Added

- Home-screen widget with the US dollar, Canadian dollar and one gram of 18K gold in Toman, from
  bonbast.com, with ▲/▼ for the direction of the last change.
- App screen with sell and buy prices, refreshing every 30 seconds while open.
- Fetching that works like Bonbast's own page: token from the home page, `POST /json`, a cached
  session token and retries.
- Automatic updates every 1, 5, 15 or 30 minutes with a non-wakeup alarm; manual refresh button.
- Persian or Latin digits.
- Signed APK built by GitHub Actions.

[Unreleased]: https://github.com/PaRHaM-M0/Bonbast-Widget/compare/v2.0.0...HEAD
[2.0.0]: https://github.com/PaRHaM-M0/Bonbast-Widget/compare/e753d2e...v2.0.0
[1.0.0]: https://github.com/PaRHaM-M0/Bonbast-Widget/tree/e753d2e
