# hollow.vpn Design Direction

Dial: ENERGY 2 / RHYTHM 2 / MOTION 2

## Design Read
Android VPN client (`hollow.vpn`) for privacy-conscious mobile users, built as a tactile industrial instrument (inspired by precision hardware rather than generic SaaS cards).

## Identity Motif: Hollow Portal
An open geometric ring with a centered accent core dot. Used consistently across:
- Adaptive launcher icon, Quick Settings tile, and status-bar notification icon.
- Main connection dial on the Home screen (segmented calibration ticks + rotary arc + tactile core switch).
- Custom geometric stroke icon vocabulary (`HollowIcons`) replacing default filled Material icons.

## Color System (R-25, R-29, R-34)
Max 2 core neutral tiers + 1 deliberate accent per theme. Every theme supports Dark, Light, and AMOLED Pure Black modes with verified WCAG AA contrast (>= 4.5:1 normal text, >= 3:1 large text):
- **Hollow (Default):** Deep charcoal (`#0E0E11` dark / `#F4F2EE` light) + Hollow Crimson (`#E6324B` dark / `#C21D38` light).
- **Signal:** Graphite + International Safety Orange (`#F05A28` dark / `#C94112` light).
- **Phosphor:** Deep slate + Calibrated Emerald (`#22C58B` dark / `#0E8A5E` light).
- **Cobalt:** Ink slate + Signal Cobalt (`#4A85FF` dark / `#1D56D8` light).
- **Brass:** Warm charcoal + Burnished Amber (`#E0A229` dark / `#9E6B08` light).
- **Mono:** Pure achromatic charcoal & chalk white.
- **Dynamic:** Android 12+ Material You wallpaper palette.
- **Custom:** User-defined hue with calibrated tonal contrast.

## Typography & Hierarchy (R-06, R-31)
- Sans-serif for titles, navigation, and readable Russian UI copy with tight display tracking (`-0.5sp` to `-0.2sp`).
- Monospace (`FontFamily.Monospace`, tabular figures `tnum`) used strictly for live numeric telemetry (session timer, throughput speeds, ping ms, MTU/DNS/IP readouts) so values never jitter horizontally while updating.

## Surface & Radius Language (R-10, R-11, R-12)
- Crisp 1dp structural hairlines (`outlineVariant`) define panels instead of heavy drop shadows or stacked glassmorphism blur.
- Deliberate radius hierarchy: `4dp` micro badges, `8dp` inputs/chips, `12dp` list rows, `16dp` instrument panels, `22dp` primary hero module (scaled cleanly by user corner setting).
- Background textures: `Clean` (matte solid), `DotMatrix` (4% opacity hardware micro-dots), or `TopGlow` (single subtle radial accent wash at top edge).

## Motion (MOTION 2, R-19, R-39)
- Purposeful mechanical transitions: rotary sweep while connecting, crisp spring press feedback on the connection dial, smooth state crossfades.
- All non-essential motion stops when `reduceMotion` is enabled in settings.
