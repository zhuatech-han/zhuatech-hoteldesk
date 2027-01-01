import { chromium } from "playwright";
import assert from "node:assert/strict";
import { mkdirSync } from "node:fs";
import { env, base } from "./client.js";
import { today, add } from "../frontend/src/common.js";
const browser = await chromium.launch({
  channel: process.env.CHANNEL || "chromium",
});
const errors = [];
const page = async () => {
  const p = await browser.newPage({
    viewport: { width: 1440, height: 900 },
    locale: "zh-CN",
    timezoneId: "Asia/Shanghai",
  });
  p.setDefaultTimeout(7000);
  p.on("pageerror", (e) => errors.push(e.message));
  return p;
};
const a = await page(),
  g = await page(),
  btn = (p, name) => p.getByRole("button", { name, exact: true }).first(),
  click = (p, n) => btn(p, n).click();
const out = "review/screens/";
mkdirSync(out, { recursive: true });
const shot = async (p, name) => {
  await p.evaluate(() => document.fonts.ready);
  assert(
    await p.evaluate(
      () =>
        document.documentElement.scrollWidth <= innerWidth + 1 &&
        [...document.querySelectorAll("dialog[open]")].every(
          (x) => x.scrollWidth <= x.clientWidth + 1,
        ),
    ),
    name + " overflow",
  );
  await p.screenshot({
    path: out + name + ".png",
    fullPage: name === "booking",
  });
};
const widths = [1440, 1366, 768, 721, 720, 421, 420, 390, 360, 320];
const resize = async (p, width) => {
  await p.setViewportSize({
    width,
    height: { 1440: 900, 1366: 768, 390: 844, 360: 800 }[width] || 850,
  });
};
const menu = async (code) => {
  if (a.viewportSize().width <= 720) await click(a, "导航菜单");
  await a.locator('[data-menu="' + code + '"]').click();
};
const close = async (p) => {
  await click(p, "关闭详情");
  await p.locator("dialog.record-drawer").waitFor({ state: "hidden" });
};
const act = async (p, name, note) => {
  await click(p, name);
  if (note) await p.locator(".editor input").first().fill(note);
  await click(p, "确认");
  await p.locator(".editor[open]").waitFor({ state: "hidden" });
  await p.getByText(name + "已提交", { exact: true }).waitFor();
};
try {
  console.log("Chromium", browser.version());
  await a.goto(base + "/admin.html");
  await a.getByLabel("员工账号").waitFor();
  await shot(a, "login");
  await a.getByLabel("员工账号").fill("admin");
  await a.getByLabel("密码").fill(env.ADMIN_PASSWORD);
  await click(a, "登录");
  await a.locator(".pager").waitFor();
  for (const w of widths) {
    await resize(a, w);
    assert.equal(await a.locator(".mobile-record-list").isVisible(), w <= 720);
    await shot(a, "orders-" + w);
  }
  await resize(a, 1440);
  await click(a, "下一页");
  await a
    .locator(".pager")
    .filter({ hasText: /2\s*\// })
    .waitFor();
  assert.match(await a.locator(".pager").innerText(), /2\s*\//);
  await click(a, "上一页");
  await a
    .locator(".pager")
    .filter({ hasText: /1\s*\// })
    .waitFor();
  await a.locator(".filters button.primary:enabled").waitFor();
  await a.getByLabel("关键词").fill("许青");
  await a.getByLabel("关键词").press("Enter");
  await a
    .locator(".pager")
    .filter({ hasText: /共\s*1\s*条/ })
    .waitFor();
  await a.locator(".desktop-record-table .name", { hasText: "许青" }).waitFor();
  for (const w of [1440, 390, 360]) {
    await resize(a, w);
    await a
      .locator(
        w > 720 ? ".desktop-record-table .name" : ".mobile-record-list .name",
      )
      .first()
      .click();
    await btn(a, "修改资料").waitFor();
    assert.match(await a.locator(".detail-meta").innerText(), /许青/);
    await shot(a, "detail-" + w);
    await click(a, "修改资料");
    await a.locator("dialog.editor[open]").waitFor();
    await shot(a, "edit-" + w);
    await a
      .locator(".editor[open]")
      .getByLabel("备注")
      .fill("傍晚到店 " + w);
    if (w === 1440) {
      await a.route(
        "**/api/action",
        (r) =>
          r.fulfill({ status: 409, json: { error: "订单已变化，请刷新" } }),
        { times: 1 },
      );
      await click(a, "确认");
      await a.locator(".editor [role=alert]").waitFor();
      assert.equal(
        await a.locator(".editor[open]").getByLabel("备注").inputValue(),
        "傍晚到店 1440",
      );
    }
    await click(a, "确认");
    await a.getByText("傍晚到店 " + w, { exact: true }).waitFor();
    await close(a);
  }
  console.log("桌面与手机同单修改、冲突保留、分页通过");
  await resize(a, 1440);
  await a.route(
    "**/api/list?*",
    (r) => r.fulfill({ status: 503, json: { error: "暂不可用" } }),
    { times: 1 },
  );
  await click(a, "重置");
  await btn(a, "重试").waitFor();
  await shot(a, "retry");
  await click(a, "重试");
  await a.locator(".pager").waitFor();
  await a.evaluate(async () => {
    await Promise.all(
      ["WindIcon", "NextIcon"].map(async (f) => {
        if (!(await document.fonts.load("16px " + f)).length) throw Error(f);
      }),
    );
  });
  for (const code of ["rooms", "members", "ledger", "audit", "calendar"]) {
    await menu(code);
    await a
      .locator(code === "calendar" ? ".cell" : ".desktop-record-table tbody tr")
      .first()
      .waitFor();
    await shot(a, code);
    if (code === "rooms") {
      await click(a, "预订设置");
      await shot(a, "policy");
      await click(a, "返回");
    }
  }
  await a.locator(".cell").first().click();
  await shot(a, "special");
  await click(a, "返回");
  await resize(a, 390);
  await shot(a, "calendar-phone");
  await menu("orders");
  await click(a, "前台代订");
  await a.getByLabel("联系电话").fill("10000002933");
  await click(a, "查房");
  await btn(a, "查看房型").waitFor();
  await shot(a, "desk-book");
  await click(a, "查看房型");
  await click(a, "下一步");
  await a.getByLabel("入住人", { exact: true }).fill("周岑");
  await a.getByLabel("已核对联系电话", { exact: false }).check();
  await a.getByLabel("已阅读预订须知").check();
  await click(a, "提交预订");
  await btn(a, "登记定金").waitFor();
  await act(a, "登记定金", "模拟回单");
  await act(a, "审核通过");
  await act(a, "办理入住", "301");
  await shot(a, "checkin");
  await act(a, "办理离店", "模拟结账");
  await close(a);
  console.log("重试、本地字体、前台代订至结账通过");
  await g.goto(base);
  await btn(g, "查看房型").waitFor();
  for (const w of widths) {
    await resize(g, w);
    await shot(g, "guest-" + w);
  }
  await resize(g, 390);
  await click(g, "登录");
  await click(g, "注册会员");
  await g.getByLabel("手机号").fill("10000" + String(Date.now()).slice(-6));
  await g.getByLabel("姓名").fill("江小宁");
  await g.getByLabel("密码").fill(crypto.randomUUID());
  await click(g, "注册");
  await btn(g, "查看房型").waitFor();
  await g.getByLabel("离店日期").fill(add(today(), 2));
  await g.getByLabel("服务类型").selectOption("含早");
  await click(g, "查房");
  await click(g, "查看房型");
  await shot(g, "room");
  await click(g, "下一步");
  await g.getByLabel("已阅读预订须知").check();
  await g.evaluate(() => window.scrollTo(0, 0));
  await shot(g, "booking");
  await click(g, "提交预订");
  await btn(g, "储值支付").waitFor();
  await shot(g, "receipt");
  await act(g, "取消", "调整行程");
  await close(g);
  await g.getByText("已取消", { exact: true }).last().waitFor();
  await shot(g, "mine");
  await click(g, "会员资料");
  await click(g, "退出登录");
  await btn(g, "登录").waitFor();
  await click(a, "退出");
  await a.getByLabel("员工账号").waitFor();
  assert.deepEqual(errors, []);
  console.log(
    "顾客注册、含早连住、查单、取消、退出通过。双端宽度",
    widths.join(","),
    "无页面异常",
  );
} catch (e) {
  console.log(
    "visible errors",
    await a.locator("[role=alert]").allTextContents(),
    await g.locator("[role=alert]").allTextContents(),
    errors,
  );
  await a.screenshot({ path: out + "debug-admin.png" });
  await g.screenshot({ path: out + "debug-guest.png" });
  throw e;
} finally {
  await browser.close();
}
