<%@ tag pageEncoding="UTF-8" body-content="empty" %>
<%@ attribute name="page" required="true" type="java.lang.Integer" %>
<%@ attribute name="pages" required="true" type="java.lang.Integer" %>
<%@ attribute name="base" required="true" %>
<%@ attribute name="query" required="false" %>
<%@ attribute name="label" required="false" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- One page bar for every paged list:
     First  Previous  1 … 11 12 13 14 15 … 19  Next  Last   Go to page [ ]
     page 1 and the last page always show; up to two pages either side of the current one. --%>
<c:if test="${pages > 1}">
    <c:set var="q" value="${fn:escapeXml(query)}"/>
    <c:set var="from" value="${page - 2 < 2 ? 2 : page - 2}"/>
    <c:set var="to" value="${page + 2 > pages - 1 ? pages - 1 : page + 2}"/>
    <div class="pager">
        <nav class="pagination" aria-label="${empty label ? 'Pages' : fn:escapeXml(label)}">
            <c:choose>
                <c:when test="${page > 1}">
                    <a href="${base}?page=1${q}" data-pager="first">First</a>
                    <a href="${base}?page=${page - 1}${q}" data-pager="prev">Previous</a>
                </c:when>
                <c:otherwise><span class="disabled">First</span><span class="disabled">Previous</span></c:otherwise>
            </c:choose>
            <c:choose>
                <c:when test="${page == 1}"><span class="current" aria-current="page">1</span></c:when>
                <c:otherwise><a href="${base}?page=1${q}">1</a></c:otherwise>
            </c:choose>
            <c:if test="${from > 2}"><span class="gap" aria-hidden="true">&hellip;</span></c:if>
            <c:if test="${from <= to}">
                <c:forEach var="n" begin="${from}" end="${to}">
                    <c:choose>
                        <c:when test="${n == page}"><span class="current" aria-current="page">${n}</span></c:when>
                        <c:otherwise><a href="${base}?page=${n}${q}">${n}</a></c:otherwise>
                    </c:choose>
                </c:forEach>
            </c:if>
            <c:if test="${to < pages - 1}"><span class="gap" aria-hidden="true">&hellip;</span></c:if>
            <c:choose>
                <c:when test="${page == pages}"><span class="current" aria-current="page">${pages}</span></c:when>
                <c:otherwise><a href="${base}?page=${pages}${q}">${pages}</a></c:otherwise>
            </c:choose>
            <c:choose>
                <c:when test="${page < pages}">
                    <a href="${base}?page=${page + 1}${q}" data-pager="next">Next</a>
                    <a href="${base}?page=${pages}${q}" data-pager="last">Last</a>
                </c:when>
                <c:otherwise><span class="disabled">Next</span><span class="disabled">Last</span></c:otherwise>
            </c:choose>
        </nav>
        <form class="pager-go" method="get" action="${base}" novalidate data-pager-go data-pages="${pages}" data-query="${q}">
            <label for="pagerGo">Go to page</label>
            <input id="pagerGo" class="form-control" type="number" name="page" min="1" max="${pages}" inputmode="numeric" placeholder="${page}" aria-label="Page number, 1 to ${pages}">
        </form>
    </div>
</c:if>
