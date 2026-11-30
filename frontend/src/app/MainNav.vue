<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '@/shared/ui/AppIcon.vue'
import type { NavGroup } from './navigation'

defineProps<{ groups: NavGroup[]; collapsed: boolean }>()

const { t } = useI18n()
const route = useRoute()
const router = useRouter()

function isActive(name: string) {
  if (route.name === name) return true
  const path = router.resolve({ name }).path
  return path !== '/' && route.path.startsWith(`${path}/`)
}
</script>

<template>
  <nav :aria-label="t('nav.main')" class="flex flex-col gap-3 text-sm">
    <div v-for="group in groups" :key="group.label">
      <p
        v-if="!collapsed"
        aria-hidden="true"
        class="px-3 pb-1 text-xs font-semibold tracking-wide text-slate-400 dark:text-slate-500"
      >
        {{ group.label }}
      </p>
      <hr v-else class="mx-3 mb-2 border-slate-200 dark:border-slate-800" />
      <ul role="group" :aria-label="group.label" class="flex flex-col gap-0.5">
        <li v-for="item in group.items" :key="item.route">
          <RouterLink
            :to="{ name: item.route }"
            :title="collapsed ? item.label : undefined"
            :aria-current="isActive(item.route) ? 'page' : undefined"
            class="relative flex items-center gap-3 rounded-lg px-3 py-1.5 whitespace-nowrap transition"
            :class="[
              isActive(item.route)
                ? 'bg-brand-50 font-semibold text-brand-700 dark:bg-brand-500/15 dark:text-brand-100'
                : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-300 dark:hover:bg-slate-800 dark:hover:text-slate-100',
              collapsed ? 'justify-center' : '',
            ]"
          >
            <AppIcon :name="item.icon" />
            <span :class="collapsed ? 'sr-only' : 'min-w-0 flex-1 truncate'">{{ item.label }}</span>
            <span
              v-if="item.badge !== undefined"
              aria-hidden="true"
              class="rounded-full bg-brand-600 px-1.5 text-xs leading-5 font-semibold text-white"
              :class="
                collapsed
                  ? 'absolute top-0.5 right-0.5 min-w-4 px-1 text-center text-[10px] leading-4'
                  : ''
              "
              >{{ item.badge }}</span
            >
          </RouterLink>
        </li>
      </ul>
    </div>
  </nav>
</template>
