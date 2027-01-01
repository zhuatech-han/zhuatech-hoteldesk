<script setup>
import { ref, onMounted } from "vue";
import { request, money } from "./common.js";
import Booking from "./Booking.vue";
import Detail from "./Detail.vue";
import Desk from "./Desk.vue";
const home = ref(),
  page = ref("订房"),
  code = ref(""),
  error = ref(""),
  busy = ref(false),
  register = ref(false),
  user = ref({}),
  key = ref(0);
async function load() {
  error.value = "";
  try {
    home.value = await request("home");
  } catch (e) {
    error.value = e.message;
  }
}
async function api(path, body) {
  try {
    return await request(path, body);
  } catch (e) {
    if (e.status === 401) {
      home.value.member = {};
      page.value = "登录";
      code.value = "";
    }
    throw e;
  }
}
async function access(exit = false) {
  if (busy.value) return;
  busy.value = true;
  error.value = "";
  try {
    await request(
      "access",
      exit
        ? { op: "退出" }
        : { ...user.value, op: register.value ? "注册" : "登录" },
    );
    if (exit) {
      location.replace("/");
      return;
    }
    user.value = {};
    await load();
    page.value = "订房";
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
function done(id) {
  code.value = id;
  page.value = "我的预订";
}
onMounted(load);
</script>
<template>
  <header class="topbar">
    <a class="brand" href="/">知华科技<span>客房预订</span></a>
    <div class="spacer"></div>
    <a href="/admin.html">酒店管理</a>
  </header>
  <main class="guest-page">
    <template v-if="home">
      <h1>{{ home.hotel }}</h1>
      <nav class="bar">
        <button
          v-for="v in [
            '订房',
            '我的预订',
            home.member.id ? '会员资料' : '登录',
          ]"
          :key="v"
          :class="{ active: page === v }"
          @click="
            page = v === '我的预订' && !home.member.id ? '登录' : v;
            error = '';
            if (page === '会员资料') load();
          "
        >
          {{ v }}
        </button>
      </nav>
      <template v-if="page === '订房'"
        ><Booking
          v-if="home.online"
          :api="api"
          :member="home.member"
          @login="page = '登录'"
          @done="done"
        />
        <p v-else>在线预订已关闭，请联系前台</p></template
      >
      <form v-if="page === '登录'" class="access" @submit.prevent="access()">
        <h2>{{ register ? "会员注册" : "会员登录" }}</h2>
        <label v-if="register"
          >姓名<input v-model.trim="user.title" maxlength="32" required
        /></label>
        <label
          >手机号<input
            type="tel"
            v-model.trim="user.phone"
            pattern="1[0-9]{10}"
            maxlength="11"
            required
        /></label>
        <label
          >密码<input
            type="password"
            v-model="user.password"
            minlength="10"
            placeholder="至少 10 位"
            required
        /></label>
        <button class="primary" :disabled="busy">
          {{ register ? "注册" : "登录" }}</button
        >　<button
          type="button"
          class="link"
          @click="
            register = !register;
            error = '';
          "
        >
          {{ register ? "已有账号" : "注册会员" }}
        </button>
      </form>
      <template v-if="page === '会员资料'"
        ><h2>{{ home.member.title }} · {{ home.member.state }}</h2>
        <p>{{ home.member.phone }}</p>
        <p>
          余额 {{ money(home.member.balance) }}　积分 {{ home.member.points }}
        </p>
        <button @click="access(true)">退出登录</button></template
      >
      <Desk v-if="page === '我的预订'" :key="key" kind="mine" :api="api" />
      <Detail
        v-if="code"
        :code="code"
        :api="api"
        @close="code = ''"
        @changed="
          key++;
          load();
        "
      />
    </template>
    <p v-if="error" role="alert">
      {{ error }} <button v-if="!home" @click="load">重试</button>
    </p>
    <footer class="app-footer">
      上海如静知华信息科技有限公司 ·
      <a href="https://www.zhuatech.cn/">知华科技</a>
    </footer>
  </main>
</template>
