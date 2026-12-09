/* Environment configuration. Loaded before banking-api-client.js on every page. */
(function () {
  var host = window.location.hostname;
  var isLocal = host === 'localhost' || host === '127.0.0.1';
  window.ENV_API_URL = isLocal
    ? 'http://localhost:8080/api'
    : 'https://REPLACE-WITH-RENDER-SERVICE.onrender.com/api';
})();
