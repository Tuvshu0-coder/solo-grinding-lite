<%-- First screen after sign-up (or the first login of a player without a character). No sidebar. --%>
<%@ include file="/WEB-INF/views/_head.jspf" %>
<body class="min-h-screen">
<main class="mx-auto w-full max-w-[1100px] min-w-0 px-4 pt-10 pb-16 md:px-8">
<div id="page">
  <div class="mb-8">
    <h1 class="section-title">${sg:icon('cursor', 4, '')}Create your character</h1>
    <div class="rule"></div>
    <p class="m-0">Welcome, <c:out value="${user.username}" />! This is your character. Pick hair, eyes and an outfit to start your adventure.
      Later you can buy new items with the coins you earn from tasks.</p>
  </div>
  <ui:flash />
  <%@ include file="/WEB-INF/views/_character.jspf" %>
</div>
</main>
<script src="${ctx}/js/nav.js?v=${applicationScope.v}"></script>
</body>
</html>
