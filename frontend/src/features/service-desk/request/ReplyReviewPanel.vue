<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { useDecideReply } from './api'

const props = defineProps<{ requestKey: string; activityId: string }>()

const { t } = useI18n()
const decide = useDecideReply(() => props.requestKey)
const declining = ref(false)
const reason = ref('')

function approve() {
  decide.mutate({ id: props.activityId, decision: 'APPROVED', reason: null })
}

function decline() {
  decide.mutate({ id: props.activityId, decision: 'DECLINED', reason: reason.value.trim() })
}
</script>

<template>
  <div class="mt-3 rounded-lg border border-warning-line bg-warning-soft p-3 text-sm">
    <p class="text-warning-strong">{{ t('request.replyReview.yourTurn') }}</p>
    <form v-if="declining" class="mt-2 space-y-2" @submit.prevent="decline">
      <label :for="`decline-reason-${activityId}`" class="block font-medium">
        {{ t('request.replyReview.reason') }}
      </label>
      <textarea
        :id="`decline-reason-${activityId}`"
        v-model="reason"
        rows="3"
        :class="inputClass"
      />
      <div class="flex flex-wrap gap-2">
        <button
          type="submit"
          :class="secondaryButtonClass"
          :disabled="decide.isPending.value || reason.trim() === ''"
        >
          {{ t('request.replyReview.confirmDecline') }}
        </button>
        <button type="button" :class="quietButtonClass" @click="declining = false">
          {{ t('request.activity.cancel') }}
        </button>
      </div>
    </form>
    <div v-else class="mt-2 flex flex-wrap gap-2">
      <button
        type="button"
        :class="primaryButtonClass"
        :disabled="decide.isPending.value"
        @click="approve"
      >
        {{ t('request.replyReview.approve') }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="declining = true">
        {{ t('request.replyReview.decline') }}
      </button>
    </div>
    <p v-if="decide.isError.value" role="alert" class="mt-2 text-danger">
      {{ t('request.replyReview.failed') }}
    </p>
  </div>
</template>
