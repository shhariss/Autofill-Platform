# Autofill — v1

A Java/Spring Boot backend that learns reusable form answers and resolves unfamiliar form fields using exact fingerprints and local semantic search. This repository introduces a prototype, with a minimal React management UI and Chrome extension used to exercise the backend.

**Status:** development snapshot, not a production autofill product. No automated tests are included in this snapshot, and the reconstructed build and clients have not been executed together.

## What the backend implements

- Validated batch observations for native form controls, including labels, constraints, selectable options and entered values.
- User-scoped SHA-256 field fingerprints for exact matching, with semantic candidate retrieval when an exact match is unavailable.
- Local Ollama embeddings (`nomic-embed-text:v1.5`, 768 dimensions) and PostgreSQL/pgvector similarity search; no paid AI API required.
- Candidate scoring and ambiguity handling, control-specific answer representations, and answer version selection. Not every match produces a safe fill value.
- User-owned policy rules, with optional password and payment-card rule packs. New accounts start without installed rules.
- Global and website-specific profiles that reference saved answer versions. The backend selects an eligible website profile before a global profile, rejects conflicting selections and falls back to global answers for data with no explicit profile entry.
- Spring Security resource-server authentication with database-backed opaque bearer tokens, BCrypt password encoding, hashed tokens, and refresh-token rotation. These are **not JWTs**.
- Asynchronous vector indexing after transaction commit; linked semantic aliases are not independently indexed.

## Architecture

```mermaid
flowchart LR
    E[Chrome extension] -->|Authenticated field observations| A[Spring Boot REST API]
    U[React management harness] -->|Authentication and management requests| A
    A --> P[Policy and profile selection]
    P --> M[Exact and semantic matcher]
    M --> D[(PostgreSQL: observations, answers, versions)]
    M --> V[(pgvector)]
    V --> O[Local Ollama embeddings]
    M --> R[Control-specific response resolver]
    R --> E
```

The matcher attempts a user-scoped exact lookup first. On a miss, it retrieves semantic candidates outside the database transaction and verifies the selected candidate before linking an observation. New answer concepts are initialized from eligible populated fields when no candidate qualifies. The resolver can abstain rather than return a value. The extension applies only `MATCHED` or `INFERRED` responses after the user explicitly requests it; `SUGGESTED` is not applied.

## Repository structure

```text
backend/      Spring Boot API and persistence (Java 21)
frontend/     React/Vite management harness
extension/    Manifest V3 Chrome extension (top-level native controls only)
```

The backend is the primary engineering project. The frontend and extension are **LLM-generated development harnesses**, not final client implementations or evidence of independent frontend development.

## Local setup

Requirements: Java 21, Maven 3.9+, PostgreSQL with pgvector installed, Ollama, Node.js 22.12+ with npm, and Chrome. The reconstructed Maven configuration uses Spring Boot 4.1.0 and Spring AI 2.0.0.

1. Create a dedicated local PostgreSQL database named `autofill` and a non-superuser login role. The role must own the application schema or have the necessary table/index creation privileges. As a database administrator, enable the extensions in that database (pgvector must already be installed on the server):

   ```sql
   CREATE EXTENSION IF NOT EXISTS vector;
   CREATE EXTENSION IF NOT EXISTS hstore;
   CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
   ```

2. Run Ollama locally (start `ollama serve` if it is not already running):

   ```sh
   ollama pull nomic-embed-text:v1.5
   ```

3. Start the backend with local environment variables. Example in PowerShell 7:

   ```powershell
   cd backend
   $env:DB_USER = Read-Host "PostgreSQL user"
   $env:DB_PASSWORD = Read-Host "PostgreSQL password" -MaskInput
   mvn spring-boot:run
   ```

   Optional variables: `DB_URL` (default `jdbc:postgresql://localhost:5432/autofill`) and `OLLAMA_URL` (default `http://localhost:11434`). The API listens on `127.0.0.1:8080/api/v1.0`. Hibernate and the pgvector starter initialize/update development tables; this is not a migration strategy for production.

