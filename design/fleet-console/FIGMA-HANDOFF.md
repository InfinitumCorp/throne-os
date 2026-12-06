# Figma Handoff — Fleet Health Console™ mocks

THRONE][OS™ · #THRONE™ · Infinitum Corporation®
Package root: `repos/throne-os/design/fleet-console/`

| Asset | Size | Contents |
|---|---|---|
| [frames/console-android.svg](frames/console-android.svg) | 412×892 | Phone console: summary strip, 4 DeviceCards (Phone/Book/Tower/Rack), Alert-detail drawer peek |
| [frames/console-ios.svg](frames/console-ios.svg) | 393×852 | Same layout in iOS idiom (Dynamic Island, home indicator, swipe-up sheet peek) |
| [frames/console-windows.svg](frames/console-windows.svg) | 1440×900 | Desktop: left rail w/ THRONE][OS™ mark + nav + fleet quick list, strip, 2×2 card grid, Recent Events, trust-line footer |
| [tokens.json](tokens.json) | W3C-DTCG-style | Paste-ready Figma variables source |
| [DESIGN-SYSTEM.md](DESIGN-SYSTEM.md) | spec | Component anatomy + platform notes |

All SVGs are self-contained and `file://`-safe: no external images/fonts/scripts; `<text>` elements carry `font-family="Inter,'Helvetica Neue',Arial,sans-serif"`; all state marks are vector strokes/fills (no emoji, no rasters).

---

## A) Import the frames (primary route — drag-in)

1. Open your Figma draft (recommended page name **`#THRONE / Fleet Health Console`**).
2. Drag each SVG from Explorer directly onto the canvas — Figma converts them to native layers.
3. After drop, per frame:
   - Select frame → set **Frame size** to exact mock size (412×892 / 393×852 / 1440×900).
   - Check **Clip content** ON so drawer sheets crop correctly.
   - Fonts: ensure **Inter** (Regular/Medium/SemiBold) is available/installed; fallback Helvetica Neue/Arial renders acceptably but letter-spacing caps (`microCaps`) were designed against Inter.
   - Run **Plugins → Flatten** only on decorative groups (device glyphs) if you need tidier layers; keep ALL text as live text.
4. Name top-level frames:
   - `FH-001 Console / Android 412`
   - `FH-002 Console / iOS 393`
   - `FH-003 Console / Windows 1440`

Imported strokes land as Figma strokes (good). If a hairline renders 1.5px, check that **Stroke align = Inside** on tiles (`#D6DCE1`, 1px).

## B) Optional plugin route — INF-Scale-Up

Manifest (existing, unmodified): `C:\Users\1\Documents\deepseek-harness\default-workspace\infinitum\plugin\manifest.json` → Plugins → Development → Import plugin from manifest… → run **INF-Scale-Up** in any draft. It generates native-Figma frames from its built-in generator.

Adapting it for THESE frames (for whoever maintains the plugin): map its section generators onto this package's constants —
- palette/tokens: read `design/fleet-console/tokens.json` (`color.*` tree);
- type ramp: Inter ramp from DESIGN-SYSTEM §2;
- frames: rebuild FH-001/002/003 anatomy (SummaryStrip 4-cell → DeviceCard ×N grid → DetailDrawer sheet), reading the seed fleet from DESIGN-SYSTEM §11 rather than hard-coding strings — keep marks verbatim: THRONE][OS™, THRONE PHONE™, #THRONE™, Fleet Health Console™, and footer "AI-powered. Blockchain-governed™."
Keep generated radii at law values (20 mobile / 16 desktop, pill 999) and shadows ≤ E2.

*Note:* prior session context records the local Figma install's Chromium runtime crashed under VM conditions; if a plugin run misbehaves, route (A) is fully independent and sufficient.

## C) Tokens → Figma variables (paste-ready table)

Create variable collection **`FHC-Core`** (modes: *Light* default), then add:

| Variable | Type | Value |
|---|---|---|
| `field` | COLOR | `#FFFFFF` |
| `ink` | COLOR | `#161616` |
| `gray` | COLOR | `#5C5C5C` |
| `muted-text` | COLOR | `#52606B` |
| `hairline` | COLOR | `#D6DCE1` |
| `accent-marketing` | COLOR | `#2454DD` |
| `state-success` | COLOR | `#0F8A6A` |
| `state-watch` | COLOR | `#E0A83A` |
| `state-alert` | COLOR | `#B3261E` |
| `surface/well` | COLOR | `#F7F9FA` |
| `surface/active-row` | COLOR | `#EFF1F4` |
| `surface/pressed` | COLOR | `#F2F4F6` |
| `track-fill` | COLOR | `#E8ECF0` |
| `scrim` | COLOR | `#16161633` |
| `radius/tile-mobile` | FLOAT | `20` |
| `radius/tile-desktop` | FLOAT | `16` |
| `radius/button` | FLOAT | `12` |
| `space/gap-grid` | FLOAT | `12` |
| `space/page-mobile` | FLOAT | `16` |
| `space/page-desktop` | FLOAT | `24` |
| `target/min-touch` | FLOAT | `44` |
| `type/font` | TEXT | `Inter` |

Number ordering note: keep `accent-marketing` usage rules attached as collection description — *"Live-status dot / active-state indicator on companion surfaces ONLY."*

---

## D) Session log — automated figma-mcp attempt

Outcome: **skipped gracefully, zero API calls made.**

Evidence trail checked before deciding (all reads, ~3 min):
- Workspace root inventory listed; probe artifacts exist but are duds:
  - `PROBE.md` contains only `probe-ok`;
  - `probe-dump.txt` is a package.json dump (`@infinitum/billing`) — no key;
  - top-level `*.mjs/*.md/*.txt/*.json` swept for `figma.com/design/<key>` and `"fileKey":…` patterns → **no matches**;
  - `figma-downloads/` empty; `figma-svg/` holds unrelated static site SVGs; `figma-mcp/` is the local MCP server package, not a recorded file key.
Decision rule applied: test at most ONE plausible key via `get_figma_data`; since no plausible key was discoverable anywhere, the single permitted probe would have been blind guessing → skipped within the 10-minute MCP budget. If lead supplies a real file key later, validate it once via `get_figma_data(fileKey)` and then use `download_figma_images` for asset pulls.

*© 2026 Infinitum Corporation® — AI-powered. Blockchain-governed™.*
