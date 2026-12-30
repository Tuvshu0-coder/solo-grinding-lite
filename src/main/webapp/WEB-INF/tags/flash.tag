<%-- The result of the last action, from ?msg=... or ?err=... in the URL, in a handheld-style text box.
     ?win=task adds the player's cheering character, ?win=level shows the level-up banner instead. --%>
<%@ tag body-content="empty" pageEncoding="UTF-8" trimDirectiveWhitespaces="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="sg" uri="/WEB-INF/sg.tld" %>
<c:set var="isErr" value="${not empty param.err}" />
<c:set var="player" value="${requestScope.user}" />
<c:choose>
<c:when test="${not isErr and param.win == 'level' and not empty param.msg}">
  <section class="levelup mb-8" role="status">
    <div class="levelup-hero"><span class="levelup-aura" aria-hidden="true"></span>${sg:cheer(player.avatar, 2)}</div>
    <div class="min-w-0">
      <p class="levelup-title">Level up → ${player.levelId}!</p>
      <p class="m-0"><c:out value="${param.msg}" /></p>
      <p class="muted m-0">A level up heals you fully. HP: ${player.hp}</p>
    </div>
  </section>
</c:when>
<c:when test="${not isErr and param.win == 'task' and not empty param.msg}">
  <div class="dialog mb-6 flex items-center gap-5" role="status">
    <%-- on the dashboard the big character cheers instead --%>
    <c:if test="${requestScope.view != 'dashboard'}"><span class="px-2">${sg:cheer(player.avatar, 1)}</span></c:if>
    <span class="min-w-0"><c:out value="${param.msg}" /></span>
  </div>
</c:when>
<c:when test="${isErr or not empty param.msg}">
  <div class="dialog mb-6 flex items-start gap-3 ${isErr ? 'text-rose-dark' : ''}" role="${isErr ? 'alert' : 'status'}">
    <span class="pt-2">${sg:icon('cursor', 3, isErr ? 'rose' : '')}</span>
    <span><c:out value="${isErr ? param.err : param.msg}" /></span>
  </div>
</c:when>
</c:choose>
