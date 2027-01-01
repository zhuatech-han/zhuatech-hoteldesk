<script setup>
import { ref, computed, onMounted } from "vue";
import RecordDrawer from "./RecordDrawer.vue";
import StatusText from "./StatusText.vue";
import Editor from "./Editor.vue";
import { fields, display, date, money, today } from "./common.js";
const props = defineProps({
  api: { type: Function, required: true },
  desk: Boolean,
  manage: Boolean,
  cash: Boolean,
  code: { type: String, required: true },
});
const emit = defineEmits(["close", "changed"]);
const r = ref(),
  error = ref(""),
  op = ref(""),
  msg = ref("");
async function load() {
  error.value = "";
  r.value = null;
  try {
    r.value = await props.api(
      "detail?code=" + props.code + "&desk=" + props.desk,
    );
  } catch (e) {
    error.value = e.message;
  }
}
onMounted(load);
const actions = computed(() => {
  let x = r.value,
    a = [],
    s = x.state,
    d = props.desk;
  if (s === "待定金") {
    if (!d) a.push("储值支付");
    else if (props.cash) a.push("登记定金");
  }
  if (s === "待审核" && d) a.push("审核通过", "拒绝");
  if (s === "已确认" && d && today() >= x.arrive) {
    if (today() < x.depart) a.push("办理入住");
    a.push("爽约");
  }
  if (s === "已入住" && props.cash) a.push("办理离店");
  if (s === "待退款" && props.cash) a.push("确认退款");
  if (["待定金", "待审核", "已确认"].includes(s)) {
    if (d) a.push("修改资料");
    a.push("取消");
  }
  if (s === "已离店" && !d && !x.comment_text) a.push("点评");
  if (d && props.manage && x.comment_text) a.push("删除点评");
  return a;
});
function done() {
  msg.value = op.value + "已提交";
  op.value = "";
  emit("changed");
  load();
}
</script>
<template>
  <RecordDrawer title="预订详情" @close="$emit('close')">
    <p v-if="error" role="alert">
      {{ error }} <button @click="load">重试</button>
    </p>
    <template v-else-if="r">
      <div class="detail-context">
        {{ r.room_name }} · {{ r.qty }} 间　{{ r.arrive }} 至 {{ r.depart }}
        <StatusText :text="r.state" />
      </div>
      <div class="detail-meta">{{ r.code }}　{{ r.title }} · {{ r.phone }}</div>
      <p v-if="msg" role="status">{{ msg }}</p>
      <p v-if="r.state === '待定金'">
        请在 {{ date(r.expires) }} 前支付
        {{ money(r.deposit) }} 或联系前台登记收款
      </p>
      <div class="action-bar">
        <button
          v-for="(a, i) in actions"
          :key="a"
          :class="{ primary: i === 0 && a !== '取消' }"
          @click="op = a"
        >
          {{ a }}
        </button>
      </div>
      <h3>逐晚房费</h3>
      <div v-for="d in r.lines" :key="d.stay" class="night">
        {{ d.stay }} · {{ d.tier }}
        <span>{{ money(d.fee) }} × {{ d.qty }}</span>
      </div>
      <div class="night">
        合计 · {{ r.lines.length }} 晚<span>{{ money(r.total) }}</span>
      </div>
      <h3>预订信息</h3>
      <div class="details-grid">
        <template v-for="(name, k) in fields.orders" :key="k"
          ><div class="muted">{{ name }}</div>
          <div>{{ display(r, k) }}</div></template
        >
      </div>
      <h3>办理记录</h3>
      <div v-for="(e, i) in r.events" :key="i" class="night">
        <div>
          {{ e.operation }} · {{ e.state }}
          <small>{{ e.actor }} {{ e.note }}</small>
        </div>
        <small>{{ date(e.at_ms) }}</small>
      </div>
      <Editor
        v-if="op"
        kind="action"
        :desk="desk"
        :api="api"
        :row="{ ...r, op }"
        @close="op = ''"
        @done="done"
      />
    </template>
    <p v-else>正在加载…</p>
  </RecordDrawer>
</template>
