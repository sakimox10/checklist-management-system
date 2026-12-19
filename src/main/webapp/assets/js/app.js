/* Checklist Management System - UI behavior */
(function () {
  // Password toggle
  document.querySelectorAll('[data-toggle-password]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      var id = btn.getAttribute('data-toggle-password');
      var input = document.getElementById(id);
      if (!input) return;
      var show = input.type === 'password';
      input.type = show ? 'text' : 'password';
      btn.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
      btn.textContent = show ? 'Hide' : 'Show';
    });
  });

  // Auto-dismiss nothing (keep messages visible), but allow manual close
  document.querySelectorAll('[data-dismiss]').forEach(function (btn) {
    btn.addEventListener('click', function () {
      var el = btn.closest('.alert');
      if (el) el.remove();
    });
  });

  // Confirm actions (deactivate/archive/restore)
  var confirmModal = document.getElementById('confirmModal');
  var confirmForm = document.getElementById('confirmModalForm');
  var confirmTitle = document.getElementById('confirmModalTitle');
  var confirmMessage = document.getElementById('confirmModalMessage');
  var confirmSubmit = document.getElementById('confirmModalSubmit');
  var confirmInputActive = document.getElementById('confirmModalActive');

  function openConfirm(opts) {
    if (!confirmModal) {
      if (window.confirm(opts.message)) opts.form.submit();
      return;
    }
    confirmTitle.textContent = opts.title;
    confirmMessage.textContent = opts.message;
    confirmSubmit.textContent = opts.confirmLabel || 'Confirm';
    confirmSubmit.className = 'btn ' + (opts.danger ? 'btn-danger' : 'btn-primary');
    confirmForm.action = opts.action;
    if (confirmInputActive) {
      if (opts.activeValue !== undefined && opts.activeValue !== null) {
        confirmInputActive.value = opts.activeValue;
        confirmInputActive.disabled = false;
      } else {
        confirmInputActive.value = '';
        confirmInputActive.disabled = true;
      }
    }
    // copy returnTo if present
    var returnTo = confirmForm.querySelector('input[name="returnTo"]');
    if (returnTo) returnTo.value = opts.returnTo || '';
    confirmModal.classList.add('show');
    confirmSubmit.focus();
  }
  function closeConfirm() { if (confirmModal) confirmModal.classList.remove('show'); }
  document.querySelectorAll('[data-confirm-close]').forEach(function (b) { b.addEventListener('click', closeConfirm); });
  if (confirmModal) {
    confirmModal.addEventListener('click', function (e) { if (e.target === confirmModal) closeConfirm(); });
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape') closeConfirm(); });
  }

  document.querySelectorAll('[data-confirm]').forEach(function (el) {
    el.addEventListener('click', function (e) {
      var msg = el.getAttribute('data-confirm');
      if (!msg) return;
      e.preventDefault();
      var form = el.closest('form');
      openConfirm({
        title: el.getAttribute('data-confirm-title') || 'Please confirm',
        message: msg,
        confirmLabel: el.getAttribute('data-confirm-label') || 'Confirm',
        danger: el.getAttribute('data-confirm-danger') === 'true',
        action: form ? form.action : el.getAttribute('data-action'),
        activeValue: el.getAttribute('data-active'),
        returnTo: el.getAttribute('data-return-to'),
        form: form
      });
    });
  });

  // Tabs
  document.querySelectorAll('[data-tabs]').forEach(function (tabGroup) {
    var buttons = tabGroup.querySelectorAll('[data-tab]');
    var panels = tabGroup.querySelectorAll('[data-tab-panel]');
    function activate(name) {
      buttons.forEach(function (b) { b.classList.toggle('active', b.getAttribute('data-tab') === name); b.setAttribute('aria-selected', b.getAttribute('data-tab') === name ? 'true' : 'false'); });
      panels.forEach(function (p) { p.classList.toggle('active', p.getAttribute('data-tab-panel') === name); });
    }
    buttons.forEach(function (b) {
      b.addEventListener('click', function () { activate(b.getAttribute('data-tab')); });
    });
    var initial = tabGroup.getAttribute('data-initial-tab');
    // open the tab named in the address (e.g. #team) so redirects land on the right tab
    var hash = (window.location.hash || '').replace('#', '');
    if (hash && tabGroup.querySelector('[data-tab="' + hash.replace(/[^a-z0-9_-]/gi, '') + '"]')) initial = hash;
    if (initial) activate(initial);
  });

  // Form submit loading state
  document.querySelectorAll('form[data-loading]').forEach(function (form) {
    form.addEventListener('submit', function () {
      var btn = form.querySelector('[data-loading-btn]');
      if (!btn || btn.disabled) return;
      btn.disabled = true;
      btn.dataset.originalText = btn.textContent;
      btn.textContent = btn.getAttribute('data-loading-text') || 'Saving...';
      form.classList.add('is-submitting');
    });
  });

  // Client-side simple validation hints (non-blocking; server validates)
  document.querySelectorAll('form[data-validate]').forEach(function (form) {
    form.addEventListener('submit', function (e) {
      var ok = true;
      form.querySelectorAll('[data-required]').forEach(function (field) {
        var err = field.closest('.form-group') ? field.closest('.form-group').querySelector('.field-error') : null;
        if (!field.value.trim()) {
          ok = false;
          field.classList.add('has-error');
          if (err) err.textContent = 'This field is required.';
        } else {
          field.classList.remove('has-error');
          if (err && err.textContent === 'This field is required.') err.textContent = '';
        }
      });
      if (!ok) {
        e.preventDefault();
        var first = form.querySelector('.has-error');
        if (first) first.focus();
        var btn = form.querySelector('[data-loading-btn]');
        if (btn && btn.dataset.originalText) { btn.disabled = false; btn.textContent = btn.dataset.originalText; }
      }
    });
  });

  // Forgot password demo message
  var forgot = document.getElementById('forgotPasswordLink');
  if (forgot) {
    forgot.addEventListener('click', function (e) {
      e.preventDefault();
      var box = document.getElementById('forgotPasswordNote');
      if (box) { box.style.display = box.style.display === 'none' ? 'block' : 'none'; }
    });
  }
})();

