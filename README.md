# TikTok Saver Android starter

## Open and build
1. Install Android Studio.
2. Open this project folder.
3. Allow Gradle sync.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. Install the generated debug APK on your Android phone.

Package: `com.example.tiktoksaver`

## Included
- Android share target for TikTok links, including short links.
- Local link storage grouped by date.
- Multi-select batch queue.
- Embedded WebView for TikTok short-link resolution and TikWM.
- Manual Cloudflare verification.
- Automation matching the supplied script's TikWM selectors: `#params`, `.btn-submit`, `a.btn.btn-success[href]`.
- Android DownloadManager with `username_videoID.mp4` filenames.

## Important
This is a starter implementation and has **not been compiled or tested against the live TikTok/TikWM websites**. Website markup, redirect behavior, cookies, anti-bot checks, or download headers may change and require adjustments. Cloudflare checks must be completed normally by the user; this app does not bypass them.

The current queue advances when Android DownloadManager accepts a download request, not when the transfer finishes. DownloadManager then handles transfers independently. A production version should add completion tracking, retry controls, duplicate filename handling, and explicit error states. Some download URLs may require browser-only headers or expiring tokens and may not work with DownloadManager.

Use only where permitted by the content owner and the relevant platform/site terms.
