<div align="center">

# 📁 Files — Android File Manager

**A powerful, beautiful, and feature-rich file manager for Android built entirely with Jetpack Compose & Material 3.**

![Android](https://img.shields.io/badge/Android-API%2024%2B-brightgreen?logo=android)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-blueviolet?logo=kotlin)
![Material 3](https://img.shields.io/badge/Material%203-Design-blue?logo=materialdesign)
![Media3](https://img.shields.io/badge/Media3-ExoPlayer-orange?logo=google)

</div>

---

## ✨ What Makes This App Stand Out

A fully native Android file manager that goes beyond just listing files. It combines a polished file explorer with a dedicated gallery, SMB/LAN browser, media and music players, PDF viewer, app manager, Hybrid Planner, and Countdown Calendar — all in one project built with modern Android development practices.

---

## 📂 File Explorer

- 🗂️ **Full folder navigation** — tap any folder to enter, swipe back or tap the back arrow to go up
- 🍞 **Scrollable breadcrumb bar** — always shows your current path from root; tap any segment to jump directly; `/storage/emulated/0` collapses to "Internal Storage"
- 🔍 **Inline folder search** — search within the current folder in real time via the 🔍 icon in the top bar
- 👁️ **Show / hide hidden files** — toggle visibility of dot-prefixed files and folders; hidden items render at 50% opacity so they're clearly distinguishable
- 📄 **Full filenames with extensions** — up to 2-line wrap so nothing gets truncated
- 📊 **File metadata** — file size, last modified date; folders show item count and direct-file sizes
- 🎞️ **Video playback progress** — video files show a thin progress bar + percentage under the filename so you know where you left off at a glance; shows 100% for completed videos
- ⭐ **Favorite star badge** — starred files display a gold star badge right in the file list
- 🔢 **Paginated loading** — loads 200 items initially, then 150 more per chunk; more items load automatically as you scroll down
- 🔄 **Pull-to-refresh** — pull down anywhere in a folder to reload its contents instantly
- 🧩 **List / Grid view switcher** — quickly toggle between compact list view and visual grid view from the explorer menus
- 🔃 **File sorting** — ⋮ menu → **Sort by Name / Date Modified / Date Created / Size / Type**; tap the same option again to toggle ascending ↑ / descending ↓ order; current direction shown with an arrow indicator
- 📄 **PDF reading progress** — PDF files show an inline reading-progress percentage (e.g. `43%`) in the file list, updated every time you return from the viewer; shows 100% when the last page is reached
- 🎵 **Quick music access** — ▶ button in the top bar reopens the last-played track in the music player without browsing to it manually
- ⬅️ **Double-back to exit** — pressing back from the root folder shows *"Press back again to exit"*; a second press within 2 seconds closes the app

### 🗃️ File Operations

- ✂️ **Cut / Copy / Paste** — long-press or use multi-select; a floating "Paste here" button appears in the destination folder
- ❌ **Cancel clipboard** — a ✕ FAB appears alongside the Paste button to discard the clipboard without pasting
- ✏️ **Rename** — inline rename dialog for any file or folder
- 🗑️ **Move to Recycle Bin** — safe deletion with confirmation; deleted items can always be restored
- 📤 **Share** — share any file or a batch selection to any installed app
- 📁 **Create new folder** — tap ＋ in the top bar → New Folder → name it → done
- 📝 **Create new file** — tap ＋ → New File → type a filename with extension → creates an empty file
- 🗜️ **Zip** — multi-select files/folders → Zip → name your archive → creates a `.zip`
- 📦 **Unzip** — long-press any `.zip` file → "Unzip here" → extracts contents to the same folder
- ⏳ **Unzip progress UI** — extraction shows live progress so long unzip tasks stay visible and reliable
- 🔍 **ZIP Viewer** — tap any `.zip` file to browse its contents in-app without extracting; breadcrumb bar lets you navigate nested folders inside the archive; back button climbs back up through ZIP directories

### 🔎 Global Search

- 🌐 **Search All Files** — tap **⋮ → Search All Files** from any folder or collection to open the global search screen
- ⚡ **Instant results as you type** — starts searching after 2 characters; previous searches are cancelled immediately so results always reflect your latest query
- 🗂️ **Recursive deep search** — walks the entire internal storage tree, returning up to 300 matches across all folders and sub-folders
- 🙈 **Hidden files skipped** — dot-prefixed files and folders are excluded automatically
- 📄 **Rich result cards** — each result shows thumbnail, file name, parent folder path (relative to Internal Storage), file size, and last-modified date
- 📁 **Folder navigation** — tapping a folder result opens the file explorer navigated directly into that folder
- 🖼️ **File opening** — tapping a file result opens it exactly like in the regular explorer: images/videos open in the swipeable media viewer loading all same-type siblings from that folder; audio opens the music player; PDF opens the PDF viewer
- 🔄 **Clear button** — the ✕ icon clears the query instantly and resets results

### ✅ Multi-Select & Batch Operations

- Long-press any item to enter selection mode
- Tap additional items to add them to the selection
- "Select All" toggle from the top bar
- Batch **Cut**, **Copy**, **Zip**, **Delete**, and **Share** from the bottom action bar
- Press back to exit selection mode and clear the clipboard

---

## 🗄️ Collections & Navigation Drawer

The hamburger menu (≡) gives you quick access to organized views of your device:

- 💾 **Internal Storage** — browse the full file system with a live storage usage bar (used / total / %)
- 🌐 **LAN / SMB Connections** — add multiple laptop/PC SMB profiles from the drawer (below Internal Storage), scan nearby devices on the same Wi-Fi, and connect using Guest (`Guest` username for Windows compatibility) or username/password authentication (SMB2/SMB3); share enumeration errors surface clearly when no default share is set
- 🖼️ **Gallery** — dedicated folder-based media gallery with sorting, hidden folders, and Recycle Bin support
- 🎵 **Music** — hierarchical folder-first browser; shows sub-folders (with song count) and audio files inside each folder; tap a folder to drill down; opens the music player when you tap a track
- 🖼️ **Images** — all image files across the device
- 🎬 **Videos** — all video files across the device
- 📷 **Images & Videos** — combined gallery view
- 📄 **PDF** — all PDF documents
- 🤖 **Applications** — installed app browser
- 🗑️ **Recycle Bin** — view and manage deleted items
- ⏳ **Background Operations** — track ongoing, completed, and failed file, gallery, and SMB operations
- ⭐ **Favorites** — your bookmarked files
- 📅 **Hybrid Planner** — Supabase-backed home/office schedule planner
- ⚙️ **Settings**

---

## 🖼️ Smart Thumbnails

- 🖼️ **Images** — actual image previews loaded via Coil
- 🎬 **Videos** — real video frame thumbnails extracted from video files
- 🎵 **Audio** — music note icon with an orange tint
- 📄 **PDF** — dedicated PDF icon
- 📦 **APK** — Android robot icon
- 🏷️ **All other file types** — colored rounded badge showing the file extension in UPPERCASE (e.g., `DOCX`, `XLSX`, `ZIP`)

---

## 🎬 Media Viewer

- 📖 **Swipeable media viewer** — horizontal pager to swipe through all media in a folder
- 🖼️ **Images** — full-resolution display via Coil
- 🎬 **Videos** — ExoPlayer-based inline video playback with full controls
- 🎵 **Audio** — in-pager audio playback with controls (part of a mixed-media folder)
- 🔁 **Type-isolated swiping** — images and videos swipe together in a loop; audio files stay in their own group
- 👆 **Immersive mode** — tap anywhere on screen to toggle the top bar and system bars; animated slide/fade transitions
- 🔢 **Track counter** — shows current position and total count (e.g., "3 / 12")
- 🖼️ **Image slideshow mode** — auto-advance images for hands-free browsing
- ⋮ **Image quick actions menu** — additional image-viewer actions available from the top-bar menu
- 🖼️ **Set as wallpaper** — choose **Home screen**, **Lock screen**, or **Both**, with an EXIF-aware interactive crop and preview dialog before applying

---

## 🖼️ Gallery

A dedicated folder-based media gallery accessible from the navigation drawer:

- 🗂️ **Folder view & media grid** — browse device image/video folders loaded via MediaStore and drill into each folder's media grid
- 🔃 **Per-folder sorting** — sort each folder by **Date created**, **Date modified**, **Name**, **Size**, or **Type** with ascending/descending toggle; the Media Viewer preserves your Gallery sort order when swiping
- 🙈 **Hide / unhide folders** — long-press or multi-select folders to hide them from the main Gallery view and restore them anytime
- 🗑️ **Batch delete to Recycle Bin** — multi-select folders or individual media files and move them safely to the Recycle Bin with live progress tracked in Background Operations

---

## 🎥 Video Player

- 🔆 **Brightness gesture** — swipe up/down on the **left** half of the screen to adjust screen brightness, with a vertical side HUD bar
- 🔊 **Volume gesture** — swipe up/down on the **right** half to adjust media volume, with a vertical side HUD bar
- 🎛️ **Custom bottom controls** — dedicated seekbar with timestamps, Rewind / Play-Pause / Fast Forward, and Settings button with auto-hide
- ⚙️ **Horizontal Settings Menu** — a persistent, horizontally-divided overlay (75% screen height) for quick access to **Actions (PiP, Share)**, **Playback Speed**, **Audio Tracks**, and **Subtitles**; switching options doesn't close the menu, allowing for multiple adjustments in one go
- ⏩ **Double-tap seek** — double-tap the left half to rewind 10 seconds; double-tap the right half to fast-forward 10 seconds
- ⚡ **Long-press speed boost** — hold anywhere on the video to play at 1.5× speed; release to return to normal speed
- 💾 **Resume playback** — automatically remembers where you stopped in every video file and resumes from that exact position next time you open it
- 📝 **Subtitles (off by default)** — embedded and sidecar `.srt` subtitles are discovered automatically for local videos, but disabled by default on open; turn them on manually from the Settings menu
- 📺 **Picture-in-Picture replay** — tapping Play in PiP after a video finishes seeks back to the beginning and replays
- 🔒 **Landscape swipe lock** — horizontal swiping between videos is disabled in landscape mode to prevent accidental track changes while watching
- 🎙️ **Background video audio** — optional setting to keep video audio playing when the app goes to background

---

## 🎵 Music Player

- 🎶 **Full-screen music player** — swipe between tracks using a horizontal pager; only the album art, folder name, and track title swipe while the seekbar and playback controls stay fixed in place
- 📁 **Jump to folder** — tap the folder name / track counter to navigate straight to that track's folder in the File Explorer
- 🖼️ **Album art** — displays embedded album artwork; falls back to a stylized music note icon when no art is found
- 🎚️ **Seekbar with time labels** — scrub to any position with a live timestamp display
- ▶️ **Playback controls** — Previous, Play/Pause (large highlighted button), Next
- 🔂 **Repeat modes** — toggle between Repeat All and Repeat One; state is preserved across swipes
- 🔔 **Media notification** — persistent notification with play/pause/skip controls powered by Media3 MediaSessionService
- 🏃 **Background playback** — music keeps playing even after closing the app or locking the screen
- 📍 **Resume position** — saves your playback position every ~5 seconds; reopening the player resumes from where you left off
- 🎶 **Auto-launch on open** — if music from Files is already playing when you open the app, the Music Player launches automatically so you can see what's playing
- 📐 **Landscape layout** — album art on the left, controls on the right in landscape orientation
- 🎵 **Track numbering** — shows "2 / 14" style track counter in the top bar

### 🪟 Home-Screen Music Widget
- 🖼️ **Album art** — embedded cover art shown on the left in a compact rounded tile; falls back to a music note icon when none is embedded
- 🏷️ **Track name** — file name displayed centre-aligned next to the art, ellipsised when it overflows
- ⏮️ **Previous** — skip to the previous track in the current folder playlist
- ⏯️ **Play / Pause** — large orange circular button; correctly resumes from the last saved position even when the playback service was not running
- ⏭️ **Next** — skip to the next track
- 🔂 **Repeat toggle** — switches between Repeat All and Repeat One; button tints orange when Repeat One is active
- 🔄 **Live sync** — widget icon and track name update automatically whenever the service changes track, pauses, or resumes — no manual refresh needed
- 📲 **Tap to open** — tapping the album art or track name launches the full Music Player screen for the current track
- 🔌 **Cold-start aware** — pressing Play on the widget while the service is stopped automatically resumes the last played track from the saved position

---

## 📄 PDF Viewer

- 📖 **Dedicated PDF screen** — opens any PDF file in a full-screen reader
- 🔍 **Pinch & double-tap zoom** — two-finger pinch-to-zoom with panning, plus double-tap to toggle zoom (1× / 2.5×)
- 🔢 **Go to Page** — tap the page counter (e.g. "4 / 12") in the top bar to open a jump-to-page dialog and navigate instantly to any page
- 🔓 **Save passwordless copy** — for unlocked password-protected PDFs, tap the unlock icon in the top bar to export a decrypted copy (`*_unlocked.pdf`) via the system file picker
- 📤 **Export PDF** — save a copy of the currently opened PDF to any location on your device via the system file picker (Download icon in the top bar)
- 👆 **Immersive toggle** — tap the screen to show/hide the top bar for distraction-free reading
- 🚫 **No cross-PDF swiping** — PDFs open independently; swiping doesn't jump to other PDFs in the same folder

---

## 🤖 Applications Manager

- 📱 **Browse all installed apps** — 7-column icon grid of every openable app on the device with icons and names; total app count shown in the top bar
- 🔍 **Search apps** — real-time filter by app name
- 🚀 **Launch app** — tap any icon to open it directly
- ⚙️ **Open App Settings** — long-press any app → **App Info** jumps to its Android settings page
- 🙈 **Hide App** — long-press any app → **Hide App** removes it from the main list; hidden apps move to a separate **Hidden Apps** section, shown dimmed
- 👁️ **Unhide App** — long-press a hidden app → **Unhide App** restores it to the main list
- 🗑️ **Uninstall App** — long-press any user-installed app → **Uninstall App** triggers the system uninstall dialog; the list refreshes automatically when you return

---

## 🔔 File Operation Notifications

Copy and move (cut-paste) operations show live system-tray notifications so you always know what's happening in the background:

- 📊 **Progress notification** — ongoing, cannot be dismissed; shows title (e.g. *"Copying 3 files"*), current file name, and an animated progress bar tracking files processed vs. total
- ✅ **Completion notification** — replaces the progress notice when done (e.g. *"Copy complete — 3 items pasted to Downloads"*); stays in the panel until you swipe it away
- ❌ **Error notification** — displayed if the operation fails, with a brief description of what went wrong
- 🔕 **Silent** — no sound or vibration; low-priority channel so it never interrupts you
- 📋 **Background Operations screen** — view ongoing, completed, and failed copy/move, gallery delete, and SMB transfer tasks in one place, clear finished items, and tap transfer notifications to jump straight there
- 🎯 **Safe paste destination** — paste operations snapshot the target folder when started so navigating elsewhere mid-paste won't move files to the wrong directory

---

## 📅 Hybrid Planner

A Supabase-backed home/office schedule planner (`public."Hybrid"`), accessible from the navigation drawer or via the app icon long-press shortcut:

- 🗓️ **Three-month tabbed view** — browse and edit the previous, current, and next month; missing date rows are created automatically
- 🏷️ **Daily mode selector** — assign `HOME`, `OFFICE`, `LEAVE`, `HOLIDAY`, `comp-off`, `none` (weekdays) or `weekend` / `comp-off` (Sat/Sun)
- 🔢 **Automatic serial codes** — tracks monthly running counts (e.g., `H1`, `O1`, `O2`); `OFFICE`, `LEAVE`, and `HOLIDAY` share the `O` counter
- ✅ **NSA toggle** — mark weekday **NSA** status (with confirmation dialog when turning it off)
- 📊 **Monthly summary** — summary pills (`O`, `H`, `X`, `N`) at the top open a detailed breakdown dialog of days, leaves, holidays, WFH, and weekends

---

## ⏳ Countdown Calendar

Included as the `:coutdowncalendar` library module (`com.gmail.coutdowncalendar`), launched via the app icon long-press shortcut:

- 👤 **Google account selection** — uses Android's built-in system account picker to scope events per account
- ☁️ **Supabase-backed events** — reads and inserts rows in `public."TasksAndDates"`
- 📆 **Year-cycle sorting** — lists upcoming dates first (today → 31 Dec), followed by earlier dates of the year (1 Jan → yesterday)
- 🔍 **Live search** — filter events by name in real time
- ➕ **Add events** — dialog with `dd-mm-yyyy` date validation
- 📋 **Event details** — long-press any event to view original date/weekday, days remaining/elapsed, day-of-year progress, and this year's weekday

---

## 🚀 App Shortcuts

Long-press the **Files** launcher icon for quick access to:

- 📅 **Hybrid Planner**
- ⏳ **Countdown Calendar**

---

## ⭐ Favorites

- Mark any file or folder as a favorite with a single tap in the bottom sheet or long-press menu
- Toggle favorites in bulk via multi-select mode
- Dedicated **Favorites screen** accessible from the navigation drawer
- Starred items display a ⭐ badge in the file list so you can spot them instantly
- Tap the star in the Favorites screen to remove an item from favorites

---

## 🗑️ Recycle Bin

- Deleted files and folders are safely moved to the Recycle Bin — nothing is lost immediately
- **Restore** any item back to its original location with one tap
- **Permanently delete** individual items or empty the entire bin at once
- Each item shows its original path and the exact date/time it was deleted

---

## 🔐 Security

- 🔢 **6-digit PIN lock** — fully custom in-app numeric keypad shown on app launch
- 🔄 **Shake animation** on wrong PIN entry with an error message
- ⚙️ **Enable / Disable from Settings** — toggle the PIN requirement on or off with a confirmation dialog to prevent accidental lock-outs

---

## ⚙️ Settings

- 🔒 **Master Password** — enable or disable the 6-digit PIN lock screen
- 👁️ **Show Hidden Files** — globally toggle visibility of dot-prefixed files and folders
- 🌗 **Theme** — three-way segmented button: **System** (follows OS), **Light**, **Dark**; applies instantly across the whole app and persists across restarts
- 🔄 **Force Media Rotation** — toggle whether image, video, music, and PDF viewers rotate with device movement even when system auto-rotate is off
- 🎵 **Background Video Playback** — toggle whether video audio continues when the app is minimized
- 🏷️ **Build version** — current version name shown at the top of the screen
- 🔗 **GitHub Releases link** — tappable URL that opens the releases page in the browser for changelog and updates

---

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Language | **Kotlin** (Java 11 + core library desugaring) |
| UI Framework | **Jetpack Compose** + **Material 3** (`:app`), **XML Views / AppCompat** (`:coutdowncalendar`) |
| Architecture | **ViewModel** + **StateFlow** (plus lightweight singleton repositories/managers) |
| Media Playback | **Media3 ExoPlayer** + **MediaSessionService** |
| Home Widget | **AppWidgetProvider** + **RemoteViews** |
| Image Loading | **Coil** (images + video frame thumbnails) |
| PDF Rendering | **PdfBox Android** + native **PdfRenderer** |
| Network Storage | **SMBJ** & **jcifs-ng** (SMB2/SMB3 + LAN discovery) |
| Backend | **Supabase PostgREST** (via `HttpURLConnection`, configured in `local.properties`) |
| Storage Access | **SAF (Storage Access Framework)** + legacy `java.io.File` / NIO attributes |
| Min SDK | **API 24** (Android 7.0) |
| Target SDK | **API 36** |

### Configuration (`local.properties`)

To enable **Hybrid Planner** and **Countdown Calendar**, add your Supabase credentials to `local.properties` (never committed to git):

```properties
supabase.url=https://YOUR_PROJECT.supabase.co
supabase.anonKey=YOUR_PUBLISHABLE_OR_ANON_KEY
```

---

## 📋 Permissions

- `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE` — file access on Android 9 and below
- `MANAGE_EXTERNAL_STORAGE` — full storage access on Android 11+
- `INTERNET` — LAN/SMB file access and Supabase sync (Hybrid Planner & Countdown Calendar)
- `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PLAYBACK` / `FOREGROUND_SERVICE_DATA_SYNC` — background music playback and SMB upload/download notifications
- `POST_NOTIFICATIONS` — media playback and file/SMB transfer notifications on Android 13+
- `SET_WALLPAPER` — applying images as home/lock screen wallpaper from the Media Viewer
- `GET_ACCOUNTS` — account lookup for Countdown Calendar
- `QUERY_ALL_PACKAGES` / `REQUEST_INSTALL_PACKAGES` / `REQUEST_DELETE_PACKAGES` — Applications manager listing, APK install, and uninstall actions

---

<div align="center">

Built with ❤️ using Jetpack Compose · Material You · ExoPlayer · AppWidgetProvider

</div>