// Three-dot row action menus and the deactivation modal (User Management)
(function () {
  function closeAllMenus(except) {
    document.querySelectorAll('[data-action-menu].open').forEach(function (m) {
      if (m !== except) {
        m.classList.remove('open');
        var t = m.querySelector('[data-action-menu-toggle]');
        if (t) t.setAttribute('aria-expanded', 'false');
      }
    });
  }
  document.querySelectorAll('[data-action-menu-toggle]').forEach(function (btn) {
    btn.addEventListener('click', function (e) {
      e.stopPropagation();
      var menu = btn.closest('[data-action-menu]');
      var open = !menu.classList.contains('open');
      closeAllMenus(menu);
      menu.classList.toggle('open', open);
      if (open) {
        // fixed position so the list is not clipped by the scrolling table
        var r = btn.getBoundingClientRect();
        var list = menu.querySelector('.action-menu-list');
        list.style.top = (r.bottom + 4) + 'px';
        list.style.right = Math.max(8, window.innerWidth - r.right) + 'px';
        var h = list.offsetHeight;
        if (r.bottom + 4 + h > window.innerHeight) list.style.top = Math.max(8, r.top - h - 4) + 'px';
      }
      btn.setAttribute('aria-expanded', open ? 'true' : 'false');
    });
  });
  document.addEventListener('click', function () { closeAllMenus(null); });
  window.addEventListener('scroll', function () { closeAllMenus(null); }, true);
  window.addEventListener('resize', function () { closeAllMenus(null); });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') closeAllMenus(null); });

  var modal = document.getElementById('deactivateModal');
  if (!modal) return;
  var form = document.getElementById('deactivateForm');
  var reason = document.getElementById('deactivateReason');
  var err = document.getElementById('deactivateReasonError');
  var nameEl = document.getElementById('deactivateUserName');
  var weak = ['test', 'testing', 'ok', 'okay', 'hi', 'hello', 'na', 'n/a', 'none', 'nil', 'abc', 'xyz', 'asdf', 'qwerty', 'reason', 'no reason', 'deactivate', 'deactivated', 'done', 'yes', 'no', 'nothing'];

  function open(btn) {
    closeAllMenus(null);
    form.action = btn.getAttribute('data-deactivate');
    form.querySelector('input[name="returnTo"]').value = btn.getAttribute('data-return-to') || '';
    nameEl.textContent = btn.getAttribute('data-user-name') || 'user';
    reason.value = '';
    err.textContent = '';
    reason.classList.remove('is-invalid');
    modal.classList.add('show');
    reason.focus();
  }
  function close() { modal.classList.remove('show'); }
  function check(v) {
    var r = (v || '').trim().replace(/\s+/g, ' ');
    if (!r) return 'Please enter a reason for deactivation.';
    if (weak.indexOf(r.toLowerCase().replace(/[^a-z/ ]/g, '').trim()) >= 0) return 'Please enter a meaningful reason for deactivation.';
    if (r.length < 15) return 'The reason must be at least 15 characters long.';
    var words = r.split(' ').map(function (w) { return w.replace(/[^A-Za-z\u00C0-\u024F]/g, '').toLowerCase(); })
      .filter(function (w) { return w.length >= 2 && !/^(.)\1+$/.test(w); });
    var distinct = words.filter(function (w, i) { return words.indexOf(w) === i; });
    if (words.length < 2 || distinct.length < 2) return 'Please enter a meaningful reason for deactivation (at least two real words).';
    return '';
  }
  document.querySelectorAll('[data-deactivate]').forEach(function (b) {
    b.addEventListener('click', function (e) { e.preventDefault(); e.stopPropagation(); open(b); });
  });
  document.querySelectorAll('[data-deactivate-close]').forEach(function (b) { b.addEventListener('click', close); });
  modal.addEventListener('click', function (e) { if (e.target === modal) close(); });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') close(); });
  form.addEventListener('submit', function (e) {
    var msg = check(reason.value);
    if (msg) {
      e.preventDefault();
      err.textContent = msg;
      reason.classList.add('is-invalid');
      reason.focus();
    }
  });
})();

