(function () {
  const hostname = window.location.hostname;
  const isLocal =
    hostname === 'localhost' ||
    hostname === '127.0.0.1' ||
    hostname.startsWith('192.168.');

  const configuredBase = isLocal
    ? 'http://localhost:8080/api'
    : 'https://virtualbank-backend.onrender.com/api';
  const parsed = new URL(configuredBase);
  const allowedOrigins = isLocal
    ? new Set(['http://localhost:8080'])
    : new Set(['https://virtualbank-backend.onrender.com']);

  if (!allowedOrigins.has(parsed.origin) || !parsed.pathname.match(/^\/api\/?$/)) {
    throw new Error('VirtualBank API configuration is invalid.');
  }

  // The sole public API configuration. Do not put credentials or secrets here.
  window.ENV = { API_BASE: parsed.origin + '/api' };
})();
