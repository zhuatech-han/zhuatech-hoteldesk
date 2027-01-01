<script setup>
import { ref, computed, onMounted } from "vue";
import StatusText from "./StatusText.vue";
import Editor from "./Editor.vue";
import Detail from "./Detail.vue";
import Booking from "./Booking.vue";
import RecordDrawer from "./RecordDrawer.vue";
import { fields, display, money, today, phases, add, costs } from "./common.js";
const props = defineProps({
  kind: { type: String, required: true },
  api: { type: Function, required: true },
  manage: Boolean,
  cash: Boolean,
});
const k = props.kind,
  mine = k === "mine",
  orders = mine || k === "orders",
  calendar = k === "calendar";
const data = ref({ rows: [] }),
  busy = ref(false),
  error = ref(""),
  msg = ref(""),
  keyword = ref(""),
  status = ref(""),
  date = ref(calendar || k === "ledger" ? today() : ""),
  current = ref(null),
  editor = ref(null),
  code = ref(""),
  book = ref(false);
const columns = orders
  ? ["room_name", "arrive", "depart", "total", "deposit", "channel"]
  : {
      rooms: ["capacity", "weekday_fee", "weekend_fee", "breakfast"],
      members: ["phone", "discount", "balance", "points", "missed"],
      ledger: ["at_ms", "code", "tender", "amount", "credits", "actor"],
    }[k];
const labels = fields[orders ? "orders" : k],
  options = orders ? phases : k === "members" ? ["正常", "冻结", "黑名单"] : [];
const rows = computed(() => data.value.rows || []);
let query = {},
  token = 0;
