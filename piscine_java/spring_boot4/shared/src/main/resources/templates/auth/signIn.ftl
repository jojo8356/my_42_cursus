<#import "/spring.ftl" as spring>
<!doctype html>
<html lang="${currentLanguage!"en"}">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title><@spring.message code="auth.signin.title"/> · <@spring.message code="auth.brand"/></title>
  <link rel="stylesheet" href="${contextPath}/assets/css/cinema.css">
</head>
<body>
<header class="topbar">
  <a class="brand" href="${contextPath}/signIn"><@spring.message code="auth.brand"/></a>
  <nav class="auth-nav">
    <a href="${contextPath}/signIn?lang=en"><@spring.message code="auth.language.english"/></a>
    <a href="${contextPath}/signIn?lang=fr"><@spring.message code="auth.language.french"/></a>
  </nav>
</header>
<main class="page-shell auth-shell">
  <section class="panel auth-panel">
    <p class="eyebrow">CINEMA · MEMBER ACCESS</p>
    <h1><@spring.message code="auth.signin.title"/></h1>
    <p class="muted"><@spring.message code="auth.signin.intro"/></p>
    <#if (loginError!false)><p class="form-error" role="alert"><@spring.message code="auth.signin.error"/></p></#if>
    <#if (loggedOut!false)><p class="form-success" role="status"><@spring.message code="auth.signin.logout"/></p></#if>
    <#if (registrationComplete!false)><p class="form-success" role="status"><@spring.message code="auth.signin.registered"/></p></#if>
    <#if (accountConfirmed!false)><p class="form-success" role="status"><@spring.message code="auth.signin.confirmed"/></p></#if>
    <form method="post" action="${contextPath}/signIn" class="stack-form" autocomplete="on">
      <input type="hidden" name="_csrf" value="${csrfToken}">
      <label><@spring.message code="auth.signin.email"/><input type="email" name="username" maxlength="254" autocomplete="username" required></label>
      <label><@spring.message code="auth.signin.password"/><input type="password" name="password" autocomplete="current-password" required></label>
      <label class="checkbox-row"><input type="checkbox" name="remember-me" value="true"><span><@spring.message code="auth.signin.remember"/></span></label>
      <button class="button" type="submit"><@spring.message code="auth.signin.submit"/></button>
    </form>
    <p class="auth-switch"><a href="${contextPath}/signUp"><@spring.message code="auth.signin.signup"/></a></p>
    <p class="form-note"><@spring.message code="auth.signin.forgot"/></p>
  </section>
</main>
</body>
</html>
