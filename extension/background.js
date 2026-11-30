// Authentication and API traffic remain in the extension worker, never the page.
const API = "http://127.0.0.1:8080/api/v1.0";
const SESSION_KEY = "authSession";
let pending = Promise.resolve();

async function request(path, body, token) {
  const response = await fetch(`${API}${path}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      ...(token && { Authorization: `Bearer ${token}` }),
    },
    body: JSON.stringify(body),
    redirect: "error",
    cache: "no-store",
  });
  if (!response.ok) {
    const error = new Error(`Backend request failed (${response.status}).`);
    error.status = response.status;
    throw error;
  }
  return response.status === 204 ? null : response.json();
}
async function getSession() {
  return (await chrome.storage.session.get(SESSION_KEY))[SESSION_KEY];
}
async function saveSession(session) {
  await chrome.storage.session.set({ [SESSION_KEY]: session });
}
async function resolve(fields) {
  let session = await getSession();
  if (!session) throw new Error("Sign in first.");
  try {
    return await request("/autofill/resolve", { fields }, session.accessToken);
  } catch (error) {
    if (error.status !== 401) throw error;
    try {
      session = await request("/auth/refresh", {
        refreshToken: session.refreshToken,
      });
      await saveSession(session);
    } catch {
      await chrome.storage.session.remove(SESSION_KEY);
      throw new Error("Session expired. Sign in again.");
    }
    return request("/autofill/resolve", { fields }, session.accessToken);
  }
}
async function handle(message) {
  switch (message.type) {
    case "STATUS":
      return { signedIn: Boolean(await getSession()) };
    case "LOGIN": {
      const session = await request("/auth/login", {
        email: message.email,
        password: message.password,
      });
      await saveSession(session);
      return { signedIn: true };
    }
    case "LOGOUT": {
      const session = await getSession();
      try {
        if (session)
          await request("/auth/logout", { refreshToken: session.refreshToken });
      } finally {
        await chrome.storage.session.remove(SESSION_KEY);
      }
      return { signedIn: false };
    }
    case "RESOLVE": {
      if (
        !Array.isArray(message.fields) ||
        message.fields.length < 1 ||
        message.fields.length > 100
      )
        throw new Error("Expected 1–100 fields.");
      return resolve(message.fields);
    }
    default:
      throw new Error("Unsupported request.");
  }
}
chrome.runtime.onMessage.addListener((message, sender, respond) => {
  // Only the popup can issue authentication or resolve requests.
  if (
    sender.id !== chrome.runtime.id ||
    sender.url !== chrome.runtime.getURL("popup.html")
  )
    return false;
  // Serialize requests so that only one refresh rotation can happen at a time.
  const operation = pending.then(() => handle(message));
  pending = operation.catch(() => {});
  operation.then(
    (data) => respond({ ok: true, data }),
    (error) => respond({ ok: false, error: error.message }),
  );
  return true;
});
