function togglePasswordVisibility(fieldId, iconId) {
  const field = document.getElementById(fieldId);
  const icon = document.getElementById(iconId);
  const button = icon && icon.closest('button');
  if (!field || !icon || !button) return;

  const visible = field.type === 'password';
  field.type = visible ? 'text' : 'password';
  button.setAttribute('aria-pressed', String(visible));
  button.setAttribute('aria-label', `${visible ? 'Hide' : 'Show'} ${button.dataset.passwordLabel || 'password'}`);

  let slash = icon.querySelector('[data-password-slash]');
  if (!slash) {
    slash = document.createElementNS('http://www.w3.org/2000/svg', 'line');
    slash.setAttribute('x1', '3');
    slash.setAttribute('y1', '3');
    slash.setAttribute('x2', '21');
    slash.setAttribute('y2', '21');
    slash.setAttribute('stroke-width', '2');
    slash.setAttribute('stroke-linecap', 'round');
    slash.setAttribute('data-password-slash', '');
    icon.appendChild(slash);
  }
  slash.style.display = visible ? '' : 'none';
}
