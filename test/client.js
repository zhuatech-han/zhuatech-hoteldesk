import { readFileSync } from "node:fs";
import { parseEnv } from "node:util";
import assert from "node:assert/strict";
import { setTimeout as wait } from "node:timers/promises";
export const env = parseEnv(readFileSync(process.env.HOTEL_TEST_ENV, "utf8"));
assert.equal(env.WEB_PORT, "18589", "仅限专用测试环境 18589");
export const base = "http://127.0.0.1:" + env.WEB_PORT;
export let count = 0;
export function client() {
  let cookie = "";
  return async (path, data, expected = 200) => {
    const r = await fetch(base + "/api/" + path, {
      method: data ? "POST" : "GET",
      headers: { cookie, "Content-Type": "application/json", "X-Hotel": "1" },
      body: data ? JSON.stringify(data) : undefined,
    });
    if (r.headers.has("set-cookie"))
      cookie = r.headers.get("set-cookie").split(";")[0];
    const body = await r.json().catch(() => ({}));
    count++;
    if (expected !== null)
      assert.equal(
        r.status,
        expected,
        path + " " + r.status + " " + (body.error || ""),
      );
    await wait(95);
    return expected === null ? { status: r.status, ...body } : body;
  };
}
