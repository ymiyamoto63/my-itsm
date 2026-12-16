<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { z } from 'zod'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { SuggestedArticles } from '@/features/self-service/knowledge'
import { useItService, useRequestTypes, useSharingTargets } from '@/features/platform/it-service'
import {
  AttachButton,
  AttachmentDraftList,
  useAttachmentDrafts,
  useSubmitRequest,
} from '@/features/service-desk/request'
import { cardClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useLeaveGuard } from '@/shared/ui/leave-guard'
import { readStored, writeStored } from '@/shared/ui/stored'
import { defaultSharing } from './my-requests'
import RequestForm from './RequestForm.vue'
import SharingChoice from './SharingChoice.vue'
import { AssetChoice } from '@/features/configuration/asset'
import { emptyValues, fieldsOf, missingOf, toAnswers } from './request-form'
import { useCurrentUser } from '@/features/platform/auth'
import { raisableBy } from './request-type-groups'
import AppPage from '@/shared/ui/AppPage.vue'

const props = defineProps<{ itServiceKey: string; requestTypeId: string }>()

const { t } = useI18n()
const router = useRouter()
const itService = useItService(() => props.itServiceKey)
const requestTypes = useRequestTypes(() => props.itServiceKey)
const submit = useSubmitRequest(() => props.itServiceKey)
const targets = useSharingTargets(() => props.itServiceKey)
const lastSharedWithKey = 'portal.lastSharedWith'
const sharedWith = ref<string | null>(null)
const assetIds = ref<string[]>([])
let sharingDefaulted = false
watch(
  () => targets.data.value,
  (mine) => {
    if (mine === undefined || sharingDefaulted) return
    sharingDefaulted = true
    sharedWith.value = defaultSharing(
      mine,
      readStored(lastSharedWithKey, z.string().nullable(), null),
    )
  },
  { immediate: true },
)
const attachments = useAttachmentDrafts()
const dragging = ref(false)

function drop(event: DragEvent) {
  dragging.value = false
  attachments.addDropped(event)
}

const user = useCurrentUser()
const raisable = computed(() => raisableBy(user.data.value?.role, requestTypes.data.value ?? []))
const requestType = computed(() => raisable.value.find((type) => type.id === props.requestTypeId))
const fields = computed(() => (requestType.value ? fieldsOf(requestType.value) : []))
const values = ref(emptyValues())
const attempted = ref(false)
const solved = ref(false)
const missing = computed(() =>
  attempted.value ? missingOf(fields.value, values.value) : new Set<string>(),
)

const form = ref<HTMLFormElement>()
const sent = ref(false)
const pristine = JSON.stringify(emptyValues())
useLeaveGuard(
  () =>
    !sent.value &&
    !submit.isPending.value &&
    !solved.value &&
    (JSON.stringify(values.value) !== pristine || attachments.ids.value.length > 0),
  {
    message: t('portal.leaveUnsent'),
    action: t('portal.discardAndLeave'),
    destructive: true,
  },
)

async function focusFirstMissing() {
  await nextTick()
  form.value?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()
}

function send() {
  attempted.value = true
  if (missing.value.size > 0) {
    void focusFirstMissing()
    return
  }
  if (!attachments.ready.value || targets.isPending.value) return
  submit.mutate(
    {
      requestTypeId: props.requestTypeId,
      summary: values.value.summary.trim(),
      details: values.value.details.trim(),
      answers: toAnswers(fields.value, values.value),
      sharedWith: sharedWith.value,
      attachmentIds: attachments.ids.value,
      assetIds: assetIds.value,
    },
    {
      onSuccess: (request) => {
        sent.value = true
        if (sharedWith.value !== null) writeStored(lastSharedWithKey, sharedWith.value)
        void router.push({
          name: 'request',
          params: { requestKey: request.key },
          state: { submitted: true },
        })
      },
    },
  )
}
</script>

<template>
  <AppPage
    :heading="requestType?.name ?? ''"
    :back="{
      to: { name: 'portal-it-service', params: { itServiceKey } },
      label: itService.data.value?.name ?? t('portal.back'),
    }"
  >
    <QueryState :queries="[requestTypes]" :not-found="t('portal.itServiceNotFound')">
      <p v-if="requestType === undefined" role="alert" class="mt-6 text-sm text-danger">
        {{ t('portal.requestTypeNotFound') }}
      </p>
      <div
        v-else-if="solved"
        role="status"
        :class="[cardClass, 'mx-auto mt-4 max-w-2xl p-8 text-center']"
      >
        <p class="text-lg font-semibold">{{ t('portal.solved.title') }}</p>
        <p class="mt-1 text-sm text-muted">{{ t('portal.solved.lead') }}</p>
        <RouterLink
          :to="{ name: 'portal-it-service', params: { itServiceKey } }"
          :class="[primaryButtonClass, 'mt-5']"
        >
          {{ t('portal.solved.back') }}
        </RouterLink>
      </div>
      <div v-else class="mt-4 grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_20rem]">
        <form
          ref="form"
          :class="[cardClass, 'p-6 sm:p-8']"
          novalidate
          @submit.prevent="send"
          @paste="attachments.addPasted"
        >
          <h1 class="text-xl font-bold">{{ requestType.name }}</h1>
          <p v-if="requestType.description" class="mt-1 text-sm text-muted">
            {{ requestType.description }}
          </p>
          <RequestForm v-model="values" class="mt-6" :fields="fields" :missing="missing" />
          <div
            role="presentation"
            :class="[
              'mt-5 rounded-lg border border-dashed p-3',
              dragging ? 'border-primary bg-primary-soft' : 'border-line-strong',
            ]"
            @dragover.prevent="dragging = true"
            @dragleave="dragging = false"
            @drop.prevent="drop"
          >
            <div class="flex flex-wrap items-center gap-2">
              <AttachButton :attachments="attachments" />
              <span class="text-xs text-muted">
                {{ t('request.composer.dropHint') }}
              </span>
            </div>
            <AttachmentDraftList :attachments="attachments" class="mt-2" />
          </div>
          <AssetChoice v-model="assetIds" class="mt-5" />
          <fieldset v-if="targets.data.value?.length" class="mt-5 space-y-2">
            <legend class="text-sm font-medium">{{ t('portal.shareWith') }}</legend>
            <SharingChoice v-model="sharedWith" name="share-with" :targets="targets.data.value" />
            <p class="text-xs text-muted">
              {{ t('portal.shareWithLater') }}
            </p>
          </fieldset>
          <p v-if="submit.isError.value" role="alert" class="mt-5 text-sm text-danger">
            {{ t('portal.submitFailed') }}
          </p>
          <div class="mt-8 flex justify-end gap-3">
            <RouterLink
              :to="{ name: 'portal-it-service', params: { itServiceKey } }"
              :class="secondaryButtonClass"
            >
              {{ t('common.cancel') }}
            </RouterLink>
            <button
              type="submit"
              :class="primaryButtonClass"
              :disabled="
                submit.isPending.value || !attachments.ready.value || targets.isPending.value
              "
            >
              {{ submit.isPending.value ? t('portal.submitting') : t('portal.submit') }}
            </button>
          </div>
        </form>
        <SuggestedArticles
          :it-service-key="itServiceKey"
          :text="values.summary"
          class="lg:sticky lg:top-20"
          @solved="solved = true"
        />
      </div>
    </QueryState>
  </AppPage>
</template>
