'use strict';

/*
 * THRONE][OS Fleet Console — Electron main process.
 * v1: window lifecycle, state:get / ack:set IPC, SMOKE mode.
 * v2: chat:send (offline assistant) + term:run (persistent-cwd cmd.exe
 *     bridge). Smoke exercises bridge + chat + terminal round-trips.
 */

const { app, BrowserWindow, Menu, ipcMain } = require('electron');
const { spawn } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { createStateStore } = require('./state');
const assistant = require('./fleet-assistant');
const fleetCore = require('./fleet-core');

const APP_ID = 'ai.infinitum.throne.fleet.console';
const WINDOW_TITLE = 'THRONE][OS Fleet Console';
const SMOKE_MODE = process.env.SMOKE === '1';
const SMOKE_DELAY_MS = 2500;
const SMOKE_TIMEOUT_MS = 30000;

const TERM_TIMEOUT_MS = 10000;
const TERM_MAX_BUFFER = 1024 * 1024;

app.setName('THRONE Fleet Console');
app.setAppUserModelId(APP_ID);

let mainWindow = null;
let store = null;

/* ---------------- terminal bridge (persistent session cwd) --------------- */

let termCwd = null;

function getTermCwd() {
  return termCwd || app.getPath('home');
}

function toLines(buffer) {
  const lines = String(buffer || '').split(/\r?\n/);
  while (lines.length && lines[lines.length - 1].trim() === '') lines.pop();
  while (lines.length && lines[0].trim() === '') lines.shift();
  return lines;
}

/* Runs one command through cmd.exe with an argument array; never builds a
   combined shell string beyond the designed single `/c` command element. */
function runShellCommand(commandStr, cwd) {
  return new Promise(function (resolve) {
    const chunks = [];
    let settled = false;
    let child;
    try {
      child = spawn('cmd.exe', ['/d', '/s', '/c', commandStr], {
        cwd: cwd,
        timeout: TERM_TIMEOUT_MS,
        maxBuffer: TERM_MAX_BUFFER,
        windowsHide: true
      });
    } catch (err) {
      resolve({ code: -1, lines: ['spawn failed: ' + err.message] });
      return;
    }
    child.stdout.on('data', function (d) { chunks.push(d); });
    child.stderr.on('data', function (d) { chunks.push(d); });
    child.on('error', function (err) {
      if (settled) return;
      settled = true;
      resolve({ code: -1, lines: ['spawn failed: ' + err.message] });
    });
    child.on('close', function (code) {
      if (settled) return;
      settled = true;
      resolve({
        code: code === null ? -1 : code,
        lines: toLines(Buffer.concat(chunks).toString('utf8'))
      });
    });
  });
}

/* Intercepts leading `cd `, validates the target, updates session cwd. */
async function runTerminalCommand(commandStr) {
  const trimmed = String(commandStr).trim();
  const match = /^cd\b\s*(.*)$/i.exec(trimmed);
  if (match) {
    const current = getTermCwd();
    const rawArg = match[1].trim().replace(/^"(.*)"$/, '$1').trim();
    if (!rawArg) {
      return { code: 0, cwd: current, lines: [current] };
    }
    const candidate = path.isAbsolute(rawArg)
      ? path.normalize(rawArg)
      : path.resolve(current, rawArg);
    try {
      if (!fs.statSync(candidate).isDirectory()) throw new Error('not a directory');
    } catch (_err) {
      return { code: 1, cwd: current, lines: ['The system cannot find the path specified: ' + candidate] };
    }
    const probe = await runShellCommand('cd /d ' + candidate, current);
    if (probe.code !== 0) {
      return { code: probe.code, cwd: current, lines: probe.lines.length ? probe.lines : ['cd rejected by cmd.exe'] };
    }
    termCwd = candidate;
    return { code: 0, cwd: candidate, lines: [candidate] };
  }
  const result = await runShellCommand(trimmed, getTermCwd());
  return { code: result.code, cwd: getTermCwd(), lines: result.lines };
}

/* ------------------------------- smoke mode ------------------------------ */

function smokeOutCandidates() {
  const candidates = [];
  if (process.env.SMOKE_OUT) candidates.push(process.env.SMOKE_OUT);
  candidates.push(path.join(process.cwd(), 'smoke-result.json'));
  candidates.push(path.join(os.tmpdir(), 'smoke-result.json'));
  return candidates;
}

function writeSmokeResult(result) {
  const failures = [];
  for (const candidate of smokeOutCandidates()) {
    try {
      fs.mkdirSync(path.dirname(candidate), { recursive: true });
      fs.writeFileSync(candidate, JSON.stringify(result, null, 2));
      return candidate;
    } catch (err) {
      failures.push(candidate + ': ' + err.message);
    }
  }
  throw new Error('could not write smoke-result.json (' + failures.join('; ') + ')');
}

