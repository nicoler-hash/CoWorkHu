// Thin client for the CoWorkHub REST API (Fetch API). Base URL can be changed before loading this file:
// <script>window.COWORKHUB_API_URL = 'http://localhost:8080'</script>
const API_URL = window.COWORKHUB_API_URL || 'http://localhost:8080';

const Api = {
  token: sessionStorage.getItem('token'),
  onUnauthorized: null,

  setToken(token) {
    this.token = token;
    if (token) sessionStorage.setItem('token', token); else sessionStorage.removeItem('token');
  },

  async request(method, path, body) {
    const headers = {};
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (this.token) headers['Authorization'] = 'Bearer ' + this.token;
    let response;
    try {
      response = await fetch(API_URL + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    } catch (e) {
      throw new Error('No se pudo conectar con el servidor (' + API_URL + ')');
    }
    const text = await response.text();
    const data = text ? JSON.parse(text) : null;
    if (!response.ok) {
      if (response.status === 401 && this.token && this.onUnauthorized) this.onUnauthorized();
      throw new Error((data && data.error) || 'Error ' + response.status);
    }
    return data;
  },

  get(path) { return this.request('GET', path); },
  post(path, body) { return this.request('POST', path, body === undefined ? undefined : body); },
  put(path, body) { return this.request('PUT', path, body); },
  patch(path) { return this.request('PATCH', path); },
  delete(path) { return this.request('DELETE', path); }
};
