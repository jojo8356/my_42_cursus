<#import "/spring.ftl" as spring>
<!doctype html>
<html lang="${currentLanguage!"en"}">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title><@spring.message code="auth.profile.title"/> · <@spring.message code="auth.brand"/></title>
  <link rel="stylesheet" href="${contextPath}/assets/css/cinema.css">
</head>
<body>
<header class="topbar">
  <a class="brand" href="${contextPath}/profile"><@spring.message code="auth.brand"/></a>
  <nav class="auth-nav">
    <a href="${contextPath}/profile?lang=en"><@spring.message code="auth.language.english"/></a>
    <a href="${contextPath}/profile?lang=fr"><@spring.message code="auth.language.french"/></a>
    <a href="${contextPath}/sessions"><@spring.message code="auth.profile.schedule"/></a>
    <#if user.administrator><a href="${contextPath}/admin/panel/halls"><@spring.message code="auth.profile.admin"/></a></#if>
  </nav>
  <form method="post" action="${contextPath}/logout" class="logout-form"><input type="hidden" name="_csrf" value="${csrfToken}"><button class="button button-secondary" type="submit"><@spring.message code="auth.signout"/></button></form>
</header>
<main class="page-shell auth-shell">
  <section class="panel auth-panel profile-panel">
    <p class="eyebrow">CINEMA · ACCOUNT</p>
    <h1><@spring.message code="auth.profile.welcome"/> ${user.firstName}</h1>
    <dl class="profile-facts">
      <div><dt><@spring.message code="auth.profile.email"/></dt><dd>${user.email}</dd></div>
      <div><dt><@spring.message code="auth.profile.role"/></dt><dd>${user.role}</dd></div>
      <div><dt><@spring.message code="auth.profile.status"/></dt><dd><@spring.message code="auth.profile.confirmed"/></dd></div>
    </dl>
    <a class="button" href="${contextPath}/sessions"><@spring.message code="auth.profile.schedule"/></a>
  </section>
</main>
</body>
</html>
