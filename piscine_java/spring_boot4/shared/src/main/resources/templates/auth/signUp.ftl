<#import "/spring.ftl" as spring>
<!doctype html>
<html lang="${currentLanguage!"en"}">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title><@spring.message code="auth.signup.title"/> · <@spring.message code="auth.brand"/></title>
  <link rel="stylesheet" href="${contextPath}/assets/css/cinema.css">
</head>
<body>
<header class="topbar">
  <a class="brand" href="${contextPath}/signIn"><@spring.message code="auth.brand"/></a>
  <nav class="auth-nav">
    <a href="${contextPath}/signUp?lang=en"><@spring.message code="auth.language.english"/></a>
    <a href="${contextPath}/signUp?lang=fr"><@spring.message code="auth.language.french"/></a>
  </nav>
</header>
<main class="page-shell auth-shell">
  <section class="panel auth-panel">
    <p class="eyebrow">CINEMA · NEW MEMBER</p>
    <h1><@spring.message code="auth.signup.title"/></h1>
    <p class="muted"><@spring.message code="auth.signup.intro"/></p>
    <#if (checkEmail!false)><p class="form-success" role="status"><@spring.message code="auth.signup.checkEmail"/></p></#if>
    <#if (formError??)><p class="form-error" role="alert">${formError}</p></#if>
    <form method="post" action="${contextPath}/signUp" class="stack-form" autocomplete="on">
      <input type="hidden" name="_csrf" value="${csrfToken}">
      <label><@spring.message code="auth.signup.firstName"/><input name="firstName" maxlength="80" autocomplete="given-name" value="${registrationForm.firstName!''}" required><#if (fieldErrors.firstName??)><span class="field-error" role="alert">${fieldErrors.firstName}</span></#if></label>
      <label><@spring.message code="auth.signup.lastName"/><input name="lastName" maxlength="80" autocomplete="family-name" value="${registrationForm.lastName!''}" required><#if (fieldErrors.lastName??)><span class="field-error" role="alert">${fieldErrors.lastName}</span></#if></label>
      <label><@spring.message code="auth.signup.email"/><input type="email" name="email" maxlength="254" autocomplete="email" value="${registrationForm.email!''}" required><#if (fieldErrors.email??)><span class="field-error" role="alert">${fieldErrors.email}</span></#if></label>
      <label><@spring.message code="auth.signup.phone"/><input type="tel" name="phone" maxlength="32" autocomplete="tel" placeholder="+7(777)777777" value="${registrationForm.phone!''}" required><#if (fieldErrors.phone??)><span class="field-error" role="alert">${fieldErrors.phone}</span></#if></label>
      <label><@spring.message code="auth.signup.password"/><input type="password" name="password" maxlength="72" autocomplete="new-password" required><span class="form-note"><@spring.message code="auth.signup.passwordHint"/></span><#if (fieldErrors.password??)><span class="field-error" role="alert">${fieldErrors.password}</span></#if></label>
      <label><@spring.message code="auth.signup.confirmPassword"/><input type="password" name="passwordConfirmation" maxlength="72" autocomplete="new-password" required><#if (fieldErrors.passwordConfirmation??)><span class="field-error" role="alert">${fieldErrors.passwordConfirmation}</span></#if></label>
      <#if (emailConfirmationEnabled!false)><p class="form-note"><@spring.message code="auth.signup.confirmationNote"/></p></#if>
      <button class="button" type="submit"><@spring.message code="auth.signup.submit"/></button>
    </form>
    <p class="auth-switch"><a href="${contextPath}/signIn"><@spring.message code="auth.signup.signin"/></a></p>
  </section>
</main>
</body>
</html>