// Friendly size check before a file is sent (the server enforces the same limit).
(function () {
  document.querySelectorAll('input[type="file"][data-max-bytes]').forEach(function (input) {
    input.addEventListener('change', function () {
      var max = parseInt(input.getAttribute('data-max-bytes'), 10);
      var f = input.files && input.files[0];
      if (f && f.size > max) {
        input.setCustomValidity('Files must be 10 MB or smaller.');
        input.reportValidity();
      } else {
        input.setCustomValidity('');
      }
    });
  });
})();

// "Add to team" popup on the project Team tab: round tick circles, several employees at once
(function () {
  var modal = document.getElementById('teamPickerModal');
  if (!modal) return;
  var form = document.getElementById('teamPickerForm');
  var count = document.getElementById('teamPickerCount');
  var submit = document.getElementById('teamPickerSubmit');
  var checks = form.querySelectorAll('.picker-check:not(:disabled)');
  function refresh() {
    var n = form.querySelectorAll('.picker-check:checked:not(:disabled)').length;
    count.textContent = n === 0 ? (checks.length === 0 ? 'Everyone is already on this team' : 'No one selected') : (n + ' selected');
    submit.disabled = n === 0;
  }
  function open() {
    checks.forEach(function (c) { c.checked = false; });
    refresh();
    modal.classList.add('show');
  }
  function close() { modal.classList.remove('show'); }
  document.querySelectorAll('[data-team-picker-open]').forEach(function (b) {
    b.addEventListener('click', function (e) { e.preventDefault(); open(); });
  });
  document.querySelectorAll('[data-team-picker-close]').forEach(function (b) { b.addEventListener('click', close); });
  modal.addEventListener('click', function (e) { if (e.target === modal) close(); });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') close(); });
  checks.forEach(function (c) { c.addEventListener('change', refresh); });
  form.addEventListener('submit', function (e) {
    if (form.querySelectorAll('.picker-check:checked:not(:disabled)').length === 0) e.preventDefault();
  });
})();

