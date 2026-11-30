const $ = (id) => document.getElementById(id);
let preview = null,
  busy = false,
  signedIn = false;
async function call(type, payload = {}) {
  const result = await chrome.runtime.sendMessage({ type, ...payload });
  if (!result?.ok)
    throw new Error(result?.error || "Extension worker unavailable.");
  return result.data;
}
function render() {
  $("login").hidden = signedIn;
  $("actions").hidden = !signedIn;
  $("scan").disabled = busy;
  $("logout").disabled = busy;
  $("login").querySelector("button").disabled = busy;
  $("apply").disabled =
    busy || !preview || !preview.fields.length || !$("consent").checked;
}
function clearPreview() {
  preview = null;
  $("results").replaceChildren();
  render();
}
async function run(action) {
  if (busy) return;
  busy = true;
  $("status").textContent = "";
  render();
  try {
    await action();
  } catch (error) {
    $("status").textContent = error.message;
  } finally {
    busy = false;
    render();
  }
}
$("login").addEventListener("submit", (event) => {
  event.preventDefault();
  run(async () => {
    try {
      await call("LOGIN", {
        email: $("email").value,
        password: $("password").value,
      });
      signedIn = true;
    } finally {
      $("password").value = "";
    }
  });
});
$("logout").addEventListener("click", () =>
  run(async () => {
    try {
      await call("LOGOUT");
    } finally {
      signedIn = false;
      clearPreview();
    }
  }),
);
$("consent").addEventListener("change", () => {
  if (!$("consent").checked) clearPreview();
  render();
});
$("scan").addEventListener("click", () =>
  run(async () => {
    clearPreview();
    if (!$("consent").checked)
      throw new Error("Confirm synthetic data before scanning.");
    const [tab] = await chrome.tabs.query({
      active: true,
      currentWindow: true,
    });
    if (!tab?.id || !/^https?:\/\//.test(tab.url ?? ""))
      throw new Error("Open a normal HTTP(S) page first.");
    const target = { tabId: tab.id, frameIds: [0] };
    await chrome.scripting.executeScript({ target, files: ["scanner.js"] });
    const [injection] = await chrome.scripting.executeScript({
      target,
      func: () => globalThis.autofillHarness?.result,
    });
    const result = injection?.result;
    if (!result?.fields?.length) throw new Error("No supported fields found.");
    const response = await call("RESOLVE", { fields: result.fields });
    if (!$("consent").checked) return;
    const counts = new Map();
    for (const field of response.fields)
      counts.set(field.status, (counts.get(field.status) ?? 0) + 1);
    for (const [status, count] of counts) {
      const item = document.createElement("li");
      item.textContent = `${status}: ${count}`;
      $("results").append(item);
    }
    // SUGGESTED and all other statuses are intentionally not applied.
    const fields = response.fields.filter(
      (field) =>
        ["MATCHED", "INFERRED"].includes(field.status) &&
        field.responseValues?.length,
    );
    preview = {
      tabId: tab.id,
      documentId: injection.documentId,
      scanId: result.scanId,
      fields,
    };
    $("status").textContent =
      `Resolved ${result.fields.length} fields; ${result.skipped} skipped. Review the page before applying.`;
  }),
);
$("apply").addEventListener("click", () =>
  run(async () => {
    if (!preview || !$("consent").checked) return;
    const { tabId, documentId, scanId, fields } = preview;
    preview = null;
    const [tab] = await chrome.tabs.query({
      active: true,
      currentWindow: true,
    });
    if (tab?.id !== tabId)
      throw new Error("The active tab changed. Scan again.");
    const [injection] = await chrome.scripting.executeScript({
      target: { tabId, documentIds: [documentId] },
      func: (id, resolved) => globalThis.autofillHarness?.apply(id, resolved),
      args: [scanId, fields],
    });
    if (!injection?.result)
      throw new Error("The document changed. Scan again.");
    $("status").textContent =
      `Applied ${injection.result.applied}; left ${injection.result.skipped} unchanged.`;
  }),
);
run(async () => {
  signedIn = (await call("STATUS")).signedIn;
});
