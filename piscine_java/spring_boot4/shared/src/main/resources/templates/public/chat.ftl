<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>${film.name} · Film chat</title>
  <link rel="stylesheet" href="${contextPath}/assets/css/cinema.css">
</head>
<body>
<header class="topbar"><a class="brand" href="${contextPath}/sessions">CINEMA<span> / FILM CHAT</span></a><nav><a href="${contextPath}/sessions">Schedule</a><a href="${contextPath}/sessions">Back to films</a><a href="${contextPath}/profile">Profile</a></nav><form method="post" action="${contextPath}/logout" class="logout-form"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="button button-secondary" type="submit">Sign out</button></form></header>
<main class="page-shell" id="chat-root" data-film-id="${filmId}" data-context-path="${contextPath}">
  <section class="page-heading"><p class="eyebrow">COMMUNITY ROOM · FILM #${film.id}</p><h1>${film.name}</h1><p class="muted">Messages are shared live and stored for your next visit.</p></section>
  <div class="chat-layout">
    <section class="panel chat-panel"><div class="section-title"><h2>Discussion</h2><span id="connection-status" class="status-pill">Connecting…</span></div>
      <ol id="message-list" class="message-list" aria-live="polite"><#list chatMessages as message><li class="message-item"><div class="message-meta"><strong>${message.author}</strong><time>${message.dateTime}</time></div><p>${message.content}</p></li><#else><li id="empty-chat" class="empty-state">Start the conversation with a kind hello.</li></#list></ol>
      <form id="chat-form" class="chat-form"><label class="visually-hidden" for="chat-content">Your message</label><input id="chat-content" name="content" maxlength="1000" autocomplete="off" required placeholder="Share a thought about the film…"><button class="button" type="submit">Send</button></form>
      <p class="form-note">You appear as Visitor <span>${browserId?substring(0, 8)}</span>. Messages are limited to 1,000 characters.</p>
    </section>
    <aside class="side-column">
      <section class="panel"><h2>Upload an avatar</h2><p class="muted">PNG or JPEG, up to 5 MiB. Each file gets a unique name.</p><form method="post" action="${contextPath}/images" enctype="multipart/form-data" class="stack-form">
        <input type="hidden" name="_csrf" value="${csrfToken}"><input type="hidden" name="filmId" value="${filmId}">
        <label>Choose image<input type="file" name="image" accept="image/png,image/jpeg" required></label><button class="button button-secondary" type="submit">Upload image</button>
      </form><#if uploadedImages?has_content><ul class="file-list"><#list uploadedImages as image><li><a href="${contextPath}${image.url}" target="_blank" rel="noopener noreferrer">${image.originalName}</a></li></#list></ul><#else><p class="empty-state compact">Your uploaded images will appear here.</p></#if></section>
      <section class="panel"><h2>Recent chat visits</h2><p class="muted">Visit times are recorded for abuse prevention. IP addresses are visible to administrators only.</p><#if visitorEvents?has_content><div class="table-wrap"><table><thead><tr><th>Browser</th><th>Date / time</th><#if canViewVisitorIps><th>IP address</th></#if></tr></thead><tbody><#list visitorEvents as event><tr><td>${event.browser}</td><td>${event.dateTime}</td><#if canViewVisitorIps><td>${event.ipAddress}</td></#if></tr></#list></tbody></table></div><#else><p class="empty-state compact">No visits recorded yet.</p></#if></section>
    </aside>
  </div>
</main>
<script src="${contextPath}/assets/js/chat.js" defer></script>
</body>
</html>
