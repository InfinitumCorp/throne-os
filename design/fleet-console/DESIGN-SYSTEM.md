# THRONE][OS™ — Fleet Health Console™ · Design System v1.0

**Infinitum Corporation®** · #THRONE™ product line (THRONE PHONE™ · Book · Tower · Rack)
Generated 2026-12-06 by the STYLING collaborator · ship-sprint package
Status schema: `fleet-health.v1` · Trust line (verbatim everywhere it appears): **AI-powered. Blockchain-governed™.**

> Brand law in one line: a white field, ink lettering, hairline discipline. State is communicated
> first by glyph + label, second by tint. The marketing accent appears only where liveness matters.
>
> Companion tokens file: [tokens.json](tokens.json) (W3C-DTCG-style).

---

## 0. Design references consulted

Queries run against the ui-ux-pro-max design DB this session:

1. `design_search` — *"device fleet health monitoring dashboard operations console"* (product domain) → top hit: Smart Home/IoT Dashboard, “Real-Time Monitoring” board style; alternates Minimalism & Swiss Style; key considerations: device status, real-time controls, quick actions. **Adopted:** real-time monitoring conventions + Swiss/minimal profile as the sanctioned overlay for Fleet Health Console™.
2. `design_search` (via recommend pipeline) → Status Page / Incident Management: severity badges, status matrix conventions. **Adopted:** threat-level chip semantics (CLEAR/WATCH/ALERT with severity dots).
3. `design_recommend` — THRONE][OS Fleet Health Console (variance 3, motion 2, density 6) → Minimalism & Swiss Style family; anti-patterns "slow updates", "no automation", frozen-UI loading rule; 4pt spacing ladder (`4/8/16/24/32/48/64`); single-accent-only rule; GSAP page-transition sample at 200ms `power1.inOut` (informative only — product uses platform-native motion).

Where brand law conflicts with DB suggestions (e.g., DB's dark-OLED glass, Playfair/serif pairings, tactical-green HUD palettes), **brand law wins**: Inter, white field, monochrome core.

---

## 1. Color tokens

| Token | HEX | Role / constraints | Contrast vs Field |
|---|---|---|---|
| `color.field` | `#FFFFFF` | THE surface of every console screen. Never tinted, never gradient. | — |
| `color.ink` | `#161616` | Primary text, primary filled control (AckButton), glyph strokes. | **18.06:1** |
| `color.gray` | `#5C5C5C` | Secondary iconography, disabled-strength hints. Never body copy. | 6.69:1 |
| `color.mutedText` | `#52606B` | Metadata, captions, timestamps ("last seen"). | 6.47:1 |
| `color.hairline` | `#D6DCE1` | Every 1px border and separator. | decorative |
| `color.accentMarketing` | `#2454DD` | Marketing accent — **SPARINGLY**: live-status dot / active-state indicator on companion surfaces ONLY (rail active row, VPN-live dot). Never large fills, never decoration on core surfaces. | 6.20:1 (white-on-accent) |
| `color.success` | `#0F8A6A` | CLEAR tint — small dots/pills ONLY, never text-size usage (4.32:1 fails AA at body sizes), never fills. Meaning rides on ● glyph + "CLEAR" label in Ink. | 4.32:1 |
| `color.watch` | `#E0A83A` | WATCH tint — dots/pills ONLY (2.14:1: unusable as text). ◐ glyph + "WATCH" label in Ink carry meaning. | 2.14:1 |
| `color.alert` | `#B3261E` | ALERT tint — dots/pills ONLY. As text passes AA (6.54:1), so may double as short emphatic inline text paired with ○ glyph. | 6.54:1 |
| `color.surfaceWell` | `#F7F9FA` | Device-glyph well inside DeviceCard (decorative). | — |
| `color.surfaceActiveRow` | `#EFF1F4` | Active nav row / avatar disc. | — |
| `color.surfacePressed` | `#F2F4F6` | Pressed fill for tiles/buttons. | — |
| `color.trackFill` | `#E8ECF0` | Meter track behind Ink progress fill. | — |
| `color.scrim` | `#16161633` | Drawer scrim = Ink @20% alpha (desktop may raise to 32%). | — |

**State hierarchy law (from verified brand sessions):**
Success / Watch / Alert are communicated **first by weight/glyph/label**, color second:
`● CLEAR` (full disc) · `◐ WATCH` (half disc) · `○ ALERT` (open ring = needs attention).
Tints appear exclusively as small dots or pill outlines — never large fills, never card backgrounds.

---

## 2. Type scale — Inter

Font stack: `Inter, "Helvetica Neue", Arial, sans-serif` (Figma/mobile render Inter natively; web loads Inter variable).
Weights: **display 600 · headings 500 · body 400**. All fleet metrics use tabular numerals (`font-feature-settings: 'tnum' 1`). Uppercase is reserved for `microCaps` labels; never apply case transforms to fleet names.

| Style | Size/LH | Weight | Tracking | Use |
|---|---|---|---|---|
| displayDesktop | 32/40 | 600 | −0.01em | Windows page title |
| display | 28/34 | 600 | −0.01em | Mobile page title |
| title | 22/28 | 500 | 0 | Topbar title (Windows), section titles |
| heading | 17/24 | 500 | 0 | DeviceCard name, dialog headers |
| body | 15/22 | 400 | 0 | Primary rows, EmptyState body |
| meta | 13/18 | 400 | 0 | Card metadata, model/platform lines |
| microCaps | 11/14 | 500 | +0.08em | Strip captions, chips, rail section labels (UPPERCASE, minimum size on any surface) |

Thin, clean, generous whitespace. Titles get room to breathe: ≥ space.5 (20px) clear above, ≥ space.3 below.

---

## 3. Spacing scale & grid

Base 4pt; layout snaps to the 8pt grid. Page padding **16 mobile / 24 desktop**. Card-grid gap **12 everywhere**.

| Token | px | Canonical use |
|---|---|---|
| space.1 | 4 | icon-to-label nudge, chip inner vertical |
| space.2 | 8 | stacking two metadata lines, chip padding horizontal min |
| space.3 | 12 | **card-grid gap**, drawer row spacing |
| space.4 | 16 | mobile page padding; card inner padding |
| space.5 | 20 | title breathing room, desktop card padding half-step |
| space.6 | 24 | desktop page padding; large module separation |
| space.8–16 | 32–64 | section rhythm, EmptyState isolation |

Touch/audio-hierarchy note: interactive adjacency (icon button + AckButton in a card footer) keeps ≥ space.2 between targets; strip tiles keep exactly space.3 gutters so the four summary cells read as one instrument.

---

## 4. Corner radii

| Token | Value | Applies to |
|---|---|---|
| radius.tileMobile | 20px | white rounded tiles/cards on phone & Book |
| radius.tileDesktop | 16px | white tiles on Windows/web |
| radius.button | 12px | AckButton, secondary buttons |
| radius.pill | 999px | ThreatPill, chips, VPN capsule |
| radius.sheet | 24px | DetailDrawer sheet top corners |

Focus ring sits outside the tile radius: 2px stroke offset 2px, never clipped by `overflow:hidden`.

---

## 5. Elevation rules

Monochrome trust: **elevation is communicated by hairlines first.**

| Level | Recipe | When |
|---|---|---|
| E0 field | flat `#FFFFFF`, no border | page background |
| E1 tile | flat fill + 1px Hairline border, r=20/16, shadow none | every card/tile/strip cell (default) |
| E2 subtle | `0 1px 2px rgba(22,22,22,0.06)` | open DetailDrawer sheet, floating chrome ONLY |

Nothing ships heavier than E2. Hover affordance = border darkens toward Gray + pressed tint `surfacePressed`; **never** add drop shadows on hover/focus. Drawer depth comes from the Ink@20% scrim, not a blur or mega-shadow.

---

## 6. Component specs

Interaction contract shared by all components: 44×44px minimum target (48dp Android), visible focus (2px ring, offset 2), pressed state = `surfacePressed` fill within 160ms, loading communicates within 1 frame (skeleton/spinner — never frozen UI), destructive paths use text-first confirmation ("ALERT" wording, not just red).

### 6.1 SummaryStrip
Top-of-screen instrument row: 4 equal cells on Hairline-separated tiles (or one segmented tile): DEVICES ONLINE (n/m) · ALERTS (count) · AGENT LINK (live % / last sync) · SYNC TIME.
- Height 84 mobile / 88 desktop; each cell = `microCaps` caption in MutedText + value in heading-weight numerals (tabular).
- Cell counts derive from `fleet-health.v1`: online = `agentOnline:true`; alerts = `threatLevel:alert`.
- Live element only: optional accent dot beside AGENT LINK when the console holds an open agent channel (companion surface — sanctioned accent use).
- No sparklines in v1: numerals first; empty mid-values collapse to "—".

### 6.2 DeviceCard
- White tile E1 (r=20/16), padding 16/24, min-height 100 mobile / 140 desktop.
- Row 1: device-glyph well (40×40, r=12, `surfaceWell`, stroke glyph in Ink — phone/book/tower/rack vector marks, 2px strokes) · Name (`heading`) · ThreatPill right-aligned.
- Row 2 (`meta`, MutedText): `{model} · {role} · {platform}` from schema.
- Row 3: live facts — battery bar (track `trackFill`, fill Ink, 6px tall), storage `x/y GB`, uptime `h`; absent optionals omit cleanly (no em-dash clutter).
- Footer: VPN chip (● on / ○ off + "VPN") and OfflineStamp when `agentOnline:false` → "Last seen HH:MM" (MutedText; if >24h, date form).
- Tap target: whole card ≥44px; expands into DetailDrawer. Pressed = tile tint, not lift.

### 6.3 ThreatPill
Pill r=999, height 28 (min touch companion: wraps inside card header which is itself tappable; standalone pills expose 44px hit area via padding).
- Structure always: **state glyph + LABEL**, then 6px tint dot trailing. Glyph & label: CLEAR=`●`+Ink; WATCH=`◐`+Ink; ALERT=`○`+label `color.alert`.
- Outline 1px Hairline on Field; never tinted backgrounds larger than the pill; never animate the label swap beyond a 120ms cross-fade.

### 6.4 AckButton
The acknowledge action for alert/watch items ("ACK ALERT" / "Acknowledge").
- Primary style: Ink fill, Field label, r=12, height 44 mobile / 38 desktop; width ≥ content + 24 padding.
- On press: `surfacePressed`→ receipt state "ACKED ✓" (checkmark vector, not emoji), disabled at Gray/40 until device state changes. Success = **glyph + word receipt**; the green tint may appear only as a small leading dot post-ack.
- Fire-and-render: optimistic flip ≤200ms; rollback to enabled + error line if the ack round-trip fails. Sits left-aligned in DetailDrawer footer; paired optional secondary ghost button ("View log").
- Loading: spinner ≤16px replaces label centering shift-free (fixed min-width, tabular layout — no layout-thrash).

### 6.5 StatusDot
8px agent-liveness disc + optional `meta` text.
- `agentOnline:true` → filled success dot (small!) or accent dot on companion surfaces when tied to a live channel; label "ONLINE"/"LIVE".
- `false` → hollow ring, Gray outline 2px, label "OFFLINE"; pulse disabled offline.
- Pulse: ALERT/WATCH live dots breathe opacity 1→0.45→1 over 2400ms; transform-free (opacity only); fully removed under reduced-motion.
- Minimum pairing: dot never renders without an accessible label (`aria-text`/SwiftUI `.accessibilityLabel` equivalent).

### 6.6 EmptyState
- Centered in content field, glyph 56px stroke mark (device constellation = outlined rack+phone+book+tower cluster, 2px Ink strokes on `surfaceWell` disc).
- Title `heading`; body `body` MutedText, max-width 320/480; action = AckButton-styled primary ("Pair device") if contextually available.
- Never orphan glyphs; every illustration carries its meaning as text too ("No devices reporting yet — pair a THRONE PHONE™ to begin."). Loading-state skeleton variant: E1 tiles with pulsing gray bars, same silhouette as loaded cards (no layout jump).

### 6.7 DetailDrawer
- Mobile: bottom sheet, r=sheet 24 top corners, E2, scrim `color.scrim`; peek height 128 showing name+ThreatPill; drag/full-tap to expand (drag is never the ONLY path — tap-to-expand button is always present).
- Desktop: right panel 420px over content grid, same scrim policy; ESC closes, focus returns to invoking card; initial focus lands on the ACK action when an alert is present.
- Contents: full `fleet-health.v1` readout (all fields verbatim, ISO timestamps humanized with raw on long-press), event timeline (latest 10), AckButton.
- Motion: translate-Y/X 200ms `easingStandard` in, `easingExit` out; reduced-motion → 150ms fade. Scroll containment inside sheet; background inert.

---

## 7. Per-platform adaptation notes

### Android Compose (THRONE PHONE™, KM4)
- Tokens map to `MaterialTheme(colorScheme=light(...))` with custom `Color(0xFF161616)` etc.; keep surfaces pure white (`Color.White`), avoid tonal elevation overlays (`ElevationDefaults` zeroed) — hairline borders instead.
- Touch targets 48dp; ripple clamped to tile shape (`RoundedCornerShape(20.dp)`).
- Typography via `Typeface.create("Inter", ...)` bundled font family (`Font(R.font.inter_*)`) — never system-default Roboto fallback silently; declare weights 400/500/600.
- Motion: `tween(160, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))`; respect `LocalAccessibilityManager`/`Settings.Global.TRANSITION_ANIMATION_SCALE == 0` → snap states.
- Battery/storage meters: draw with `drawRoundRect` twice (track+fill); never crossfade composables (recomposition churn).
- Do not enable grayscale/"digital wellbeing" filters anywhere in Console code paths.

### iOS / iPadOS SwiftUI (Book)
- List the console as cards in `ScrollView` w/ `.background(Color.white)`; borders `.overlay(RoundedRectangle(cornerRadius:20).stroke(.init(hex:#D6DCE1)))` — avoid default `.cardBackground` materials (they tint gray).
- Targets ≥44pt (`Image(systemName:)` glyph buttons carry `.frame(minWidth:44, minHeight:44)`); SF-Symbol-ish glyphs are custom-drawn vectors matching house 2px strokes; do not let SF Symbols default weights drift past `medium`.
- Respect `UIAccessibility.isReduceMotionEnabled` / `accessibilityReduceMotion` env: swaps transitions to opacity; hides pulses.
- Sheets: `.presentationDetents([.height(128), .large])` encodes peek-128 law; grabber visible; VoiceOver reads ThreatPill as "WATCH: Fleet is degraded." combined traits.

### Windows / Web HTML-CSS (Tower/Rack companion)
- `inter var` webfont; CSS vars generated 1:1 from tokens.json; container queries drive the 12-gap grid (breakpoints: ≥720 dual-column cards, ≥1100 rail+grid).
- Focus-visible ring: `outline:2px solid` Ink (accent allowed on rail) `outline-offset:2px`; honor `prefers-reduced-motion` identically to OS toggles above.
- Transitions strictly on `transform`, `opacity`, `filter` (`translate3d(0,0,0)` compositing for the drawer) — **no animating top/left/width/height; no layout-thrash** (read/write phases batched under `requestAnimationFrame`).
- Fluent-friendly convergence: `RadiusSmall=12 / RadiusMedium=16 / RadiusLarge=20` tokens exported so WinUI host chrome can align; hover lifts are prohibited — use border emphasis.

---

## 8. Accessibility notes

- Text contrast ≥ **4.5:1** against Field for all text roles (ink 18.06, muted 6.47, gray 6.69 — pass; watch/orange never used as text; success reserved for non-text or ≥18.66px-bold auxillary contexts).
- Non-text UI indicators (dots, meter fills) meet 3:1 against adjacent color or carry a simultaneous text label (law: glyph+label always).
- Touch targets ≥44×44px everywhere; Android produces 48dp; adjacent targets ≥8px apart.
- Screen-reader ordering: Card = name → role/model → threat state phrase ("ALERT: VPN tunnel up, storage 11% free") → actions. Never announce color names.
- Alerts auto-announced politely (`aria-live="polite"` / `UIAccessibilityNotification`); count changes in SummaryStrip announced with context ("Fleet alerts now 1").
- Keyboard: Tab order follows visual order; Esc collapses drawer; focus returns to invoker; visible ring in two colors per §7 Windows rule.
- Motion sensitivity: reduced-motion honored across platforms (§9); no parallax, no auto-carousels.
- Language/marks: trademark symbols announce acceptably (™); do not strip them from accessible names — they're part of the mark (`Fleet Health Console™`).

---

## 9. Motion rules

- Durations live in the **120–200ms band only**: instant 120 (chips/dots), quick 160 (press/hover/focus), emphatic 200 (drawer slide, view change). Hard ceiling 200ms — anything slower feels like legacy software in a health console.
- Easing standard `(0.2, 0, 0, 1)`; exits `(0.4, 0, 1, 1)`; NO springy overshoot on health data (implies instability).
- Property hygiene: animate transform/opacity/filter only. Layout-affecting changes (meter refill, card insert/remove) swap instantly or via FLIP-less reordering with a single 160ms opacity settle — never reflow mid-animation (no layout-thrash, no janky reflows).
- Pulses limited to StatusDot/strip live-dot, opacity-only, 2400ms period; paused when window unfocused; destroyed under reduced-motion.
- Reduced motion (`prefers-reduced-motion`, iOS `accessibilityReduceMotion`, Android animation-scale 0): cross-fades ≤150ms or instant state swap; drawer fade-instead-of-slide; skeletons static.
- Data updates: values tick with a single 120ms cross-fade per numeral group while keeping width fixed (`tnum`); fleet deltas from `fleet-health.v1` render diffed, not reloaded.

---

## 10. Anti-patterns (do NOT ship)

1. ❌ Large colored fills/banners for status (a red alert wall). Tints live in dots/pills only.
2. ❌ Color as the sole carrier of state — glyph+label must survive a grayscale screenshot (brand law: never enable system grayscale… but the design must survive it anyway).
3. ❌ Drop shadows on tiles/hover/focus; layered shadows; frosted-glass blurs on core surfaces.
4. ❌ Dark-mode-by-default OLED styling on the console field (brand law: white field; dark theme is a future companion-surface concern).
5. ❌ Accent blue splashed on headers/backgrounds/fills — rail active-row dot and live-link dot ONLY.
6. ❌ Emoji anywhere (⚠️✅🔴 forbidden; vector glyphs only — matches SVG-vector law).
7. ❌ Frozen UI during agent refresh: missing skeleton/spinner = bug; slow-update tickers that imply stale data are trustworthy if `lastSeenIso` staleness shows ("last seen 19:58").
8. ❌ Rounded-corners soup: inconsistent radii (mixing 12/14/16/20 in one view outside spec table), squircle over-correction.
9. ❌ Dragging-only interactions (drawer must open/close via buttons too).
10. ❌ Animating layout properties (`top/left/width/height`) or mid-animation reflow; layout-thrash.
11. ❌ Serif/display fonts (Playfair etc.) creeping into console UI — Inter 400/500/600 only.
12. ❌ Renaming marks: it is `THRONE][OS™`, `THRONE PHONE™`, `#THRONE™`, `Fleet Health Console™`; trust line exact string "AI-powered. Blockchain-governed™."
13. ❌ Meters without textual values (battery bar always pairs with "78%").
14. ❌ Toast spam for alert state changes — inline Diff communication + polite live-region only.

---

## 11. Mock-annotation snapshot (seed fleet, `fleet-health.v1`)

| id | name | model | platform | role | agentOnline | batteryPct | storageFreeGb/total | uptimeH | vpnActive | threatLevel |
|---|---|---|---|---|---|---|---|---|---|---|
| throne-phone-km4 | THRONE PHONE™ | KM4 | android | phone | true | 84 | 96/256 | 52 | true | clear |
| throne-book | #THRONE Book™ | BK2 | ios | book | true | 61 | 512/1024 | 121 | true | clear |
| throne-tower | #THRONE Tower™ | TW7 | windows | tower | false | — | 1800/4000 | — | false | watch (offline since 19:58) |
| throne-rack | #THRONE Rack™ | RK1 | linux | rack | true | — | 72000/96000 | 1440 | true | alert |

Mocks: [frames/console-android.svg](frames/console-android.svg) (412×892) · [frames/console-ios.svg](frames/console-ios.svg) (393×852) · [frames/console-windows.svg](frames/console-windows.svg) (1440×900). Handoff: [FIGMA-HANDOFF.md](FIGMA-HANDOFF.md).

*© 2026 Infinitum Corporation® — AI-powered. Blockchain-governed™.*
