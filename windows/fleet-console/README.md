# THRONE][OS Fleet Console — Windows Desktop App

**Fleet Health Console™** for THRONE][OS devices. Electron 33, vanilla JavaScript,
no React, no bundler, no runtime dependencies. Ships by Infinitum Corporation®.

## Changelog

- ## 1.1.0 — Chat + Terminal
- 1.0.0 — Fleet Health Console: summary chips, device cards, ACK flow, offline seed.

## Quick start

```bash
pnpm install          # deps: electron ^33, electron-builder ^25 (dev only)
pnpm start            # launches the console GUI (Console / CHAT / TERMINAL views)
pnpm run smoke        # headful smoke test, prints PASS/FAIL, exit code 0/1
pnpm run dist         # electron-builder NSIS + portable installers (see yml)
pnpm exec electron-builder --dir   # unpacked build only -> dist/win-unpacked/
```

Requires Windows 10/11 x64 with a working desktop session (the smoke test opens
a real window). Network is needed once for the Electron binary.

## Architecture

```
┌──────────────┐ contextBridge 'throne'      ┌────────────────┐
│ renderer.js  │ requestState() ───────────► │ ipcMain        │
│ index.html   │ ack(deviceId) ────────────► │ state.js       │─► data/fleet-seed.json
│ fleet-core   │ chat(text) ───────────────► │ assistant.js   │─► %APPDATA%\THRONE Fleet Console\acks.json
│ (browser)    │ term(command) ────────────► │ cmd.exe bridge │    (session cwd, persistent)
└──────────────┘ ◄──── state / replies ───── └────────────────┘
```

* **main.js** — window lifecycle (1280×800, `contextIsolation:true`,
  `nodeIntegration:false`, empty menu, app id `ai.infinitum.throne.fleet.console`);
  IPC handlers `state:get`, `ack:set`, `chat:send`, `term:run`; SMOKE orchestration.
* **preload.js** — the entire renderer surface: `requestState`, `ack`, `chat`, `term`.
* **state.js** — main-side store; validates the seed via fleet-core, merges
  `acks.json` at boot (persists across restarts), synchronous write on ack.
* **fleet-core.js** — pure shared logic, dual export (`module.exports` +
  `window.FleetCore`): `parseState` (strict `fleet-health.v1`),
  `computeSummary`, `applyAck`.
* **fleet-assistant.js** — offline pure assistant (`respond(text,state,hooks)`),
  dual export (`window.FleetAssistant`). No network. Slash commands delegate to
  the same executor the terminal view uses.
* **Terminal bridge** — persistent session cwd starting at the user home;
  leading `cd` handled locally (validated through `cmd /c cd /d`); other
  commands spawn `cmd.exe ['/d','/s','/c',command]`, timeout 10 s, maxBuffer
  1 MB, windowsHide. Renderer keeps last 500 lines + 50-entry history.
* **UI law** — white field, ink text, hairlines `#D6DCE1`, radius 16/20,
  rail 220px, minmax(280px) cards, threat pills (CLEAR ● / WATCH ◐ / ALERT ●),
  44px hit areas, 2px focus-visible rings, `prefers-reduced-motion` honored,
  semantic HTML + ARIA. Chat bubbles: user ink-filled right, assistant
  hairline left; thread container `aria-live="polite"`.

## Data contract — `fleet-health.v1`

Top level: `schema`, `units {battery:"PCT", storage:"MB", uptime:"MIN"}`,
`fleet`, `notes`, `devices[]`. Integer units keep all platforms byte-consistent:

| Field | Unit | Renderer display |
|---|---|---|
| `batteryPct` | percent | `82 %` |
| `storageFreeMb` / `totalStorageMb` | MB | MB ÷ 1024 → `41.2 GB free of 128.0 GB` |
| `uptimeMin` | minutes | MIN ÷ 60 → `37.5 h` |

`batteryPct`/`uptimeMin` optional (wall-powered devices omit them); integers,
free ≤ total.

## Smoke mode (`SMOKE=1`)

`main.js`: on `ready-to-show` waits 2500 ms, then evaluates probes inside the
renderer main world through the real contextBridge:

1. **bridge** — `window.throne.requestState()` re-validated via FleetCore.
2. **chat** — `window.throne.chat('status')` → assistant; requires
   `kind==='text'` and joined lines containing `ONLINE`.
3. **terminal** — `window.throne.term('echo throne-smoke')` → cmd.exe;
   requires exit code 0 and stdout containing `throne-smoke`.

Writes `smoke-result.json` — `{ok,bridge,chat,terminal,…}` only when ALL pass —
path priority `$SMOKE_OUT` → CWD → `%TEMP%`; exits 0/1. `smoke.js` spawns the
app with that env and asserts the strict shape.

## Screenshots

Placeholders reserved at `docs/screenshots/console-main.png` *(to be captured
after visual QA; intentionally not committed yet)*.
