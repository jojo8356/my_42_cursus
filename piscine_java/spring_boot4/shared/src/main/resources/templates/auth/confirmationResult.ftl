<#import "/spring.ftl" as spring>
<!doctype html>
<html lang="${currentLanguage!"en"}">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title><@spring.message code="auth.confirm.invalidTitle"/> · <@spring.message code="auth.brand"/></title>
  <link rel="stylesheet" href="${contextPath}/assets/css/cinema.css">
</head>
<body>
<header class="topbar"><a class="brand" href="${contextPath}/signIn"><@spring.message code="auth.brand"/></a></header>
<main class="page-shell auth-shell">
  <section class="panel auth-panel">
    <p class="eyebrow">CINEMA · ACCOUNT CONFIRMATION</p>
    <h1><@spring.message code="auth.confirm.invalidTitle"/></h1>
    <p class="muted"><@spring.message code="auth.confirm.invalidBody"/></p>
    <a class="button" href="${contextPath}/signIn"><@spring.message code="auth.confirm.signin"/></a>
  </section>
</main>
</body>
</html>
