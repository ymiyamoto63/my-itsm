<script setup lang="ts">
import { computed, nextTick, onMounted, ref, useTemplateRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import type { Role } from '@/features/platform/auth'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { inputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import { contextOf, type AssistantContext } from './context'
import { useConversation } from './conversation'
import { useAssistantPanel } from './panel'
import ProposalCard from './ProposalCard.vue'
import type { ProposalSender } from './proposals'
import type { AssistantReplier } from './replier'
import { starterPromptsFor, type StarterPrompt } from './starter-prompts'

const props = defineProps<{
  role: Role
  connected: boolean
  replier?: AssistantReplier
  proposalSender?: ProposalSender
}>()

const { t } = useI18n()
const route = useRoute()
const { setOpen } = useAssistantPanel()
const { turns, waiting, ask, clear, outcomeOf, settle } = useConversation(props.replier)

const draft = ref('')
const dismissedPath = ref<string | null>(null)
const input = useTemplateRef<HTMLTextAreaElement>('input')
const log = useTemplateRef<HTMLElement>('log')

const screenContext = computed(() => contextOf(route))
const context = computed(() => (dismissedPath.value === route.path ? null : screenContext.value))
const starters = computed(() => starterPromptsFor(props.role))
const lastText = computed(() => {
  const last = turns.value.at(-1)
  return last?.from === 'assistant' && last.reply.kind === 'answer' ? last.reply.text : ''
})

watch(
  () => route.path,
  () => {
    dismissedPath.value = null
  },
)

watch(
  () => [turns.value.length, lastText.value],
  async () => {
    await nextTick()
    if (log.value) log.value.scrollTop = log.value.scrollHeight
  },
)

onMounted(() => input.value?.focus())

function contextName(each: AssistantContext) {
  return t(`assistant.context.${each.kind}`, { key: each.key })
}

async function send(text: string) {
  if (text.trim() === '' || waiting.value) return
  draft.value = ''
  await ask(text, context.value)
}

function sendStarter(prompt: StarterPrompt) {
  void send(t(`assistant.prompts.${prompt}`))
}

function onEnter(event: KeyboardEvent) {
  if (event.shiftKey || event.isComposing) return
  event.preventDefault()
  void send(draft.value)
}

function startOver() {
  clear()
  draft.value = ''
  input.value?.focus()
}
</script>

<template>
  <aside
    id="assistant-panel"
    :aria-label="t('assistant.title')"
    class="fixed inset-0 z-40 flex flex-col bg-surface lg:sticky lg:top-0 lg:z-auto lg:h-dvh lg:w-96 lg:shrink-0 lg:border-l lg:border-line"
  >
    <div role="presentation" class="flex min-h-0 flex-1 flex-col" @keydown.esc="setOpen(false)">
      <div class="flex h-14 shrink-0 items-center gap-2 border-b border-line px-4">
        <AppIcon name="sparkles" />
        <h2 class="flex-1 truncate text-sm font-semibold">{{ t('assistant.title') }}</h2>
        <button
          type="button"
          :class="quietButtonClass"
          :disabled="turns.length === 0"
          @click="startOver"
        >
          {{ t('assistant.newConversation') }}
        </button>
        <button
          type="button"
          class="flex size-9 items-center justify-center rounded-full text-secondary transition hover:bg-sunken"
          :aria-label="t('assistant.close')"
          @click="setOpen(false)"
        >
          <AppIcon name="close" />
        </button>
      </div>
      <p
        v-if="!connected"
        role="note"
        class="shrink-0 border-b border-warning-line bg-warning-soft px-4 py-2 text-xs text-warning-strong"
      >
        {{ t('assistant.notConnected') }}
      </p>
      <div ref="log" class="min-h-0 flex-1 overflow-y-auto px-4 py-4">
        <div v-if="turns.length === 0" class="space-y-3">
          <p class="text-sm text-secondary">{{ t('assistant.lead') }}</p>
          <p class="text-xs font-semibold text-faint">
            {{ t('assistant.starters') }}
          </p>
          <ul class="space-y-2">
            <li v-for="prompt in starters" :key="prompt">
              <button
                type="button"
                class="w-full rounded-xl border border-line px-3 py-2 text-left text-sm transition hover:border-primary-line hover:bg-primary-soft"
                @click="sendStarter(prompt)"
              >
                {{ t(`assistant.prompts.${prompt}`) }}
              </button>
            </li>
          </ul>
        </div>
        <ol v-else role="log" :aria-label="t('assistant.conversation')" class="space-y-3">
          <li
            v-for="turn in turns"
            :key="turn.id"
            :class="turn.from === 'user' ? 'flex flex-col items-end' : 'flex flex-col items-start'"
          >
            <template v-if="turn.from === 'user'">
              <p class="sr-only">{{ t('assistant.you') }}</p>
              <p
                class="max-w-[85%] rounded-2xl rounded-br-sm bg-primary-solid px-3 py-2 text-sm whitespace-pre-line text-on-accent"
              >
                {{ turn.text }}
              </p>
              <p v-if="turn.context" class="mt-1 text-xs text-faint">
                {{ t('assistant.context.label') }}: {{ contextName(turn.context) }}
              </p>
            </template>
            <template v-else>
              <p class="sr-only">{{ t('assistant.title') }}</p>
              <div
                v-if="turn.reply.kind === 'answer'"
                class="max-w-[85%] space-y-2 rounded-2xl rounded-bl-sm bg-sunken px-3 py-2 text-sm"
              >
                <p class="whitespace-pre-line">{{ turn.reply.text }}</p>
                <nav
                  v-if="turn.reply.citations.length > 0"
                  :aria-label="t('assistant.citations')"
                  class="border-t border-line pt-2"
                >
                  <p class="text-xs font-semibold text-faint">{{ t('assistant.citations') }}</p>
                  <ol class="mt-1 space-y-1">
                    <li v-for="citation in turn.reply.citations" :key="citation.n" class="text-xs">
                      <RouterLink :to="citation.path" class="text-primary-strong underline"
                        >[{{ citation.n }}] {{ citation.title }}</RouterLink
                      >
                    </li>
                  </ol>
                </nav>
              </div>
              <p v-else class="max-w-[85%] rounded-2xl rounded-bl-sm bg-sunken px-3 py-2 text-sm">
                {{ t(`assistant.replies.${turn.reply.kind}`) }}
              </p>
              <template v-if="turn.reply.kind === 'answer'">
                <ProposalCard
                  v-for="(proposal, index) in turn.reply.proposals"
                  :key="index"
                  class="mt-2"
                  :proposal="proposal"
                  :outcome="outcomeOf(turn.id, index)"
                  :sender="proposalSender"
                  @settle="settle(turn.id, index, $event)"
                />
              </template>
            </template>
          </li>
          <li v-if="waiting && lastText === ''" class="text-sm text-muted" aria-live="polite">
            {{ t('assistant.thinking') }}
          </li>
        </ol>
      </div>
      <form class="shrink-0 space-y-2 border-t border-line p-3" @submit.prevent="send(draft)">
        <p
          v-if="context"
          class="inline-flex max-w-full items-center gap-1 rounded-full bg-sunken py-0.5 pr-1 pl-3 text-xs text-secondary"
        >
          <span class="truncate"
            >{{ t('assistant.context.label') }}: {{ contextName(context) }}</span
          >
          <button
            type="button"
            class="flex size-5 items-center justify-center rounded-full hover:bg-sunken-strong"
            :aria-label="t('assistant.context.remove', { name: contextName(context) })"
            @click="dismissedPath = route.path"
          >
            <AppIcon name="close" />
          </button>
        </p>
        <div class="flex items-end gap-2">
          <textarea
            ref="input"
            v-model="draft"
            rows="2"
            :aria-label="t('assistant.input')"
            :placeholder="t('assistant.placeholder')"
            :class="[inputClass, 'resize-none']"
            @keydown.enter="onEnter"
          />
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="draft.trim() === '' || waiting"
            :aria-label="t('assistant.send')"
          >
            <AppIcon name="send" />
          </button>
        </div>
      </form>
    </div>
  </aside>
</template>
