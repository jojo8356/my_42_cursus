<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Now showing · Cinema</title>
  <link rel="stylesheet" href="${contextPath}/assets/css/cinema.css">
</head>
<body>
<header class="topbar"><a class="brand" href="${contextPath}/sessions">CINEMA<span> / NOW SHOWING</span></a><nav><a class="active" href="${contextPath}/sessions">Schedule</a><a href="${contextPath}/profile">Profile</a></nav><form method="post" action="${contextPath}/logout" class="logout-form"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="button button-secondary" type="submit">Sign out</button></form></header>
<main class="page-shell">
  <section class="hero"><p class="eyebrow">YOUR NEXT NIGHT OUT</p><h1>Stories look better<br>on the <em>big screen.</em></h1><p class="muted">Explore upcoming screenings and discover your next favourite film.</p></section>
  <section class="section-block" data-session-search data-context-path="${contextPath}">
    <div class="search-heading"><div><p class="eyebrow">LIVE SEARCH · EXERCISE 01</p><h2>Screening schedule</h2></div><label class="search-box"><span aria-hidden="true">⌕</span><input id="film-search" type="search" autocomplete="off" placeholder="Search by film title" aria-label="Search sessions by film title"></label></div>
    <p id="search-status" class="muted" role="status" aria-live="polite">Showing ${sessions?size} scheduled screening(s).</p>
    <div id="session-results" class="session-grid">
      <#list sessions as session><article class="session-card"><a class="poster-link" href="${contextPath}/sessions/${session.id}"><img src="${contextPath}${session.film.posterUrl}" alt="Poster for ${session.film.name}" loading="lazy"></a><div class="session-card-body"><p class="eyebrow">${session.scheduleDisplay}</p><h3><a href="${contextPath}/sessions/${session.id}">${session.film.name}</a></h3><p class="muted">${session.hall.name} · ${session.hall.seatCount} seats</p><p class="price">€${session.ticketPrice?string["0.00"]}</p></div></article></#list>
      <#if !sessions?has_content><p class="empty-state">No upcoming screenings have been scheduled yet.</p></#if>
    </div>
  </section>
</main>
<footer class="site-footer">Cinema · Spring MVC, Hibernate &amp; Freemarker</footer>
<script src="${contextPath}/assets/js/session-search.js" defer></script>
</body>
</html>
