import { env, client, count } from "./client.js";
import { today, add } from "../frontend/src/common.js";
import assert from "node:assert/strict";
const a = client(),
  g = client(),
  ph = "10000002985";
await a("login", { login: "admin", password: env.ADMIN_PASSWORD });
await g("access", {
  op: "注册",
  title: "路明",
  phone: ph,
  password: crypto.randomUUID(),
});
const list = await a("list?kind=rooms");
const r = list.rows.find((r) => r.id === 2);
await a("save", { ...r, kind: "rooms", weekday_fee: 30000 });
await a("save", { ...r, kind: "rooms" }, 409);
await a("save", { ...r, kind: "rooms", rev: r.rev + 1 });
const d = add(today(), 56);
const rates = async () =>
  (await g("rates?arrive=" + d + "&depart=" + add(d, 1))).rooms.find(
    (r) => r.id === 2,
  ).rates[0];
const base = await rates();
await a("save", {
  kind: "special",
  id: 2,
  rev: 0,
  stay: d,
  capacity: 0,
  fee: 32811,
});
assert.equal((await rates()).left, 0);
await a("save", {
  kind: "special",
  id: 2,
  rev: 1,
  stay: d,
  capacity: null,
  fee: null,
});
assert.equal((await rates()).left, base.left);
assert.equal((await rates()).plain, base.plain);
const p = list.policy;
const t =
  new Date(Date.now() + 28800000).getUTCHours() > 12 ? "01:00" : "20:00";
await a("save", { kind: "policy", ...p, opening: t, closing: t });
const form = {
  request_id: crypto.randomUUID(),
  arrive: d,
  depart: add(d, 1),
  phone: ph,
  service: "不含早",
  room_id: 2,
  persons: 2,
  qty: 1,
  title: "路明",
  read: true,
  policy_rev: p.rev + 1,
  total: base.plain,
  deposit: p.fixed_fee,
  arrival: "17:00",
};
assert.match((await g("book", form, 409)).error, /时段/);
await a("save", { kind: "policy", ...p, rev: p.rev + 1 });
await g("book", form, 409);
const x = await g("book", { ...form, policy_rev: p.rev + 2 });
const act = (op, rev, desk = true, expected = 200) =>
  (desk ? a : g)(
    "action",
    { op, rev, desk, code: x.code, note: "模拟测试" },
    expected,
  );
await act("登记定金", 0);
await act("审核通过", 1);
await act("爽约", 2, true, 409);
await act("取消", 2, false);
await act("确认退款", 3);
assert.equal((await rates()).left, base.left);
console.log(
  count,
  "HTTP checks passed: room update, stale version, override reset, hours, stale rules, no-show boundary and refund",
);
