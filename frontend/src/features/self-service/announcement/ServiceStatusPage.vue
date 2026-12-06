<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass, emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { formatPeriod } from './announcement-time'
import { UPCOMING_DAYS, useServiceStatus } from './api'
import { conditionClass, toneClass } from './tone-classes'

const { t } = useI18n()
const status = useServiceStatus()
</script>

<template>
  <section class="mx-auto max-w-5xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('announcement.status.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
      {{ t('announcement.status.lead', { days: UPCOMING_DAYS }) }}
    </p>

    <QueryState :queries="[status]">
      <section
        v-if="status.data.value && status.data.value.general.length > 0"
        :aria-label="t('announcement.status.general')"
        class="mt-6 space-y-2"
      >
        <h2 class="text-sm font-semibold text-slate-600 dark:text-slate-300">
          {{ t('announcement.status.general') }}
        </h2>
        <article
          v-for="announcement in status.data.value.general"
          :key="announcement.id"
          :class="['rounded-xl border px-4 py-3', toneClass[announcement.tone]]"
        >
          <p class="text-sm font-semibold">{{ announcement.title }}</p>
          <p v-if="announcement.body" class="mt-1 text-sm whitespace-pre-line">
            {{ announcement.body }}
          </p>
        </article>
      </section>

      <section :aria-label="t('announcement.status.services')" class="mt-6 space-y-2">
        <h2 class="text-sm font-semibold text-slate-600 dark:text-slate-300">
          {{ t('announcement.status.services') }}
        </h2>
        <p v-if="status.data.value?.services.length === 0" :class="emptyStateClass">
          {{ t('announcement.status.noServices') }}
        </p>
        <ul v-else :class="[cardClass, 'divide-y divide-slate-100 dark:divide-slate-800']">
          <li
            v-for="service in status.data.value?.services"
            :key="service.itServiceKey"
            :aria-label="service.itServiceName"
            class="space-y-2 px-5 py-4"
          >
            <p class="flex flex-wrap items-center gap-2">
              <span class="font-medium break-words">{{ service.itServiceName }}</span>
              <span
                :class="[
                  'rounded-full px-2 py-0.5 text-xs font-semibold',
                  conditionClass[service.condition],
                ]"
              >
                {{ t(`announcement.status.conditions.${service.condition}`) }}
              </span>
            </p>
            <article
              v-for="announcement in service.current"
              :key="announcement.id"
              :class="['rounded-lg border px-3 py-2 text-sm', toneClass[announcement.tone]]"
            >
              <p class="font-semibold">{{ announcement.title }}</p>
              <p class="text-xs opacity-80">
                {{ formatPeriod(announcement.startsAt, announcement.endsAt) }}
              </p>
              <p v-if="announcement.body" class="mt-1 whitespace-pre-line">
                {{ announcement.body }}
              </p>
            </article>
            <div v-if="service.upcoming.length > 0">
              <p class="text-xs font-semibold text-slate-500 dark:text-slate-400">
                {{ t('announcement.status.upcoming') }}
              </p>
              <ul class="mt-1 space-y-1 text-sm">
                <li v-for="announcement in service.upcoming" :key="announcement.id">
                  <span class="text-slate-500 dark:text-slate-400">
                    {{ formatPeriod(announcement.startsAt, announcement.endsAt) }}
                  </span>
                  <span class="ml-2 text-xs">
                    {{ t(`announcement.tones.${announcement.tone}`) }}
                  </span>
                  <span class="ml-2 font-medium">{{ announcement.title }}</span>
                </li>
              </ul>
            </div>
          </li>
        </ul>
      </section>
    </QueryState>
  </section>
</template>
