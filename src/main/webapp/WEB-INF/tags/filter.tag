<%@ tag pageEncoding="UTF-8" body-content="scriptless" description="One small dropdown inside the filter popup" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fn" uri="jakarta.tags.functions" %>
<%-- The body holds the <option> elements. value = what is applied now; the script selects it.
     defaultValue = the value that counts as "no filter" (empty unless set, e.g. Show = active). --%>
<%@ attribute name="name" required="true" %>
<%@ attribute name="label" required="true" %>
<%@ attribute name="value" required="false" %>
<%@ attribute name="defaultValue" required="false" %>
<%@ attribute name="allLabel" required="false" %>
<%@ attribute name="noAll" required="false" type="java.lang.Boolean" %>
<label class="lt-field">
    <span><c:out value="${label}"/></span>
    <select class="lt-select" name="${fn:escapeXml(name)}" data-lt-filter data-default="${fn:escapeXml(defaultValue)}" data-applied="${fn:escapeXml(empty value ? defaultValue : value)}">
        <c:if test="${!noAll}"><option value=""><c:out value="${empty allLabel ? 'All' : allLabel}"/></option></c:if>
        <jsp:doBody/>
    </select>
</label>