async function load(page = 1, apply = false) {
  const id = ++token;
  if (apply)
    query = { keyword: keyword.value, status: status.value, date: date.value };
  query.page = page;
  busy.value = true;
  error.value = "";
  try {
    const path = calendar
      ? "rates?desk=true&calendar=true&arrive=" +
        query.date +
        "&depart=" +
        add(query.date, 7)
      : "list?" + new URLSearchParams({ kind: k, ...query });
    const result = await props.api(path);
    if (id === token) data.value = result;
  } catch (e) {
    if (id === token) error.value = e.message;
  } finally {
    if (id === token) busy.value = false;
  }
}
function search(reset = false) {
  msg.value = "";
  if (reset) {
    keyword.value = status.value = "";
    date.value = calendar || k === "ledger" ? today() : "";
  }
  load(1, true);
}
function refresh() {
  return load(data.value.page || 1);
}
function view(r) {
  if (orders) code.value = r.code;
  else current.value = r;
}
function edit(row = {}, kind = k) {
  if (orders) {
    book.value = true;
    return;
  }
  editor.value = { row, kind };
}
function done() {
  editor.value = current.value = null;
  msg.value = "已保存";
  refresh();
}
function name(r) {
  return r.title || r.operation;
}
function state(r) {
  return k === "rooms" ? display(r, "active") : r.state;
}
function exportOrders() {
  const keys = [
    "code",
    "state",
    "title",
    "phone",
    ...columns,
    "qty",
    "persons",
    "service",
    "arrival",
    "creator",
  ];
  const lines = [
    keys.map((key) => labels[key] || "状态"),
    ...rows.value.map((r) => keys.map((key) => String(display(r, key)))),
  ];
  const a = document.createElement("a");
  a.href = URL.createObjectURL(
    new Blob(
      [
        "\ufeff" +
          lines
            .map((line) =>
              line
                .map(
                  (x) =>
                    '"' +
                    x.replace(/^[\s=+@-]/, "'$&").replaceAll('"', '""') +
                    '"',
                )
                .join(","),
            )
            .join("\r\n"),
      ],
      { type: "text/csv" },
    ),
  );
  a.download = "HotelDesk-" + data.value.page + ".csv";
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
}
onMounted(() => search());
defineExpose({ refresh, edit });
</script>
<template>
  <form class="filters" @submit.prevent="search()">
    <input
      v-if="!calendar"
      type="search"
      v-model="keyword"
      @keydown.enter.prevent="search()"
      aria-label="关键词"
      :placeholder="
        orders
          ? '入住人、电话、房型或单号'
          : k === 'members'
            ? '姓名或手机号'
            : k === 'rooms'
              ? '名称或介绍'
              : '业务、编号或经办人'
      "
    />
    <select v-if="options.length" v-model="status" aria-label="状态">
      <option value="">全部状态</option>
      <option v-for="v in options" :key="v">{{ v }}</option>
    </select>
    <label v-if="orders || calendar || k === 'ledger'" class="date-filter"
      >{{ orders ? "入住日" : calendar ? "起始日" : "营业日"
      }}<input
        v-model="date"
        type="date"
        :required="!orders"
        :min="calendar ? today() : undefined"
    /></label>
    <button class="primary" :disabled="busy">查询</button
    ><button type="button" @click="search(true)">重置</button>
    <button
      type="button"
      v-if="k === 'rooms' && data.policy"
      @click="edit(data.policy, 'policy')"
    >
      预订设置
    </button>
    <button
      type="button"
      v-if="k === 'orders' && rows.length && !error"
      :disabled="busy"
      @click="exportOrders"
    >
      导出本页 CSV
    </button>
  </form>
  <p v-if="msg" role="status">{{ msg }}</p>
  <div class="results">
    <p v-if="error" role="alert">
      {{ error }} <button @click="refresh">重试</button>
    </p>
    <template v-else-if="calendar"
      ><div class="scroll">
        <table class="calendar">
          <thead>
            <tr>
              <th>房型 / 余房</th>
              <th v-for="d in data.rooms?.[0]?.rates" :key="d.stay">
                {{ d.stay.slice(5) }} 周{{
                  "日一二三四五六"[new Date(d.stay).getUTCDay()]
                }}
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="room in data.rooms" :key="room.id">
              <td>{{ room.title }}</td>
              <td
                v-for="d in room.rates"
                :key="d.stay"
                :class="{ full: !d.left }"
              >
                <button
                  class="cell"
                  :disabled="!manage"
                  @click="
                    edit(
                      {
                        ...d,
                        id: room.id,
                        room: room.title,
                        rev: d.rev || 0,
                        capacity: d.capacity ?? '',
                        fee: d.fee ?? '',
                      },
                      'special',
                    )
                  "
                >
                  {{
                    d.closed
                      ? "停订"
                      : d.left
                        ? "余 " + d.left + " / " + d.limit
                        : "满房"
                  }}<small>已订 {{ d.used }} 间</small
                  ><small>{{ d.tier }} {{ money(d.base) }}</small>
                </button>
              </td>
            </tr>
          </tbody>
        </table>
      </div></template
    >
    <template v-else>
      <div v-if="data.summary" class="bar">
        收定金 {{ money(data.summary.collected) }}　退定金
        {{ money(data.summary.refunded) }}　尾款 {{ money(data.summary.settled)
        }}<span v-for="c in data.clerks" :key="c.creator"
          >{{ c.creator }} 代订 {{ c.orders_count }} 单 /
          {{ c.rooms_count }} 间</span
        >
      </div>
      <div class="desktop-record-table">
        <table>
          <thead>
            <tr>
              <th>{{ orders ? "入住人 / 单号" : labels.title || "业务" }}</th>
              <th v-if="k !== 'ledger'">状态</th>
              <th
                v-for="f in columns"
                :key="f"
                :class="{ price: costs.includes(f) }"
              >
                {{ labels[f] }}
              </th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in rows" :key="r.id">
              <td>
                <button class="link name" @click="view(r)">{{ name(r) }}</button
                ><small class="code-line">{{ r.code || r.id }}</small>
              </td>
              <td v-if="k !== 'ledger'"><StatusText :text="state(r)" /></td>
              <td
                v-for="f in columns"
                :key="f"
                :class="{ price: costs.includes(f) }"
              >
                {{ display(r, f)
                }}<small v-if="f === 'room_name'" class="code-line"
                  >{{ r.service }} · {{ r.qty }} 间</small
                >
              </td>
              <td>
                <div class="row-actions">
                  <button class="link" @click="view(r)">查看</button
                  ><button
                    v-if="['rooms', 'members'].includes(k)"
                    class="link"
                    @click="edit(r)"
                  >
                    编辑
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div class="mobile-record-list">
        <article v-for="r in rows" :key="r.id">
          <div class="mobile-record-heading">
            <button class="link name" @click="view(r)">{{ name(r) }}</button
            ><StatusText v-if="k !== 'ledger'" :text="state(r)" />
          </div>
          <small>{{ r.code || r.id }}</small>
          <p v-if="orders">
            {{ r.room_name }} · {{ r.qty }} 间 · {{ r.service }} ·
            {{ r.channel }}
          </p>
          <div class="facts">
            <span
              v-for="f in orders
                ? ['arrive', 'depart', 'total', 'deposit']
                : columns"
              :key="f"
              >{{ labels[f] }} {{ display(r, f) }}</span
            >
          </div>
          <div class="row-actions">
            <button class="link" @click="view(r)">查看</button
            ><button
              v-if="['rooms', 'members'].includes(k)"
              class="link"
              @click="edit(r)"
            >
              编辑
            </button>
          </div>
        </article>
      </div>
      <p v-if="!busy && !rows.length" class="empty">
        暂无记录
        <button
          v-if="keyword || status || date"
          class="link"
          @click="search(true)"
        >
          重置条件
        </button>
      </p>
      <div v-if="data.total" class="pager">
        共 {{ data.total }} 条<button
          :disabled="busy || data.page === 1"
          @click="load(data.page - 1)"
        >
          上一页</button
        >{{ data.page }} / {{ Math.ceil(data.total / 10)
        }}<button
          :disabled="busy || data.page * 10 >= data.total"
          @click="load(data.page + 1)"
        >
          下一页
        </button>
      </div>
    </template>
    <p v-if="busy" role="status" class="loading">正在加载…</p>
  </div>
  <Detail
    v-if="code"
    :code="code"
    :desk="!mine"
    :api="api"
    :cash="cash"
    :manage="manage"
    @close="code = ''"
    @changed="refresh"
  />
  <RecordDrawer v-if="current" :title="name(current)" @close="current = null"
    ><div class="action-bar">
      <button class="primary" v-if="k !== 'ledger'" @click="edit(current)">
        编辑</button
      ><button
        v-if="cash && k === 'members'"
        @click="edit({ ...current, points: 0 }, 'credit')"
      >
        储值与积分
      </button>
    </div>
    <div class="details-grid">
      <template v-for="(label, f) in labels" :key="f"
        ><div class="muted">{{ label }}</div>
        <div>{{ display(current, f) }}</div></template
      >
    </div></RecordDrawer
  >
  <Editor
    v-if="editor"
    :api="api"
    v-bind="editor"
    desk
    @done="done"
    @close="editor = null"
  />
  <RecordDrawer v-if="book" title="前台代订" @close="book = false"
    ><Booking
      :api="api"
      desk
      @done="
        book = false;
        code = $event;
        refresh();
      "
  /></RecordDrawer>
</template>
