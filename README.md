# NullWave (Stop Scrolling Reels)

A privacy-first Android digital wellbeing application that detects, tracks, and limits short-form video doomscrolling in real time across major social platforms.

## Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="screenshots/01_home.jpg" alt="Home Dashboard" width="230" /><br />
      <sub><b>Home & Daily Budget</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="screenshots/03_overlay_preview.jpg" alt="Floating Overlay Companion" width="230" /><br />
      <sub><b>Live Floating Counter</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="screenshots/02_limits_wheel.jpg" alt="Limits & Lucky Wheel" width="230" /><br />
      <sub><b>Limits & Lucky Wheel</b></sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%">
      <img src="screenshots/04_insights_weekly.jpg" alt="Weekly Insights" width="230" /><br />
      <sub><b>Weekly Insights</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="screenshots/05_insights_breakdown.jpg" alt="Heatmap & Platform Breakdown" width="230" /><br />
      <sub><b>Heatmap & Breakdown</b></sub>
    </td>
    <td align="center" width="33%">
      <img src="screenshots/06_streak_tiers.jpg" alt="Streak Flame Tiers" width="230" /><br />
      <sub><b>Streak Flame Tiers</b></sub>
    </td>
  </tr>
</table>

## Tech Stack

`Kotlin` · `Jetpack Compose` · `AccessibilityService` · `WindowManager Overlay` · `Coroutines & Flow (StateFlow, Channel)` · `Dagger Hilt` · `Navigation Compose`

## Key Features

- **Cross-Platform Short-Video Detection Engine:** Real-time detection and counting of Reels/Shorts across YouTube, TikTok, Instagram, Facebook, Snapchat, and X via bounded BFS Accessibility tree snapshotting and platform-specific detector adapters.
- **Live System Overlays & Auto-Blocking:** Draggable floating counter overlay with animated WebP mascot feedback and a live OS-blurred focus pause screen.
- **Daily Quota, Commitment Lock & Analytics:** Persistent daily view limits with automatic midnight rollover, daily streak tracking, and custom charts.

## Highlights

- **Low-Overhead Async Event Pipeline:** Offloaded Accessibility tree scanning off the main thread using a Coroutine worker backed by a `CONFLATED` channel, adaptive event throttling (`150ms–1000ms`), and bounded BFS traversal budgets.
- **Modular Architecture:** Pure-Kotlin counting & deduplication policy (`ReelsCountPolicy`), platform-specific detector registry, and custom service lifecycle management.

---

> **Note:** This repository is public solely for portfolio and technical interview review. Proprietary visual assets and production keys (`secrets.properties`) are intentionally excluded. Redistribution or publishing to app stores without permission is prohibited. **All Rights Reserved.**
