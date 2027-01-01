// 知华科技 · https://www.zhuatech.cn/ · 微信 zhuatech / zhuatech2
export const money = (n) => "¥" + (n / 100).toFixed(2);
export const date = (n) =>
  new Date(n).toLocaleString("zh-CN", {
    hour12: false,
    timeZone: "Asia/Shanghai",
  });
export const phases = [
  "待定金",
  "待审核",
  "已确认",
  "已入住",
  "已离店",
  "待退款",
  "已退款",
  "已取消",
  "已拒绝",
  "已超时",
  "已爽约",
];
export async function request(path, data) {
  let r;
  try {
    r = await fetch("/api/" + path, {
      signal: AbortSignal.timeout?.(15000),
      ...(data
        ? {
            method: "POST",
            headers: { "Content-Type": "application/json", "X-Hotel": "1" },
            body: JSON.stringify(data),
          }
        : {}),
    });
  } catch {
    throw Error(data ? "未确认提交结果，请先核对记录" : "网络连接失败");
  }
  const v = await r.json().catch(() => null);
  if (!r.ok || !v)
    throw Object.assign(
      Error(
        r.status === 429 ? "请求频繁，请稍后重试" : v?.error || "服务暂不可用",
      ),
      { status: r.status },
    );
  return v;
}
export function add(day, delta) {
  return new Date(Date.parse(day) + delta * 86400000)
    .toISOString()
    .slice(0, 10);
}
export const today = () =>
  new Date(Date.now() + 28800000).toISOString().slice(0, 10);
export const fields = {
  orders: {
    code: "预订编号",
    channel: "来源",
    creator: "经办人",
    created: "下单时间",
    title: "入住人",
    phone: "联系电话",
    arrive: "入住日期",
    depart: "离店日期",
    arrival: "预计到店",
    room_name: "房型",
    service: "服务类型",
    qty: "间数",
    persons: "人数",
    memo: "备注",
    extra: "附加信息",
    discount: "计价比例（%）",
    total: "房费",
    deposit: "定金",
    tender: "收款方式",
    paid: "定金收取时间",
    expires: "付款截止",
    window_mins: "自助退款时限（分钟）",
    comment_text: "点评",
  },
  rooms: {
    title: "房型名称",
    intro: "房间介绍",
    beds: "每间可住人数",
    capacity: "每日房量",
    weekday_fee: "平日房价",
    weekend_fee: "周末房价",
    breakfast: "含早加价",
    active: "销售状态",
    art: "房间示意图",
  },
  members: {
    title: "姓名",
    phone: "手机号",
    state: "会员状态",
    discount: "计价比例（%）",
    balance: "储值余额",
    points: "积分",
    missed: "爽约次数",
  },
  ledger: {
    at_ms: "发生时间",
    operation: "业务",
    code: "关联编号",
    tender: "方式",
    amount: "金额",
    credits: "涉及积分",
    actor: "经办人",
  },
  policy: {
    hotel: "门店名",
    notice: "预订须知",
    online: "在线预订",
    opening: "开放时间",
    closing: "截止时间",
    closed: "休息日（1 至 7）",
    extra: "附加字段名",
    mode_name: "定金规则",
    fixed_fee: "固定定金",
    ttl: "待付保留（分钟）",
    refund_minutes: "自助退款时限（分钟）",
    day_max: "每日限单",
    week_max: "每周限单",
  },
  special: { capacity: "当日房量", fee: "指定日房价" },
  credit: { cash: "线下储值", points: "赠送积分", note: "凭据编号" },
};
export const costs = [
  "weekday_fee",
  "weekend_fee",
  "breakfast",
  "fixed_fee",
  "cash",
  "fee",
  "total",
  "deposit",
  "balance",
  "amount",
];
export function display(r, k) {
  if (r[k] == null || r[k] === "") return "—";
  if (costs.includes(k)) return money(r[k]);
  if (["created", "paid", "at_ms", "expires"].includes(k))
    return r[k] ? date(r[k]) : "—";
  if (k === "active") return r[k] ? "在售" : "停售";
  return r[k];
}
