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
