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
