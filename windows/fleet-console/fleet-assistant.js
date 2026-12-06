'use strict';

/*
 * THRONE][OS Fleet Assistant — offline pure logic (no network calls).
 * respond(text, state, hooks) -> Promise<{kind:'text'|'command', lines[]}>
 * hooks: { runCommand: async(command) => {code, cwd, lines} }
 * Answers quote real parsed fleet-health.v1 state values. Brand voice:
 * ink on paper, precise sentences, no emoji, no exclamation marks.
 */

(function (root, factory) {
  if (typeof module === 'object' && module.exports) {
    module.exports = factory();
  } else {
    root.FleetAssistant = factory();
  }
})(typeof self !== 'undefined' ? self : this, function () {

  function computeSummary(devices) {
    var list = Array.isArray(devices) ? devices : [];
    var s = { total: list.length, online: 0, offline: 0, alert: 0, watch: 0 };
    list.forEach(function (d) {
      if (!d) return;
      if (d.agentOnline) s.online += 1; else s.offline += 1;
      if (d.threatLevel === 'alert') s.alert += 1;
      else if (d.threatLevel === 'watch') s.watch += 1;
    });
    return s;
  }

  function hoursSince(iso) {
    var ms = Date.now() - Date.parse(iso);
    if (!isFinite(ms)) return null;
    return Math.round((ms / 3600000) * 10) / 10;
  }

  function gb(mb) {
    return Math.round((mb / 1024) * 10) / 10;
  }

  function level(tag) {
    return String(tag || '').toUpperCase();
  }

  function deviceLine(d) {
    var h = hoursSince(d.lastSeenIso);
    return d.name + ' \u2014 ' + (d.agentOnline ? 'online' : 'offline') +
      ', threat ' + level(d.threatLevel) +
      (h === null ? '' : ', last seen ' + h + ' h ago');
  }

  function respond(text, state, hooks) {
    var input = String(text == null ? '' : text).trim();
    var devices = (state && Array.isArray(state.devices)) ? state.devices : [];

    /* Slash commands ride the same executor as the terminal view. */
    if (input.charAt(0) === '/') {
      var command = input.slice(1).trim();
      if (!command) {
        return Promise.resolve({ kind: 'command', lines: ['Empty command after "/". Nothing was executed.'] });
      }
      if (!hooks || typeof hooks.runCommand !== 'function') {
        return Promise.resolve({ kind: 'command', lines: ['Command execution is unavailable in this context.'] });
      }
      return Promise.resolve()
        .then(function () { return hooks.runCommand(command); })
        .then(function (result) {
          var lines = (result && Array.isArray(result.lines)) ? result.lines.slice() : [];
          lines.push((result && typeof result.cwd === 'string' ? '(' + result.cwd + ') ' : '') +
            'exit code ' + String(result ? result.code : '?'));
          return { kind: 'command', lines: lines };
        })
        .catch(function (err) {
          return { kind: 'command', lines: ['Command failed: ' + (err && err.message ? err.message : String(err))] };
        });
    }

    var lower = input.toLowerCase();

    if (lower.indexOf('help') !== -1) {
      return Promise.resolve({ kind: 'text', lines: [
        'Available intents:',
        'status \u2014 fleet totals and per-device state',
        'offline \u2014 devices whose agent is unreachable',
        'alerts \u2014 devices at WATCH or ALERT',
        'vpn \u2014 VPN coverage across the fleet',
        'storage \u2014 free space per device',
        '"/command" \u2014 run a local command via the terminal bridge'
      ] });
    }

    if (lower.indexOf('status') !== -1 || lower.indexOf('summary') !== -1 ||
        lower.indexOf('fleet') !== -1 || lower.indexOf('health') !== -1) {
      var s = computeSummary(devices);
      var lines = [
        'Fleet ' + state.fleet + ': ' + s.total + ' devices.',
        s.online + ' ONLINE / ' + s.offline + ' OFFLINE. Threats: ' + s.alert + ' ALERT, ' + s.watch + ' WATCH.'
      ].concat(devices.map(deviceLine));
      return Promise.resolve({ kind: 'text', lines: lines });
    }

    if (lower.indexOf('offline') !== -1) {
      var off = devices.filter(function (d) { return !d.agentOnline; });
      if (off.length === 0) {
        return Promise.resolve({ kind: 'text', lines: ['Every agent reported in. No offline devices.'] });
      }
      return Promise.resolve({ kind: 'text', lines: [off.length + ' offline:'].concat(off.map(deviceLine)) });
    }

    if (lower.indexOf('alert') !== -1 || lower.indexOf('watch') !== -1 || lower.indexOf('threat') !== -1) {
      var hot = devices.filter(function (d) { return d.threatLevel && d.threatLevel !== 'clear'; });
      if (hot.length === 0) {
        return Promise.resolve({ kind: 'text', lines: ['No WATCH or ALERT devices. All clear.'] });
      }
      return Promise.resolve({ kind: 'text', lines: [hot.length + ' devices need attention:'].concat(hot.map(deviceLine)) });
    }

    if (lower.indexOf('vpn') !== -1) {
      var active = devices.filter(function (d) { return d.vpnActive; });
      var down = devices.filter(function (d) { return !d.vpnActive; });
      var vpnLines = ['VPN: ' + active.length + ' of ' + devices.length + ' devices tunnelled.'];
      if (down.length) vpnLines = vpnLines.concat(down.map(function (d) { return d.name + ' \u2014 VPN not active.'; }));
      return Promise.resolve({ kind: 'text', lines: vpnLines });
    }

    if (lower.indexOf('storage') !== -1 || lower.indexOf('disk') !== -1 || lower.indexOf('space') !== -1) {
      var storLines = devices.map(function (d) {
        var pct = d.totalStorageMb > 0 ? Math.round((d.storageFreeMb / d.totalStorageMb) * 1000) / 10 : 0;
        return d.name + ' \u2014 ' + gb(d.storageFreeMb) + ' GB free of ' + gb(d.totalStorageMb) + ' GB (' + pct + '%)';
      }).sort(function (a, b) { return a.localeCompare(b); });
      return Promise.resolve({ kind: 'text', lines: ['Free storage per device:'].concat(storLines) });
    }

    if (/^(hi|hello|hey|greetings)\b/.test(lower) || lower.indexOf('who are you') !== -1) {
      return Promise.resolve({ kind: 'text', lines: [
        'I am the ' + state.fleet + ' fleet assistant, resident in this console.',
        'I answer from the local fleet-health.v1 snapshot. No network, no cloud.',
        'Type "help" for intents, or "/dir" to exercise the terminal bridge.'
      ] });
    }

    return Promise.resolve({ kind: 'text', lines: [
      'I cover fleet matters only: status, offline, alerts, vpn, storage, help.',
      'Commands starting with "/" run locally through the terminal bridge.'
    ] });
  }

  return { respond: respond };
});
