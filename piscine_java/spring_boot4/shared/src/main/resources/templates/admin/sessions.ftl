<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Sessions · Cinema</title>
  <link rel="stylesheet" href="${contextPath}/assets/css/cinema.css">
</head>
<body>
<header class="topbar"><a class="brand" href="${contextPath}/sessions">CINEMA<span> / ADMIN</span></a><nav><a href="${contextPath}/admin/panel/halls">Halls</a><a href="${contextPath}/admin/panel/films">Films</a><a class="active" href="${contextPath}/admin/panel/sessions">Sessions</a><a href="${contextPath}/sessions">Public schedule</a><a href="${contextPath}/profile">Profile</a></nav><form method="post" action="${contextPath}/logout" class="logout-form"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="button button-secondary" type="submit">Sign out</button></form></header>
<main class="page-shell">
  <section class="page-heading"><p class="eyebrow">EXERCISE 00 · MANAGEMENT</p><h1>Screening schedule</h1><p class="muted">Select a film and a hall, then set the start time and ticket price.</p></section>
  <div class="admin-grid">
    <section class="panel"><h2>Schedule a screening</h2>
      <#if films?has_content && halls?has_content><form method="post" action="${contextPath}/admin/panel/sessions" class="stack-form">
        <input type="hidden" name="_csrf" value="${csrfToken}">
        <label>Film<select name="filmId" required><#list films as film><option value="${film.id}">${film.name} (${film.releaseYear})</option></#list></select></label>
        <label>Hall<select name="hallId" required><#list halls as hall><option value="${hall.id}">${hall.name} · ${hall.seatCount} seats</option></#list></select></label>
        <label>Date and time<input type="datetime-local" name="dateTime" required></label>
        <label>Ticket price<input type="number" name="ticketPrice" min="0" max="999999.99" step="0.01" required></label>
        <button class="button" type="submit">Schedule screening</button>
      </form><#else><p class="empty-state">Add at least one film and one hall before scheduling a screening.</p></#if>
    </section>
    <section class="panel"><div class="section-title"><h2>Upcoming sessions</h2><span class="count">${sessions?size}</span></div>
      <#if sessions?has_content><div class="table-wrap"><table><thead><tr><th>When</th><th>Film</th><th>Hall</th><th>Price</th></tr></thead><tbody>
      <#list sessions as session><tr><td>${session.dateTimeDisplay}</td><td>${session.film.name}</td><td>${session.hall.name}</td><td>${session.ticketPrice?string["0.00"]}</td></tr></#list>
      </tbody></table></div><#else><p class="empty-state">No screenings have been scheduled yet.</p></#if>
    </section>
  </div>
</main>
</body>
</html>
