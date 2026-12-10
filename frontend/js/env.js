(function () {
  const hostname = window.location.hostname;
  const isLocal =
    hostname === 'localhost' ||
    hostname === '127.0.0.1' ||
    hostname.startsWith('192.168.');

  window.ENV = {
    API_BASE: isLocal
      ? 'http://localhost:8080/api'
      : 'https://virtualbank-backend.onrender.com/api'
  };
})();
