<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { cardClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  portalAccesses,
  usePortalAccess,
  useSavePortalAccess,
  type PortalAccess,
} from './portal-access-api'

const props = defineProps<{ supportDeskKey: string }>()

const { t } = useI18n()
const current = usePortalAccess(() => props.supportDeskKey)
const save = useSavePortalAccess(() => props.supportDeskKey)

const access = ref<PortalAccess>('EVERYONE')
const baseline = ref<PortalAccess>('EVERYONE')

watch(
  () => current.data.value,
  (audience) => {
    if (audience === undefined) return
    access.value = audience.access
    baseline.value = audience.access
  },
  { immediate: true },
)

const dirty = computed(() => access.value !== baseline.value)
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})
</script>

<template>
  <QueryState :queries="[current]">
    <form
      :class="[cardClass, 'max-w-3xl space-y-5 p-5']"
      :aria-label="t('supportDeskAdmin.portalAccess.title')"
      @submit.prevent="save.mutate(access)"
    >
      <div>
        <h2 class="text-base font-semibold">{{ t('supportDeskAdmin.portalAccess.title') }}</h2>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('supportDeskAdmin.portalAccess.lead') }}
        </p>
      </div>
      <fieldset class="space-y-2 text-sm">
        <legend class="sr-only">{{ t('supportDeskAdmin.portalAccess.title') }}</legend>
        <label v-for="option in portalAccesses" :key="option" class="flex items-center gap-2">
          <input v-model="access" type="radio" name="portal-access" :value="option" />
          {{ t(`supportDeskAdmin.portalAccess.accesses.${option}`) }}
        </label>
      </fieldset>
      <p v-if="access === 'CONTRACTED'" class="text-sm text-slate-600 dark:text-slate-300">
        {{ t('supportDeskAdmin.portalAccess.contracts') }}
        <RouterLink to="/services" class="text-brand-600 hover:underline">
          {{ t('supportDeskAdmin.portalAccess.services') }}
        </RouterLink>
      </p>

      <div class="flex flex-wrap items-center gap-3">
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="!dirty || save.isPending.value"
        >
          {{ save.isPending.value ? t('common.saving') : t('common.save') }}
        </button>
        <span v-if="dirty" class="text-sm text-amber-700 dark:text-amber-400">
          {{ t('common.unsaved') }}
        </span>
        <span
          v-else-if="save.isSuccess.value"
          role="status"
          class="text-sm text-emerald-700 dark:text-emerald-400"
        >
          {{ t('supportDeskAdmin.portalAccess.saved') }}
        </span>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </form>
  </QueryState>
</template>
