import { env, client, count, base } from "./client.js";
import assert from "node:assert/strict";
import { add } from "../frontend/src/common.js";
import { setTimeout as wait } from "node:timers/promises";
const admin = client(),
  guest = client(),
  other = client(),
  staff = client();
const uuid = () => crypto.randomUUID();
const password = uuid(),
  phone = "10000002901";
const { today } = await guest("home");
await other("list?kind=orders", null, 401);
assert.equal(
  (await fetch(base + "/api/login", { method: "POST" })).status,
  403,
);
await admin("login", { login: "admin", password: env.ADMIN_PASSWORD });
await guest("access", { op: "注册", title: "林晓", password, phone });
const employee = {
  kind: "accounts",
  key: "reception",
  title: "值班前台",
  role: 2,
  org: 1,
  enabled: true,
  password: uuid(),
};
await admin("directory", employee);
await staff("login", { login: "reception", password: employee.password });
await staff("save", { kind: "rooms" }, 403);
await staff("list?kind=ledger", null, 403);
await staff("directory", employee, 403);
await guest("list?kind=members", null, 401);
let policy = (await admin("list?kind=rooms")).policy;
const config = async (opts) => {
  await admin("save", { ...policy, ...opts, kind: "policy" });
  policy = (await admin("list?kind=rooms")).policy;
};
const member = async () =>
  (await admin("list?kind=members&keyword=" + phone)).rows[0];
const saveMember = async (opts) =>
  admin("save", { ...(await member()), kind: "members", ...opts });
const rates = async (a, b, user = admin) =>
  (
    await user(
      "rates?arrive=" + a + "&depart=" + b + "&desk=" + (user === admin),
    )
  ).rooms[0].rates;
const detail = (code) => admin("detail?desk=true&code=" + code);
const act = async (code, op, user = admin, expected = 200, extra = {}) =>
  user(
    "action",
    {
      code,
      op,
      note: "前台核对",
      rev: (await detail(code)).rev,
      desk: user !== guest,
      ...extra,
    },
    expected,
  );
const special = (stay, capacity, fee, expected = 200, rev = 0) =>
  admin("save", { id: 1, rev, kind: "special", stay, capacity, fee }, expected);
let fri = add(today, 14 + ((12 - new Date(today).getUTCDay()) % 7)),
  sat = add(fri, 1),
  sun = add(fri, 2),
  mon = add(fri, 3);
