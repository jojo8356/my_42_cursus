(function () {
  'use strict';
  var root = document.getElementById('chat-root');
  var form = document.getElementById('chat-form');
  var input = document.getElementById('chat-content');
  var list = document.getElementById('message-list');
  var status = document.getElementById('connection-status');
  if (!root || !form || !input || !list || !status || !window.WebSocket) return;

  var filmId = root.getAttribute('data-film-id');
  var contextPath = root.getAttribute('data-context-path') || '';
  var socket = null;
  var retryTimer = null;
  var retryDelay = 1000;
  var subscriptionId = 'cinema-chat-' + filmId;
  var connected = false;

  function setStatus(text, state) {
    status.textContent = text;
    status.classList.remove('connected', 'disconnected');
    if (state) status.classList.add(state);
  }

  function renderMessage(message) {
    var empty = document.getElementById('empty-chat');
    if (empty) empty.remove();
    var item = document.createElement('li');
    item.className = 'message-item';
    var meta = document.createElement('div');
    meta.className = 'message-meta';
    var author = document.createElement('strong');
    author.textContent = message.author || 'Visitor';
    var time = document.createElement('time');
    time.textContent = message.dateTime || '';
    meta.appendChild(author);
    meta.appendChild(time);
    var content = document.createElement('p');
    content.textContent = message.content || '';
    item.appendChild(meta);
    item.appendChild(content);
    list.appendChild(item);
    while (list.children.length > 20) list.removeChild(list.firstElementChild);
    list.scrollTop = list.scrollHeight;
  }

  function parseFrame(frame) {
    var boundary = frame.indexOf('\n\n');
    if (boundary < 0) return;
    var command = frame.slice(0, boundary).split('\n')[0].replace(/\r$/, '');
    var body = frame.slice(boundary + 2);
    if (command === 'CONNECTED') {
      connected = true;
      retryDelay = 1000;
      setStatus('Live', 'connected');
      socket.send('SUBSCRIBE\nid:' + subscriptionId + '\ndestination:/films/' + filmId + '/chat/messages\nack:auto\n\n\u0000');
    } else if (command === 'MESSAGE') {
      try { renderMessage(JSON.parse(body)); } catch (error) { setStatus('Received an unreadable message.', 'disconnected'); }
    } else if (command === 'ERROR') {
      setStatus('Chat server rejected a message.', 'disconnected');
    }
  }

  function connect() {
    if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) return;
    var scheme = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    socket = new WebSocket(scheme + '//' + window.location.host + contextPath + '/ws');
    setStatus('Connecting…', '');
    socket.onopen = function () {
      socket.send('CONNECT\naccept-version:1.2\nhost:' + window.location.host
        + '\nheart-beat:0,0\n\n\u0000');
    };
    socket.onmessage = function (event) {
      String(event.data).split('\u0000').forEach(parseFrame);
    };
    socket.onerror = function () {
      setStatus('Connection problem', 'disconnected');
    };
    socket.onclose = function () {
      connected = false;
      setStatus('Reconnecting…', 'disconnected');
      window.clearTimeout(retryTimer);
      retryTimer = window.setTimeout(connect, retryDelay);
      retryDelay = Math.min(retryDelay * 2, 30000);
    };
  }

  form.addEventListener('submit', function (event) {
    event.preventDefault();
    var content = input.value.trim();
    if (!content || content.length > 1000) return;
    if (!connected || !socket || socket.readyState !== WebSocket.OPEN) {
      setStatus('Waiting for the chat connection…', 'disconnected');
      return;
    }
    socket.send('SEND\ndestination:/app/films/' + filmId + '/chat/send\ncontent-type:application/json\n\n'
      + JSON.stringify({ content: content }) + '\u0000');
    input.value = '';
    input.focus();
  });

  connect();
})();
