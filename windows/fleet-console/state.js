'use strict';

/*
 * THRONE][OS Fleet Console — main-side state store.
 * Loads the bundled seed (data/fleet-seed.json), validates it through
 * fleet-core, then merges persisted acknowledgements from acks.json
 * (in-memory plain-object map kept in sync with disk on every ack).
 */

const fs = require('fs');
const path = require('path');
const core = require('./fleet-core');

const SEED_PATH = path.join(__dirname, 'data', 'fleet-seed.json');

function createStateStore(options) {
  const opts = options || {};
  const acksPath = opts.acksPath;
  if (!acksPath || typeof acksPath !== 'string') {
    throw new Error('createStateStore: acksPath (userData/acks.json) is required');
  }

  const seed = core.parseState(fs.readFileSync(SEED_PATH, 'utf8'));
  let acks = readAcks();
  let devices = seed.devices.map(function (d) {
    return acks[d.id] ? Object.assign({}, d, { acked: true }) : Object.assign({}, d);
  });

  function readAcks() {
    try {
      const raw = JSON.parse(fs.readFileSync(acksPath, 'utf8'));
      const map = {};
      if (raw && typeof raw === 'object' && !Array.isArray(raw)) {
        Object.keys(raw).forEach(function (key) {
          const entry = raw[key];
          if (key && entry && typeof entry === 'object' && !Array.isArray(entry)) {
            map[key] = entry;
          }
        });
      }
      return map;
    } catch (err) {
      if (err && err.code !== 'ENOENT') {
        console.warn('[state] acks.json unreadable, starting clean:', err.message);
      }
      return {};
    }
  }

  function writeAcks() {
    fs.mkdirSync(path.dirname(acksPath), { recursive: true });
    fs.writeFileSync(acksPath, JSON.stringify(acks, null, 2) + '\n');
  }

  function snapshot() {
    return {
      schema: seed.schema,
      units: Object.assign({}, seed.units),
      fleet: seed.fleet,
      notes: seed.notes,
      devices: devices.map(function (d) { return Object.assign({}, d); })
    };
  }

  return {
    getState: function () {
      return snapshot();
    },
    ack: function (deviceId) {
      const current = snapshot();
      const next = core.applyAck(current, String(deviceId));
      devices = next.devices.map(function (d) { return Object.assign({}, d); });
      acks = Object.assign({}, acks);
      acks[String(deviceId)] = { ackedAt: new Date().toISOString() };
      writeAcks();
      return this.getState();
    }
  };
}

module.exports = { createStateStore, SEED_PATH };
