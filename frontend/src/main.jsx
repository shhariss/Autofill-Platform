import React, { useState } from "react";
import { createRoot } from "react-dom/client";
import { api, login, logout, register } from "./api.js";
import "./style.css";

const dataPath = "/autofill/data";
const policyPath = "/autofill/policies";
const profilePath = "/autofill/profiles";
const versionsPath = (id) => `${dataPath}/${id}/versions`;
const entriesPath = (id) => `${profilePath}/${id}/entries`;

function App() {
  const [signedIn, setSignedIn] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  const [data, setData] = useState([]);
  const [policies, setPolicies] = useState([]);
  const [profiles, setProfiles] = useState([]);
  const [selectedData, setSelectedData] = useState(null);
  const [versions, setVersions] = useState([]);
  const [selectedProfile, setSelectedProfile] = useState(null);
  const [entries, setEntries] = useState([]);
  const [rule, setRule] = useState(null);
  const [representation, setRepresentation] = useState(null);
  const [values, setValues] = useState([]);

  async function run(action) {
    setBusy(true);
    setMessage("");
    try {
      await action();
    } catch (error) {
      setMessage(error.message);
    } finally {
      setBusy(false);
    }
  }
  // Sequential requests avoid concurrent refresh-token rotations.
  async function reload() {
    setData(await api(dataPath));
    setPolicies(await api(policyPath));
    setProfiles(await api(profilePath));
    if (selectedData) setVersions(await api(versionsPath(selectedData)));
    if (selectedProfile) setEntries(await api(entriesPath(selectedProfile)));
  }
  function submit(action) {
    return (event) => {
      event.preventDefault();
      const fields = new FormData(event.currentTarget);
      run(() => action(fields));
    };
  }
  const mutate = (path, method, body) =>
    run(async () => {
      await api(path, method, body);
      await reload();
    });
  if (!signedIn)
    return (
      <main>
        <h1>Autofill v1</h1>
        <p>Local backend management harness</p>
        <form
          onSubmit={submit(async (fields) => {
            const email = fields.get("email"),
              password = fields.get("password");
            if (fields.get("mode") === "register") {
              await register(email, password);
              setMessage("Account created. Sign in now.");
            } else {
              await login(email, password);
              setSignedIn(true);
              await reload();
            }
          })}
        >
          <label>
            Email <input name="email" type="email" required />
          </label>
          <label>
            Password <input name="password" type="password" required />
          </label>
          <label>
            Action{" "}
            <select name="mode">
              <option value="login">Sign in</option>
              <option value="register">Register</option>
            </select>
          </label>
          <button disabled={busy}>Continue</button>
        </form>
        <p role="status">{message}</p>
      </main>
    );
  return (
    <main>
      <header>
        <div>
          <h1>Autofill v1</h1>
          <p>Local development harness — synthetic data only.</p>
        </div>
        <div className="actions">
          <button disabled={busy} onClick={() => run(reload)}>
            Reload
          </button>
          <button
            disabled={busy}
            onClick={() =>
              run(async () => {
                try {
                  await logout();
                } finally {
                  setSignedIn(false);
                  setData([]);
                  setPolicies([]);
                  setProfiles([]);
                  setVersions([]);
                  setEntries([]);
                  setSelectedData(null);
                  setSelectedProfile(null);
                  setRule(null);
                  setRepresentation(null);
                  setValues([]);
                }
              })
            }
          >
            Sign out
          </button>
        </div>
      </header>
      <p role="status">{message}</p>
      <fieldset disabled={busy}>
        <legend>Saved answers</legend>
        <table>
          <thead>
            <tr>
              <th>Field</th>
              <th>Current version</th>
              <th>Enabled</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {data.map((item) => (
              <tr key={item.id}>
                <td>{item.displayName}</td>
                <td>{item.currentVersionId ?? "—"}</td>
                <td>{String(item.enabled)}</td>
                <td>
                  <button
                    onClick={() =>
                      run(async () => {
                        setSelectedData(item.id);
                        setRepresentation(null);
                        setVersions(await api(versionsPath(item.id)));
                      })
                    }
                  >
                    Versions
                  </button>{" "}
                  <button
                    onClick={() =>
                      mutate(`${dataPath}/${item.id}/enabled`, "PATCH", {
                        enabled: !item.enabled,
                      })
                    }
                  >
                    {item.enabled ? "Disable" : "Enable"}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
        {!data.length && (
          <p>
            No saved answers yet. Use the extension to learn a populated field.
          </p>
        )}
        {selectedData && (
          <section>
            <h3>Versions for data #{selectedData}</h3>
            {versions.map((version) => (
              <article key={version.id}>
                <strong>
                  Version {version.versionNumber} (ID {version.id})
                  {version.current ? " (current)" : ""}
                </strong>
                <p>{version.defaultValue}</p>
                {!version.current && (
                  <button
                    onClick={() =>
                      mutate(`${versionsPath(selectedData)}/current`, "PUT", {
                        versionId: version.id,
                      })
                    }
                  >
                    Make current
                  </button>
                )}
                {version.representations.map((rep) => (
                  <div key={rep.id} className="representation">
                    <span>
                      {rep.controlType}: {rep.responseValues.join(", ")}
                    </span>{" "}
                    {rep.editable && (
                      <button
                        onClick={() => {
                          setRepresentation(rep);
                          setValues(rep.responseValues);
                        }}
                      >
                        New version
                      </button>
                    )}
                  </div>
                ))}
              </article>
            ))}
            {representation && (
              <form
                onSubmit={submit(async (fields) => {
                  await api(versionsPath(selectedData), "POST", {
                    sourceRepresentationId: representation.id,
                    responseValues: values,
                    makeCurrent: fields.has("current"),
                  });
                  setRepresentation(null);
                  await reload();
                })}
              >
                <h4>Edit {representation.controlType} representation</h4>
                {representation.options?.length ? (
                  <select
                    multiple={representation.multiple}
                    value={representation.multiple ? values : (values[0] ?? "")}
                    onChange={(event) =>
                      setValues(
                        Array.from(
                          event.target.selectedOptions,
                          (option) => option.value,
                        ),
                      )
                    }
                  >
                    {!representation.multiple && (
                      <option value="" disabled>
                        Select answer
                      </option>
                    )}
                    {representation.options.map((option) => (
                      <option
                        key={option.submittedValue}
                        value={option.submittedValue}
                      >
                        {option.label}
                      </option>
                    ))}
                  </select>
                ) : representation.controlType === "CHECKBOX" ? (
                  <select
                    value={values[0] ?? ""}
                    onChange={(event) => setValues([event.target.value])}
                  >
                    <option value="true">Checked</option>
                    <option value="false">Unchecked</option>
                  </select>
                ) : (
                  <textarea
                    value={values[0] ?? ""}
                    onChange={(event) => setValues([event.target.value])}
                    required
                  />
                )}
                <label>
                  <input type="checkbox" name="current" defaultChecked /> Make
                  current
                </label>
                <button>Save version</button>
                <button type="button" onClick={() => setRepresentation(null)}>
                  Cancel
                </button>
              </form>
            )}
          </section>
        )}
      </fieldset>
      <fieldset disabled={busy}>
        <legend>Policy rules</legend>
        <p>
          Accounts begin without rules. Install optional rule packs or create a
          rule.
        </p>
        <div className="actions">
          {["PASSWORD", "PAYMENT_CARD"].map((pack) => (
            <button
              key={pack}
              onClick={() =>
                mutate(`${policyPath}/packs/${pack}/install`, "POST")
              }
            >
              Install {pack}
            </button>
          ))}
        </div>
        {policies.map((item) => (
          <article key={item.id}>
            <strong>
              {item.scope}: {item.target}
            </strong>{" "}
            {item.operator} {item.matchValue} {item.siteOrigin}
            <div className="actions">
              <button onClick={() => setRule(item)}>Edit</button>
              <button
                onClick={() =>
                  mutate(`${policyPath}/${item.id}/enabled`, "PATCH", {
                    enabled: !item.enabled,
                  })
                }
              >
                {item.enabled ? "Disable" : "Enable"}
              </button>
              <button
                onClick={() => mutate(`${policyPath}/${item.id}`, "DELETE")}
              >
                Delete
              </button>
            </div>
          </article>
        ))}
        <form
          key={rule?.id ?? "new"}
          onSubmit={submit(async (fields) => {
            const body = {
              scope: fields.get("scope"),
              siteOrigin: fields.get("origin") || null,
              target: fields.get("target"),
              operator:
                fields.get("target") === "ANY_FIELD"
                  ? null
                  : fields.get("operator"),
              matchValue:
                fields.get("target") === "ANY_FIELD"
                  ? null
                  : fields.get("value") || null,
            };
            await api(
              rule ? `${policyPath}/${rule.id}` : policyPath,
              rule ? "PUT" : "POST",
              body,
            );
            setRule(null);
            await reload();
          })}
        >
          <h3>{rule ? `Edit rule #${rule.id}` : "New rule"}</h3>
          <label>
            Scope{" "}
            <select name="scope" defaultValue={rule?.scope}>
              <option>GLOBAL</option>
              <option>ORIGIN</option>
            </select>
          </label>
          <label>
            Origin (for ORIGIN scope){" "}
            <input
              name="origin"
              defaultValue={rule?.siteOrigin ?? ""}
              placeholder="https://example.com"
            />
          </label>
          <label>
            Target{" "}
            <select name="target" defaultValue={rule?.target}>
              {[
                "ANY_FIELD",
                "CONTROL_TYPE",
                "LABEL",
                "ARIA_LABEL",
                "PLACEHOLDER",
                "FIELD_NAME",
                "AUTOCOMPLETE",
              ].map((x) => (
                <option key={x}>{x}</option>
              ))}
            </select>
          </label>
          <label>
            Operator{" "}
            <select name="operator" defaultValue={rule?.operator}>
              {["EQUALS", "CONTAINS", "HAS_TOKEN"].map((x) => (
                <option key={x}>{x}</option>
              ))}
            </select>
          </label>
          <label>
            Match value{" "}
            <input name="value" defaultValue={rule?.matchValue ?? ""} />
          </label>
          <button>Save rule</button>
          {rule && (
            <button type="button" onClick={() => setRule(null)}>
              Cancel edit
            </button>
          )}
        </form>
      </fieldset>
      <fieldset disabled={busy}>
        <legend>Profiles</legend>
        <form
          onSubmit={submit(async (fields) => {
            await api(profilePath, "POST", { name: fields.get("name") });
            await reload();
          })}
        >
          <label>
            Profile name <input name="name" required />
          </label>
          <button>Create profile</button>
        </form>
        {profiles.map((profile) => (
          <article key={profile.id}>
            <strong>
              {profile.name} (#{profile.id})
            </strong>
            <form
              key={`${profile.id}:${profile.updatedAt}`}
              onSubmit={submit(async (fields) => {
                await api(`${profilePath}/${profile.id}/configuration`, "PUT", {
                  scope: fields.get("scope"),
                  enabled: fields.has("enabled"),
                  websiteOrigins: fields
                    .get("origins")
                    .split(/\s+/)
                    .filter(Boolean),
                });
                await reload();
              })}
            >
              <label>
                Scope{" "}
                <select name="scope" defaultValue={profile.scope}>
                  <option>GLOBAL</option>
                  <option>WEBSITE</option>
                </select>
              </label>
              <label>
                Website origins (one per line){" "}
                <textarea
                  name="origins"
                  defaultValue={profile.websiteOrigins.join("\n")}
                />
              </label>
              <label>
                <input
                  type="checkbox"
                  name="enabled"
                  defaultChecked={profile.enabled}
                />{" "}
                Enabled
              </label>
              <button>Save configuration</button>
            </form>
            <button
              onClick={() =>
                run(async () => {
                  setSelectedProfile(profile.id);
                  setEntries(await api(entriesPath(profile.id)));
                })
              }
            >
              Entries
            </button>
          </article>
        ))}
        {selectedProfile && (
          <section>
            <h3>Entries for profile #{selectedProfile}</h3>
            {entries.map((entry) => (
              <article key={entry.id}>
                Data #{entry.autofillDataId}: version #{entry.versionId} —{" "}
                {entry.defaultValue} ({entry.enabled ? "enabled" : "disabled"}){" "}
                <button
                  onClick={() =>
                    mutate(
                      `${entriesPath(selectedProfile)}/${entry.autofillDataId}`,
                      "DELETE",
                    )
                  }
                >
                  Remove
                </button>
              </article>
            ))}
            <form
              onSubmit={submit(async (fields) => {
                await api(
                  `${entriesPath(selectedProfile)}/${fields.get("dataId")}`,
                  "PUT",
                  {
                    versionId: Number(fields.get("versionId")),
                    enabled: fields.has("enabled"),
                  },
                );
                await reload();
              })}
            >
              <label>
                Data ID <input name="dataId" type="number" min="1" required />
              </label>
              <label>
                Version ID (from saved answers){" "}
                <input name="versionId" type="number" min="1" required />
              </label>
              <label>
                <input name="enabled" type="checkbox" defaultChecked /> Enabled
              </label>
              <button>Save entry</button>
            </form>
          </section>
        )}
      </fieldset>
    </main>
  );
}

createRoot(document.getElementById("root")).render(<App />);
