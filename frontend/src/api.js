// Separate from the extension session. Tokens are held in memory, not localStorage.
let session;
async function request(path, method = "GET", body, token) {
  const response = await fetch(`/api/v1.0${path}`, {
    method,
    headers: {
      ...(body !== undefined && { "Content-Type": "application/json" }),
      ...(token && { Authorization: `Bearer ${token}` }),
    },
    ...(body !== undefined && { body: JSON.stringify(body) }),
  });
  if (!response.ok) {
    const error = new Error(`Request failed (${response.status})`);
    error.status = response.status;
    throw error;
  }
  return response.status === 204 ? null : response.json();
}
export const register = (email, password) =>
  request("/auth/register", "POST", { email, password });
export async function login(email, password) {
  session = await request("/auth/login", "POST", { email, password });
}
export async function logout() {
  try {
    if (session)
      await request("/auth/logout", "POST", {
        refreshToken: session.refreshToken,
      });
  } finally {
    session = undefined;
  }
}
export async function api(path, method = "GET", body) {
  if (!session) throw new Error("Log in first.");
  try {
    return await request(path, method, body, session.accessToken);
  } catch (error) {
    if (error.status !== 401) throw error;
    try {
      session = await request("/auth/refresh", "POST", {
        refreshToken: session.refreshToken,
      });
    } catch {
      session = undefined;
      throw new Error("Session expired. Log in again.");
    }
    return request(path, method, body, session.accessToken);
  }
}
