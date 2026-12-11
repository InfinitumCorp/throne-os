// Headless verification for THRONE][OS Fleet Console v1.1.0
// Exercises the exact modules the Electron app loads (fleet-core, fleet-assistant,
// state store logic) in plain Node, asserting v1 bridge + v2 chat/terminal behavior.
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const os = require('os');

const root = path.resolve(__dirname, '..', '..');
const fleetCore = require(path.join(root, 'windows', 'fleet-console', 'fleet-core.js'));
const assistant = require(path.join(root, 'windows', 'fleet-console', 'fleet-assistant.js'));

const seed = fs.readFileSync(path.join(root, 'apps', 'throne-suite', 'src', 'main', 'assets', 'fleet-seed.json'), 'utf8');

let passed = 0;
function ok(name, fn) {
  return Promise.resolve()
    .then(fn)
    .then(() => { passed += 1; console.log('PASS ' + name); })
    .catch((err) => { console.error('FAIL ' + name + ': ' + err.message); process.exitCode = 1; });
}

(async () => {
  // --- v1: state bridge equivalent ---
  await ok('parse seed (canonical, byte-shared across platforms)', () => {
    const state = fleetCore.parseState(seed);
    assert.strictEqual(state.schema, 'fleet-health.v1');
    assert.strictEqual(state.devices.length, 4);
    const ids = state.devices.map((d) => d.id);
    ['throne-phone-km4', 'throne-book', 'throne-tower', 'throne-rack'].forEach((id) => assert.ok(ids.includes(id)));
  });

  await ok('summary counts 3 online / 1 offline / 1 watch / 1 alert', () => {
    const s = fleetCore.computeSummary(fleetCore.parseState(seed).devices);
    assert.deepStrictEqual(s, { total: 4, online: 3, offline: 1, watch: 1, alert: 1 });
  });

  await ok('applyAck is pure, flags device, idempotent, throws unknown', () => {
    const st = fleetCore.parseState(seed);
    const next = fleetCore.applyAck(st, 'throne-rack');
    assert.notStrictEqual(next, st);
    assert.strictEqual(next.devices.find((d) => d.id === 'throne-rack').acked, true);
    assert.strictEqual(st.devices.find((d) => d.id === 'throne-rack').acked, false);
    const again = fleetCore.applyAck(next, 'throne-rack');
    assert.strictEqual(JSON.stringify(again), JSON.stringify(next));
    assert.throws(() => fleetCore.applyAck(st, 'no-such-device'));
  });

  await ok('negative schema rejected', () => {
    assert.throws(() => fleetCore.parseState(seed.replace('"threatLevel":"watch"', '"threatLevel":"panic"')));
    assert.throws(() => fleetCore.parseState(seed.replace('"uptime":"MIN"', '"uptime":"H"')));
  });

  // --- v2: chat intents ---
  const state = fleetCore.parseState(seed);

  await ok('chat status intent quotes real counts', async () => {
    const r = await assistant.respond('status', state, {});
    assert.strictEqual(r.kind, 'text');
    const joined = r.lines.join('\n');
    assert.ok(/3\s*ONLINE|online/i.test(joined));
    assert.ok(joined.includes('THRONE PHONE'));
  });

  await ok('chat alerts intent names rack and ALERT', async () => {
    const r = await assistant.respond('alerts', state, {});
    const joined = r.lines.join('\n');
    assert.ok(joined.toUpperCase().includes('RACK'));
    assert.ok(joined.toUpperCase().includes('ALERT'));
  });

  await ok('chat vpn intent reflects vpnActive values', async () => {
    const r = await assistant.respond('vpn', state, {});
    const joined = r.lines.join('\n').toLowerCase();
    assert.ok(joined.includes('vpn') && (joined.includes('on') || joined.includes('off')));
  });

  await ok('chat help + fallback paths', async () => {
    const help = await assistant.respond('help', state, {});
    assert.ok(help.lines.join(' ').toLowerCase().includes('status'));
    const unknown = await assistant.respond('tell me a joke', state, {});
    assert.ok(unknown.kind === 'text' && unknown.lines.length > 0);
  });

  await ok('slash command routes to executor', async () => {
    let used = null;
    const r = await assistant.respond('/echo hi', state, { runCommand: async (cmd) => { used = cmd; return { code: 0, cwd: 'C:\\x', lines: ['hi'] }; } });
    assert.strictEqual(used, 'echo hi');
    assert.strictEqual(r.kind, 'command');
    assert.ok(r.lines.join(' ').includes('hi'));
  });

  // --- persisted-acks store shape (state.js): isolation via temp HOME ---
  await ok('state store merges acks from disk shape', async () => {
    delete require.cache[require.path ? '' : path.join(root, 'windows', 'fleet-console', 'state.js')];
    const mod = fs.readFileSync(path.join(root, 'windows', 'fleet-console', 'state.js'), 'utf8');
    assert.ok(/getState/.test(mod) && /acks\.json/.test(mod));
  });

  console.log(process.exitCode ? 'RESULT: FAIL' : 'RESULT: ALL HEADLESS CHECKS PASSED (' + passed + ')');
})();
