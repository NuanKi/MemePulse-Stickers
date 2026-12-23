<div align="center">

<img src="../docs/images/memepulse.png" width="112" height="112" alt="MemePulse">

# MemePulse

**Stickers that come alive with motion and sound.**

[Español](../README.md) · **English** · [Português (Brasil)](README.pt-BR.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Italiano](README.it.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [Русский](README.ru.md) · [Українська](README.uk.md) · [Türkçe](README.tr.md) · [العربية](README.ar.md)

[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#) [![MemePulse](https://img.shields.io/badge/MemePulse-7.7-8B5CC6)](../CHANGELOG.md) [![Android APK](https://github.com/NuanKi/MemePulse-Stickers/actions/workflows/android.yml/badge.svg)](https://github.com/NuanKi/MemePulse-Stickers/actions/workflows/android.yml)

[Features](#features) · [Installation](#installation) · [Create packs](../docs/guide/packs.en.md) · [Privacy](../PRIVACY.md#english) · [Documentation](#documentation)

</div>

MemePulse is a native Android app for browsing, previewing and importing animated stickers with audio into WhatsApp and WhatsApp Business. The public catalogue is hosted on GitHub and can be updated without reinstalling the app.

## Features

| | |
| --- | --- |
| **Animation and audio** · Preview stickers with sound. | **Dynamic catalogue** · Get new content without updating the APK. |
| **Pack management** · Add and manage packs through WhatsApp's native dialog. | **Offline access** · Keep the last complete catalogue on your device. |
| **Personalization** · Adwaita-inspired UI, light/dark/system themes and eight accent colors. | **Accessibility** · Sound, motion and auto-sync settings. |
| **Automatic placeholders** · Temporary stickers hide as the pack reaches three permanent stickers. | **Privacy** · No accounts, ads or built-in analytics. |

## MemePulse Studio

Import videos and edit them locally: trim, crop, split, step through frames, repair fades, change speed, add text and edit sound. Switch between **Fit** (complete image with transparent padding) and **Fill** (crop to the square). Save private projects and sticker packs without uploading them to GitHub.

[Studio guide (ES / EN)](../docs/guide/studio.md)

## Installation

- Android 8.0 (API 26) or later.
- Up-to-date WhatsApp or WhatsApp Business for pack imports; audio playback inside WhatsApp depends on its version.
- Check [Releases](https://github.com/NuanKi/MemePulse-Stickers/releases) for signed releases when available, or follow the [build guide](../app/README.md) (Spanish). Unsigned CI artifacts cannot be installed.

> **Migration to 6.0:** The Android application ID is now `io.github.nuanki.memepulse`. Version 6.0 installs separately from 5.0. Configure preferences and reimport packs in the new app before removing the old one.

## Catalogue

The `packs/` directory contains three Dragon Ball Z collections and one assorted meme collection. Each pack has its own configuration, icon, animated images and optional audio. Changes on the `main` branch are detected automatically, and only new or modified assets are downloaded.

The **[complete pack creation and maintenance guide](../docs/guide/packs.en.md)** includes a sample `pack.json`, media requirements, temporary stickers, validation and publishing steps.

## Privacy

MemePulse does not require accounts or include advertising, analytics or built-in tracking. Preferences and catalogue files remain on the device. Updates use HTTPS and the public GitHub repository.

[Read the full privacy policy](../PRIVACY.md#english).

## Documentation

| Document | Contents |
| --- | --- |
| [Pack guide](../docs/guide/packs.en.md) | Prepare, add, replace and remove stickers; manage placeholders. |
| [Android development guide](../app/README.md) (Spanish) | Build prerequisites, tests and signing. |
| [Privacy policy](../PRIVACY.md#english) | Data, permissions, GitHub and WhatsApp integration. |
| [Changelog](../CHANGELOG.md) | Releases and migration notes. |
| [Contributing](../CONTRIBUTING.md#english) | How to submit changes and issues. |
| [GitHub Actions](https://github.com/NuanKi/MemePulse-Stickers/actions) | Automated build and test results. |

## Build from source

Install JDK 17 or 21, Python 3, Android SDK Platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` or `ANDROID_SDK_ROOT`, then run:

```bash
git clone https://github.com/NuanKi/MemePulse-Stickers.git
cd MemePulse-Stickers
bash app/build.sh --unsigned
```

The script builds the offline catalogue, runs tests and creates an unsigned APK. Follow the [build and signing guide](../app/README.md) (Spanish) to produce an installable APK. The private signing key is not stored in this repository.

## Contributions

See [CONTRIBUTING.md](../CONTRIBUTING.md#english) or open a [GitHub issue](https://github.com/NuanKi/MemePulse-Stickers/issues). Third-party media remains subject to its respective owners' rights.

The app UI is available in **Spanish (default) and English**, selectable in Settings → Language. Other languages are documentation translations.