4. In another terminal, from the repository root:

   ```sh
   cd frontend
   npm install
   npm run dev
   ```

   Visit `http://localhost:5173`. Register a synthetic account (minimum 12 characters, at most 72 UTF-8 bytes), then sign in. The development proxy avoids cross-origin API configuration. The management UI supports saved answers, versions, policy rules and profile entries.

5. In Chrome, navigate to `chrome://extensions`, enable Developer mode, choose **Load unpacked**, and select the `extension/` directory. Sign in separately with the same synthetic account. On an ordinary HTTP(S) page containing only synthetic form data, open the popup and explicitly scan/resolve. Review the status counts and optionally apply matched answers. The scan itself may create saved answers.

## API overview

All paths below are relative to `/api/v1.0`. Protected endpoints use `Authorization: Bearer <access-token>`.

| Method           | Path                                              | Purpose                                         |
| ---------------- | ------------------------------------------------- | ----------------------------------------------- |
| POST             | `/auth/register`, `/auth/login`                   | Create account and start session                |
| GET              | `/auth/me`                                        | Authenticated user ID                           |
| POST             | `/auth/refresh`, `/auth/logout`                   | Rotate or revoke session using refresh token    |
| POST             | `/autofill/resolve`                               | Resolve a batch of up to 100 field observations |
| GET              | `/autofill/data`                                  | List saved answer concepts                      |
| PATCH            | `/autofill/data/{dataId}/enabled`                 | Enable/disable a concept                        |
| GET, POST        | `/autofill/data/{dataId}/versions`                | List/create answer versions                     |
| PUT              | `/autofill/data/{dataId}/versions/current`        | Choose current global version                   |
| GET, POST        | `/autofill/policies`                              | List/create rules                               |
| GET, PUT, DELETE | `/autofill/policies/{id}`                         | Retrieve, update or delete rule                 |
| PATCH            | `/autofill/policies/{id}/enabled`                 | Enable/disable rule                             |
| POST             | `/autofill/policies/packs/{pack}/install`         | Install optional rule pack                      |
| GET, POST        | `/autofill/profiles`                              | List/create profiles                            |
| PUT              | `/autofill/profiles/{profileId}/configuration`    | Configure scope and enabled state               |
| GET              | `/autofill/profiles/{profileId}/entries`          | List profile answer references                  |
| PUT, DELETE      | `/autofill/profiles/{profileId}/entries/{dataId}` | Save/remove profile entry                       |

## Scope and limitations

- Local use only; no iframe traversal, shadow-DOM traversal, custom widget automation or automatic form submission.
- Saved values are not encrypted at rest in this backend snapshot. Policy rules are opt-in, not an assurance that every sensitive field is recognized. The extension has a narrow guard against obvious credential/payment fields but cannot identify all sensitive data. Use synthetic data only.
- Browser sessions are intentionally separate and temporary in the harnesses: the React client holds tokens in memory, and the extension holds tokens in extension session storage. Restarting or refreshing the respective client may require sign-in.
- Semantic thresholds and cross-control conversions are heuristic and not benchmarked in this snapshot. Indexing is asynchronous; recent observations may not be searchable immediately.
- No automated testing is included; the original tests are not represented as valid for this snapshot. No claims of coverage, production readiness or measured performance are made.

## Roadmap

This repository preserves the v1 backend and its development harnesses. The following are planned or proposed improvements, not features implemented in this snapshot. The v2 matching design is still exploratory and will be evaluated before implementation.

### Browser and form coverage

