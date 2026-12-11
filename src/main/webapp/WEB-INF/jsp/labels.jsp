<%--
    Printable QR label sheet for one batch. Data: "batch", "labels" (List<PackLabel>), "baseUrl".
    On screen it shows a toolbar; when printed (Ctrl+P) only the label grid is printed,
    sized for A4 sticker sheets (3 columns).
--%>
<c:set var="pageTitle" value="QR labels · ${batch.batchNo}"/>
<c:set var="bodyClass" value="area-manufacturer labels-body"/>
<%@ include file="/WEB-INF/jsp/fragments/head.jspf" %>
<%@ include file="/WEB-INF/jsp/fragments/header.jspf" %>

<main class="container labels-page">
    <section class="card no-print">
        <p style="margin:0 0 6px"><a href="${ctx}/manufacturer/batches?no=${fn:escapeXml(batch.batchNo)}">← Back to batch <c:out value="${batch.batchNo}"/></a></p>
        <h2>QR labels · <span class="mono"><c:out value="${batch.batchNo}"/></span> · <c:out value="${batch.productName}"/></h2>
        <p class="muted small">${fn:length(labels)} labels. Each QR opens
            <span class="mono"><c:out value="${baseUrl}"/>/verify?code=…</span> on a phone camera.
            Use your browser's Print (Ctrl+P) - only the labels are printed.</p>
        <button class="btn btn-area" type="button" onclick="window.print()">Print labels</button>
    </section>

    <div class="label-grid">
        <c:forEach var="l" items="${labels}">
            <figure class="qr-label">
                <div class="qr">${l.qrSvg}</div>
                <figcaption>
                    <strong class="mono"><c:out value="${l.packCode}"/></strong>
                    <span><c:out value="${batch.productName}"/></span>
                    <span>Batch <c:out value="${batch.batchNo}"/> · Exp ${batch.expiryDateText} · MRP ${batch.mrpText}</span>
                    <span class="scan-hint">Scan to verify · MediTrace</span>
                </figcaption>
            </figure>
        </c:forEach>
    </div>
</main>

<%@ include file="/WEB-INF/jsp/fragments/footer.jspf" %>
