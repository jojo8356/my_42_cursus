<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Halls · Cinema</title>
  <link rel="stylesheet" href="${contextPath}/assets/css/cinema.css">
</head>
<body>
<header class="topbar"><a class="brand" href="${contextPath}/sessions">CINEMA<span> / ADMIN</span></a><nav><a class="active" href="${contextPath}/admin/panel/halls">Halls</a><a href="${contextPath}/admin/panel/films">Films</a><a href="${contextPath}/admin/panel/sessions">Sessions</a><a href="${contextPath}/sessions">Public schedule</a><a href="${contextPath}/profile">Profile</a></nav><form method="post" action="${contextPath}/logout" class="logout-form"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="button button-secondary" type="submit">Sign out</button></form></header>
<main class="page-shell">
  <section class="page-heading"><p class="eyebrow">EXERCISE 00 · MANAGEMENT</p><h1>Movie halls</h1><p class="muted">Create a hall; the database assigns its permanent serial number.</p></section>
  <div class="admin-grid">
    <section class="panel"><h2>Register a hall</h2><form method="post" action="${contextPath}/admin/panel/halls" class="stack-form">
      <input type="hidden" name="_csrf" value="${csrfToken}">
      <label>Hall name<input name="name" maxlength="80" required placeholder="e.g. Grand Hall"></label>
      <label>Number of seats<input type="number" name="seatCount" min="1" max="10000" required></label>
      <button class="button" type="submit">Create hall</button>
    </form></section>
    <section class="panel"><div class="section-title"><h2>Registered halls</h2><span class="count">${halls?size}</span></div>
      <#if halls?has_content><div class="table-wrap"><table><thead><tr><th>Serial no.</th><th>Hall</th><th>Seats</th></tr></thead><tbody>
      <#list halls as hall><tr><td>#${hall.id}</td><td>${hall.name}</td><td>${hall.seatCount}</td></tr></#list>
      </tbody></table></div><#else><p class="empty-state">No halls yet. Add the first one using the form.</p></#if>
    </section>
  </div>
</main>
</body>
</html>
