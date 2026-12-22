# Creating and maintaining sticker packs

[Español](packs.md) · **English** · [Home](../../readme/README.en.md)

MemePulse automatically discovers content in the `packs/` directory on the `main` branch. The catalogue is public. Publishing changes requires repository write access or an accepted pull request.

## 1. Prepare files

| Asset | Format | Limit |
| --- | --- | --- |
| Sticker | Animated WebP, 512 × 512 px, preferably looping | 500,000 bytes, 10 seconds, at least 2 frames |
| Optional sound | Opus in Ogg container (`.opus`) | 256,000 bytes, 10 seconds |
| Pack icon | PNG, 96 × 96 px | 50,000 bytes |

Crop unwanted bars and headers, preserve the meme's proportions, and use transparent padding instead of a white border. If there is an opening fade, you can replace it with a normal frame while keeping the sound in sync. Adjust quality, frame rate or the effective image size within the 512 × 512 canvas to meet the size limit. Audio and WebP must share the same basename, e.g. `meme_01.webp` and `meme_01.opus`. Only distribute content you have the right to share.

## 2. Create a pack

Create a unique folder in `packs/` (1–80 letters, digits, dashes or underscores):

```text
packs/
└── assorted-memes-vol-2/
    ├── pack.json
    ├── tray.png
    ├── meme_01.webp
    ├── meme_01.opus
    ├── meme_02.webp
    └── meme_03.webp
```

Example configuration (choose an unused ID and never change it once published):

```json
{
  "schema": 1,
  "identifier": "5",
  "name": "Assorted memes · Vol. 2",
  "publisher": "MemePulse",
  "order": 5,
  "tray_image_file": "tray.png",
  "temporary": [],
  "emojis": {
    "meme_01": ["😂", "🎵"],
    "meme_02": ["😆"],
    "meme_03": ["😮"]
  }
}
```

| Field | Purpose |
| --- | --- |
| `schema` | Catalogue format version; use 1. |
| `identifier` | Unique permanent string (1–80 letters, digits, dashes or underscores). |
| `name` | Display name, max 128 characters. |
| `publisher` | Publisher name, defaults to MemePulse, max 128 characters. |
| `order` | Integer display order, lowest first. |
| `tray_image_file` | PNG icon filename. |
| `temporary` | Temporary sticker basenames, without extensions, oldest to newest. |
| `emojis` | Optional map of one to three emojis per basename; defaults to 😂. |

WhatsApp requires **3–30 active stickers** per pack. Packs with fewer than three may be previewed in MemePulse. The catalogue supports up to 100 packs and 100 MiB of active assets.

## 3. Add, replace or remove stickers

Open the existing pack folder, choose the next unused zero-padded filename, add optional matching Opus audio and update the emoji map if needed. Commit related files together. To replace a sticker, retain its basename; remove audio if it no longer applies. To remove a sticker, remove both files and matching emoji/temporary entries. Never change the pack ID; versions are calculated automatically using active content. Leave legacy fingerprint and version fields unchanged.

## 4. Temporary stickers

Add temporary stickers while a pack is being filled, and list their basenames oldest to newest, e.g. `"temporary": ["meme_02", "meme_03"]`.

| Permanent stickers | Temporaries shown (if available) |
| ---: | --- |
| 0 | 3 newest |
| 1 | 2 newest |
| 2 | Newest only |
| 3 or more | None |

As you add permanent stickers, older temporaries are deactivated. Their files remain in the repository but are not included in the active pack.

## 5. Publish

- Use GitHub's website, GitHub Desktop or Git to prepare the change.
- Maintainers can commit to `main`; other contributors should open a pull request from a fork.
- Optionally run `python3 app/tools/prepare_assets.py` from the repository root to generate and validate the offline snapshot.
- To validate media file structure as well, run `bash app/build.sh --unsigned` with the prerequisites from the [build guide](../../app/README.md) (Spanish).
- Open MemePulse, choose Settings → Catalogue → Sync now, then use **Manage pack** if WhatsApp still shows the old pack.

Sticker updates require no changes to the Android source or a new APK.
