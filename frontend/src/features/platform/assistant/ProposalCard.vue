<script setup lang="ts">
import { useQueryClient } from '@tanstack/vue-query'
import { computed, ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import type { ProposalOutcome } from './conversation'
import { editsOf, serverProposalSender, type ProposalSender } from './proposals'
import type { Proposal } from './replier'

const props = defineProps<{
  proposal: Proposal
  outcome: ProposalOutcome | null
  sender?: ProposalSender
}>()
const emit = defineEmits<{ settle: [outcome: ProposalOutcome] }>()

const { t } = useI18n()
const queryClient = useQueryClient()
const id = useId()
const edits = ref(editsOf(props.proposal))
const sending = ref(false)
const failed = ref(false)

const title = computed(() => {
  if (props.proposal.kind === 'REQUEST') return t('assistant.proposal.request')
  return props.proposal.internal ? t('assistant.proposal.note') : t('assistant.proposal.reply')
})
const ready = computed(() =>
  props.proposal.kind === 'REQUEST'
    ? edits.value.summary.trim() !== ''
    : edits.value.body.trim() !== '',
)

async function send() {
  if (!ready.value || sending.value) return
  sending.value = true
  failed.value = false
  try {
    const key = await (props.sender ?? serverProposalSender)(props.proposal, edits.value)
    emit('settle', { kind: 'sent', key })
    void queryClient.invalidateQueries()
  } catch {
    failed.value = true
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <section
    :aria-labelledby="`${id}-title`"
    class="w-full space-y-2 rounded-xl border border-primary-line bg-surface p-3 text-sm"
  >
    <h3 :id="`${id}-title`" class="text-xs font-semibold text-primary-strong">{{ title }}</h3>
    <template v-if="proposal.kind === 'REQUEST'">
      <p class="text-xs text-secondary">
        {{
          t('assistant.proposal.form', {
            service: proposal.itServiceName,
            form: proposal.requestTypeName,
          })
        }}
      </p>
      <dl v-if="proposal.answers.length > 0" class="space-y-1 text-xs">
        <div v-for="answer in proposal.answers" :key="answer.fieldId" class="flex gap-2">
          <dt class="text-faint">{{ answer.label }}</dt>
          <dd>{{ answer.value }}</dd>
        </div>
      </dl>
    </template>
    <p v-else class="text-xs text-secondary">
      {{ t('assistant.proposal.on', { key: proposal.key, summary: proposal.summary }) }}
    </p>

    <p v-if="outcome?.kind === 'sent'" role="status" class="text-xs">
      {{
        proposal.kind === 'REQUEST'
          ? t('assistant.proposal.created', { key: outcome.key })
          : t('assistant.proposal.replied')
      }}
      <RouterLink :to="`/requests/${outcome.key}`" class="text-primary-strong underline">{{
        t('assistant.proposal.open', { key: outcome.key })
      }}</RouterLink>
    </p>
    <p v-else-if="outcome?.kind === 'dismissed'" class="text-xs text-faint">
      {{ t('assistant.proposal.dismissed') }}
    </p>
    <form v-else class="space-y-2" @submit.prevent="send">
      <template v-if="proposal.kind === 'REQUEST'">
        <label class="block space-y-1">
          <span class="text-xs text-secondary">{{ t('assistant.proposal.summary') }}</span>
          <input v-model="edits.summary" :class="inputClass" />
        </label>
        <label class="block space-y-1">
          <span class="text-xs text-secondary">{{ t('assistant.proposal.details') }}</span>
          <textarea v-model="edits.details" rows="4" :class="[inputClass, 'resize-y']" />
        </label>
      </template>
      <label v-else class="block space-y-1">
        <span class="text-xs text-secondary">{{ t('assistant.proposal.body') }}</span>
        <textarea v-model="edits.body" rows="5" :class="[inputClass, 'resize-y']" />
      </label>
      <p class="text-xs text-faint">{{ t('assistant.proposal.notYet') }}</p>
      <p v-if="failed" role="alert" class="text-xs text-danger-strong">
        {{ t('assistant.proposal.failed') }}
      </p>
      <div class="flex flex-wrap gap-2">
        <button type="submit" :class="primaryButtonClass" :disabled="!ready || sending">
          {{
            proposal.kind === 'REQUEST'
              ? t('assistant.proposal.submit')
              : t('assistant.proposal.send')
          }}
        </button>
        <button
          type="button"
          :class="secondaryButtonClass"
          :disabled="sending"
          @click="emit('settle', { kind: 'dismissed' })"
        >
          {{ t('assistant.proposal.dismiss') }}
        </button>
      </div>
    </form>
  </section>
</template>
