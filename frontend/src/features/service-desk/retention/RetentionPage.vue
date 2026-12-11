<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCustomerCompanies } from '@/features/platform/organization'
import { formatDateTime } from '@/features/service-desk/request'
import { HttpError } from '@/shared/api/http'
import AppPage from '@/shared/ui/AppPage.vue'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { confirmAction } from '@/shared/ui/confirm'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { notify } from '@/shared/ui/toast'
import {
  previewRetention,
  useLegalHolds,
  useLiftHold,
  usePlaceHold,
  useRetention,
  useSaveRetention,
  useStopRetention,
  type LegalHold,
} from './api'

const { t } = useI18n()
const retention = useRetention()
const save = useSaveRetention()
const stop = useStopRetention()
const holds = useLegalHolds()
const companies = useCustomerCompanies()
const place = usePlaceHold()
const lift = useLiftHold()

const requestYears = ref(5)
const attachmentYears = ref(5)
const serviceFileDays = ref(90)
const endedCompanyDays = ref(90)
const companyId = ref('')
const requestKey = ref('')
const previewing = ref(false)

watch(
  () => retention.data.value?.policy,
  (policy) => {
    requestYears.value = policy?.requestYears ?? 5
    attachmentYears.value = policy?.attachmentYears ?? 5
    serviceFileDays.value = policy?.serviceFileDays ?? 90
    endedCompanyDays.value = policy?.endedCompanyDays ?? 90
  },
  { immediate: true },
)

const active = computed(() => (retention.data.value?.policy ?? null) !== null)

function messageOf(failure: Error | null, fallback: string) {
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined ? failure.detail : fallback
}

const policyError = computed(() =>
  messageOf(save.error.value ?? stop.error.value, t('retention.policy.failed')),
)
const holdError = computed(() =>
  messageOf(place.error.value ?? lift.error.value, t('retention.holds.failed')),
)

async function submit() {
  const policy = {
    requestYears: requestYears.value,
    attachmentYears: attachmentYears.value,
    serviceFileDays: serviceFileDays.value,
    endedCompanyDays: endedCompanyDays.value,
  }
  previewing.value = true
  try {
    const due = await previewRetention(policy)
    const confirmed = await confirmAction({
      message: t('retention.policy.confirm', due),
      action: active.value ? t('retention.policy.save') : t('retention.policy.start'),
      destructive: true,
    })
    if (!confirmed) return
    save.mutate(policy, {
      onSuccess: () => {
        notify(t('retention.policy.saved'))
      },
    })
  } catch (failure) {
    save.reset()
    notify(messageOf(failure as Error, t('retention.policy.failed')) ?? '')
  } finally {
    previewing.value = false
  }
}

async function stopDeleting() {
  const confirmed = await confirmAction({
    message: t('retention.policy.stopConfirm'),
    action: t('retention.policy.stop'),
  })
  if (!confirmed) return
  stop.mutate(undefined, {
    onSuccess: () => {
      notify(t('retention.policy.stopped'))
    },
  })
}

function holdCompany() {
  place.mutate({ companyId: companyId.value }, { onSuccess: () => (companyId.value = '') })
}

function holdRequest() {
  place.mutate(
    { requestKey: requestKey.value.trim().toUpperCase() },
    { onSuccess: () => (requestKey.value = '') },
  )
}

function nameOf(hold: LegalHold) {
  if (hold.company !== null) return hold.company.name
  return `${hold.request?.key ?? ''} ${hold.request?.summary ?? ''}`
}

async function liftHold(hold: LegalHold) {
  const confirmed = await confirmAction({
    message: t('retention.holds.liftConfirm', { name: nameOf(hold) }),
    action: t('retention.holds.lift'),
    destructive: true,
  })
  if (!confirmed) return
  lift.mutate(hold.id)
}
</script>