await special(sat, 1, null);
await special(sun, 2, 50001);
const days = await rates(fri, mon, guest);
assert.deepEqual(
  days.map((d) => d.tier),
  ["平日", "周末", "指定日"],
);
assert.deepEqual(
  days.map((d) => d.meal),
  [37600, 44600, 54801],
);
let order = (desk = false) => ({
  request_id: uuid(),
  desk,
  verified: true,
  phone,
  room_id: 1,
  service: "含早",
  qty: 1,
  persons: 2,
  title: "林晓",
  arrival: "18:30",
  read: true,
  policy_rev: policy.rev,
  arrive: fri,
  depart: mon,
  total: 137001,
  deposit: 10000,
});
await guest("book", { ...order(), total: 1 }, 409);
await guest("book", { ...order(), qty: 1.2 }, 400);
await guest("book", { ...order(), depart: fri }, 400);
await guest("book", { ...order(), desk: true }, 401);
await guest("book", { ...order(), persons: 3 }, 400);
await guest("book", { ...order(), read: false }, 400);
await guest("book", { ...order(), phone: "10000002903" }, 403);
const held = { ...order(true), arrive: sat, depart: sun, total: 44600 };
const { code: occupied } = await staff("book", held);
await guest("book", order(), 409);
assert.deepEqual(
  (await rates(fri, mon, guest)).map((d) => d.left),
  [6, 0, 2],
);
await special(sat, 0, null, 409, 1);
await act(occupied, "取消");
console.log(
  "工作日、周末、指定日含早合计 1370.01，第二晚满房整单拒绝，余房 6/0/2，禁止压低库存",
);
let results = await Promise.all(
  Array.from({ length: 8 }, (_, i) =>
    (i % 2 ? guest : staff)("book", order(i % 2 === 0), null),
  ),
);
assert.equal(results.filter((r) => r.status === 409).length, 7);
let win = results.find((r) => r.status === 200).code;
assert.deepEqual(
  (await rates(fri, add(mon, 1))).map((d) => d.left),
  [5, 0, 1, 6],
);
await other("detail?code=" + win, null, 401);
await other("access", {
  op: "注册",
  phone: "10000002909",
  password: uuid(),
  title: "严禾",
});
await other("detail?code=" + win, null, 403);
await act(win, "取消", other, 403, { desk: false });
assert.equal((await detail(win)).arrive, fri);
assert.equal((await detail(win)).lines[1].stay, sat);
await staff("book", { ...order(true), verified: false }, 400);
await act(win, "登记定金", staff, 403);
await act(win, "审核通过", guest, 403);
await act(win, "储值支付", guest, 409, { credits: 0 });
await act(win, "登记定金");
await act(win, "审核通过");
await act(win, "办理入住", admin, 409);
await act(win, "取消", guest);
assert.equal((await detail(win)).state, "待退款");
assert.equal((await rates(sat, sun))[0].left, 1);
let rev = (await detail(win)).rev;
results = await Promise.all(
  [1, 2, 3].map(() =>
    admin(
      "action",
      { desk: true, code: win, op: "确认退款", rev, note: "已退回" },
      null,
    ),
  ),
);
assert.deepEqual(results.map((r) => r.status).sort(), [200, 409, 409]);
console.log("双端 8 抢 1，7 冲突，离店日仍余 6 间，三路退款仅一次成功");
const same = order();
const replay = await Promise.all([1, 2, 3].map(() => guest("book", same)));
assert.equal(new Set(replay.map((r) => r.code)).size, 1);
await guest("book", { ...same, title: "同号异参" }, 409);
await act(replay[0].code, "取消");
await saveMember({ state: "黑名单" });
await staff("book", order(true), 409);
await guest("book", order(), 401);
await saveMember({ state: "冻结" });
await guest("access", { phone, password });
await guest("book", order(), 409);
await saveMember({ state: "正常", discount: 90 });
await guest("access", { phone, password });
await admin("save", {
  ...(await member()),
  kind: "credit",
  cash: 12300,
  points: 500,
  note: "储值测试",
});
const discount = await rates(fri, mon, guest);
assert.deepEqual(
  discount.map((d) => d.meal),
  [33840, 40140, 49321],
);
let paid = (await guest("book", { ...order(), total: 123301 })).code;
await act(paid, "储值支付", guest, 200, { credits: 500 });
assert.equal((await member()).balance, 2800);
await act(paid, "拒绝");
assert.equal((await member()).balance, 12300);
assert.equal((await member()).points, 500);
console.log("三次同号重放一单，黑名单、冻结、九折、储值与积分回退通过");
await config({ mode_name: "全额", day_max: 1, week_max: 2 });
let target = (
  await guest("book", { ...order(), total: 123301, deposit: 123301 })
).code;
await guest("book", { ...order(), total: 123301, deposit: 123301 }, 409);
await config({ day_max: 3, week_max: 1 });
assert.match((await staff("book", order(true), 409)).error, /本周/);
await act(target, "取消");
await config({ online: 0 });
await guest("book", order(), 403);
await guest("rates?arrive=" + fri + "&depart=" + mon, null, 403);
await config({ online: 1, closed: "6" });
assert.equal((await rates(sat, sun))[0].left, 0);
await config({ closed: "", mode_name: "免收", day_max: 3, week_max: 8 });
const one = (await rates(today, add(today, 1)))[0];
const live = {
  ...order(true),
  arrive: today,
  depart: add(today, 1),
  phone: "10000002902",
  total: one.meal,
  deposit: 0,
};
const liveCode = (await admin("book", live)).code;
await act(liveCode, "审核通过");
await act(liveCode, "办理入住");
await act(liveCode, "办理离店");
await act(liveCode, "办理离店", admin, 409);
assert.equal((await rates(today, add(today, 1)))[0].left, 6);
const reviewed = (
  await guest("book", {
    ...live,
    desk: false,
    phone,
    total: Math.round(one.meal * 0.9),
    request_id: uuid(),
  })
).code;
for (const op of ["审核通过", "办理入住", "办理离店"]) await act(reviewed, op);
await act(reviewed, "点评", guest, 200, { liked: true, note: "安静舒适" });
await act(reviewed, "删除点评");
assert.equal((await detail(reviewed)).comment_text, "");
await admin("directory", {
  ...employee,
  password: "",
  existing: true,
  enabled: false,
});
await staff("list?kind=orders", null, 401);
console.log("日限、周限、关闭自助、免定金入住离店、停用会话通过");
await config({ mode_name: "固定", ttl: 1 });
const exp = (await guest("book", { ...order(), total: 123301 })).code;
assert.equal((await rates(sat, sun))[0].left, 0);
await config({ ttl: 15 });
for (let i = 0; i < 7; i++) {
  let day = add(today, 2 + i),
    fee = (await rates(day, add(day, 1)))[0].meal;
  const body = {
    ...order(true),
    title: ["方宁", "陆川", "周岚", "丁悦", "赵文", "宋明", "许青"][i],
    phone: "1000000291" + i,
    arrive: day,
    depart: add(day, 1),
    total: fee,
  };
  const code = (await admin("book", body)).code;
  if (i % 3 !== 0) await act(code, "登记定金");
  if (i % 3 === 2) await act(code, "审核通过");
}
console.log("等待真实 1 分钟超时释放");
await wait(72000);
assert.equal((await detail(exp)).state, "已超时");
assert.equal((await rates(sat, sun))[0].left, 1);
await act(exp, "登记定金", admin, 409);
assert((await admin("list?kind=orders&page=2")).rows.length > 0);
assert((await admin("directory/page?kind=audit")).total > 20);
console.log(
  count,
  "次 HTTP 响应核对，另验缺写头 403；超时拒收、释放及审计通过",
);
