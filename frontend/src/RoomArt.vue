<script setup>
defineProps({ art: { type: Number, required: true } });
</script>
<template>
  <svg viewBox="0 0 240 150" aria-label="客房示意图" role="img">
    <path fill="#ebdfce" d="M0 0h240v150H0z" />
    <path fill="#cdb89d" d="M0 108h240v42H0z" />
    <path fill="#ad8f74" d="M0 109h152V58H0z" />
    <path fill="#98c6d6" d="M152 0h88v98h-88z" />
    <circle cx="208" cy="24" r="14" fill="#fff1bd" />
    <path fill="#7fa7a2" d="M152 56l24-20 24 24 16-18 24 16v40h-88z" />
    <path fill="#53878c" d="M152 82l55-17 33 8v25h-88z" />
    <path stroke="#fefcf5" stroke-width="4" d="M197 0v99M151 98h89" />
    <path fill="#f9f5eb" d="M138 0h27l-10 72 7 40h-24zM228 0h12v112h-9l4-40z" />
    <g :fill="['#6e8873', '#476a7f', '#af634b'][art - 1]">
      <path d="M0 109h205l35 41H0z" opacity=".28" />
      <path d="M25 15h82v34H25z" />
      <path fill="#f8f0e1" d="M30 43l27-20 14 13 12-6 20 13z" />
      <g
        v-for="i in art === 1 ? 1 : 2"
        :key="i"
        :transform="
          'translate(' +
          (i === 1 ? 10 : art === 2 ? 98 : 128) +
          ' 0) scale(' +
          (art === 1 ? 1.8 : art === 3 && i === 1 ? 1.4 : 1) +
          ' 1)'
        "
      >
        <path fill="#755641" d="M0 66h68v39l14 20v11H0z" />
        <path fill="#faf7ee" d="M0 96l5-19h55l8 19 14 22v10H0z" />
        <path fill="#e1d9c9" d="M0 93h68v4H0z" />
        <path d="M0 108h76l6 10v10H0z" />
      </g>
    </g>
    <path stroke="#73583f" stroke-width="3" d="M212 87v35m-10 0h20" />
    <path fill="#fff1c9" d="M202 66h18l7 23h-32z" />
  </svg>
</template>
