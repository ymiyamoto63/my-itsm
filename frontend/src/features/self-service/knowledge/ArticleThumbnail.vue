<script setup lang="ts">
defineProps<{ src: string | null }>()
</script>

<template>
  <div class="aspect-video overflow-hidden bg-slate-100 dark:bg-slate-800">
    <img v-if="src !== null" :src="src" alt="" class="size-full object-cover" decoding="async" />
    <svg
      v-else
      viewBox="0 0 320 180"
      preserveAspectRatio="xMidYMid slice"
      class="size-full bg-linear-to-br from-brand-50 to-brand-100 text-brand-500 dark:from-slate-800 dark:to-slate-900 dark:text-brand-500"
      aria-hidden="true"
      data-default-thumbnail
    >
      <circle cx="292" cy="18" r="74" fill="currentColor" opacity="0.08" />
      <circle cx="24" cy="172" r="58" fill="currentColor" opacity="0.1" />
      <circle cx="252" cy="150" r="16" fill="currentColor" opacity="0.08" />
      <g transform="translate(160 94)">
        <path d="M-58 -34 Q-28 -46 -2 -32 V38 Q-28 26 -58 36 Z" fill="currentColor" opacity="0.3" />
        <path d="M58 -34 Q28 -46 2 -32 V38 Q28 26 58 36 Z" fill="currentColor" opacity="0.5" />
        <g fill="none" stroke="white" stroke-width="3.5" stroke-linecap="round" opacity="0.85">
          <path d="M-46 -18 Q-30 -24 -14 -17 M-46 -4 Q-30 -10 -14 -3 M-46 10 Q-30 4 -22 8" />
          <path d="M46 -18 Q30 -24 14 -17 M46 -4 Q30 -10 14 -3 M46 10 Q30 4 22 8" />
        </g>
      </g>
      <path
        d="M226 38 Q228 50 240 52 Q228 54 226 66 Q224 54 212 52 Q224 50 226 38 Z"
        fill="currentColor"
        opacity="0.45"
      />
      <path
        d="M96 44 Q97 50 103 51 Q97 52 96 58 Q95 52 89 51 Q95 50 96 44 Z"
        fill="currentColor"
        opacity="0.3"
      />
    </svg>
  </div>
</template>
