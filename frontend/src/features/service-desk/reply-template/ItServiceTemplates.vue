<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import {
  useChangeTemplate,
  useCreateTemplate,
  useDeleteTemplate,
  useItServiceTemplates,
  type ReplyTemplate,
  type TemplateBody,
} from './api'
import TemplateForm from './TemplateForm.vue'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const templates = useItServiceTemplates(() => props.itServiceKey)
const create = useCreateTemplate(() => props.itServiceKey)
const change = useChangeTemplate(() => props.itServiceKey)
const deletion = useDeleteTemplate(() => props.itServiceKey)
const adding = ref(false)
const editing = ref<string | null>(null)
const confirming = ref<string | null>(null)

function startAdding() {
  create.reset()
  editing.value = null
  adding.value = true
}

function startEditing(template: ReplyTemplate) {
  change.reset()
  adding.value = false
  editing.value = template.id
}

function add(body: TemplateBody) {
  create.mutate(body, {
    onSuccess: () => {
      adding.value = false
    },
  })
}

function save(id: string, body: TemplateBody) {
  change.mutate(
    { id, ...body },
    {
      onSuccess: () => {
        editing.value = null
      },
    },
  )
}

function remove(id: string) {
  deletion.mutate(id, {
    onSuccess: () => {
      confirming.value = null
    },
  })
}
</script>

<template>
  <QueryState :queries="[templates]">
    <div v-if="templates.data.value" class="mt-6 space-y-4">
      <div v-if="adding" :class="[cardClass, 'p-5']">
        <TemplateForm
          :initial="{ name: '', body: '' }"
          :saving="create.isPending.value"
          :error="create.error.value"
          @save="add"
          @cancel="adding = false"
        />
      </div>
      <button v-else type="button" :class="primaryButtonClass" @click="startAdding">
        {{ t('replyTemplate.add') }}
      </button>

      <EmptyState
        v-if="templates.data.value.length === 0 && !adding"
        class="mt-6"
        :message="t('replyTemplate.empty')"
      />
      <ul v-else class="space-y-3">
        <li v-for="template in templates.data.value" :key="template.id" :class="[cardClass, 'p-5']">
          <TemplateForm
            v-if="editing === template.id"
            :initial="template"
            :saving="change.isPending.value"
            :error="change.error.value"
            @save="(body) => save(template.id, body)"
            @cancel="editing = null"
          />
          <template v-else>
            <div class="flex flex-wrap items-start gap-2">
              <h2 class="min-w-0 flex-1 font-semibold wrap-anywhere">{{ template.name }}</h2>
              <button
                type="button"
                :class="quietButtonClass"
                :aria-label="t('replyTemplate.editLabel', { name: template.name })"
                @click="startEditing(template)"
              >
                {{ t('replyTemplate.edit') }}
              </button>
              <button
                v-if="confirming === template.id"
                type="button"
                :class="[quietButtonClass, 'text-red-600']"
                :aria-label="t('replyTemplate.confirmDeleteLabel', { name: template.name })"
                :disabled="deletion.isPending.value"
                @click="remove(template.id)"
              >
                {{ t('replyTemplate.confirmDelete') }}
              </button>
              <button
                v-else
                type="button"
                :class="quietButtonClass"
                :aria-label="t('replyTemplate.deleteLabel', { name: template.name })"
                @click="confirming = template.id"
              >
                {{ t('replyTemplate.delete') }}
              </button>
            </div>
            <p
              class="mt-2 line-clamp-4 text-sm whitespace-pre-wrap text-slate-600 wrap-anywhere dark:text-slate-300"
            >
              {{ template.body }}
            </p>
          </template>
        </li>
      </ul>
      <p v-if="deletion.isError.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
        {{ t('common.deleteFailed') }}
      </p>
    </div>
  </QueryState>
</template>
