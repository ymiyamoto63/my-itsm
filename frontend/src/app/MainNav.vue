<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { useActiveRoute } from './active-route'
import type { NavGroup } from './navigation'

defineProps<{ groups: NavGroup[]; collapsed: boolean }>()

const { t } = useI18n()
const isActive = useActiveRoute()
</script>

<template>
  <nav :aria-label="t('nav.main')" class="flex flex-col gap-3 text-sm">
    <div v-for="group in groups" :key="group.label" role="group" :aria-label="group.label">
      <p
        v-if="!collapsed"
        aria-hidden="true"
        class="px-3 pb-1 text-xs font-semibold tracking-wide text-muted"
      >
        {{ group.label }}
      </p>
      <hr v-else class="mx-3 mb-2 border-line" />
      <ul class="flex flex-col gap-0.5">
        <li v-for="item in group.items" :key="item.route">
          <RouterLink
            :to="{ name: item.route }"
            :title="collapsed ? item.label : undefined"
            :aria-current="isActive(item.route) ? 'page' : undefined"
            class="relative flex items-center gap-3 rounded-lg px-3 py-1.5 whitespace-nowrap transition"
            :class="[
              isActive(item.route)
                ? 'bg-primary-soft font-semibold text-primary-strong before:absolute before:inset-y-1.5 before:-left-2 before:w-1 before:rounded-r-full before:bg-primary-solid'
                : 'text-secondary hover:bg-sunken hover:text-ink',
              collapsed ? 'justify-center' : '',
            ]"
          >
            <AppIcon :name="item.icon" />
            <span :class="collapsed ? 'sr-only' : 'min-w-0 flex-1 truncate'">{{ item.label }}</span>
            <span
              v-if="item.badge !== undefined"
              aria-hidden="true"
              class="rounded-full bg-primary-solid px-1.5 text-xs leading-5 font-semibold text-on-accent"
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
