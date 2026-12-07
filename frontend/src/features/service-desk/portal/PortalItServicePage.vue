<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { AnnouncementBanner } from '@/features/self-service/announcement'
import { PublishedArticles } from '@/features/self-service/knowledge'
import { PortalBanner, useItService, useRequestTypes } from '@/features/platform/it-service'
import { cardClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { activeGroup, groupRequestTypes } from './request-type-groups'
import AppPage from '@/shared/ui/AppPage.vue'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const itService = useItService(() => props.itServiceKey)
const requestTypes = useRequestTypes(() => props.itServiceKey)
const groups = computed(() => groupRequestTypes(requestTypes.data.value ?? []))
const grouped = computed(() => groups.value.some((group) => group.name !== ''))
const chosen = ref<string | null>(null)
const active = computed(() => activeGroup(groups.value, chosen.value))
const shown = computed(() =>
  groups.value.filter((group) => active.value === null || group.name === active.value),
)

function groupName(name: string) {
  return name === '' ? t('portal.otherRequestTypes') : name
}

function chipClass(pressed: boolean) {
  return [
    'rounded-full border px-3 py-1 text-sm transition',
    pressed
      ? 'border-brand-600 bg-brand-600 text-white'
      : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800',
  ]
}
</script>

<template>
  <AppPage width="narrow" :back="{ to: { name: 'home' }, label: t('portal.helpCenter') }">
    <QueryState :queries="[itService, requestTypes]" :not-found="t('portal.itServiceNotFound')">
      <template v-if="itService.data.value">
        <PortalBanner :it-service="itService.data.value" class="mt-3" />
        <AnnouncementBanner :it-service-key="itServiceKey" class="mt-4" />

        <h2 class="mt-8 text-sm font-semibold text-slate-500 dark:text-slate-400">
          {{ t('portal.pickRequestType') }}
        </h2>
        <EmptyState v-if="groups.length === 0" class="mt-3" :message="t('portal.noRequestTypes')" />
        <template v-else>
          <div
            v-if="grouped"
            role="group"
            :aria-label="t('portal.groupFilter')"
            class="mt-3 flex flex-wrap gap-2"
          >
            <button
              type="button"
              :class="chipClass(active === null)"
              :aria-pressed="active === null"
              @click="chosen = null"
            >
              {{ t('portal.allGroups') }}
            </button>
            <button
              v-for="group in groups"
              :key="group.name"
              type="button"
              :class="chipClass(active === group.name)"
              :aria-pressed="active === group.name"
              @click="chosen = group.name"
            >
              {{ groupName(group.name) }}
            </button>
          </div>
          <section
            v-for="group in shown"
            :key="group.name"
            class="mt-4"
            :aria-label="grouped ? groupName(group.name) : undefined"
          >
            <h3 v-if="grouped" class="mb-2 text-sm font-semibold">{{ groupName(group.name) }}</h3>
            <ul :class="[cardClass, 'divide-y divide-slate-200 dark:divide-slate-800']">
              <li v-for="type in group.types" :key="type.id">
                <RouterLink
                  :to="{
                    name: 'portal-new-request',
                    params: { itServiceKey, requestTypeId: type.id },
                  }"
                  class="group flex items-center gap-4 px-5 py-4 transition first:rounded-t-2xl last:rounded-b-2xl hover:bg-slate-50 dark:hover:bg-slate-800/50"
                >
                  <span class="min-w-0 flex-1">
                    <span class="block font-medium">{{ type.name }}</span>
                    <span class="block text-sm text-slate-500 dark:text-slate-400">
                      {{ type.description }}
                    </span>
                  </span>
                  <span
                    class="text-slate-400 transition group-hover:translate-x-0.5 group-hover:text-brand-600"
                    aria-hidden="true"
                    >→</span
                  >
                </RouterLink>
              </li>
            </ul>
          </section>
        </template>

        <PublishedArticles :it-service-key="itServiceKey" class="mt-10" />
      </template>
    </QueryState>
  </AppPage>
</template>