- **Iframe support:** discover and resolve fields across nested frames, including cross-origin frames where browser permissions allow access. Preserve frame identity from observation through value application so answers are delivered to the correct field.
- **Broader input support:** extend detection and value application beyond native HTML controls to custom comboboxes, searchable dropdowns, date pickers, content-editable fields, shadow DOM and dynamically rendered forms. Leave unsupported or ambiguous controls untouched.
- **Client improvements:** replace the development harnesses with maintainable clients that provide clearer match previews, user confirmation, answer management and recovery from unsupported controls. Retain explicit user control over filling and submission.

### V2 — Multi-context matching engine

The goal is to distinguish fields that look semantically similar but request different information, while recognizing equivalent fields across different websites and control types.

- **Multi-context observations:** represent field labels, surrounding context, page context and available choices as distinct sources of evidence instead of relying on a single combined semantic representation. Retain the relationships between components and their originating observations.
- **Multiple semantic reference points:** explore multi-view embeddings and candidate retrieval across relevant context components, rather than relying on one reference point per observation. Retain the exact-fingerprint path for known fields where appropriate.
- **Pairwise candidate reranking:** retrieve top-k candidates using pgvector, then explore Cartesian-product comparisons between relevant incoming and stored observation components. Use structured evidence to rerank candidates, account for contradictory signals and avoid double-counting correlated evidence. Bound comparison costs rather than assume every possible pairing is useful.
- **Reusable semantic component storage:** investigate storing identical normalized context components and their embeddings once, within the appropriate user scope, and referencing them from multiple observations. Preserve contextual relationships, embedding model/version metadata, invalidation and deletion behavior. The objective is to reduce redundant storage and computation without merging distinct answer concepts.
- **Confidence and abstention:** evaluate score thresholds, candidate gaps and identity constraints against labeled examples; prefer leaving a field unresolved over incorrectly linking or filling it. In particular, similar fields such as given name and family name must remain distinct.
- **Retrieval performance:** establish a recall and latency baseline with exact vector search before evaluating approximate indexes such as HNSW, if dataset growth warrants them.

### Security and persistence

- **Saved-answer encryption:** introduce an isolated encryption service for sensitive stored answers, exploring envelope encryption with managed key-encryption and data-encryption keys, authenticated encryption and key rotation. Define how encryption interacts with semantic indexing and avoid placing confidential answer values in searchable embeddings or logs.
- **Privacy and access controls:** preserve user isolation across fingerprints, shared semantic components, vector retrieval and answer references. Review policy enforcement, token/session handling, rate limiting and data deletion before broader deployment.
- **Database hardening:** introduce versioned schema migrations and database constraints where appropriate, replacing development-time schema updates with a controlled migration process.

### Testing and evaluation

- **Automated regression testing:** rebuild the test suite against the current backend contracts, including unit tests for matching, policy evaluation and answer resolution, plus integration tests using PostgreSQL/pgvector for ownership, persistence and transactional behavior. Add reproducible end-to-end scenarios to detect regressions as features evolve.
- **Repeatable test harness:** provide an isolated backend and browser environment with synthetic accounts, resettable database state and representative forms, including ambiguous labels, different control types, iframe boundaries and cross-user access attempts.
- **AI-assisted exploratory testing:** investigate giving a tool-enabled AI agent controlled access to the test harness so it can exercise API endpoints and browser workflows, generate new scenarios, inspect sanitized results and identify unexpected behavior. Explore a dedicated Model Context Protocol (MCP) server as one possible interface for exposing bounded test operations. The model, agent framework and integration approach have not yet been selected.
- **Reproducibility and validation:** restrict agent access to disposable test environments and synthetic data. Record test inputs, actions, expected and actual results, and reproduction steps. Review AI-discovered failures and convert confirmed defects into deterministic regression tests. Use explicit assertions and labeled fixtures as the source of truth; AI-assisted exploration complements rather than replaces conventional testing.
- **Matching engine evaluation:** evaluate v1 and v2 against representative labeled observations, measuring match precision, recall, incorrect links, abstention, latency and storage growth before adopting the redesigned engine.

The roadmap describes intended engineering directions rather than a release schedule or a claim of measured improvements.