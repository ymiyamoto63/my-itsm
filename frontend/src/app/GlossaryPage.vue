<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass } from '@/shared/ui/classes'
import { glossaryFor } from './glossary'

const { t } = useI18n()
const query = ref('')
const groups = computed(() => glossaryFor(query.value))
import AppPage from '@/shared/ui/AppPage.vue'
</script>

<template>
  <AppPage :title="t('glossary.title')" :lead="t('glossary.lead')">
    <div class="mt-6 space-y-6">
      <input
        v-model="query"
        type="search"
        :aria-label="t('glossary.search')"
        :placeholder="t('glossary.search')"
        :class="inputClass"
      />
      <nav
        v-if="groups.length > 0 && query === ''"
        :aria-label="t('glossary.contents')"
        class="flex flex-wrap gap-2 text-sm"
      >
        <a
          v-for="group in groups"
          :key="group.id"
          :href="`#glossary-${group.id}`"
          class="rounded-full border border-slate-200 px-3 py-1 text-slate-600 hover:border-brand-500 hover:text-brand-600 dark:border-slate-700 dark:text-slate-300"
          >{{ group.label }}</a
        >
      </nav>
      <p v-if="groups.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
        {{ t('glossary.noMatch', { query }) }}
      </p>
      <section
        v-for="group in groups"
        :id="`glossary-${group.id}`"
        :key="group.id"
        :aria-labelledby="`glossary-${group.id}-title`"
        :class="[cardClass, 'scroll-mt-20 p-5']"
      >
        <h2 :id="`glossary-${group.id}-title`" class="font-semibold">{{ group.label }}</h2>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ group.lead }}</p>
        <dl class="mt-4 divide-y divide-slate-100 dark:divide-slate-800">
          <div
            v-for="entry in group.terms"
            :key="entry.term"
            class="grid gap-1 py-3 sm:grid-cols-[12rem_1fr] sm:gap-4"
          >
            <dt class="text-sm font-semibold">
              {{ entry.term }}
              <span
                v-if="entry.aliases.length > 0"
                class="block text-xs font-normal text-slate-500 dark:text-slate-400"
                >{{ t('glossary.alsoCalled', { names: entry.aliases.join('、') }) }}</span
              >
            </dt>
            <dd class="text-sm text-slate-600 dark:text-slate-300">{{ entry.definition }}</dd>
          </div>
        </dl>
      </section>
    </div>
  </AppPage>
</template>
