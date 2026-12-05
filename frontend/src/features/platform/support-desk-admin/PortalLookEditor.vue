<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  PortalBanner,
  portalColors,
  useUpdatePortal,
  type PortalColor,
  type SupportDesk,
} from '@/features/platform/support-desk'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'

const props = defineProps<{ supportDesk: SupportDesk }>()

const { t } = useI18n()
const save = useUpdatePortal(() => props.supportDesk.key)
const greeting = ref('')
const color = ref<PortalColor>('BLUE')

watch(
  () => props.supportDesk.portal,
  (portal) => {
    greeting.value = portal.greeting
    color.value = portal.color
  },
  { immediate: true },
)

const dirty = computed(
  () =>
    greeting.value.trim() !== props.supportDesk.portal.greeting ||
    color.value !== props.supportDesk.portal.color,
)
const preview = computed(() => ({
  ...props.supportDesk,
  portal: { greeting: greeting.value.trim(), color: color.value },
}))
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})
</script>

<template>
  <form
    class="grid max-w-5xl gap-6 lg:grid-cols-2"
    @submit.prevent="save.mutate({ greeting: greeting.trim(), color })"
  >
    <div :class="[cardClass, 'space-y-5 p-5']">
      <p class="text-sm text-slate-500 dark:text-slate-400">
        {{ t('supportDeskAdmin.portal.lead') }}
      </p>
      <div class="space-y-1.5">
        <label for="portal-greeting" class="block text-sm font-medium">
          {{ t('supportDeskAdmin.portal.greeting') }}
        </label>
        <textarea
          id="portal-greeting"
          v-model="greeting"
          rows="4"
          maxlength="1000"
          :placeholder="t('supportDeskAdmin.portal.greetingPlaceholder')"
          :class="inputClass"
        />
      </div>
      <fieldset class="space-y-2">
        <legend class="text-sm font-medium">{{ t('supportDeskAdmin.portal.color') }}</legend>
        <div class="flex flex-wrap gap-2">
          <label
            v-for="option in portalColors"
            :key="option"
            class="flex cursor-pointer items-center gap-2 rounded-lg px-3 py-1.5 text-sm ring-1 ring-slate-200 has-checked:ring-2 has-checked:ring-brand-600 dark:ring-slate-700"
          >
            <input
              v-model="color"
              type="radio"
              name="portal-color"
              :value="option"
              class="sr-only"
            />
            {{ t(`supportDeskAdmin.portal.colors.${option}`) }}
          </label>
        </div>
      </fieldset>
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
          {{ t('supportDeskAdmin.portal.saved') }}
        </span>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </div>
    <div class="space-y-2">
      <p class="text-sm font-medium">{{ t('supportDeskAdmin.portal.preview') }}</p>
      <PortalBanner :support-desk="preview" />
    </div>
  </form>
</template>
