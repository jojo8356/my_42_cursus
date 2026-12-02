<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Sign in · Cinema</title>
</head>
<body>
  <main>
    <h1>Sign in</h1>
    <c:if test="${registered}"><p role="status">Account created. You can sign in now.</p></c:if>
    <c:if test="${loginError}"><p role="alert">Invalid email or password.</p></c:if>
    <form method="post" action="<c:url value='/signIn' />">
      <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}' />">
      <label for="email">Email</label>
      <input id="email" name="email" type="email" autocomplete="username" maxlength="254" required>
      <label for="password">Password</label>
      <input id="password" name="password" type="password" autocomplete="current-password" required>
      <button type="submit">Sign in</button>
    </form>
    <p><a href="<c:url value='/signUp' />">Create an account</a></p>
  </main>
</body>
</html>
