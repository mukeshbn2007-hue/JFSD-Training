const BASE = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(/\/$/, '');
const KEY = 'srms_session';

export function loadSession() {
  try {
    return JSON.parse(localStorage.getItem(KEY)) || null;
  } catch {
    return null;
  }
}
export function saveSession(s) {
  if (s) localStorage.setItem(KEY, JSON.stringify(s));
  else localStorage.removeItem(KEY);
}

async function request(method, path, body) {
  const session = loadSession();
  const headers = { 'Content-Type': 'application/json' };
  if (session?.token) headers.Authorization = `Bearer ${session.token}`;
  let res;
  try {
    res = await fetch(BASE + path, { method, headers, body: body ? JSON.stringify(body) : undefined });
  } catch {
    throw new Error('Cannot reach the server. Is the backend running?');
  }
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) {
    if (res.status === 401 && session) {
      // token expired / invalid -> force re-login
      saveSession(null);
      window.dispatchEvent(new Event('srms-logout'));
    }
    const detail = data?.details ? ' ' + Object.values(data.details).join(', ') : '';
    throw new Error((data?.message || `Request failed (${res.status})`) + detail);
  }
  return data;
}

export const api = {
  register: (b) => request('POST', '/api/auth/register', b),
  login: (b) => request('POST', '/api/auth/login', b),
  mySubmissions: () => request('GET', '/api/submissions/my'),
  allSubmissions: (status) => request('GET', '/api/submissions' + (status ? `?status=${status}` : '')),
  create: (b) => request('POST', '/api/submissions', b),
  resubmit: (id, b) => request('PUT', `/api/submissions/${id}/resubmit`, b),
  review: (id, b) => request('PATCH', `/api/submissions/${id}/review`, b),
};
