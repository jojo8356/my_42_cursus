<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>${session.film.name} · Cinema</title>
  <link rel="stylesheet" href="${contextPath}/assets/css/cinema.css">
</head>
<body>
<header class="topbar"><a class="brand" href="${contextPath}/sessions">CINEMA<span> / SCREENING</span></a><nav><a href="${contextPath}/sessions">Schedule</a><a href="${contextPath}/profile">Profile</a></nav><form method="post" action="${contextPath}/logout" class="logout-form"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="button button-secondary" type="submit">Sign out</button></form></header>
<main class="page-shell detail-shell">
  <a class="back-link" href="${contextPath}/sessions">← Back to schedule</a>
  <article class="detail-card"><img class="detail-poster" src="${contextPath}${session.film.posterUrl}" alt="Poster for ${session.film.name}"><div class="detail-copy"><p class="eyebrow">${session.longDateTimeDisplay}</p><h1>${session.film.name}</h1><p class="muted">Released ${session.film.releaseYear} · Age ${session.film.ageRestriction}+</p><p class="description">${session.film.description}</p><dl class="facts"><div><dt>Hall</dt><dd>${session.hall.name} · ${session.hall.seatCount} seats</dd></div><div><dt>Ticket</dt><dd>€${session.ticketPrice?string["0.00"]}</dd></div></dl><a class="button" href="${contextPath}/films/${session.film.id}/chat">Join the film discussion</a></div></article>
</main>
</body>
</html>
