<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, quietButtonClass } from '@/shared/ui/classes'
import {
  MAX_SERVICES_PER_REQUEST,
  useLinkServices,
  useRequestServices,
  useServices,
  useSuggestedServices,
} from './api'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const linked = useRequestServices(() => props.requestKey)
const link = useLinkServices(() => props.requestKey)
const services = useServices()
const suggestions = useSuggestedServices(() => props.requestKey)

const linkedIds = computed(() => (linked.data.value ?? []).map((service) => service.id))
const candidates = computed(() =>
  (services.data.value ?? []).filter((service) => !linkedIds.value.includes(service.id)),
)
const suggested = computed(() =>
  (suggestions.data.value ?? []).filter((service) => !linkedIds.value.includes(service.id)),
)
const full = computed(() => linkedIds.value.length >= MAX_SERVICES_PER_REQUEST)

function add(event: Event) {
  const select = event.target as HTMLSelectElement
  const id = select.value
  select.value = ''
  if (id !== '') link.mutate([...linkedIds.value, id])
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('serviceCatalog.ofRequest.title')">
    <div>
      <h2 class="text-sm font-semibold">{{ t('serviceCatalog.ofRequest.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t('serviceCatalog.ofRequest.lead') }}
      </p>
    </div>
    <ul v-if="linked.data.value && linked.data.value.length > 0" class="flex flex-wrap gap-1.5">
      <li
        v-for="service in linked.data.value"
        :key="service.id"
        class="inline-flex max-w-full items-center gap-1 rounded-full bg-slate-100 py-0.5 pr-1 pl-2.5 text-sm dark:bg-slate-800"
      >
        <span class="truncate">{{ service.name }}</span>
        <span
          v-if="service.owners.length > 0"
          class="truncate text-xs text-slate-500 dark:text-slate-400"
        >
          {{ t('serviceCatalog.ofRequest.owner', { name: service.owners.join('、') }) }}
        </span>
        <button
          type="button"
          :class="[quietButtonClass, 'px-1.5 py-0']"
          :aria-label="t('serviceCatalog.ofRequest.remove', { name: service.name })"
          :disabled="link.isPending.value"
          @click="link.mutate(linkedIds.filter((id) => id !== service.id))"
        >
          ×
        </button>
      </li>
    </ul>
    <p v-else-if="linked.data.value" class="text-sm text-slate-500 dark:text-slate-400">
      {{ t('serviceCatalog.ofRequest.none') }}
    </p>
    <div
      v-if="!full && suggested.length > 0"
      role="group"
      :aria-label="t('serviceCatalog.ofRequest.suggested')"
      class="space-y-1"
    >
      <p class="text-xs text-slate-500 dark:text-slate-400">
        {{ t('serviceCatalog.ofRequest.suggested') }}
      </p>
      <ul class="flex flex-wrap gap-1.5">
        <li v-for="service in suggested" :key="service.id">
          <button
            type="button"
            class="rounded-full border border-dashed border-slate-300 px-2.5 py-0.5 text-sm hover:bg-slate-50 dark:border-slate-600 dark:hover:bg-slate-800"
            :disabled="link.isPending.value"
            @click="link.mutate([...linkedIds, service.id])"
          >
            + {{ t('serviceCatalog.ofRequest.addSuggested', { name: service.name }) }}
          </button>
        </li>
      </ul>
    </div>
    <select
      v-if="!full && candidates.length > 0"
      :aria-label="t('serviceCatalog.ofRequest.add')"
      :class="inputClass"
      :disabled="link.isPending.value"
      @change="add"
    >
      <option value="">{{ t('serviceCatalog.ofRequest.add') }}</option>
      <option v-for="service in candidates" :key="service.id" :value="service.id">
        {{ service.name }}
      </option>
    </select>
    <p v-if="link.error.value" role="alert" class="text-sm text-red-600">
      {{ t('serviceCatalog.ofRequest.failed') }}
    </p>
  </section>
</template>
