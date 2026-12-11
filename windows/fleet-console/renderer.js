'use strict';

/*
 * THRONE][OS Fleet Console — renderer.
 * v1: pulls state through the throne bridge; renders console cards.
 * v2: view switching (Console/CHAT/TERMINAL), chat with the offline
 * assistant, terminal bridge with persistent cwd + history.
 * CSP allows only same-origin assets; all text inserted via textContent.
 */

(function () {
  var core = window.FleetCore;

  /* ============================== shared ============================== */

  function el(tag, className, text) {
    var node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = text;
    return node;
  }

  function setError(container, message) {
    container.replaceChildren(el('p', 'loading', 'Failed to load fleet state: ' + message));
  }

  /* ======================== view switching ============================ */

  var views = { console: document.getElementById('view-console'),
                chat: document.getElementById('view-chat'),
                terminal: document.getElementById('view-terminal') };

  Array.prototype.forEach.call(document.querySelectorAll('.nav-item[data-view]'), function (link) {
    link.addEventListener('click', function (event) {
      event.preventDefault();
      var name = link.getAttribute('data-view');
      Object.keys(views).forEach(function (key) {
        views[key].hidden = key !== name;
      });
      Array.prototype.forEach.call(document.querySelectorAll('.nav-item[data-view]'), function (item) {
        var active = item === link;
        item.classList.toggle('active', active);
        if (active) item.setAttribute('aria-current', 'page');
        else item.removeAttribute('aria-current');
      });
      if (name === 'chat') document.getElementById('chat-input').focus();
      if (name === 'terminal') document.getElementById('term-input').focus();
    });
  });

  /* ====================== console view (v1 law) ======================= */

  var gridEl = document.getElementById('device-grid');
  var stripEl = document.getElementById('summary-strip');
  var state = null;

  var GLYPHS = { clear: '\u25CF', watch: '\u25D0', alert: '\u25CF' }; /* ● ◐ ● */
  var LABELS = { clear: 'CLEAR', watch: 'WATCH', alert: 'ALERT' };

  var summary = { total: 0, online: 0, offline: 0, alert: 0, watch: 0 };

  function chip(summaryKey, label) {
    var chipEl = el('span', 'chip');
    chipEl.appendChild(el('span', 'count', String(summary[summaryKey])));
    chipEl.appendChild(el('span', 'label', label));
    chipEl.setAttribute('aria-label', summary[summaryKey] + ' ' + label.toLowerCase());
    return chipEl;
  }

  function renderSummary() {
    var frag = document.createDocumentFragment();
    frag.appendChild(chip('online', 'ONLINE'));
    frag.appendChild(chip('offline', 'OFFLINE'));
    frag.appendChild(chip('alert', 'ALERT'));
    stripEl.replaceChildren(frag);
  }

  function row(keyLabel, valueText) {
    var rowEl = el('div', 'row');
    rowEl.appendChild(el('span', 'k', keyLabel));
    rowEl.appendChild(el('span', 'v', valueText));
    return rowEl;
  }

  function gb(mbValue) {
    return Math.round((mbValue / 1024) * 10) / 10;
  }

  function fmtStorage(freeMb, totalMb) {
    return gb(freeMb).toFixed(1) + ' GB free of ' + gb(totalMb).toFixed(1) + ' GB';
  }

  function fmtUptime(uptimeMin) {
    return (uptimeMin / 60).toFixed(1) + ' h';
  }

  /* lastSeenIso carries an explicit +03:00 offset; rendering the embedded
     clock time avoids locale/timezone drift between machines. */
  function fmtLastSeen(iso) {
    return 'Seen ' + String(iso).slice(11, 16);
  }

  function cardEl(d) {
    var card = el('article', 'card');
    card.setAttribute('aria-label', d.name + ' device card');

    var head = el('div', 'card-head');
    var titleWrap = el('div');
    titleWrap.appendChild(el('div', 'card-title', d.name));
    titleWrap.appendChild(el('div', 'card-model', d.model));
    head.appendChild(titleWrap);
    head.appendChild(el('span', 'role-tag', d.role));
    card.appendChild(head);

    var statusRow = el('div', 'status-row');
    var dot = el('span', 'dot ' + (d.agentOnline ? 'online' : 'offline'));
    dot.setAttribute('role', 'img');
    dot.setAttribute('aria-label', d.agentOnline ? 'Agent online' : 'Agent offline');
    statusRow.appendChild(dot);
    statusRow.appendChild(document.createTextNode(fmtLastSeen(d.lastSeenIso) + ' \u00B7 ' + d.osVersion));
    card.appendChild(statusRow);

    var rows = el('div', 'rows');
    if (typeof d.batteryPct === 'number') rows.appendChild(row('Battery', d.batteryPct + '%'));
    rows.appendChild(row('Storage', fmtStorage(d.storageFreeMb, d.totalStorageMb)));
    if (typeof d.uptimeMin === 'number') rows.appendChild(row('Uptime', fmtUptime(d.uptimeMin)));
    rows.appendChild(row('VPN', d.vpnActive ? 'Active' : 'Not active'));
    card.appendChild(rows);

    var foot = el('div', 'card-foot');
    var pill = el('span', 'pill pill-' + d.threatLevel, GLYPHS[d.threatLevel] + ' ' + LABELS[d.threatLevel]);
    pill.setAttribute('role', 'status');
    pill.setAttribute('aria-label', 'Threat level ' + LABELS[d.threatLevel].toLowerCase());
    foot.appendChild(pill);

    if (d.threatLevel !== 'clear') {
      if (d.acked) {
        foot.appendChild(el('span', 'pill pill-acked', '\u2713 ACKED'));
      } else {
        var btn = el('button', 'btn', 'ACK');
        btn.type = 'button';
        btn.setAttribute('aria-label', 'Acknowledge ' + LABELS[d.threatLevel].toLowerCase() + ' threat for ' + d.name);
        btn.addEventListener('click', function () { onAck(d.id, btn); });
        foot.appendChild(btn);
      }
    }
    card.appendChild(foot);

    return card;
  }

  function render() {
    if (!state) return;
    summary = core.computeSummary(state.devices);
    renderSummary();
    var frag = document.createDocumentFragment();
    state.devices.forEach(function (d) { frag.appendChild(cardEl(d)); });
    gridEl.replaceChildren(frag);
  }

  function onAck(deviceId, btn) {
    btn.disabled = true;
    btn.textContent = 'ACK\u2026';
    window.throne.ack(deviceId)
      .then(function (nextState) {
        adopt(nextState);
      })
      .catch(function (err) {
        btn.disabled = false;
        btn.textContent = 'ACK';
        window.console && window.console.error('[throne] ack failed:', err);
      });
  }

  function adopt(rawState) {
    state = core.parseState(typeof rawState === 'string' ? rawState : JSON.stringify(rawState));
    render();
    initChatIfIdle(state);
  }

  /* ========================== chat view (v2) ========================== */

  var chatThread = document.getElementById('chat-thread');
  var chatForm = document.getElementById('chat-form');
  var chatInput = document.getElementById('chat-input');
  var chatSend = document.getElementById('chat-send');
  var chatReady = false;

  function appendBubble(className, lines, sender) {
    var bubble = el('div', 'msg ' + className, Array.isArray(lines) ? lines.join('\n') : String(lines));
    if (sender) bubble.setAttribute('data-sender', sender);
    chatThread.appendChild(bubble);
    chatThread.scrollTop = chatThread.scrollHeight;
    return bubble;
  }

  function initChatIfIdle(currentState) {
    if (chatReady) return;
    chatReady = true;
    appendBubble('sys',
      'Fleet assistant ready. Offline; answers come from the local snapshot of ' +
      currentState.fleet + '. Type help for intents.');
  }

  function sendChat() {
    var text = chatInput.value.trim();
    if (!text) return;
    chatInput.value = '';
    chatInput.style.height = 'auto';
    appendBubble('user', text, 'user');

    chatSend.disabled = true;
    window.throne.chat(text)
      .then(function (reply) {
        var prefix = reply.kind === 'command' ? null : null; /* kinds share rendering */
        appendBubble(prefix === null ? 'bot' : 'bot', reply.lines, reply.kind);
      })
      .catch(function (err) {
        appendBubble('bot', ['Assistant unavailable: ' + (err && err.message ? err.message : String(err))]);
      })
      .then(function () {
        chatSend.disabled = false;
        chatInput.focus();
      });
  }

  chatForm.addEventListener('submit', function (event) {
    event.preventDefault();
    sendChat();
  });

  chatInput.addEventListener('keydown', function (event) {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault();
      sendChat();
    }
  });

  chatInput.addEventListener('input', function () {
    chatInput.style.height = 'auto';
    chatInput.style.height = Math.min(chatInput.scrollHeight, 120) + 'px';
  });

  /* ======================== terminal view (v2) ========================= */

  var termOut = document.getElementById('term-output');
  var termForm = document.getElementById('term-form');
  var termInput = document.getElementById('term-input');
  var termPrompt = document.getElementById('term-prompt');
  var termHistory = [];
  var historyIndex = 0;
  var TERM_MAX_LINES = 500;
  var TERM_HISTORY_MAX = 50;

  function trimTermOutput() {
    while (termOut.childNodes.length > TERM_MAX_LINES) {
      termOut.removeChild(termOut.firstChild);
    }
    termOut.scrollTop = termOut.scrollHeight;
  }

  function appendTermLine(className, text) {
    termOut.appendChild(el('div', className, text));
    trimTermOutput();
  }

  function setCwdPrompt(cwd) {
    if (typeof cwd === 'string' && cwd) termPrompt.textContent = 'CWD>';
    termPrompt.title = cwd || '';
  }

  function shortCwd(cwd) {
    return String(cwd || '').length > 38 ? '\u2026' + String(cwd).slice(-37) : String(cwd || '');
  }

  function runTermCommand(command) {
    appendTermLine('t-meta', shortCwd(termPrompt.title) + '> ' + command);
    termHistory.push(command);
    if (termHistory.length > TERM_HISTORY_MAX) termHistory.shift();
    historyIndex = termHistory.length;

    window.throne.term(command)
      .then(function (result) {
        (result.lines || []).forEach(function (line) {
          appendTermLine(result.code === 0 ? '' : 't-err', line);
        });
        appendTermLine('t-meta', '[' + result.code + '] cwd ' + result.cwd);
        setCwdPrompt(result.cwd);
        termOut.scrollTop = termOut.scrollHeight;
      })
      .catch(function (err) {
        appendTermLine('t-err', 'Bridge error: ' + (err && err.message ? err.message : String(err)));
      });
  }

  termForm.addEventListener('submit', function (event) {
    event.preventDefault();
    var command = termInput.value.trim();
    if (!command) return;
    termInput.value = '';
    runTermCommand(command);
  });

  termInput.addEventListener('keydown', function (event) {
    if (event.key === 'ArrowUp') {
      if (historyIndex > 0) {
        historyIndex -= 1;
        termInput.value = termHistory[historyIndex] || '';
      }
      event.preventDefault();
    } else if (event.key === 'ArrowDown') {
      if (historyIndex < termHistory.length) {
        historyIndex += 1;
        termInput.value = termHistory[historyIndex] || '';
      }
      event.preventDefault();
    }
  });

  /* ============================= bootstrap ============================= */

  function init() {
    appendTermLine('t-meta', 'THRONE][OS terminal bridge. Commands run under cmd.exe in the session directory.');
    window.throne.requestState()
      .then(adopt)
      .catch(function (err) {
        setError(gridEl, String(err && err.message ? err.message : err));
      });
  }

  init();
})();
