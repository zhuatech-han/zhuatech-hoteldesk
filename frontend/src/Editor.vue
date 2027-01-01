<script setup>
import { ref, onMounted } from "vue";
import { fields, costs, money } from "./common.js";
const props = defineProps({
  kind: { type: String, required: true },
  row: { type: Object, required: true },
  api: { type: Function, required: true },
  desk: Boolean,
});
const emit = defineEmits(["done", "close"]);
const { kind: k, row: r } = props;
const dialog = ref(),
  pending = ref(false),
  error = ref("");
const defaults = {
  id: 0,
  rev: 0,
  active: 1,
  art: 1,
  capacity: 1,
  beds: 2,
  breakfast: 0,
  discount: 100,
  state: "正常",
  cash: 0,
  points: 0,
  credits: 0,
  ...r,
};
const values = ref({ ...defaults });
const choices = {
  active: ["停售", "在售"],
  online: ["仅前台", "开放"],
  mode_name: ["固定", "全额", "免收"],
  art: ["大床", "双床", "套房"],
  state: ["正常", "冻结", "黑名单"],
};
const numeric = [
  "capacity",
  "beds",
  "discount",
  "points",
  "credits",
  "ttl",
  "refund_minutes",
  "day_max",
  "week_max",
];
const action = k === "action";
const labels = action
  ? r.op === "修改资料"
    ? { title: "入住人", arrival: "预计到店", memo: "备注" }
    : r.op === "储值支付"
      ? { credits: "抵扣积分（1 分抵 1 分钱）" }
      : r.op === "审核通过" || r.op === "删除点评"
        ? {}
        : {
            note:
              {
                办理入住: "房号",
                登记定金: "收款凭据",
                办理离店: "结账凭据",
                确认退款: "退款凭据",
                点评: "住宿体验",
              }[r.op] || "原因",
          }
  : { ...fields[k] };
if (k === "members") {
  for (let key of ["balance", "points", "missed"]) delete labels[key];
  labels.password = r.id ? "重置密码（留空不改）" : "会员密码";
}
for (const key of Object.keys(labels))
  if (costs.includes(key) && r[key] != null) values.value[key] = r[key] / 100;
const title = action
  ? r.op
  : {
      rooms: "房型房价",
      members: "会员资料",
      policy: "预订设置",
      special: "调整房态",
      credit: "储值与积分",
    }[k];
const hint = action
  ? {
      登记定金: "线下实收 " + money(r.deposit),
      办理离店: "结清余款 " + money(r.total - r.deposit) + " 并释放剩余房晚",
      确认退款: "已在线下实退 " + money(r.deposit),
      储值支付: "扣除定金 " + money(r.deposit) + "，积分不足时请减少抵扣",
      取消: "取消后立即释放房量，已付定金全退",
      拒绝: "拒绝后释放房量，已付定金全退",
      爽约: "记入爽约统计并释放房量，已付定金全退",
      删除点评: "公开房型页将移除此条点评",
    }[r.op]
  : "";
function inputType(key) {
  return costs.includes(key) || numeric.includes(key)
    ? "number"
    : ["opening", "closing", "arrival"].includes(key)
      ? "time"
      : key === "password"
        ? "password"
        : "text";
}
async function submit() {
  if (pending.value) return;
  pending.value = true;
  error.value = "";
  const data = {
    id: defaults.id,
    rev: defaults.rev,
    kind: k,
    code: r.code,
    op: r.op,
    desk: props.desk,
    stay: r.stay,
    liked: !!values.value.liked,
  };
  for (const key of Object.keys(labels)) {
    let v = values.value[key];
    if (v === "" || v == null) v = k === "special" ? null : "";
    else if (costs.includes(key)) v = Math.round(Number(v) * 100);
    data[key] = v;
  }
  try {
    await props.api(action ? "action" : "save", data);
    emit("done");
  } catch (e) {
    error.value = e.message;
  } finally {
    pending.value = false;
  }
}
onMounted(() => dialog.value.showModal());
</script>
<template>
  <dialog
    ref="dialog"
    class="editor"
    @cancel.prevent="!pending && $emit('close')"
  >
    <form @submit.prevent="submit">
      <h2>{{ title }}</h2>
      <div class="editor-body">
        <p v-if="action">{{ r.room_name }}　{{ r.code }}</p>
        <p v-if="hint">{{ hint }}</p>
        <p v-if="k === 'special'">
          {{ r.room }}　{{ r.stay }}　已订 {{ r.used }} 间，留空沿用房型默认值
        </p>
        <p v-if="k === 'credit'">{{ r.title }}　{{ r.phone }}</p>
        <label v-for="(name, key) in labels" :key="key"
          ><span>{{ name }}{{ costs.includes(key) ? "（元）" : "" }}</span>
          <select v-if="choices[key]" v-model="values[key]">
            <option
              v-for="(v, i) in choices[key]"
              :key="v"
              :value="
                ['online', 'active'].includes(key)
                  ? i
                  : key === 'art'
                    ? i + 1
                    : v
              "
            >
              {{ v }}
            </option>
          </select>
          <input
            v-else
            v-model="values[key]"
            :type="inputType(key)"
            :step="
              inputType(key) === 'time' ? 60 : costs.includes(key) ? 0.01 : 1
            "
            :min="key === 'discount' ? 1 : 0"
            :max="key === 'discount' ? 100 : undefined"
            :placeholder="
              key === 'password'
                ? '至少 10 位'
                : key === 'closed'
                  ? '如 67 表示周六、周日'
                  : undefined
            "
            :readonly="key === 'phone' && !!r.id"
            :maxlength="
              {
                title: k === 'rooms' ? 40 : 32,
                notice: 300,
                phone: 11,
                closed: 7,
                extra: 24,
              }[key] || 200
            "
            :required="
              k !== 'special' &&
              !['closed', 'extra', 'memo'].includes(key) &&
              !(key === 'password' && r.id)
            "
            autocomplete="off"
        /></label>
        <label v-if="r.op === '点评'"
          ><input v-model="values.liked" type="checkbox" />点赞</label
        >
      </div>
      <div class="bar">
        <span v-if="error" role="alert">{{ error }}</span
        ><button class="primary" :disabled="pending">
          {{ action ? "确认" : "保存" }}</button
        ><button type="button" :disabled="pending" @click="$emit('close')">
          返回
        </button>
      </div>
    </form>
  </dialog>
</template>