// Employee project page: "Upload" button on an item opens a popup that posts a document to that item
(function () {
  var modal = document.getElementById('uploadModal');
  if (!modal) return;
  var form = document.getElementById('uploadForm');
  var name = document.getElementById('uploadItemName');
  var file = document.getElementById('uploadFile');
  var submit = document.getElementById('uploadSubmit');
  function open(btn) {
    form.reset();
    file.setCustomValidity('');
    submit.disabled = false;
    submit.textContent = 'Upload';
    name.textContent = btn.getAttribute('data-item-title') || '';
    form.action = form.getAttribute('data-action-base') + encodeURIComponent(btn.getAttribute('data-upload-open'))
      + '/documents?returnTo=' + encodeURIComponent(form.getAttribute('data-return'));
    modal.classList.add('show');
    modal.setAttribute('aria-hidden', 'false');
    document.getElementById('uploadTitle').focus();
  }
  function close() { modal.classList.remove('show'); modal.setAttribute('aria-hidden', 'true'); }
  document.querySelectorAll('[data-upload-open]').forEach(function (b) {
    b.addEventListener('click', function (e) { e.preventDefault(); open(b); });
  });
  document.querySelectorAll('[data-upload-close]').forEach(function (b) { b.addEventListener('click', close); });
  modal.addEventListener('click', function (e) { if (e.target === modal) close(); });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') close(); });
  form.addEventListener('submit', function (e) {
    if (!form.action || form.action.indexOf('/documents') < 0 || !form.checkValidity()) { e.preventDefault(); return; }
    submit.disabled = true; // stop double uploads
    submit.textContent = 'Uploading...';
  });
})();

// ---------------------------------------------------------------------------------------------
// Popups that close on outside click / Escape (filter, sort, status). Only one is open at a time.
// ---------------------------------------------------------------------------------------------
var CmsPop = (function () {
  var openPop = null, openBtn = null, onClose = null;
  function close() {
    if (!openPop) return;
    openPop.hidden = true;
    if (openBtn) openBtn.setAttribute('aria-expanded', 'false');
    var cb = onClose; openPop = null; openBtn = null; onClose = null;
    if (cb) cb();
  }
  function open(pop, btn, closeCb) {
    close();
    pop.hidden = false;
    pop.classList.remove('align-right');
    var r = pop.getBoundingClientRect();
    if (r.right > window.innerWidth - 8) pop.classList.add('align-right');
    btn.setAttribute('aria-expanded', 'true');
    openPop = pop; openBtn = btn; onClose = closeCb || null;
  }
  document.addEventListener('click', function (e) {
    if (openPop && !openPop.contains(e.target) && (!openBtn || !openBtn.contains(e.target))) close();
  });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape' && openPop) { var b = openBtn; close(); if (b) b.focus(); } });
  return { open: open, close: close, isOpen: function (p) { return openPop === p; } };
})();

