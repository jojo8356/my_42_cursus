<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Films · Cinema</title>
  <link rel="stylesheet" href="${contextPath}/assets/css/cinema.css">
</head>
<body>
<header class="topbar"><a class="brand" href="${contextPath}/sessions">CINEMA<span> / ADMIN</span></a><nav><a href="${contextPath}/admin/panel/halls">Halls</a><a class="active" href="${contextPath}/admin/panel/films">Films</a><a href="${contextPath}/admin/panel/sessions">Sessions</a><a href="${contextPath}/sessions">Public schedule</a><a href="${contextPath}/profile">Profile</a></nav><form method="post" action="${contextPath}/logout" class="logout-form"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="button button-secondary" type="submit">Sign out</button></form></header>
<main class="page-shell">
  <section class="page-heading"><p class="eyebrow">EXERCISE 00 · MANAGEMENT</p><h1>Film catalogue</h1><p class="muted">Add a title, its rating and description. Posters are optional PNG or JPEG images.</p></section>
  <div class="admin-grid">
    <section class="panel"><h2>Add a film</h2><form method="post" action="${contextPath}/admin/panel/films" enctype="multipart/form-data" class="stack-form">
      <input type="hidden" name="_csrf" value="${csrfToken}">
      <label>Title<input name="name" maxlength="160" required></label>
      <div class="form-row"><label>Release year<input type="number" name="releaseYear" min="1888" max="${currentYear + 5}" required></label>
      <label>Age restriction<select name="ageRestriction" required><option value="0">All ages</option><option value="6">6+</option><option value="12">12+</option><option value="16">16+</option><option value="18">18+</option><option value="21">21+</option></select></label></div>
      <label>Description<textarea name="description" rows="5" maxlength="2000" required></textarea></label>
      <label>Poster<input type="file" name="poster" accept="image/png,image/jpeg"></label>
      <p class="form-note">Maximum 5 MiB · decoded image validation · unique server filename.</p>
      <button class="button" type="submit">Save film</button>
    </form></section>
    <section class="panel"><div class="section-title"><h2>Films</h2><span class="count">${films?size}</span></div>
      <#if films?has_content><div class="film-list"><#list films as film><article class="film-row"><img src="${contextPath}${film.posterUrl}" alt="Poster for ${film.name}" loading="lazy"><div><h3>${film.name}</h3><p class="muted">${film.releaseYear} · ${film.ageRestriction}+ · #${film.id}</p><p>${film.description}</p></div></article></#list></div><#else><p class="empty-state">The catalogue is empty.</p></#if>
    </section>
  </div>
</main>
</body>
</html>
