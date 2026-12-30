# Media Organizer

![Android 11+](https://img.shields.io/badge/Android-11%2B-176B68) [![Latest release including prereleases](https://img.shields.io/github/v/release/MagiNazar/media-organizer?include_prereleases&sort=date&color=385A85)](https://github.com/MagiNazar/media-organizer/releases) [![Android preview workflow](https://github.com/MagiNazar/media-organizer/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/MagiNazar/media-organizer/actions/workflows/android.yml)

**Android alpha · 0.8.0 · Working title**  
[Changelog](CHANGELOG.md) · [Build and test](#build-and-test)

Give your camera roll two minutes. Try **Quick Draw** for a shuffled round, **Heavy Hitters** for your ten largest videos, or **On This Day** for photos and videos from past years. Keeping everything still counts as a completed review.

## Compare photos

| Quest | What it looks for | How to use it |
| --- | --- | --- |
| Lookalikes | Similar brightness patterns and colors across folders | Compare the pair, then keep both, discard A, B or both, or decide later. Swap exchanges A and B. Undo reverses one pair decision. |
| Déjà Vu | Equal file sizes followed by a byte comparison | Check the paths before queuing a copy. |
| Best of the Bunch | Photos in one folder taken within 30 seconds | Pick a favorite through successive matchups. Both sides stay. |

Lookalikes scans accessible, unqueued photos newest first. It compares small 8 × 8 thumbnail summaries against up to 4,096 recent unmatched samples and stops at 30 separate pairs. It skips very low contrast images. Crops, rotation and large changes in framing can hide a match. Similar layouts can also produce false matches. Check important details before queuing anything.

## First session

Start **First Steps** before granting access. Read how Keep works, then tap **Start practice**. Follow the arrows above the action labels or tap a button to sort three illustrated samples. Try Undo, then tap a thumbnail to enlarge it in practice review. Uncheck any choice to skip it. Finish practice to try a suggested quest, browse all quests or choose **Not now**. No round starts automatically. The free-space meter shows the Android data volume in decimal GB. It turns amber below 20% free and red below 10%. Give the app access to a few disposable copies for real device tests.

- **Library** — Tap a photo to zoom, swipe to browse, or hold a tile to select several files. Open Actions to choose a destination, protect an item or queue it for disposal. A selection by itself never requests Trash.
- **Quests** — In ordinary rounds, swipe right for Keep, left for Discard, up for Favorite and down for Later. In Sort It Out, tap a direction and choose a folder. For example, assign Right to Trips and Up to Family. Other directions start on Later and leave photos in place. Confirm queued moves in Review.
- **Review** — Tap End or Review, expand categories, edit individual decisions or uncheck changes. Confirm only the choices you want. Unchecked items drop out at the end. Android can request separate approvals. Canceling one category does not reverse other approved actions.
- **Settings** — Choose system, light, dark or AMOLED colors, list or grid, thumbnail size, swipe sensitivity, handedness, haptics and quest sounds.

## Playback and comparison

Tap a video to play or pause. The centered buttons jump 10 or 30 seconds in either direction. Double-tapping the left or right half still skips ten seconds. Hold during playback for temporary 2× speed. Rotate to landscape for fullscreen and back to portrait for regular controls. With rotation locked, use Full. Tap once to reveal hidden controls.

### Save an edited copy

Open a single image and choose **Crop**. Drag the corners to resize or drag inside to move the selection. Save copy creates a static PNG in Pictures/Media Organizer. The crop is decoded from the source with a 12 MP and 4,096-pixel output limit. Animation and original metadata are not preserved.

For video, seek to a starting point and choose **Trim**. Adjust the upper slider for the start and the lower one for the end. Preview the selection, then check the actual times in the save dialog. This mode copies encoded samples into Movies/Media Organizer as MP4. The start snaps forward to a video keyframe. The final boundary depends on encoded sample timing. Only the first video and audio tracks are included. Some formats cannot be remuxed. Check exports before sharing or deleting originals.

Both editors save immediately after confirmation, outside the review queue. Originals remain unchanged. New copies take extra space and may require reopening the app to appear.

Tap **Compare** to open Overlay Comparison. Drag the divider or slider to reveal A on the left and B on the right. In **Split View**, pinch to zoom and pan both images together. Each filename has its own Info button. **Hide details** toggles original dimensions, megapixels and file size. Higher resolution means more pixels. Enable Appearance and controls in Settings to remember this choice. Initial previews cap large decodes at 4,096 pixels per side and 12 megapixels for single images or 6 megapixels per photo in comparisons. On a reduced single photo, tap **Full detail** to inspect the visible region at original resolution. Drag to pan, pinch to magnify, then tap **Back to preview**. This does not change crop export limits.

## Privacy and changes

Finishing First Steps or tapping × saves one local flag to hide the prompt. Replay it from Settings. Practice choices are never saved. Saving Keep IDs, folder shortcuts and controls is off by default. The app has no internet permission, account, telemetry or persistent thumbnail index. Local memory is optional. The three settings independently save confirmed Keep IDs, controls and appearance, or pinned folders and up to five recent Move or Copy destinations in private app preferences. Switching them off clears those saved values. Android manages its permission records, media index and caches.

Return from Recents to resume the in-memory session. Screen previews are protected. Finishing, renewing media access, or Android reclaiming the process can clear pending choices. One choice per file is supported. Review lets you approve whole categories or inspect 25 entries per page. Android approvals are requested in batches of up to 100 per action. Clear a pending protection before discarding. Protected files can appear in comparisons. Existing Android favorites are protected and must be unfavorited separately in a compatible gallery. Approved favorites use Android’s media flag. Gallery providers may differ.

Moves and copies target compatible folders on primary shared storage under Pictures, Movies or DCIM. Use **Create folder** beside All folders to prepare a destination before selecting files. It is pinned in compatible Move and Copy menus for the session. If the device blocks empty folders, add a destination to try on the first transfer. Gallery apps may hide empty folders. Known name conflicts are skipped. Limited access can hide existing files, and the provider may rename or reject conflicts. Review results in your gallery. Trash may still occupy storage. Forgetting decisions never reverses gallery changes.

## Engineering highlights

- **Finding lookalikes on the phone.** [Similarity.java](Similarity.java) compares brightness patterns and colors from 8 × 8 thumbnails. A rolling window of 4,096 candidates bounds memory use, so photos far apart in the scan can miss each other.
- **Inspecting large photos.** [The viewer](Viewer.java) starts with a scaled preview. Full detail reads the visible region at original resolution as you pan. [The editor](MediaEdit.java) writes crops and clips to separate files.
- **Continuous integration and delivery (CI/CD).** [GitHub Actions](.github/workflows/android.yml) builds the APK and runs [UI tests](viewer_test.py) on an Android 15 emulator with generated media. The tests reopen a photo after an app switch and decode exported images and videos. Designated builds publish the tested APK to GitHub Releases only after those checks pass.

I use AI assistants for implementation, debugging and documentation. I test trial builds on my phone and use those results to guide changes and add regression tests.

## Build and test

The [Android preview workflow](https://github.com/MagiNazar/media-organizer/actions/workflows/android.yml) targets a separate Media Organizer Trial package. Download trial APKs from [GitHub Releases](https://github.com/MagiNazar/media-organizer/releases) without signing in or extracting a ZIP. To publish a new version, start the main branch commit message with `Release trial v` or select **Publish the tested APK** when running the workflow on main. Only builds that pass the emulator checks can publish. Regular CI artifacts expire after 14 days. Each run generates a fresh key, so you may need to remove an earlier **Trial** before installing another. The regular app can stay installed. Both apps can modify the same media with permission.

For the regular app on Windows, install Python 3, a JDK with javac, jar, java and keytool on PATH, and Android SDK platform 35 with Build Tools 35.0.0. Set ANDROID_HOME to the SDK folder.

```powershell
python build.py
javac -d build/test Logic.java Decisions.java Similarity.java Test.java
java -ea -cp build/test app.nazar.media.preview.Test
```

The first build creates a local test key. Keep private.p12 and private.txt out of version control. To reuse your own signing files, set MEDIA_SIGNING_DIR to their directory. A different signing key requires a separate installation after removing the previous build.

### Device checks still needed

Use test copies on Android 11 or later. Try limited photo access, a lightly edited copy, a different photo with a similar layout and a byte-identical copy. Verify swap, Undo, cancellation of the system Trash prompt and session continuity across app switches. Report issues without attaching private media.
