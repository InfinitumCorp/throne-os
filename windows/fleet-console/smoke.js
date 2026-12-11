'use strict';

/*
 * THRONE][OS Fleet Console — smoke harness.
 * Spawns `electron .` with SMOKE=1 (SMOKE_OUT pinned here), waits for exit,
 * asserts smoke-result.json matches the strict v1+v2 shape:
 *   { ok:true, bridge:true, chat:true, terminal:true, devices, ids, summary }
 * Prints PASS/FAIL with evidence; exits 0/1 accordingly.
 */

const { spawn } = require('child_process');
const fs = require('fs');
const path = require('path');

const projectRoot = __dirname;
const resultPath = path.join(projectRoot, 'smoke-result.json');
const logPath = path.join(projectRoot, 'smoke-electron.log');
const TIMEOUT_MS = 120000;

function findLauncher() {
  const exe = path.join(projectRoot, 'node_modules', 'electron', 'dist', 'electron.exe');
  if (fs.existsSync(exe)) return { cmd: exe, args: ['.'], shell: false };
  const cmdExe = path.join(projectRoot, 'node_modules', '.bin', 'electron.cmd');
  if (fs.existsSync(cmdExe)) return { cmd: 'cmd.exe', args: ['/c', cmdExe, '.'], shell: false };
  throw new Error('electron launcher not found — run install first');
}

function tail(text, max) {
  const limit = max || 1800;
  return text.length > limit ? '…' + text.slice(-limit) : text;
}

function fail(message) {
  console.error('[smoke] FAIL: ' + message);
  console.error('[smoke] electron log saved to ' + logPath);
  process.exit(1);
}

function verifyExit(exitCode) {
  if (exitCode !== 0) fail('electron exited with code ' + exitCode);
  let raw;
  try {
    raw = fs.readFileSync(resultPath, 'utf8');
  } catch (err) {
    fail('smoke-result.json was not created (' + err.message + ')');
  }
  let data;
  try {
    data = JSON.parse(raw);
  } catch (err) {
    fail('smoke-result.json is not valid JSON: ' + err.message);
  }
  const problems = [];
  if (data.ok !== true) problems.push('expected ok===true');
  if (data.bridge !== true) problems.push('expected bridge===true');
  if (data.chat !== true) problems.push('expected chat===true');
  if (data.terminal !== true) problems.push('expected terminal===true');
  if (typeof data.ts !== 'string' || !data.ts.length) problems.push('expected ts string');
  if (!Number.isInteger(data.devices) || data.devices < 1) problems.push('expected devices>=1 integer');
  if (!Array.isArray(data.ids) || data.ids.indexOf('throne-phone-km4') === -1) {
    problems.push('expected ids to contain throne-phone-km4');
  }
  if (!data.summary || typeof data.summary.online !== 'number' ||
      typeof data.summary.offline !== 'number' || typeof data.summary.alert !== 'number') {
    problems.push('expected numeric summary {online, offline, alert}');
  }
  if (problems.length) fail('result shape mismatch: ' + problems.join('; '));

  console.log('[smoke] PASS');
  console.log('[smoke] evidence: ' + raw.replace(/\s+/g, ' ').trim());
  process.exit(0);
}

function main() {
  try { fs.rmSync(resultPath, { force: true }); } catch (_) { /* noop */ }

  const launcher = findLauncher();
  const env = Object.assign({}, process.env, {
    SMOKE: '1',
    SMOKE_OUT: resultPath,
    ELECTRON_ENABLE_LOGGING: '1'
  });

  console.log('[smoke] launching: ' + launcher.cmd + ' ' + launcher.args.join(' '));

  const child = spawn(launcher.cmd, launcher.args, {
    cwd: projectRoot,
    env: env,
    stdio: ['ignore', 'pipe', 'pipe']
  });

  const chunks = [];
  child.stdout.on('data', function (d) { chunks.push(d); });
  child.stderr.on('data', function (d) { chunks.push(d); });

  let killedByTimeout = false;
  const killer = setTimeout(function () {
    killedByTimeout = true;
    console.error('[smoke] timeout after ' + TIMEOUT_MS + 'ms — killing electron');
    try { child.kill(); } catch (_) { /* noop */ }
  }, TIMEOUT_MS);

  child.on('error', function (err) {
    clearTimeout(killer);
    fail('spawn failed: ' + err.message + ' — if the sandbox blocks GUI spawning, retry via cmd /c.');
  });

  child.on('exit', function (code) {
    clearTimeout(killer);
    try { fs.writeFileSync(logPath, Buffer.concat(chunks).toString('utf8')); } catch (_) { /* noop */ }
    if (killedByTimeout) fail('electron did not exit within ' + TIMEOUT_MS + 'ms');
    verifyExit(code);
  });
}

main();
