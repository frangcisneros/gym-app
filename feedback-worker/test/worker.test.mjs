import test from "node:test";
import assert from "node:assert/strict";
import { handleRequest } from "../src/index.mjs";

function makeRequest(path, { method = "POST", headers = {}, body } = {}) {
  return new Request(`https://feedback.example.workers.dev${path}`, {
    method,
    headers: {
      "Content-Type": "application/json",
      ...headers,
    },
    body,
  });
}

test("GET /health returns 200 ok", async () => {
  const res = await handleRequest(new Request("https://feedback.example.workers.dev/health"));
  assert.equal(res.status, 200);
  assert.deepEqual(await res.json(), { ok: true, service: "gym-app-feedback" });
});

test("POST /feedback creates bug issue with collapsible sanitized usageStats", async () => {
  let capturedUrl = null;
  let capturedInit = null;

  const mockFetch = async (url, init) => {
    capturedUrl = url;
    capturedInit = init;
    return new Response(
      JSON.stringify({ number: 88, html_url: "https://github.com/frangcisneros/gym-app/issues/88" }),
      { status: 201 },
    );
  };

  const res = await handleRequest(
    makeRequest("/feedback", {
      body: JSON.stringify({
        clientId: "gym-uuid-1",
        kind: "bug",
        title: "Se traba el timer",
        message: "El timer de descanso queda congelado al bloquear la pantalla.",
        contact: "@fran",
        includeDeviceInfo: true,
        appVersion: "0.3.8",
        versionCode: 308,
        deviceModel: "Pixel 8",
        androidVersion: "15",
        locale: "es_AR",
        usageStats: "[level=full] workouts=12\n--- LOGS ---\n```fake fence```\n12-14 | timer_start",
      }),
    }),
    { GITHUB_TOKEN: "ghp_secret" },
    mockFetch,
  );

  assert.equal(res.status, 201);
  assert.deepEqual(await res.json(), {
    ok: true,
    issueNumber: 88,
    issueUrl: "https://github.com/frangcisneros/gym-app/issues/88",
  });
  assert.equal(capturedUrl, "https://api.github.com/repos/frangcisneros/gym-app/issues");

  const ghBody = JSON.parse(capturedInit.body);
  assert.equal(ghBody.title, "[Bug] Se traba el timer");
  assert.deepEqual(ghBody.labels, ["bug"]);
  assert.match(ghBody.body, /<details><summary>Datos de uso y logs<\/summary>/);
  assert.match(ghBody.body, /'''fake fence'''/);
  assert.match(ghBody.body, /- \*\*Dispositivo:\*\* Pixel 8/);
});

test("POST / maps idea -> enhancement and other -> question without double prefix", async () => {
  const sent = [];
  const mockFetch = async (_url, init) => {
    sent.push(JSON.parse(init.body));
    return new Response(JSON.stringify({ number: sent.length, html_url: `https://github.com/issues/${sent.length}` }), { status: 201 });
  };

  await handleRequest(
    makeRequest("/", {
      body: JSON.stringify({
        kind: "idea",
        title: "[Idea] Curl en polea baja",
        message: "Ejercicio personalizado: Curl en polea baja (Bíceps, Polea).",
        includeDeviceInfo: false,
      }),
    }),
    { GITHUB_TOKEN: "ghp_secret" },
    mockFetch,
  );

  await handleRequest(
    makeRequest("/", {
      body: JSON.stringify({
        kind: "other",
        message: "Consulta sobre backups automáticos\nSegunda línea.",
      }),
    }),
    { GITHUB_TOKEN: "ghp_secret" },
    mockFetch,
  );

  assert.equal(sent[0].title, "[Idea] Curl en polea baja");
  assert.deepEqual(sent[0].labels, ["enhancement"]);
  assert.equal(sent[1].title, "[Feedback] Consulta sobre backups automáticos");
  assert.deepEqual(sent[1].labels, ["question"]);
});

test("APP_FEEDBACK_TOKEN enforces X-Feedback-Token header", async () => {
  const env = { GITHUB_TOKEN: "ghp_secret", APP_FEEDBACK_TOKEN: "gym-secret" };
  const body = JSON.stringify({ kind: "idea", message: "Sumar supersets en historial." });
  const mockFetch = async () =>
    new Response(JSON.stringify({ number: 9, html_url: "https://github.com/issues/9" }), { status: 201 });

  const missing = await handleRequest(makeRequest("/feedback", { body }), env, mockFetch);
  assert.equal(missing.status, 401);

  const ok = await handleRequest(
    makeRequest("/feedback", { headers: { "X-Feedback-Token": "gym-secret" }, body }),
    env,
    mockFetch,
  );
  assert.equal(ok.status, 201);
});

