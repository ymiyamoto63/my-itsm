<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useSharingOrganizations } from '@/features/platform/project'
import { useShareRequest, type ServiceRequest } from '@/features/service-desk/request'
import { cardClass } from '@/shared/ui/classes'
import SharingChoice from './SharingChoice.vue'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const organizations = useSharingOrganizations(() => props.request.projectKey)
const share = useShareRequest(() => props.request.key)

const choices = computed(() => {
  const mine = organizations.data.value ?? []
  const current = props.request.sharedWith
  return current === null || mine.some((organization) => organization.id === current.id)
    ? mine
    : [current, ...mine]
})
const sharedWith = computed({
  get: () => props.request.sharedWith?.id ?? null,
  set: (organizationId: string | null) => {
    share.mutate(organizationId)
  },
})
</script>

<template>
  <section
    v-if="choices.length > 0"
    :class="[cardClass, 'space-y-3 p-5']"
    :aria-label="t('portal.shareWith')"
  >
    <div>
      <h2 class="text-sm font-semibold">{{ t('portal.shareWith') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('portal.sharing.lead') }}</p>
    </div>
    <SharingChoice
      v-model="sharedWith"
      name="request-sharing"
      :organizations="choices"
      :disabled="share.isPending.value"
    />
    <p v-if="share.isError.value" role="alert" class="text-sm text-red-600">
      {{ t('portal.sharing.failed') }}
    </p>
  </section>
</template>
