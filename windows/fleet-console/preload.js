'use strict';

/*
 * THRONE][OS Fleet Console — preload bridge.
 * Exactly this public surface; contextIsolation stays on.
 */

const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('throne', {
  requestState: async () => ipcRenderer.invoke('state:get'),
  ack: (deviceId) => ipcRenderer.invoke('ack:set', deviceId),
  chat: (text) => ipcRenderer.invoke('chat:send', text),
  term: (command) => ipcRenderer.invoke('term:run', { command })
});
