<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Sign up · Cinema</title>
</head>
<body>
  <main>
    <h1>Sign up</h1>
    <c:if test="${not empty registrationError}"><p role="alert"><c:out value="${registrationError}" /></p></c:if>
    <form method="post" action="<c:url value='/signUp' />">
      <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}' />">
      <label for="firstName">First name</label>
      <input id="firstName" name="firstName" type="text" maxlength="100" autocomplete="given-name" required>
      <label for="lastName">Last name</label>
      <input id="lastName" name="lastName" type="text" maxlength="100" autocomplete="family-name" required>
      <label for="phone">Phone number</label>
      <input id="phone" name="phone" type="tel" maxlength="32" autocomplete="tel" required>
      <label for="email">Email</label>
      <input id="email" name="email" type="email" maxlength="254" autocomplete="email" required>
      <label for="password">Password</label>
      <input id="password" name="password" type="password" minlength="8" maxlength="72" autocomplete="new-password" required>
      <button type="submit">Create account</button>
    </form>
    <p><a href="<c:url value='/signIn' />">Back to sign in</a></p>
  </main>
</body>
</html>
