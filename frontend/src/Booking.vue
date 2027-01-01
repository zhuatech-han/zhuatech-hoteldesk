<script setup>
import { computed, ref, onMounted } from "vue";
import { today, add, money } from "./common.js";
import RoomArt from "./RoomArt.vue";
const props = defineProps({
  api: { type: Function, required: true },
  desk: Boolean,
  member: { type: Object, default: () => ({}) },
});
const emit = defineEmits(["done", "login"]);
const form = ref({
  arrive: today(),
  depart: add(today(), 1),
  title: props.member.title || "",
  phone: props.member.phone || "",
  service: "不含早",
  qty: 1,
  persons: 1,
  arrival: "18:00",
  memo: "",
  extra: "",
  read: false,
  verified: false,
});
const room = ref(),
  result = ref(),
  busy = ref(false),
  error = ref(""),
  step = ref(0),
  requestId = ref("");
const meal = computed(() => (form.value.service === "含早" ? "meal" : "plain"));
const p = computed(() => result.value?.policy);
const left = (r) => Math.min(...r.rates.map((d) => d.left));
const sum = (r) => r.rates.reduce((s, d) => s + d[meal.value], 0);
const total = computed(() => sum(room.value) * form.value.qty);
const deposit = computed(() =>
  p.value.mode_name === "免收"
    ? 0
    : p.value.mode_name === "全额"
      ? total.value
      : Math.min(p.value.fixed_fee, total.value),
);
function reset() {
  result.value = room.value = null;
  step.value = 0;
  error.value = "";
}
async function search() {
  if (busy.value) return;
  reset();
  busy.value = true;
  try {
    const { arrive, depart, phone } = form.value;
    result.value = await props.api(
      "rates?" +
        new URLSearchParams({ arrive, depart, desk: props.desk, phone }),
    );
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
function choose(r) {
  room.value = r;
  step.value = 1;
  form.value.read = false;
  form.value.verified = false;
  form.value.qty = 1;
  form.value.persons = 1;
  requestId.value = crypto.randomUUID();
}
async function submit() {
  if (busy.value) return;
  error.value = "";
  busy.value = true;
  try {
    const data = await props.api("book", {
      ...form.value,
      desk: props.desk,
      room_id: room.value.id,
      total: total.value,
      deposit: deposit.value,
      policy_rev: p.value.rev,
      request_id: requestId.value,
    });
    emit("done", data.code);
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
onMounted(() => {
  if (!props.desk) search();
});
</script>
<template>
  <div class="booking">
    <form v-if="!step" class="dates" @submit.prevent="search">
      <label v-if="desk"
        >联系电话<input
          required
          v-model.trim="form.phone"
          pattern="1[0-9]{10}"
          maxlength="11"
          inputmode="tel"
          :disabled="busy"
          @input="reset"
      /></label>
      <label
        >入住日期<input
          v-model="form.arrive"
          type="date"
          :min="today()"
          required
          :disabled="busy"
          @change="
            reset();
            if (form.arrive && form.depart <= form.arrive)
              form.depart = add(form.arrive, 1);
          "
      /></label>
      <label
        >离店日期<input
          v-model="form.depart"
          type="date"
          :min="form.arrive ? add(form.arrive, 1) : today()"
          required
          :disabled="busy"
          @change="reset"
      /></label>
      <label
        >服务类型<select v-model="form.service">
          <option>不含早</option>
          <option>含早</option>
        </select></label
      >
      <button class="primary" :disabled="busy">查房</button>
    </form>
    <p v-if="busy" role="status">正在处理…</p>
    <template v-if="result && !step"
      ><div class="summary">
        {{ result.rooms[0]?.rates.length || 0 }} 晚 · 每间合计<span
          v-if="result.discount !== 100"
        >
          · 会员价 {{ result.discount }}%</span
        >
      </div>
      <article v-for="r in result.rooms" :key="r.id" class="room-line">
        <RoomArt :art="r.art" />
        <div>
          <h2>{{ r.title }}</h2>
          <p>{{ r.intro }}</p>
          <small
            >每间可住 {{ r.beds }} 人　{{
              left(r) ? "余 " + left(r) + " 间" : "不可订"
            }}</small
          >
        </div>
        <div class="quote">
          <strong>{{ money(sum(r)) }}</strong
          ><button :disabled="!left(r)" @click="choose(r)">查看房型</button>
        </div>
      </article>
      <p v-if="!result.rooms.length" class="empty">暂无在售房型</p></template
    >
    <template v-if="step"
      ><div class="summary">
        <button
          class="link"
          @click="
            step--;
            error = '';
          "
          :disabled="busy"
        >
          返回</button
        >　{{ form.arrive }} 至 {{ form.depart }} · {{ room.rates.length }} 晚
      </div>
      <h2>{{ room.title }} · {{ form.service }}</h2>
      <template v-if="step === 1">
        <RoomArt class="room-cover" :art="room.art" />
        <p>{{ room.intro }} · 每间可住 {{ room.beds }} 人</p>
        <h3>预订须知</h3>
        <p>{{ p.notice }}</p>
        <p>
          定金{{
            p.mode_name === "免收"
              ? "免收"
              : "须在 " +
                p.ttl +
                " 分钟内支付，支付后 " +
                p.refund_minutes +
                " 分钟内可自助取消"
          }}。
        </p>
        <h3>住客点评 · {{ room.likes }} 次点赞</h3>
        <p v-if="!room.reviews.length">暂无点评</p>
        <p v-for="(c, i) in room.reviews" :key="i">{{ c.comment_text }}</p>
        <button
          class="primary"
          @click="desk || member.id ? (step = 2) : $emit('login')"
        >
          {{ desk || member.id ? "下一步" : "登录后预订" }}
        </button>
      </template>
      <form v-else @submit.prevent="submit">
        <div v-for="d in room.rates" :key="d.stay" class="night">
          {{ d.stay }} · {{ d.tier }} · 余 {{ d.left }} 间
          <span>{{ money(d[meal]) }}</span>
        </div>
        <div class="book-fields">
          <label
            >预订间数<input
              type="number"
              v-model.number="form.qty"
              min="1"
              :max="Math.min(20, left(room))"
              required
          /></label>
          <label
            >入住人数<input
              type="number"
              v-model.number="form.persons"
              :min="form.qty || 1"
              :max="form.qty * room.beds"
              required
          /></label>
          <label
            >入住人<input required maxlength="32" v-model.trim="form.title"
          /></label>
          <label>联系电话<input readonly :value="form.phone" /></label>
          <label
            >预计到店<input type="time" v-model="form.arrival" required
          /></label>
          <label v-if="p.extra"
            >{{ p.extra }}<input v-model.trim="form.extra" maxlength="80"
          /></label>
          <label>备注<input v-model.trim="form.memo" maxlength="200" /></label>
        </div>
        <label v-if="desk"
          ><input
            type="checkbox"
            required
            v-model="form.verified"
          />已核对联系电话与归属，匹配的会员可查本单</label
        ><label
          ><input
            required
            type="checkbox"
            v-model="form.read"
          />已阅读预订须知</label
        >
        <div class="night">
          <div>房费 {{ money(total) }}　定金 {{ money(deposit) }}</div>
          <button class="primary" :disabled="busy">提交预订</button>
        </div>
      </form>
    </template>
    <p v-if="error" role="alert">
      {{ error }} <button v-if="!step" @click="search">重试</button>
    </p>
  </div>
</template>
