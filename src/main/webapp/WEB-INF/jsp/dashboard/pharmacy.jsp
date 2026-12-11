<%-- Pharmacy dashboard (magenta area colour). Data: request attributes "user" and "view". --%>
<c:set var="pageTitle" value="Pharmacy dashboard"/>
<c:set var="bodyClass" value="area-pharmacy"/>
<%@ include file="/WEB-INF/jsp/fragments/head.jspf" %>
<%@ include file="/WEB-INF/jsp/fragments/header.jspf" %>
<%@ include file="/WEB-INF/jsp/fragments/dash-header.jspf" %>

<main class="container dash-body">
    <%@ include file="/WEB-INF/jsp/fragments/dash-top.jspf" %>

    <div class="dash-grid">
        <%@ include file="/WEB-INF/jsp/fragments/incoming.jspf" %>

        <section class="card" id="sell">
            <h2>Sell to a customer</h2>
            <p class="muted small">Marks one pack as sold. If anyone scans the same code later, MediTrace
                warns them that the QR may have been copied.</p>
            <c:choose>
                <c:when test="${empty handover.sellableCodes}">
                    <p class="empty">No packs on your shelves yet. Confirm an incoming consignment first.</p>
                </c:when>
                <c:otherwise>
                    <form method="post" action="${ctx}/pharmacy/handover">
                        <input type="hidden" name="action" value="sell">
                        <div class="field">
                            <label for="sellCode">Pack code</label>
                            <input id="sellCode" name="packCode" type="text" class="mono" required maxlength="40"
                                   list="sellableCodes" autocomplete="off" autocapitalize="characters"
                                   spellcheck="false" placeholder="${fn:escapeXml(handover.sellableCodes[0])}">
                            <datalist id="sellableCodes">
                                <c:forEach var="code" items="${handover.sellableCodes}"><option value="${fn:escapeXml(code)}"></c:forEach>
                            </datalist>
                            <p class="hint">${fn:length(handover.sellableCodes)} pack(s) in stock. Type or scan the code printed on the pack.</p>
                        </div>
                        <div class="field">
                            <label for="sellCity">City of sale</label>
                            <input id="sellCity" name="city" type="text" maxlength="60" value="${fn:escapeXml(user.city)}">
                        </div>
                        <button class="btn btn-area btn-block" type="submit">Mark as sold</button>
                    </form>
                </c:otherwise>
            </c:choose>
        </section>

        <c:set var="stockTitle" value="On your shelves"/>
        <c:set var="linkBatches" value="${false}"/>
        <%@ include file="/WEB-INF/jsp/fragments/stock.jspf" %>

        <%@ include file="/WEB-INF/jsp/fragments/scans.jspf" %>

        <div class="span-2">
            <%@ include file="/WEB-INF/jsp/fragments/activity.jspf" %>
        </div>
    </div>
</main>

<%@ include file="/WEB-INF/jsp/fragments/footer.jspf" %>