<template>
  <AppPage :title="t('retention.title')" :lead="t('retention.lead')">
    <div class="mt-6 space-y-6">
      <section :class="[cardClass, 'space-y-4 p-5']" aria-labelledby="retention-policy-title">
        <h2 id="retention-policy-title" class="text-base font-semibold">
          {{ t('retention.policy.heading') }}
        </h2>
        <QueryState :queries="[retention]">
          <p class="text-sm">
            {{ active ? t('retention.policy.on') : t('retention.policy.off') }}
          </p>
          <p v-if="active && retention.data.value" class="text-sm font-medium">
            {{ t('retention.policy.due', retention.data.value.due) }}
          </p>
          <p v-if="policyError" role="alert" class="text-sm text-danger">{{ policyError }}</p>
          <form class="space-y-4" @submit.prevent="submit">
            <div class="space-y-1.5">
              <label for="retention-request-years" class="block text-sm font-medium">
                {{ t('retention.policy.requestYears') }}
              </label>
              <input
                id="retention-request-years"
                v-model.number="requestYears"
                type="number"
                min="1"
                max="30"
                required
                :class="[inputClass, 'max-w-32']"
              />
              <p class="text-xs text-muted">{{ t('retention.policy.requestHint') }}</p>
            </div>
            <div class="space-y-1.5">
              <label for="retention-attachment-years" class="block text-sm font-medium">
                {{ t('retention.policy.attachmentYears') }}
              </label>
              <input
                id="retention-attachment-years"
                v-model.number="attachmentYears"
                type="number"
                min="1"
                :max="requestYears"
                required
                :class="[inputClass, 'max-w-32']"
              />
              <p class="text-xs text-muted">{{ t('retention.policy.attachmentHint') }}</p>
            </div>
            <div class="space-y-1.5">
              <label for="retention-service-file-days" class="block text-sm font-medium">
                {{ t('retention.policy.serviceFileDays') }}
              </label>
              <input
                id="retention-service-file-days"
                v-model.number="serviceFileDays"
                type="number"
                min="0"
                max="3650"
                required
                :class="[inputClass, 'max-w-32']"
              />
              <p class="text-xs text-muted">{{ t('retention.policy.serviceFileHint') }}</p>
            </div>
            <div class="space-y-1.5">
              <label for="retention-ended-company-days" class="block text-sm font-medium">
                {{ t('retention.policy.endedCompanyDays') }}
              </label>
              <input
                id="retention-ended-company-days"
                v-model.number="endedCompanyDays"
                type="number"
                min="0"
                max="3650"
                required
                :class="[inputClass, 'max-w-32']"
              />
              <p class="text-xs text-muted">{{ t('retention.policy.endedCompanyHint') }}</p>
            </div>
            <div class="flex flex-wrap gap-2">
              <button
                type="submit"
                :class="primaryButtonClass"
                :disabled="previewing || save.isPending.value"
              >
                {{ active ? t('retention.policy.save') : t('retention.policy.start') }}
              </button>
              <button
                v-if="active"
                type="button"
                :class="secondaryButtonClass"
                :disabled="stop.isPending.value"
                @click="stopDeleting"
              >
                {{ t('retention.policy.stop') }}
              </button>
            </div>
          </form>
        </QueryState>
      </section>

      <section :class="[cardClass, 'space-y-4 p-5']" aria-labelledby="legal-holds-title">
        <h2 id="legal-holds-title" class="text-base font-semibold">
          {{ t('retention.holds.heading') }}
        </h2>
        <p class="text-sm text-muted">{{ t('retention.holds.lead') }}</p>
        <p v-if="holdError" role="alert" class="text-sm text-danger">{{ holdError }}</p>
        <QueryState :queries="[holds]">
          <EmptyState v-if="holds.data.value?.length === 0" :message="t('retention.holds.none')" />
          <ul v-else class="divide-y divide-line">
            <li
              v-for="hold in holds.data.value"
              :key="hold.id"
              class="flex flex-wrap items-center justify-between gap-2 py-2"
            >
              <div class="min-w-0">
                <p class="text-sm font-medium wrap-anywhere">{{ nameOf(hold) }}</p>
                <p class="text-xs text-muted">
                  {{
                    t('retention.holds.placedBy', {
                      name: hold.placedBy,
                      date: formatDateTime(hold.placedAt),
                    })
                  }}
                </p>
              </div>
              <button
                type="button"
                :class="secondaryButtonClass"
                :disabled="lift.isPending.value"
                @click="liftHold(hold)"
              >
                {{ t('retention.holds.lift') }}
              </button>
            </li>
          </ul>
        </QueryState>
        <form class="flex flex-wrap items-end gap-2" @submit.prevent="holdCompany">
          <div class="min-w-60 flex-1 space-y-1.5">
            <label for="legal-hold-company" class="block text-sm font-medium">
              {{ t('retention.holds.company') }}
            </label>
            <select id="legal-hold-company" v-model="companyId" required :class="inputClass">
              <option value="" disabled>{{ t('retention.holds.chooseCompany') }}</option>
              <option v-for="company in companies.data.value" :key="company.id" :value="company.id">
                {{ company.name }}
              </option>
            </select>
          </div>
          <button type="submit" :class="secondaryButtonClass" :disabled="place.isPending.value">
            {{ t('retention.holds.add') }}
          </button>
        </form>
        <form class="flex flex-wrap items-end gap-2" @submit.prevent="holdRequest">
          <div class="min-w-60 flex-1 space-y-1.5">
            <label for="legal-hold-request" class="block text-sm font-medium">
              {{ t('retention.holds.request') }}
            </label>
            <input
              id="legal-hold-request"
              v-model="requestKey"
              required
              :placeholder="t('retention.holds.requestPlaceholder')"
              :class="inputClass"
            />
          </div>
          <button type="submit" :class="secondaryButtonClass" :disabled="place.isPending.value">
            {{ t('retention.holds.add') }}
          </button>
        </form>
      </section>
    </div>
  </AppPage>
</template>
