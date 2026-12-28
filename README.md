# Media Organizer

**Android alpha · 0.3.0 · Working title**  
[Changelog](CHANGELOG.md) · [Build and test](#build-and-test)

Give your camera roll two minutes. Try **Quick Draw** for a shuffled round, **Heavy Hitters** for your ten largest videos, or **On This Day** for photos and videos from past years. Keeping everything still counts as a completed review.

## Compare photos

| Quest | What it looks for | How to use it |
| --- | --- | --- |
| Lookalikes | Similar brightness patterns and colors across folders | Tap either image to enlarge it. Keep both or swap sides and queue B. |
| Déjà Vu | Equal file sizes followed by a byte comparison | Check the paths before queuing a copy. |
| Best of the Bunch | Photos in one folder taken within 30 seconds | Pick a favorite through successive matchups. Both sides stay. |

Lookalikes scans accessible, unqueued photos newest first. It compares small 8 × 8 thumbnail summaries against up to 4,096 recent unmatched samples and stops at 30 separate pairs. It skips very low contrast images. Crops, rotation and large changes in framing can hide a match. Similar layouts can also produce false matches. Check important details before queuing anything.

## Review without rushing

Swipe right to keep, left to queue, up to star or down to revisit. Use Undo to change a decision. The review screen lists every queued item before Android asks for Trash approval. Queued bytes estimate potential savings. Files in Trash can still occupy storage.

## Privacy

The app reads permitted photos and videos from primary shared storage. It has no internet permission, account, analytics or persistent media index. The comparison data stays in memory during a scan. Stars and deferred items clear when you leave the round summary. The queue clears on End or when Android stops the activity. Android manages its own permission records, thumbnail caches and approved Trash changes.

## Build and test

On Windows, install Python 3, a JDK with javac, jar, java and keytool on PATH, and Android SDK platform 35 with Build Tools 35.0.0. Set ANDROID_HOME to the SDK folder.

```powershell
python build.py
javac -d build/test Logic.java Similarity.java Test.java
java -ea -cp build/test app.nazar.media.preview.Test
```

The first build creates a local test key. Keep private.p12 and private.txt out of version control. To reuse your own signing files, set MEDIA_SIGNING_DIR to their directory. A different signing key requires a separate installation after removing the previous build.

### Device checks still needed

Use test copies on Android 11 or later. Try limited photo access, a lightly edited copy, a different photo with a similar layout and a byte-identical copy. Verify swap, Undo, cancellation of the system Trash prompt and session clearing after backgrounding. Report issues without attaching private media.