test("validation rejects bad JSON, short messages, wrong method, and >256KB payloads", async () => {
  let called = false;
  const mockFetch = async () => {
    called = true;
    return new Response("{}", { status: 201 });
  };
  const env = { GITHUB_TOKEN: "ghp_secret" };

  assert.equal((await handleRequest(makeRequest("/feedback", { body: "{bad" }), env, mockFetch)).status, 400);
  assert.equal(
    (await handleRequest(makeRequest("/feedback", { body: JSON.stringify({ kind: "bug", message: "abc" }) }), env, mockFetch)).status,
    400,
  );
  assert.equal(
    (await handleRequest(makeRequest("/feedback", { body: JSON.stringify({ kind: "bug", message: "a".repeat(260 * 1024) }) }), env, mockFetch)).status,
    413,
  );
  assert.equal((await handleRequest(makeRequest("/feedback", { method: "GET" }), env, mockFetch)).status, 405);
  assert.equal(called, false);
});

test("POST /feedback stores attachment in KV and GET /image/:key serves it", async () => {
  const kvStore = new Map();
  const mockKv = {
    async put(key, value) {
      kvStore.set(key, value instanceof Uint8Array ? value.buffer : value);
    },
    async get(key) {
      return kvStore.get(key) || null;
    },
  };
  let capturedIssue = null;
  const mockFetch = async (_url, init) => {
    capturedIssue = JSON.parse(init.body);
    return new Response(JSON.stringify({ number: 74, html_url: "https://github.com/issues/74" }), { status: 201 });
  };
  const env = { GITHUB_TOKEN: "ghp_secret", FEEDBACK_IMAGES: mockKv };

  const sampleB64 = btoa("fake-jpeg-bytes");
  const postRes = await handleRequest(
    makeRequest("/feedback", {
      body: JSON.stringify({
        kind: "bug",
        message: "Botón tapado en la sesión.",
        attachment: {
          mimeType: "image/jpeg",
          dataBase64: sampleB64,
          caption: "Arriba a la derecha",
          genericScreen: "workout",
          zoneSummary: "Sesión activa · 1 zona (10%,10%–50%,50%)",
        },
      }),
    }),
    env,
    mockFetch,
  );
  assert.equal(postRes.status, 201);
  assert.equal(kvStore.size, 1);
  const [storedKey] = kvStore.keys();
  assert.match(capturedIssue.body, new RegExp(`https://feedback\\.example\\.workers\\.dev/image/${storedKey}`));
  assert.match(capturedIssue.body, /Sesión activa · 1 zona/);
  assert.match(capturedIssue.body, /Arriba a la derecha/);

  const imgRes = await handleRequest(
    new Request(`https://feedback.example.workers.dev/image/${storedKey}`),
    env,
  );
  assert.equal(imgRes.status, 200);
  assert.equal(imgRes.headers.get("Content-Type"), "image/jpeg");
  assert.equal(await imgRes.text(), "fake-jpeg-bytes");

  assert.equal(
    (await handleRequest(new Request("https://feedback.example.workers.dev/image/../secret"), env)).status,
    404,
  );
  assert.equal(
    (await handleRequest(new Request("https://feedback.example.workers.dev/image/bad!key"), env)).status,
    400,
  );
  assert.equal(
    (await handleRequest(new Request("https://feedback.example.workers.dev/image/img_missing123.jpg"), env)).status,
    404,
  );
});

test("POST /feedback still succeeds cleanly when FEEDBACK_IMAGES KV is not bound", async () => {
  let capturedIssue = null;
  const mockFetch = async (_url, init) => {
    capturedIssue = JSON.parse(init.body);
    return new Response(JSON.stringify({ number: 75, html_url: "https://github.com/issues/75" }), { status: 201 });
  };
  const res = await handleRequest(
    makeRequest("/feedback", {
      body: JSON.stringify({
        kind: "bug",
        message: "Reporte con captura sin KV.",
        attachment: {
          mimeType: "image/jpeg",
          dataBase64: btoa("img-bytes"),
          zoneSummary: "Historial · 1 zona (20%,20%–60%,60%)",
        },
      }),
    }),
    { GITHUB_TOKEN: "ghp_secret" },
    mockFetch,
  );
  assert.equal(res.status, 201);
  assert.match(capturedIssue.body, /Historial · 1 zona/);
  assert.match(capturedIssue.body, /FEEDBACK_IMAGES/);
});

test("upstream GitHub error returns 502", async () => {
  const mockFetch = async () => new Response("Server error", { status: 500 });
  const res = await handleRequest(
    makeRequest("/feedback", { body: JSON.stringify({ kind: "bug", message: "Falla simulada." }) }),
    { GITHUB_TOKEN: "ghp_secret" },
    mockFetch,
  );
  assert.equal(res.status, 502);
  const data = await res.json();
  assert.equal(data.ok, false);
  assert.match(data.error, /500/);
});
