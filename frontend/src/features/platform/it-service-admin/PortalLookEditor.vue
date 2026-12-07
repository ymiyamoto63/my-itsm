<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  PortalBanner,
  portalColors,
  portalIcons,
  serviceColorClass,
  serviceIconName,
  useUpdatePortal,
  type PortalColor,
  type PortalIcon,
  type ItService,
} from '@/features/platform/it-service'
import { HttpError } from '@/shared/api/http'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'

const props = defineProps<{ itService: ItService }>()

const { t } = useI18n()
const save = useUpdatePortal(() => props.itService.key)
const greeting = ref('')
const color = ref<PortalColor>('BLUE')
const icon = ref<PortalIcon>('HEADSET')

watch(
  () => props.itService.portal,
  (portal) => {
    greeting.value = portal.greeting
    color.value = portal.color
    icon.value = portal.icon
  },
  { immediate: true },
)

const dirty = computed(
  () =>
    greeting.value.trim() !== props.itService.portal.greeting ||
    color.value !== props.itService.portal.color ||
    icon.value !== props.itService.portal.icon,
)
const preview = computed(() => ({
  ...props.itService,
  portal: { greeting: greeting.value.trim(), color: color.value, icon: icon.value },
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
    @submit.prevent="save.mutate({ greeting: greeting.trim(), color, icon })"
  >
    <div :class="[cardClass, 'space-y-5 p-5']">
      <p class="text-sm text-muted">
        {{ t('itServiceAdmin.portal.lead') }}
      </p>
      <div class="space-y-1.5">
        <label for="portal-greeting" class="block text-sm font-medium">
          {{ t('itServiceAdmin.portal.greeting') }}
        </label>
        <textarea
          id="portal-greeting"
          v-model="greeting"
          rows="4"
          maxlength="1000"
          :placeholder="t('itServiceAdmin.portal.greetingPlaceholder')"
          :class="inputClass"
        />
      </div>
      <fieldset class="space-y-2">
        <legend class="text-sm font-medium">{{ t('itServiceAdmin.portal.color') }}</legend>
        <div class="flex flex-wrap gap-2">
          <label
            v-for="option in portalColors"
            :key="option"
            class="flex cursor-pointer items-center gap-2 rounded-lg px-3 py-1.5 text-sm ring-1 ring-line has-checked:ring-2 has-checked:ring-primary"
          >
            <input
              v-model="color"
              type="radio"
              name="portal-color"
              :value="option"
              class="sr-only"
            />
            <span
              aria-hidden="true"
              :class="['size-3 rounded-full', serviceColorClass[option].solid]"
            />
            {{ t(`itServiceAdmin.portal.colors.${option}`) }}
          </label>
        </div>
      </fieldset>
      <fieldset class="space-y-2">
        <legend class="text-sm font-medium">{{ t('itServiceAdmin.portal.icon') }}</legend>
        <div class="flex flex-wrap gap-2">
          <label
            v-for="option in portalIcons"
            :key="option"
            class="flex cursor-pointer items-center gap-2 rounded-lg px-3 py-1.5 text-sm ring-1 ring-line has-checked:ring-2 has-checked:ring-primary"
          >
            <input v-model="icon" type="radio" name="portal-icon" :value="option" class="sr-only" />
            <AppIcon :name="serviceIconName[option]" />
            {{ t(`itServiceAdmin.portal.icons.${option}`) }}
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
        <span v-if="dirty" class="text-sm text-warning">
          {{ t('common.unsaved') }}
        </span>
        <span v-else-if="save.isSuccess.value" role="status" class="text-sm text-success">
          {{ t('itServiceAdmin.portal.saved') }}
        </span>
        <p v-if="saveError" role="alert" class="w-full text-sm text-danger">
          {{ saveError }}
        </p>
      </div>
    </div>
    <div class="space-y-2">
      <p class="text-sm font-medium">{{ t('itServiceAdmin.portal.preview') }}</p>
      <PortalBanner :it-service="preview" />
    </div>
  </form>
</template>
