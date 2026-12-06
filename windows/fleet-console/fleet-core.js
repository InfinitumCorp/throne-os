/*
 * THRONE][OS Fleet Console — shared pure logic.
 * Runs identically in the Electron main process (CommonJS) and in the
 * renderer (browser global window.FleetCore). No dependencies.
 */
'use strict';

(function (root, factory) {
  if (typeof module === 'object' && module.exports) {
    module.exports = factory();
  } else {
    root.FleetCore = factory();
  }
})(typeof self !== 'undefined' ? self : this, function () {
  var SCHEMA = 'fleet-health.v1';
  var THREAT_LEVELS = ['clear', 'watch', 'alert'];
  var REQUIRED_UNITS = { battery: 'PCT', storage: 'MB', uptime: 'MIN' };

  function fail(reasons) {
    throw new Error('invalid fleet-health.v1 payload: ' + reasons.join('; '));
  }

  function isInt(value) {
    return typeof value === 'number' && Number.isFinite(value) && Number.isInteger(value);
  }

  function isNonEmptyString(value) {
    return typeof value === 'string' && value.trim().length > 0;
  }

  function validateDevice(raw, reasons, index) {
    var where = 'devices[' + index + ']';
    var d = raw;

    if (!d || typeof d !== 'object' || Array.isArray(d)) {
      reasons.push(where + ' must be an object');
      return null;
    }

    ['id', 'name', 'model', 'platform', 'role', 'osVersion', 'lastSeenIso'].forEach(function (key) {
      if (!isNonEmptyString(d[key])) reasons.push(where + '.' + key + ' must be a non-empty string');
    });

    if (typeof d.lastSeenIso === 'string' && isNaN(Date.parse(d.lastSeenIso))) {
      reasons.push(where + '.lastSeenIso must be an ISO date-time');
    }

    if (typeof d.agentOnline !== 'boolean') reasons.push(where + '.agentOnline must be a boolean');
    if (typeof d.vpnActive !== 'boolean') reasons.push(where + '.vpnActive must be a boolean');

    if (isInt(d.storageFreeMb) && isInt(d.totalStorageMb)) {
      if (d.storageFreeMb <= 0) reasons.push(where + '.storageFreeMb must be > 0');
      if (d.totalStorageMb <= 0) reasons.push(where + '.totalStorageMb must be > 0');
      if (d.storageFreeMb > d.totalStorageMb) reasons.push(where + '.storageFreeMb exceeds totalStorageMb');
    } else {
      reasons.push(where + '.storageFreeMb/totalStorageMb must be integers (MB)');
    }

    if (THREAT_LEVELS.indexOf(d.threatLevel) === -1) {
      reasons.push(where + '.threatLevel must be one of ' + THREAT_LEVELS.join('|'));
    }

    if (d.batteryPct !== undefined && d.batteryPct !== null) {
      if (!isInt(d.batteryPct) || d.batteryPct < 0 || d.batteryPct > 100) {
        reasons.push(where + '.batteryPct must be an integer in [0..100]');
      }
    }

    if (d.uptimeMin !== undefined && d.uptimeMin !== null) {
      if (!isInt(d.uptimeMin) || d.uptimeMin <= 0) {
        reasons.push(where + '.uptimeMin must be an integer > 0');
      }
    }

    return {
      id: d.id,
      name: d.name,
      model: d.model,
      platform: d.platform,
      role: d.role,
      agentOnline: d.agentOnline,
      lastSeenIso: d.lastSeenIso,
      batteryPct: d.batteryPct === undefined ? null : d.batteryPct,
      storageFreeMb: d.storageFreeMb,
      totalStorageMb: d.totalStorageMb,
      uptimeMin: d.uptimeMin === undefined ? null : d.uptimeMin,
      vpnActive: d.vpnActive,
      threatLevel: d.threatLevel,
      osVersion: d.osVersion,
      acked: d.acked === true
    };
  }

  /**
   * parseState(jsonOrObject) -> normalized state object.
   * Throws Error listing every violation for schema fleet-health.v1.
   */
  function parseState(input) {
    var reasons = [];
    var data = input;

    if (typeof input === 'string') {
      try {
        data = JSON.parse(input);
      } catch (err) {
        fail(['JSON parse failed: ' + err.message]);
      }
    }

    if (!data || typeof data !== 'object' || Array.isArray(data)) {
      fail(['payload must be an object']);
    }

    if (data.schema !== SCHEMA) {
      reasons.push('schema expected "' + SCHEMA + '" got "' + String(data.schema) + '"');
    }

    var units = data.units;
    if (!units || typeof units !== 'object' || Array.isArray(units)) {
      reasons.push('units object missing ({"battery":"PCT","storage":"MB","uptime":"MIN"} required)');
    } else {
      Object.keys(REQUIRED_UNITS).forEach(function (key) {
        if (units[key] !== REQUIRED_UNITS[key]) {
          reasons.push('units.' + key + ' expected "' + REQUIRED_UNITS[key] + '" got "' + String(units[key]) + '"');
        }
      });
    }

    if (!Array.isArray(data.devices) || data.devices.length === 0) {
      reasons.push('devices must be a non-empty array');
    }

    if (reasons.length) fail(reasons);

    var devices = [];
    data.devices.forEach(function (raw, i) {
      var normalized = validateDevice(raw, reasons, i);
      if (normalized) devices.push(normalized);
    });

    if (reasons.length) fail(reasons);

    return {
      schema: data.schema,
      units: {
        battery: units.battery,
        storage: units.storage,
        uptime: units.uptime
      },
      fleet: isNonEmptyString(data.fleet) ? data.fleet : SCHEMA,
      notes: typeof data.notes === 'string' ? data.notes : '',
      devices: devices
    };
  }

  /**
   * computeSummary(devices) -> { total, online, offline, alert, watch }.
   * ONLINE/OFFLINE derive from agentOnline; ALERT/WATCH from threatLevel
   * regardless of connectivity (an offline device can still be hot).
   */
  function computeSummary(devices) {
    var list = Array.isArray(devices) ? devices : [];
    var summary = { total: list.length, online: 0, offline: 0, alert: 0, watch: 0 };
    list.forEach(function (d) {
      if (!d) return;
      if (d.agentOnline) summary.online += 1; else summary.offline += 1;
      if (d.threatLevel === 'alert') summary.alert += 1;
      else if (d.threatLevel === 'watch') summary.watch += 1;
    });
    return summary;
  }

  /**
   * applyAck(state, deviceId) -> NEW state (pure, no mutation) with the
   * matching device flagged acked:true. Throws for unknown device.
   */
  function applyAck(state, deviceId) {
    if (!state || typeof state !== 'object') throw new Error('applyAck: state object required');
    if (typeof deviceId !== 'string' || deviceId.length === 0) throw new Error('applyAck: deviceId string required');
    var found = (state.devices || []).some(function (d) { return d && d.id === deviceId; });
    if (!found) throw new Error('applyAck: unknown device "' + deviceId + '"');
    var devices = state.devices.map(function (d) {
      if (d && d.id === deviceId) {
        var copy = {};
        Object.keys(d).forEach(function (k) { copy[k] = d[k]; });
        copy.acked = true;
        return copy;
      }
      return d;
    });
    var next = {};
    Object.keys(state).forEach(function (k) { next[k] = state[k]; });
    next.devices = devices;
    return next;
  }

  return {
    SCHEMA: SCHEMA,
    THREAT_LEVELS: THREAT_LEVELS.slice(),
    REQUIRED_UNITS: { battery: 'PCT', storage: 'MB', uptime: 'MIN' },
    parseState: parseState,
    computeSummary: computeSummary,
    applyAck: applyAck
  };
});