function endSmoke(ok, payload, note) {
  const record = Object.assign({ ok: ok, ts: new Date().toISOString() }, payload || {});
  if (note) record.note = note;
  try {
    const written = writeSmokeResult(record);
    console.log('[smoke] ' + (ok ? 'PASS' : 'FAIL') + ' -> ' + written);
  } catch (err) {
    console.error('[smoke] ' + err.message);
  }
  app.exit(ok ? 0 : 1);
}

/*
 * Full-bridge probes, evaluated inside the RENDERER main world:
 *  bridge  — window.throne.requestState() -> ipcMain 'state:get'
 *  chat    — window.throne.chat('status')  -> assistant -> must quote ONLINE
 *  terminal— window.throne.term('echo …')  -> cmd.exe -> exit 0 + marker
 */
function runSmokeProbe(win) {
  const probe =
    '(async () => {' +
    'const state = await window.throne.requestState();' +
    'const parsed = window.FleetCore.parseState(JSON.stringify(state));' +
    'const summary = window.FleetCore.computeSummary(parsed.devices);' +
    'const chat = await window.throne.chat("status");' +
    'const term = await window.throne.term("echo throne-smoke");' +
    'return {' +
    'devices: parsed.devices.length,' +
    'ids: parsed.devices.map(d => d.id),' +
    'summary: summary,' +
    'chat: { kind: chat.kind, text: chat.lines.join(" | ") },' +
    'term: { code: term.code, text: term.lines.join(" | ") }' +
    '};})()';

  win.webContents.executeJavaScript(probe, true)
    .then(function (p) {
      const problems = [];
      if (!p || typeof p !== 'object') problems.push('probe returned no payload');
      else {
        if (!Array.isArray(p.ids) || p.ids.indexOf('throne-phone-km4') === -1) problems.push('missing device ids');
        if (!p.summary || typeof p.summary.online !== 'number') problems.push('missing numeric summary');
        const chatOk = !!p.chat && p.chat.kind === 'text' && p.chat.text.indexOf('ONLINE') !== -1;
        if (!chatOk) problems.push('chat status did not answer with ONLINE (' + JSON.stringify(p.chat) + ')');
        const termOk = !!p.term && p.term.code === 0 && p.term.text.indexOf('throne-smoke') !== -1;
        if (!termOk) problems.push('terminal echo failed (' + JSON.stringify(p.term) + ')');
        if (problems.length === 0) {
          endSmoke(true, {
            bridge: true,
            chat: true,
            terminal: true,
            devices: p.devices,
            ids: p.ids,
            summary: p.summary
          });
          return;
        }
      }
      endSmoke(false, null, problems.join('; ') || 'probe failure');
    })
    .catch(function (err) {
      endSmoke(false, null, String(err && err.message ? err.message : err));
    });
}

function armSmokeWatchdog() {
  if (!SMOKE_MODE) return;
  setTimeout(function () {
    endSmoke(false, null, 'smoke timed out after ' + SMOKE_TIMEOUT_MS + 'ms before renderer probes completed');
  }, SMOKE_TIMEOUT_MS);
}

/* -------------------------------- lifecycle ------------------------------ */

function createWindow() {
  mainWindow = new BrowserWindow({
    width: 1280,
    height: 800,
    backgroundColor: '#FFFFFF',
    title: WINDOW_TITLE,
    show: false,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  mainWindow.loadFile(path.join(__dirname, 'index.html'));

  mainWindow.once('ready-to-show', function () {
    mainWindow.show();
    if (SMOKE_MODE) {
      setTimeout(function () {
        if (mainWindow && !mainWindow.isDestroyed()) runSmokeProbe(mainWindow);
      }, SMOKE_DELAY_MS);
    }
  });

  mainWindow.on('closed', function () {
    mainWindow = null;
  });
}

ipcMain.handle('state:get', function () {
  return store.getState();
});

ipcMain.handle('ack:set', function (_event, deviceId) {
  if (typeof deviceId !== 'string' || deviceId.trim().length === 0) {
    throw new Error('ack:set requires a non-empty deviceId string');
  }
  return store.ack(deviceId.trim());
});

ipcMain.handle('chat:send', async function (_event, text) {
  if (typeof text !== 'string' || text.trim().length === 0) {
    throw new Error('chat:send requires a non-empty text string');
  }
  return assistant.respond(text.trim(), store.getState(), {
    runCommand: async function (command) {
      return runTerminalCommand(command);
    }
  });
});

ipcMain.handle('term:run', async function (_event, payload) {
  const command = payload && typeof payload === 'object' ? payload.command : undefined;
  if (typeof command !== 'string' || command.trim().length === 0) {
    throw new Error('term:run requires {command:string}');
  }
  return runTerminalCommand(command);
});

app.whenReady().then(function () {
  store = createStateStore({
    acksPath: path.join(app.getPath('userData'), 'acks.json')
  });

  Menu.setApplicationMenu(Menu.buildFromTemplate([]));

  createWindow();
  armSmokeWatchdog();

  app.on('activate', function () {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', function () {
  app.quit();
});

if (process.env.THRONE_DEBUG_CORE === '1') {
  console.log('[main] fleet-core schema:', fleetCore.SCHEMA);
}
