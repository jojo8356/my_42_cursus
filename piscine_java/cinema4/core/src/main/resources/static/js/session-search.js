(function () {
  'use strict';
  var root = document.querySelector('[data-session-search]');
  var input = document.getElementById('film-search');
  var results = document.getElementById('session-results');
  var status = document.getElementById('search-status');
  if (!root || !input || !results || !status) return;

  var contextPath = root.getAttribute('data-context-path') || '';
  var timer = null;
  var controller = null;

  function makeText(tag, className, text) {
    var node = document.createElement(tag);
    if (className) node.className = className;
    node.textContent = text == null ? '' : String(text);
    return node;
  }

  function render(sessions) {
    results.replaceChildren();
    if (!sessions.length) {
      results.appendChild(makeText('p', 'empty-state', 'No screenings match that title.'));
      return;
    }
    sessions.forEach(function (session) {
      var card = document.createElement('article');
      card.className = 'session-card';
      var link = document.createElement('a');
      link.className = 'poster-link';
      link.href = contextPath + '/sessions/' + encodeURIComponent(session.id);
      var image = document.createElement('img');
      image.alt = 'Poster for ' + session.film.name;
      var poster = session.film.posterUrl || '/assets/images/poster-placeholder.svg';
      image.src = contextPath + (poster.charAt(0) === '/' ? poster : '/' + poster);
      image.loading = 'lazy';
      link.appendChild(image);
      var body = document.createElement('div');
      body.className = 'session-card-body';
      body.appendChild(makeText('p', 'eyebrow', session.dateTime));
      var title = document.createElement('h3');
      var titleLink = document.createElement('a');
      titleLink.href = link.href;
      titleLink.textContent = session.film.name;
      title.appendChild(titleLink);
      body.appendChild(title);
      card.appendChild(link);
      card.appendChild(body);
      results.appendChild(card);
    });
  }

  function search() {
    if (controller) controller.abort();
    controller = new AbortController();
    status.textContent = 'Searching…';
    fetch(contextPath + '/sessions/search?filmName=' + encodeURIComponent(input.value.trim()), {
      headers: { Accept: 'application/json' },
      credentials: 'same-origin',
      signal: controller.signal
    }).then(function (response) {
      if (!response.ok) throw new Error('Search is temporarily unavailable.');
      return response.json();
    }).then(function (payload) {
      var sessions = payload && Array.isArray(payload.sessions) ? payload.sessions : [];
      render(sessions);
      status.textContent = 'Showing ' + sessions.length + ' screening(s).';
    }).catch(function (error) {
      if (error.name === 'AbortError') return;
      status.textContent = 'Could not load screenings. Please try again.';
    });
  }

  input.addEventListener('input', function () {
    window.clearTimeout(timer);
    timer = window.setTimeout(search, 220);
  });
  input.addEventListener('keydown', function (event) {
    if (event.key === 'Escape') {
      input.value = '';
      search();
    }
  });
})();
