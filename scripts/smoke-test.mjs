#!/usr/bin/env node
// End-to-end smoke test against a running stack (docker compose up, or services started locally).
//   node scripts/smoke-test.mjs                 # API at http://localhost:8080
//   API=http://localhost:3000 node scripts/smoke-test.mjs   # through the nginx front door
//
// Walks a real interview: register → start → approach → coding → Run (infinite loop → TLE) → Run the reference
// solution (ACCEPTED, executed in the Docker sandbox by the worker) → wrong Submit → hint → accepted Submit
// (auto REVIEW) → end → evaluation report.

const API = process.env.API ?? "http://localhost:8080";
const ADMIN_EMAIL = process.env.ADMIN_EMAIL ?? "admin@interviewprep.local";
const ADMIN_PASSWORD = process.env.ADMIN_PASSWORD ?? "admin12345";

let failures = 0;
const ok = (msg) => console.log(`  ✔ ${msg}`);
const fail = (msg) => { failures++; console.log(`  ✘ ${msg}`); };
const check = (cond, msg) => (cond ? ok(msg) : fail(msg));
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function call(method, path, token, body) {
  const res = await fetch(API + path, {
    method,
    headers: { "Content-Type": "application/json", ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await res.text();
  const json = text ? JSON.parse(text) : null;
  if (!res.ok) {
    throw new Error(`${method} ${path} → ${res.status} ${json?.code ?? ""} ${json?.detail ?? text}`);
  }
  return json;
}

async function waitFor(description, fn, timeoutMs = 60_000) {
  const start = Date.now();
  while (Date.now() - start < timeoutMs) {
    const value = await fn();
    if (value) return value;
    await sleep(1000);
  }
  throw new Error(`Timed out waiting for ${description}`);
}

async function runAndWait(token, sessionId, kind, code) {
  const submission = await call("POST", `/api/coding-sessions/${sessionId}/${kind}`, token, { code });
  return waitFor(`${kind} result`, async () => {
    const s = await call("GET", `/api/coding-sessions/${sessionId}/submissions/${submission.id}`, token);
    return s.status === "DONE" || s.status === "FAILED" ? s : null;
  }, 120_000);
}

async function main() {
  console.log(`Smoke test against ${API}`);

  // An /api endpoint answering with JSON (401 without a token) means the service is up. /actuator/health isn't
  // proxied by nginx, where the SPA's index.html would answer 200 for any unknown path.
  await waitFor("API", async () => {
    try {
      const res = await fetch(API + "/api/coding-sessions/options");
      return res.status === 401 && (res.headers.get("content-type") ?? "").includes("json");
    } catch {
      return false;
    }
  }, 180_000);
  ok("API is up");

  const email = `smoke-${Date.now()}@example.com`;
  const { accessToken: token } = await call("POST", "/api/auth/register", null,
    { email, password: "smoke-test-password", name: "Smoke Test" });
  const { accessToken: admin } = await call("POST", "/api/auth/login", null,
    { email: ADMIN_EMAIL, password: ADMIN_PASSWORD });
  ok("registered a candidate and logged in as admin");

  const options = await call("GET", "/api/coding-sessions/options", token);
  check(options.topics.length > 0, `setup options: ${options.topics.length} topics`);

  let session = await call("POST", "/api/coding-sessions", token, { difficulty: "EASY", topic: null, language: "JAVA" });
  const id = session.id;
  ok(`started session ${id}: "${session.problem.title}"`);
  check(!JSON.stringify(session).includes("referenceSolution"), "no hidden data in the session payload");

  await waitFor("interviewer intro", async () => {
    const s = await call("GET", `/api/coding-sessions/${id}`, token);
    return s.messages.some((m) => m.role === "AI");
  });
  ok("interviewer introduced the problem");

  await call("POST", `/api/coding-sessions/${id}/phase`, token, { targetPhase: "APPROACH" });
  await call("POST", `/api/coding-sessions/${id}/messages`, token,
    { content: "Brute force first, then I'd optimise with a better data structure. Linear time should be possible." });
  await call("POST", `/api/coding-sessions/${id}/phase`, token, { targetPhase: "CODING" });
  ok("moved through APPROACH to CODING");

  const loop = await runAndWait(token, id, "run",
    "public class Main { public static void main(String[] a) { while (true) { } } }");
  check(loop.overallVerdict === "TIME_LIMIT_EXCEEDED", `infinite loop → ${loop.overallVerdict}`);

  const problem = await call("GET", `/api/admin/problems/${session.problem.id}`, admin);
  const reference = problem.referenceSolution;

  const run = await runAndWait(token, id, "run", reference);
  check(run.overallVerdict === "ACCEPTED", `Run with the reference solution → ${run.overallVerdict} ` +
    `(${run.passedCount}/${run.totalCount}, ${run.results.map((r) => r.runtimeMs + "ms").join(", ")})`);

  const wrong = await runAndWait(token, id, "submit", session.problem.starterCode);
  check(wrong.overallVerdict !== "ACCEPTED", `Submit with the untouched starter code → ${wrong.overallVerdict}`);
  check(wrong.results.filter((r) => r.hidden).every((r) => r.input === null && r.stdout === null),
    "hidden test details are not revealed");

  const hint = await call("POST", `/api/coding-sessions/${id}/hint`, token);
  check(hint.level === 1, `hint level ${hint.level}, ${hint.remaining} left`);

  const accepted = await runAndWait(token, id, "submit", reference);
  check(accepted.overallVerdict === "ACCEPTED", `Submit with the reference solution → ${accepted.overallVerdict} ` +
    `(${accepted.passedCount}/${accepted.totalCount})`);

  session = await waitFor("REVIEW phase", async () => {
    const s = await call("GET", `/api/coding-sessions/${id}`, token);
    return s.phase === "REVIEW" ? s : null;
  });
  ok("accepted Submit moved the interview to REVIEW");

  await call("POST", `/api/coding-sessions/${id}/end`, token);
  const evaluation = await waitFor("evaluation", async () => {
    const e = await call("GET", `/api/coding-sessions/${id}/evaluation`, token);
    return e.status === "READY" || e.status === "FAILED" ? e : null;
  }, 120_000);
  check(evaluation.status === "READY", `evaluation ${evaluation.status}: ${evaluation.verdict} ` +
    `(${evaluation.overallScore}) by ${evaluation.generatedBy}`);
  for (const s of evaluation.scores ?? []) {
    console.log(`      ${s.label.padEnd(28)} ${s.score}/5  ${s.justification}`);
  }

  console.log(failures === 0 ? "\nSMOKE TEST PASSED" : `\nSMOKE TEST FAILED (${failures} check(s))`);
  process.exit(failures === 0 ? 0 : 1);
}

main().catch((e) => {
  console.error(`\nSMOKE TEST ERROR: ${e.message}`);
  process.exit(1);
});