// ---------------------------------------------------------------------------------------------
// Search + filter + sort. Same look and behaviour on every list.
//   server mode: the form is sent (search on Enter, filters on Apply, sort on click).
//   page mode:   rows of the target table(s) are filtered and sorted here; the address keeps the state.
// Apply with nothing changed does nothing. The filter icon shows how many filters are on.
// ---------------------------------------------------------------------------------------------
(function () {
  document.querySelectorAll('[data-lt]').forEach(function (root) {
    var mode = root.getAttribute('data-lt-mode');
    var form = root.querySelector('form');
    var q = root.querySelector('[data-lt-q]');
    var filters = Array.prototype.slice.call(root.querySelectorAll('[data-lt-filter]'));
    var sortInput = root.querySelector('[data-lt-sort-input]');
    var countEl = root.querySelector('[data-lt-count]');
    var dot = root.querySelector('[data-lt-sort-dot]');
    var filterBtn = root.querySelector('[data-lt-open="filter"]');
    var sortBtn = root.querySelector('[data-lt-open="sort"]');
    var filterPop = root.querySelector('[data-lt-pop="filter"]');
    var sortPop = root.querySelector('[data-lt-pop="sort"]');
    var target = mode === 'client' ? document.querySelector(root.getAttribute('data-lt-target') || '#none') : null;

    function def(f) { return f.getAttribute('data-default') || ''; }
    function setSel(f, v) { f.value = v; if (f.value !== v) f.value = def(f); }

    if (mode === 'client') {
      var sp = new URLSearchParams(window.location.search);
      if (sp.has('q')) q.value = sp.get('q');
      filters.forEach(function (f) { if (sp.has(f.name)) f.setAttribute('data-applied', sp.get(f.name)); });
      if (sp.has('sort')) sortInput.value = sp.get('sort');
    }
    filters.forEach(function (f) { setSel(f, f.getAttribute('data-applied') || def(f)); f.setAttribute('data-applied', f.value); });

    function changed() { return filters.some(function (f) { return f.value !== f.getAttribute('data-applied'); }); }
    function badges() {
      var n = filters.filter(function (f) { return f.getAttribute('data-applied') !== def(f); }).length;
      if (countEl) { countEl.hidden = n === 0; countEl.textContent = n; }
      if (filterBtn) filterBtn.classList.toggle('is-on', n > 0);
      var s = sortInput.value || 'newest';
      dot.hidden = s === 'newest';
      sortPop.querySelectorAll('[data-lt-sort]').forEach(function (o) {
        var on = o.getAttribute('data-lt-sort') === s;
        o.classList.toggle('is-selected', on);
        o.setAttribute('aria-checked', on ? 'true' : 'false');
      });
    }
    function submit() {
      filters.forEach(function (f) { setSel(f, f.getAttribute('data-applied')); f.disabled = f.value === def(f); });
      if (!sortInput.value || sortInput.value === 'newest') sortInput.disabled = true;
      if (!q.value.trim()) q.disabled = true;
      form.submit();
    }

    // ---- page mode ----
    var rows = [];
    function collect() {
      if (!target) return;
      rows = Array.prototype.slice.call(target.querySelectorAll('tbody tr')).filter(function (r) { return !r.classList.contains('lt-empty') && !r.hasAttribute('data-lt-skip'); });
      rows.forEach(function (r, i) { if (!r.hasAttribute('data-lt-idx')) r.setAttribute('data-lt-idx', i); });
    }
    function nameOf(r) { var n = r.getAttribute('data-lt-name'); if (n === null) { var c = r.querySelector('td'); n = c ? c.textContent : ''; } return n.trim().toLowerCase(); }
    function run() {
      if (!target) return;
      var term = q.value.trim().toLowerCase();
      var active = filters.filter(function (f) { return f.getAttribute('data-applied') !== ''; });
      rows.forEach(function (r) {
        var ok = !term || (r.getAttribute('data-lt-text') || r.textContent).toLowerCase().indexOf(term) >= 0;
        for (var k = 0; ok && k < active.length; k++) {
          var want = active[k].getAttribute('data-applied');
          var have = (r.getAttribute('data-lt-' + active[k].name) || '').split('|');
          ok = have.indexOf(want) >= 0;
        }
        r.classList.toggle('lt-hide', !ok);
      });
      var s = sortInput.value || 'newest';
      var tbodies = [];
      rows.forEach(function (r) { if (tbodies.indexOf(r.parentNode) < 0) tbodies.push(r.parentNode); });
      tbodies.forEach(function (tb) {
        var list = rows.filter(function (r) { return r.parentNode === tb; });
        var hasDate = list.some(function (r) { return r.hasAttribute('data-lt-date'); });
        list.sort(function (a, b) {
          var ia = +a.getAttribute('data-lt-idx'), ib = +b.getAttribute('data-lt-idx');
          if (s === 'name_asc' || s === 'name_desc') {
            var c = nameOf(a).localeCompare(nameOf(b), undefined, { numeric: true, sensitivity: 'base' });
            return (s === 'name_asc' ? c : -c) || ia - ib;
          }
          if (s === 'oldest') {
            if (hasDate) { var da = a.getAttribute('data-lt-date') || '', db = b.getAttribute('data-lt-date') || ''; return da < db ? -1 : da > db ? 1 : ia - ib; }
            return ib - ia;
          }
          return ia - ib; // newest first = the page's own order
        });
        list.forEach(function (r) { tb.appendChild(r); });
        var empty = tb.querySelector('tr.lt-empty');
        var visible = list.some(function (r) { return !r.classList.contains('lt-hide'); });
        if (!visible && list.length) {
          if (!empty) {
            empty = document.createElement('tr'); empty.className = 'lt-empty';
            var td = document.createElement('td');
            var head = tb.parentNode.querySelector('thead tr');
            td.colSpan = head ? head.children.length : 1;
            td.textContent = 'Nothing matches your search or filters.';
            empty.appendChild(td);
          }
          tb.appendChild(empty);
        } else if (empty) { empty.remove(); }
      });
      var url = new URL(window.location.href);
      ['q', 'sort'].concat(filters.map(function (f) { return f.name; })).forEach(function (k) { url.searchParams.delete(k); });
      if (term) url.searchParams.set('q', q.value.trim());
      filters.forEach(function (f) { var v = f.getAttribute('data-applied'); if (v !== def(f)) url.searchParams.set(f.name, v); });
      if (s !== 'newest') url.searchParams.set('sort', s);
      window.history.replaceState(null, '', url.pathname + url.search + url.hash);
    }

    function commit() {
      filters.forEach(function (f) { f.setAttribute('data-applied', f.value); });
      badges();
      if (mode === 'server') submit(); else run();
    }

    if (filterBtn) filterBtn.addEventListener('click', function (e) {
      e.stopPropagation();
      if (CmsPop.isOpen(filterPop)) { CmsPop.close(); return; }
      filters.forEach(function (f) { setSel(f, f.getAttribute('data-applied')); });
      CmsPop.open(filterPop, filterBtn);
      if (filters[0]) filters[0].focus();
    });
    sortBtn.addEventListener('click', function (e) {
      e.stopPropagation();
      if (CmsPop.isOpen(sortPop)) { CmsPop.close(); return; }
      CmsPop.open(sortPop, sortBtn);
    });
    var applyBtn = root.querySelector('[data-lt-apply]');
    if (applyBtn) applyBtn.addEventListener('click', function () {
      CmsPop.close();
      if (changed()) commit(); // nothing changed: nothing happens
    });
    var clearBtn = root.querySelector('[data-lt-clear]');
    if (clearBtn) clearBtn.addEventListener('click', function () {
      var anyOn = filters.some(function (f) { return f.getAttribute('data-applied') !== def(f); });
      filters.forEach(function (f) { setSel(f, def(f)); });
      CmsPop.close();
      if (anyOn) commit();
    });
    sortPop.querySelectorAll('[data-lt-sort]').forEach(function (o) {
      o.addEventListener('click', function () {
        var v = o.getAttribute('data-lt-sort');
        var cur = sortInput.value || 'newest';
        CmsPop.close();
        if (v === cur) return;
        sortInput.value = v === 'newest' ? '' : v;
        badges();
        if (mode === 'server') submit(); else run();
      });
    });
    form.addEventListener('submit', function (e) {
      if (mode === 'client') { e.preventDefault(); run(); return; }
      e.preventDefault();
      submit();
    });
    if (mode === 'client') {
      var t = null;
      q.addEventListener('input', function () { clearTimeout(t); t = setTimeout(run, 120); });
      collect();
      run();
    }
    badges();
  });
})();

