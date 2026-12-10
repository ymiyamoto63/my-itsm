<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { z } from 'zod'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { readStored, writeStored } from '@/shared/ui/stored'
import { useActiveRoute } from './active-route'
import type { NavGroup } from './navigation'

defineProps<{ groups: NavGroup[]; collapsed: boolean }>()

const { t } = useI18n()
const isActive = useActiveRoute()

const foldedKey = 'nav.foldedGroups'
const folded = ref(new Set(readStored(foldedKey, z.array(z.string()), [])))

function toggle(label: string) {
  const next = new Set(folded.value)
  if (next.has(label)) next.delete(label)
  else next.add(label)
  folded.value = next
  writeStored(foldedKey, [...next])
}

function isOpen(group: NavGroup, collapsed: boolean) {
  return (
    collapsed || !folded.value.has(group.label) || group.items.some((item) => isActive(item.route))
  )
}

function titleOf(item: NavGroup['items'][number], collapsed: boolean) {
  const parts = [collapsed ? item.label : undefined, item.badgeLabel].filter(
    (part) => part !== undefined,
  )
  return parts.length === 0 ? undefined : parts.join(' / ')
}

function badgeText(count: number) {
  return count > 99 ? '99+' : String(count)
}
</script>

<template>
  <nav :aria-label="t('nav.main')" class="flex flex-col gap-3 text-sm">
    <div v-for="group in groups" :key="group.label" role="group" :aria-label="group.label">
      <button
        v-if="!collapsed"
        type="button"
        class="flex min-h-6 w-full items-center justify-between gap-1 overflow-hidden rounded px-3 pb-1 text-xs font-semibold tracking-wide text-muted hover:text-ink-soft"
        :aria-expanded="isOpen(group, collapsed)"
        @click="toggle(group.label)"
      >
        <span class="truncate whitespace-nowrap">{{ group.label }}</span>
        <AppIcon
          name="chevron-down"
          class="size-3.5! transition"
          :class="isOpen(group, collapsed) ? '' : '-rotate-90'"
        />
      </button>
      <hr v-else class="mx-3 mb-2 border-line" />
      <ul v-if="isOpen(group, collapsed)" class="flex flex-col gap-0.5">
        <li v-for="item in group.items" :key="item.route">
          <RouterLink
            :to="{ name: item.route }"
            :title="titleOf(item, collapsed)"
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
            <template v-if="item.badge !== undefined">
              <span
                aria-hidden="true"
                class="rounded-full bg-primary-solid px-1.5 text-xs leading-5 font-semibold text-on-accent"
                :class="
                  collapsed
                    ? 'absolute top-0.5 right-0.5 min-w-4 px-1 text-center text-[10px] leading-4'
                    : ''
                "
                >{{ badgeText(item.badge) }}</span
              >
            </template>
          </RouterLink>
        </li>
      </ul>
    </div>
  </nav>
</template>
