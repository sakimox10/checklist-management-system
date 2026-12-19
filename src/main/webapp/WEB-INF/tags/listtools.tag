<%@ tag pageEncoding="UTF-8" body-content="empty" description="Search box + filter icon + sort icon, the same on every list" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- action set   = server mode: the form is sent as a GET request (search on Enter, filters on Apply, sort on click).
     target set   = page mode: rows inside the target are filtered and sorted in the browser, nothing is reloaded.
     filters      = <ui:filter> fields shown in the filter popup (leave out for a list with nothing to filter).
     hidden       = extra hidden inputs that must travel with the search (server mode only). --%>
<%@ attribute name="action" required="false" %>
<%@ attribute name="target" required="false" %>
<%@ attribute name="q" required="false" %>
<%@ attribute name="sort" required="false" %>
<%@ attribute name="placeholder" required="false" %>
<%@ attribute name="nameLabel" required="false" description="What 'Name' means on this list, e.g. Title" %>
<%@ attribute name="filters" fragment="true" required="false" %>
<%@ attribute name="hidden" fragment="true" required="false" %>
<c:set var="ltName" value="${empty nameLabel ? 'Name' : nameLabel}"/>
<div class="lt" data-lt data-lt-mode="${empty action ? 'client' : 'server'}" data-lt-target="${fn:escapeXml(target)}">
    <form class="lt-form" method="get" action="${fn:escapeXml(action)}" autocomplete="off" role="search">
        <c:if test="${not empty hidden}"><jsp:invoke fragment="hidden"/></c:if>
        <label class="lt-search">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>
            <input type="search" name="q" value="${fn:escapeXml(q)}" placeholder="${fn:escapeXml(empty placeholder ? 'Search' : placeholder)}" aria-label="Search" data-lt-q maxlength="120">
        </label>
        <c:if test="${not empty filters}">
        <div class="lt-anchor">
            <button type="button" class="lt-icon" data-lt-open="filter" aria-label="Filter" title="Filter" aria-haspopup="dialog" aria-expanded="false">
                <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round" aria-hidden="true"><path d="M3 5h18l-7 8.5V19l-4 2v-7.5z"/></svg>
                <span class="lt-count" data-lt-count hidden></span>
            </button>
            <div class="lt-pop" data-lt-pop="filter" role="dialog" aria-label="Filter" hidden>
                <div class="lt-pop-head">Filter</div>
                <div class="lt-fields"><jsp:invoke fragment="filters"/></div>
                <div class="lt-pop-foot">
                    <button type="button" class="btn btn-ghost btn-sm" data-lt-clear>Clear</button>
                    <button type="button" class="btn btn-primary btn-sm" data-lt-apply>Apply</button>
                </div>
            </div>
        </div>
        </c:if>
        <div class="lt-anchor">
            <button type="button" class="lt-icon" data-lt-open="sort" aria-label="Sort" title="Sort" aria-haspopup="menu" aria-expanded="false">
                <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M7 4v16M3.5 7.5 7 4l3.5 3.5M17 20V4M13.5 16.5 17 20l3.5-3.5"/></svg>
                <span class="lt-dot" data-lt-sort-dot hidden></span>
            </button>
            <div class="lt-pop lt-pop-sort" data-lt-pop="sort" role="menu" aria-label="Sort" hidden>
                <div class="lt-pop-head">Sort</div>
                <button type="button" role="menuitemradio" class="lt-sort-opt" data-lt-sort="newest">Newest first</button>
                <button type="button" role="menuitemradio" class="lt-sort-opt" data-lt-sort="oldest">Oldest first</button>
                <button type="button" role="menuitemradio" class="lt-sort-opt" data-lt-sort="name_asc"><c:out value="${ltName}"/> A to Z</button>
                <button type="button" role="menuitemradio" class="lt-sort-opt" data-lt-sort="name_desc"><c:out value="${ltName}"/> Z to A</button>
            </div>
        </div>
        <input type="hidden" name="sort" value="${fn:escapeXml(sort)}" data-lt-sort-input>
    </form>
</div>
