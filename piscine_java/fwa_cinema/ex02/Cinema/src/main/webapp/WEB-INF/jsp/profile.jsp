<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<fmt:setTimeZone value="UTC" />
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Profile · Cinema</title>
</head>
<body>
  <main>
    <h1>Profile</h1>
    <section aria-labelledby="profile-details">
      <h2 id="profile-details">Your details</h2>
      <dl>
        <dt>First name</dt><dd><c:out value="${user.firstName}" /></dd>
        <dt>Last name</dt><dd><c:out value="${user.lastName}" /></dd>
        <dt>Email</dt><dd><c:out value="${user.email}" /></dd>
      </dl>
    </section>

    <section aria-labelledby="login-history">
      <h2 id="login-history">Authentication history</h2>
      <c:choose>
        <c:when test="${empty authentications}"><p>No authentication history yet.</p></c:when>
        <c:otherwise>
          <ul>
            <c:forEach items="${authentications}" var="entry">
              <li><fmt:formatDate value="${entry.authenticatedAt}" pattern="yyyy-MM-dd HH:mm:ss 'UTC'" />
                  — <c:out value="${entry.ipAddress}" /></li>
            </c:forEach>
          </ul>
        </c:otherwise>
      </c:choose>
    </section>

    <section aria-labelledby="avatar-upload">
      <h2 id="avatar-upload">Upload an image</h2>
      <c:if test="${uploadError eq 'invalid'}">
        <p role="alert">Choose a valid PNG or JPEG image up to 10 MiB.</p>
      </c:if>
      <form method="post" action="<c:url value='/images' />" enctype="multipart/form-data">
        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}' />">
        <label for="image">Image file</label>
        <input id="image" name="image" type="file" accept="image/png,image/jpeg" required>
        <button type="submit">Upload</button>
      </form>
    </section>

    <section aria-labelledby="uploaded-images">
      <h2 id="uploaded-images">Your images</h2>
      <c:choose>
        <c:when test="${empty images}"><p>No images uploaded.</p></c:when>
        <c:otherwise>
          <ul>
            <c:forEach items="${images}" var="image">
              <li>
                <c:url var="imageUrl" value="/images/${image.storedName}" />
                <a href="<c:out value='${imageUrl}' />" target="_blank" rel="noopener noreferrer">
                  <c:out value="${image.originalName}" />
                </a>
              </li>
            </c:forEach>
          </ul>
        </c:otherwise>
      </c:choose>
    </section>
  </main>
</body>
</html>
