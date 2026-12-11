<%--
    "Report fake" page (public). Two modes:
      - request attribute "report" set: thank-you page after a report was saved (PRG target);
      - otherwise: the report form for request attributes "scanId" / "packCode"
        (opened from ?scan=<id>, or shown again after a validation error).
--%>
<c:set var="pageTitle" value="${empty report ? 'Report a suspicious pack' : 'Report received'}"/>
<%@ include file="/WEB-INF/jsp/fragments/head.jspf" %>
<%@ include file="/WEB-INF/jsp/fragments/header.jspf" %>

<main class="container verify-page">
    <c:choose>
        <c:when test="${not empty report}">
            <section class="result-hero genuine" aria-live="polite">
                <span class="icon" aria-hidden="true">
                    <svg width="36" height="36" viewBox="0 0 24 24"><path d="m5 12.5 4.5 4.5L19 7.5" stroke="#fff" stroke-width="2.8" fill="none" stroke-linecap="round" stroke-linejoin="round"/></svg>
                </span>
                <h1>Thank you</h1>
                <p>Your report has been sent to the manufacturer and the MediTrace team.</p>
                <c:if test="${report.reportId > 0}">
                    <span class="code">Reference #${report.reportId}</span>
                </c:if>
            </section>
            <section class="card" style="margin-top:16px">
                <h2>What happens next?</h2>
                <ul style="margin:0;padding-left:20px">
                    <li>Keep the pack and your bill: they are evidence.</li>
                    <li>Do not take this medicine. Ask your pharmacist or doctor for a replacement.</li>
                    <li>The manufacturer will investigate<c:if test="${not empty report.packCode}"> the code
                        <span class="mono"><c:out value="${report.packCode}"/></span></c:if>.</li>
                </ul>
            </section>
        </c:when>
        <c:otherwise>
            <section class="result-hero warning">
                <h1>Report a suspicious pack</h1>
                <span class="code"><c:out value="${packCode}"/></span>
            </section>
            <c:set var="rfScanId" value="${scanId}"/>
            <c:set var="rfPackCode" value="${packCode}"/>
            <div style="margin-top:16px">
                <%@ include file="/WEB-INF/jsp/fragments/report-form.jspf" %>
            </div>
        </c:otherwise>
    </c:choose>
    <p style="margin-top:16px"><a href="${ctx}/">Check another pack</a></p>
</main>

<%@ include file="/WEB-INF/jsp/fragments/footer.jspf" %>
