<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <title>${mode == 'edit' ? 'Edit User' : 'Add User'} | Checklist Management System</title>
    <%@ include file="/WEB-INF/views/common/head.jspf" %>
</head>
<body>
<div class="app-shell">
    <%@ include file="/WEB-INF/views/common/sidebar.jspf" %>
    <div class="main-wrap">
        <header class="topbar">
            <div class="topbar-left">
                <div class="page-breadcrumb">
                    <a href="${pageContext.request.contextPath}/admin/dashboard">Admin</a><span>/</span>
                    <a href="${pageContext.request.contextPath}/admin/users">User Management</a><span>/</span>
                    <span>${mode == 'edit' ? 'Edit User' : 'Add User'}</span>
                </div>
                <h1>${mode == 'edit' ? 'Edit User' : 'Add New User'}</h1>
                <p>${mode == 'edit' ? 'Name, email and role are locked. You can update the contact and organisation details here.' : 'Create a new application user and assign their role.'}</p>
            </div>
            <div class="topbar-right">
                <a class="btn btn-secondary" href="${pageContext.request.contextPath}/admin/users">Back to users</a>
            </div>
        </header>
        <main class="content">
            <%@ include file="/WEB-INF/views/common/messages.jspf" %>

            <div class="card" style="max-width: 980px;">
                <div class="card-header">
                    <div>
                        <h3>${mode == 'edit' ? 'User details' : 'New user details'}</h3>
                        <p>Fields marked with <span style="color:#b45454;">*</span> are required.</p>
                    </div>
                </div>
                <div class="card-body">
                    <form method="post" action="${formAction}" data-loading data-validate novalidate>
                        <input type="hidden" name="_csrf" value="${csrfToken}">

                        <div class="form-section">
                            <div class="form-section-title"><span class="step">1</span> Personal information</div>
                            <div class="form-row">
                                <c:choose>
                                    <c:when test="${mode == 'edit'}">
                                        <div class="form-group">
                                            <label class="form-label">Full name <span class="muted">(locked)</span></label>
                                            <div class="readonly-value"><c:out value="${form.fullName}"/></div>
                                        </div>
                                        <div class="form-group">
                                            <label class="form-label">Email address <span class="muted">(locked)</span></label>
                                            <div class="readonly-value"><c:out value="${form.email}"/></div>
                                        </div>
                                    </c:when>
                                    <c:otherwise>
                                        <div class="form-group">
                                            <label class="form-label" for="fullName">Full name <span class="req">*</span></label>
                                            <input class="form-control" type="text" id="fullName" name="fullName" value="<c:out value='${form.fullName}'/>" required data-required placeholder="e.g. Jane Smith">
                                            <div class="field-error"></div>
                                        </div>
                                        <div class="form-group">
                                            <label class="form-label" for="email">Email address <span class="req">*</span></label>
                                            <input class="form-control" type="email" id="email" name="email" value="<c:out value='${form.email}'/>" required data-required placeholder="name@company.com">
                                            <div class="field-error"></div>
                                        </div>
                                    </c:otherwise>
                                </c:choose>
                            </div>
                            <div class="form-row">
                                <div class="form-group">
                                    <label class="form-label" for="phone">Phone number <span class="muted">(optional)</span></label>
                                    <input class="form-control" type="text" id="phone" name="phone" value="<c:out value='${form.phone}'/>" placeholder="e.g. 555-0100">
                                    <div class="field-error"></div>
                                </div>
                                <c:choose>
                                    <c:when test="${mode == 'edit' && form.role == 'EMPLOYEE'}">
                                        <div class="form-group">
                                            <label class="form-label" for="employeeId">Employee ID <span class="req">*</span></label>
                                            <input class="form-control" type="text" id="employeeId" name="employeeId" value="<c:out value='${form.employeeId}'/>" required data-required placeholder="e.g. EMP004" maxlength="20" style="text-transform:uppercase;">
                                            <div class="field-error"></div>
                                            <div class="form-hint">Format EMP followed by at least 3 digits. IDs already used by anyone, now or in the past, cannot be reused.</div>
                                        </div>
                                    </c:when>
                                    <c:when test="${mode != 'edit'}">
                                        <div class="form-group">
                                            <label class="form-label">Employee ID</label>
                                            <div class="readonly-value muted">Assigned automatically for Employees (EMP001, EMP002...)</div>
                                        </div>
                                    </c:when>
                                    <c:otherwise><div class="form-group"></div></c:otherwise>
                                </c:choose>
                            </div>
                        </div>

                        <div class="form-section">
                            <div class="form-section-title"><span class="step">2</span> Organization &amp; role</div>
                            <div class="form-row">
                                <div class="form-group">
                                    <label class="form-label" for="department">Department <span class="req">*</span></label>
                                    <input class="form-control" type="text" id="department" name="department" value="<c:out value='${form.department}'/>" required data-required placeholder="e.g. Quality Operations">
                                    <div class="field-error"></div>
                                </div>
                                <div class="form-group">
                                    <label class="form-label" for="designation">Designation / title <span class="req">*</span></label>
                                    <input class="form-control" type="text" id="designation" name="designation" value="<c:out value='${form.designation}'/>" required data-required placeholder="e.g. QA Manager / Compliance Lead">
                                    <div class="field-error"></div>
                                </div>
                            </div>
                            <div class="form-row">
                                <c:choose>
                                    <c:when test="${mode == 'edit'}">
                                        <div class="form-group">
                                            <label class="form-label">Role <span class="muted">(locked)</span></label>
                                            <div class="readonly-value"><c:out value="${form.role == 'ADMIN' ? 'Admin' : form.role == 'MANAGER' ? 'Manager' : form.role == 'EMPLOYEE' ? 'Employee' : 'Client'}"/></div>
                                        </div>
                                        <div class="form-group">
                                            <label class="form-label">Account status</label>
                                            <div class="readonly-value">${form.status == 'INACTIVE' ? 'Inactive' : 'Active'} <span class="muted small">&middot; change it from the actions menu in User Management</span></div>
                                        </div>
                                    </c:when>
                                    <c:otherwise>
                                <div class="form-group">
                                    <label class="form-label" for="role">Role <span class="req">*</span></label>
                                    <select class="form-select" id="role" name="role" required data-required>
                                        <option value="">Select a role</option>
                                        <option value="ADMIN" ${form.role == 'ADMIN' ? 'selected' : ''}>Admin</option>
                                        <option value="MANAGER" ${form.role == 'MANAGER' ? 'selected' : ''}>Manager</option>
                                        <option value="EMPLOYEE" ${form.role == 'EMPLOYEE' ? 'selected' : ''}>Employee</option>
                                        <option value="CLIENT" ${form.role == 'CLIENT' ? 'selected' : ''}>Client</option>
                                    </select>
                                    <div class="field-error"></div>
                                </div>
                                <div class="form-group">
                                    <label class="form-label" for="status">Account status <span class="req">*</span></label>
                                    <select class="form-select" id="status" name="status">
                                        <option value="ACTIVE" ${empty form.status || form.status == 'ACTIVE' ? 'selected' : ''}>Active</option>
                                        <option value="INACTIVE" ${form.status == 'INACTIVE' ? 'selected' : ''}>Inactive</option>
                                    </select>
                                    <div class="field-error"></div>
                                </div>
                                    </c:otherwise>
                                </c:choose>
                            </div>
                            <c:if test="${mode != 'edit' || form.role == 'CLIENT'}">
                            <div class="form-row">
                                <div class="form-group">
                                    <label class="form-label" for="companyName">Company / client name <span class="muted">(required for Client role)</span></label>
                                    <input class="form-control" type="text" id="companyName" name="companyName" value="<c:out value='${form.companyName}'/>" placeholder="e.g. Northwind Labs">
                                    <div class="field-error"></div>
                                    <div class="form-hint">Used to associate the client account with its projects.</div>
                                </div>
                                <div class="form-group"></div>
                            </div>
                            </c:if>
                        </div>

                        <c:if test="${mode != 'edit'}">
                            <div class="form-section">
                                <div class="form-section-title"><span class="step">3</span> Account security</div>
                                <div class="form-row">
                                    <div class="form-group">
                                        <label class="form-label" for="password">Initial password <span class="req">*</span></label>
                                        <div class="input-wrap">
                                            <input class="form-control" type="password" id="password" name="password" required data-required placeholder="Set an initial password">
                                            <button type="button" class="toggle-password" data-toggle-password="password" aria-label="Show password">Show</button>
                                        </div>
                                        <div class="form-hint">Minimum 8 characters, including upper/lower case, a number, and a special character.</div>
                                        <div class="field-error"></div>
                                    </div>
                                    <div class="form-group">
                                        <label class="form-label">Password guidance</label>
                                        <div class="alert alert-info" style="margin:0;">
                                            <span>The user should change this password after first sign-in in a future release. For now, share it securely with the user.</span>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        </c:if>

                        <div class="form-actions">
                            <button type="submit" class="btn btn-primary" data-loading-btn data-loading-text="Saving...">${mode == 'edit' ? 'Save changes' : 'Save user'}</button>
                            <a class="btn btn-secondary" href="${pageContext.request.contextPath}/admin/users${mode == 'edit' ? '/' : ''}${mode == 'edit' ? userId : ''}">Cancel</a>
                        </div>
                    </form>
                </div>
            </div>
        </main>
    </div>
</div>
<script src="${pageContext.request.contextPath}/assets/js/app.js?v=${applicationScope.assetVersion}"></script>
</body>
</html>
