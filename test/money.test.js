import test from "node:test";
import assert from "node:assert/strict";
import { add, money } from "../frontend/src/common.js";
test("跨年与闰日", () => {
  assert.equal(add("2027-12-31", 1), "2028-01-01");
  assert.equal(add("2028-02-28", 1), "2028-02-29");
});
test("金额精确到分", () => assert.equal(money(101), "¥1.01"));