// ---------------------------------------------------------------------------------------------
// Project status: one button, popup with the stages in order; only allowed next steps can be clicked.
// ---------------------------------------------------------------------------------------------
(function () {
  document.querySelectorAll('[data-status-open]').forEach(function (btn) {
    var pop = document.getElementById(btn.getAttribute('aria-controls'));
    if (!pop) return;
    btn.addEventListener('click', function (e) {
      e.stopPropagation();
      if (CmsPop.isOpen(pop)) { CmsPop.close(); return; }
      CmsPop.open(pop, btn);
      var first = pop.querySelector('.stage:not([disabled])');
      if (first) first.focus();
    });
  });
})();

// ---------------------------------------------------------------------------------------------
// Tick-list popups: "Assign" (several employees on one item) and "Add from template" (several templates).
// The same round tick circles as the Add to team popup.
// ---------------------------------------------------------------------------------------------
(function () {
  function setup(modalId, openAttr, opts) {
    var modal = document.getElementById(modalId);
    if (!modal) return;
    var form = modal.querySelector('form');
    var count = modal.querySelector('[data-pick-count]');
    var submit = modal.querySelector('[data-pick-submit]');
    var checks = Array.prototype.slice.call(form.querySelectorAll('.picker-check'));
    var start = [];
    function selected() { return checks.filter(function (c) { return c.checked && !c.disabled; }).map(function (c) { return c.value; }); }
    function refresh() {
      var sel = selected();
      count.textContent = opts.countText(sel.length);
      var same = sel.length === start.length && sel.every(function (v) { return start.indexOf(v) >= 0; });
      submit.disabled = opts.allowEmpty ? same : (sel.length === 0 || same);
      if (opts.label) submit.textContent = opts.label(sel.length, start.length);
    }
    function open(btn) {
      start = (btn.getAttribute('data-picked') || '').split(',').filter(Boolean);
      checks.forEach(function (c) {
        c.checked = start.indexOf(c.value) >= 0;
        var lockedFor = (c.getAttribute('data-locked-for') || '').split(',');
        var locked = c.hasAttribute('data-locked') || lockedFor.indexOf(btn.getAttribute(openAttr)) >= 0;
        c.disabled = locked && !c.checked;
        var row = c.closest('.picker-row');
        if (row) row.classList.toggle('is-locked', c.disabled);
      });
      if (opts.onOpen) opts.onOpen(btn, form, modal);
      refresh();
      modal.classList.add('show');
      modal.setAttribute('aria-hidden', 'false');
    }
    function close() { modal.classList.remove('show'); modal.setAttribute('aria-hidden', 'true'); }
    document.querySelectorAll('[' + openAttr + ']').forEach(function (b) {
      b.addEventListener('click', function (e) { e.preventDefault(); open(b); });
    });
    modal.querySelectorAll('[data-pick-close]').forEach(function (b) { b.addEventListener('click', close); });
    modal.addEventListener('click', function (e) { if (e.target === modal) close(); });
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape') close(); });
    checks.forEach(function (c) { c.addEventListener('change', refresh); });
    form.addEventListener('submit', function (e) {
      if (submit.disabled) { e.preventDefault(); return; }
      submit.disabled = true;
    });
  }

  setup('assignModal', 'data-assign-open', {
    allowEmpty: true,
    countText: function (n) { return n === 0 ? 'No one selected' : n + ' selected'; },
    label: function (n, before) { return n === 0 && before > 0 ? 'Return to Open' : 'Save'; },
    onOpen: function (btn, form, modal) {
      form.action = form.getAttribute('data-action-base') + encodeURIComponent(btn.getAttribute('data-assign-open')) + '/assign';
      var t = modal.querySelector('[data-pick-title]');
      if (t) t.textContent = btn.getAttribute('data-item-title') || '';
    }
  });
  setup('templateModal', 'data-template-open', {
    allowEmpty: false,
    countText: function (n) { return n === 0 ? 'No template selected' : n + (n === 1 ? ' template' : ' templates') + ' selected'; },
    label: function (n) { return n > 1 ? 'Apply ' + n + ' templates' : 'Apply template'; }
  });
})();

