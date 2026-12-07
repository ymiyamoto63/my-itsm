<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useAssistantPanel } from '@/features/platform/assistant'
import { useCurrentUser } from '@/features/platform/auth'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { cardClass, inputClass } from '@/shared/ui/classes'
import { everywhereManual, manualFor } from './manual'

const { t } = useI18n()
const { data: user } = useCurrentUser()
const query = ref('')

const groups = computed(() => (user.value ? manualFor(user.value.role, query.value) : []))
const everywhere = computed(() => everywhereManual(query.value))
const { setOpen: openAssistant } = useAssistantPanel()
import AppPage from '@/shared/ui/AppPage.vue'
</script>

<template>
  <AppPage :title="t('manual.title')" :lead="t('manual.lead')">
    <div class="mt-6 space-y-6">
      <input
        v-model="query"
        type="search"
        :aria-label="t('manual.search')"
        :placeholder="t('manual.search')"
        :class="inputClass"
      />
      <nav
        v-if="groups.length + everywhere.length > 0 && query === ''"
        :aria-label="t('manual.contents')"
        :class="[cardClass, 'p-4']"
      >
        <ul class="grid gap-x-6 gap-y-3 text-sm sm:grid-cols-2">
          <li v-if="everywhere.length > 0">
            <p class="text-xs font-semibold text-slate-500 dark:text-slate-400">
              {{ t('manual.everywhereLabel') }}
            </p>
            <ul class="mt-1 flex flex-wrap gap-x-3 gap-y-1">
              <li v-for="item in everywhere" :key="item.feature">
                <a :href="`#manual-${item.feature}`" class="text-brand-600 hover:underline">{{
                  item.label
                }}</a>
              </li>
            </ul>
          </li>
          <li v-for="group in groups" :key="group.label">
            <p class="text-xs font-semibold text-slate-500 dark:text-slate-400">
              {{ group.label }}
            </p>
            <ul class="mt-1 flex flex-wrap gap-x-3 gap-y-1">
              <li v-for="item in group.items" :key="item.route">
                <a :href="`#manual-${item.route}`" class="text-brand-600 hover:underline">{{
                  item.label
                }}</a>
              </li>
            </ul>
          </li>
        </ul>
      </nav>
      <p
        v-if="groups.length + everywhere.length === 0"
        class="text-sm text-slate-500 dark:text-slate-400"
      >
        {{ t('manual.noMatch', { query }) }}
      </p>
      <section
        v-if="everywhere.length > 0"
        :aria-label="t('manual.everywhereLabel')"
        class="space-y-3"
      >
        <h2 class="text-sm font-semibold tracking-wide text-slate-500 dark:text-slate-400">
          {{ t('manual.everywhereLabel') }}
        </h2>
        <article
          v-for="item in everywhere"
          :id="`manual-${item.feature}`"
          :key="item.feature"
          :aria-labelledby="`manual-${item.feature}-title`"
          :class="[cardClass, 'scroll-mt-20 space-y-3 p-5']"
        >
          <div class="flex flex-wrap items-center justify-between gap-2">
            <h3 :id="`manual-${item.feature}-title`" class="flex items-center gap-2 font-semibold">
              <AppIcon :name="item.icon" />
              {{ item.label }}
            </h3>
            <button
              type="button"
              class="text-sm text-brand-600 hover:underline"
              :aria-label="`${item.label}: ${t('manual.open')}`"
              @click="openAssistant(true)"
            >
              {{ t('manual.open') }}
            </button>
          </div>
          <p class="text-sm">{{ item.summary }}</p>
          <ol class="list-decimal space-y-1 pl-5 text-sm text-slate-600 dark:text-slate-300">
            <li v-for="step in item.steps" :key="step">{{ step }}</li>
          </ol>
        </article>
      </section>
      <section
        v-for="group in groups"
        :key="group.label"
        :aria-label="group.label"
        class="space-y-3"
      >
        <h2 class="text-sm font-semibold tracking-wide text-slate-500 dark:text-slate-400">
          {{ group.label }}
        </h2>
        <article
          v-for="item in group.items"
          :id="`manual-${item.route}`"
          :key="item.route"
          :aria-labelledby="`manual-${item.route}-title`"
          :class="[cardClass, 'scroll-mt-20 space-y-3 p-5']"
        >
          <div class="flex flex-wrap items-center justify-between gap-2">
            <h3 :id="`manual-${item.route}-title`" class="flex items-center gap-2 font-semibold">
              <AppIcon :name="item.icon" />
              {{ item.label }}
            </h3>
            <RouterLink
              :to="{ name: item.route }"
              class="text-sm text-brand-600 hover:underline"
              :aria-label="`${item.label}: ${t('manual.open')}`"
            >
              {{ t('manual.open') }}
            </RouterLink>
          </div>
          <p class="text-sm">{{ item.summary }}</p>
          <ol class="list-decimal space-y-1 pl-5 text-sm text-slate-600 dark:text-slate-300">
            <li v-for="step in item.steps" :key="step">{{ step }}</li>
          </ol>
        </article>
      </section>
    </div>
  </AppPage>
</template>
