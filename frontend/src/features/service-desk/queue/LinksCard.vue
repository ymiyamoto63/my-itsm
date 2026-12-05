<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ProblemWorkaround } from '@/features/itsm/problem'
import { isOpen, StatusBadge, type ServiceRequest } from '@/features/service-desk/request'
import { cardClass, inputClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import {
  useLinkRequests,
  useRequestLinks,
  useUnlinkRequests,
  type NewLink,
  type RequestLink,
} from './api'

const props = defineProps<{ request: ServiceRequest }>()

const relationsOf = {
  INCIDENT: ['RELATES', 'DUPLICATES', 'BLOCKS', 'BLOCKED_BY', 'CAUSED_BY'],
  PROBLEM: ['RELATES', 'DUPLICATES', 'BLOCKS', 'BLOCKED_BY', 'CAUSES', 'FIXED_BY'],
  CHANGE: ['RELATES', 'DUPLICATES', 'BLOCKS', 'BLOCKED_BY', 'FIXES'],
  SERVICE_REQUEST: ['RELATES', 'DUPLICATES', 'BLOCKS', 'BLOCKED_BY'],
} as const
type Relation = (typeof relationsOf)[keyof typeof relationsOf][number]
const inverses = { BLOCKED_BY: 'BLOCKS', CAUSES: 'CAUSED_BY', FIXES: 'FIXED_BY' } as const

const { t } = useI18n()
const links = useRequestLinks(() => props.request.key)
const linking = useLinkRequests()
const unlinking = useUnlinkRequests(() => props.request.key)
const relation = ref<Relation>('RELATES')
const target = ref('')
const closeAsDuplicate = ref(true)

const relations = computed<readonly Relation[]>(() => relationsOf[props.request.workCategory])

const canClose = computed(
  () => relation.value === 'DUPLICATES' && isOpen(props.request.status.category),
)

function labelOf(link: RequestLink): string {
  return t(`queue.links.label.${link.kind}.${link.direction}`)
}

function newLink(other: string): NewLink {
  const current = props.request.key
  const chosen = relation.value
  if (chosen === 'BLOCKED_BY' || chosen === 'CAUSES' || chosen === 'FIXES') {
    return { from: other, kind: inverses[chosen], to: current, closeAsDuplicate: false }
  }
  return {
    from: current,
    kind: chosen,
    to: other,
    closeAsDuplicate: canClose.value && closeAsDuplicate.value,
  }
}

function submit() {
  linking.mutate(newLink(target.value.trim().toUpperCase()), {
    onSuccess: () => {
      target.value = ''
    },
  })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('queue.links.title')">
    <div>
      <h2 class="text-sm font-semibold">{{ t('queue.links.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('queue.links.lead') }}</p>
    </div>
    <ul v-if="links.data.value && links.data.value.length > 0" class="space-y-2">
      <li v-for="link in links.data.value" :key="link.id" class="flex items-start gap-2 text-sm">
        <div class="min-w-0 flex-1">
          <p class="text-xs text-slate-500 dark:text-slate-400">{{ labelOf(link) }}</p>
          <RouterLink
            :to="`/queue/${link.key}`"
            class="block truncate font-medium text-brand-600 hover:underline"
          >
            {{ link.key }} {{ link.summary }}
          </RouterLink>
          <StatusBadge :status="link.status" class="mt-1" />
          <ProblemWorkaround
            v-if="link.kind === 'CAUSED_BY' && link.direction === 'OUTWARD'"
            :problem-key="link.key"
          />
        </div>
        <button
          type="button"
          :class="quietButtonClass"
          :aria-label="t('queue.links.remove', { key: link.key })"
          :disabled="unlinking.isPending.value"
          @click="unlinking.mutate(link)"
        >
          ×
        </button>
      </li>
    </ul>
    <p v-else-if="links.data.value" class="text-sm text-slate-500 dark:text-slate-400">
      {{ t('queue.links.none') }}
    </p>
    <form class="space-y-2" @submit.prevent="submit">
      <div class="flex gap-2">
        <select v-model="relation" :aria-label="t('queue.links.relation')" :class="inputClass">
          <option v-for="option in relations" :key="option" :value="option">
            {{ t(`queue.links.relations.${option}`) }}
          </option>
        </select>
        <input
          v-model="target"
          required
          :aria-label="t('queue.links.target')"
          :placeholder="t('queue.links.targetPlaceholder')"
          :class="inputClass"
        />
      </div>
      <label v-if="canClose" class="flex items-start gap-2 text-sm">
        <input v-model="closeAsDuplicate" type="checkbox" class="mt-1" />
        <span>{{ t('queue.links.closeAsDuplicate') }}</span>
      </label>
      <button
        type="submit"
        :class="secondaryButtonClass"
        :disabled="linking.isPending.value || target.trim() === ''"
      >
        {{ t('queue.links.add') }}
      </button>
    </form>
    <p
      v-if="linking.isError.value || unlinking.isError.value"
      role="alert"
      class="text-sm text-red-600"
    >
      {{ t('queue.links.failed') }}
    </p>
  </section>
</template>