// Upload popup: when the item already has documents, choose "new version of ..." (picked for you after
// changes were requested) or a separate document.
(function () {
  var modal = document.getElementById('uploadModal');
  if (!modal) return;
  var wrap = document.getElementById('uploadVersionWrap');
  var sel = document.getElementById('uploadVersionOf');
  if (!wrap || !sel) return;
  document.querySelectorAll('[data-upload-open]').forEach(function (b) {
    b.addEventListener('click', function () {
      var src = document.getElementById('docopts-' + b.getAttribute('data-upload-open'));
      sel.innerHTML = '';
      if (!src) { wrap.hidden = true; sel.disabled = true; return; }
      sel.innerHTML = src.innerHTML;
      sel.value = src.getAttribute('data-default') || 'new';
      wrap.hidden = false; sel.disabled = false;
    });
  });
})();

// Client documents: Accept / Request changes become clickable once the client has opened the document.
(function () {
  document.querySelectorAll('[data-doc-open]').forEach(function (a) {
    a.addEventListener('click', function () {
      var row = a.closest('tr');
      setTimeout(function () {
        row.querySelectorAll('[data-needs-open]').forEach(function (b) { b.disabled = false; b.removeAttribute('title'); });
        var hint = row.querySelector('.decision-hint');
        if (hint) hint.remove();
      }, 800);
    });
  });
  var modal = document.getElementById('changesModal');
  if (!modal) return;
  var form = modal.querySelector('form');
  var text = modal.querySelector('textarea');
  var err = modal.querySelector('.field-error');
  function close() { modal.classList.remove('show'); }
  document.querySelectorAll('[data-changes-open]').forEach(function (b) {
    b.addEventListener('click', function (e) {
      e.preventDefault();
      if (b.disabled) return;
      form.action = b.getAttribute('data-changes-open');
      modal.querySelector('[data-doc-name]').textContent = b.getAttribute('data-doc-title') || '';
      text.value = ''; err.textContent = '';
      modal.classList.add('show');
      text.focus();
    });
  });
  modal.querySelectorAll('[data-changes-close]').forEach(function (b) { b.addEventListener('click', close); });
  modal.addEventListener('click', function (e) { if (e.target === modal) close(); });
  document.addEventListener('keydown', function (e) { if (e.key === 'Escape') close(); });
  form.addEventListener('submit', function (e) {
    if (text.value.trim().length < 10) { e.preventDefault(); err.textContent = 'Please say what needs to change (at least 10 characters).'; text.focus(); }
  });
})();
