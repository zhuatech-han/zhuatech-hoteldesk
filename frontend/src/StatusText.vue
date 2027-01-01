<!-- 知华科技（上海如静知华信息科技有限公司） · https://www.zhuatech.cn/ · 商业授权微信 zhuatech / zhuatech2 -->
<script setup>
defineProps({ text: { type: String, required: true } });
</script>
<template>
  <span
    class="record-status"
    :class="{
      waiting: ['待定金', '待审核'].includes(text),
      working: ['已确认', '已入住'].includes(text),
      'record-status--success': [
        '成功',
        '启用',
        '显示',
        '已离店',
        '正常',
        '已退款',
      ].includes(text),
      'record-status--error': [
        '失败',
        '拒绝',
        '待退款',
        '黑名单',
        '冻结',
        '已拒绝',
      ].includes(text),
    }"
    ><i class="record-status-dot" aria-hidden="true"></i>{{ text || "—" }}</span
  >
</template>
