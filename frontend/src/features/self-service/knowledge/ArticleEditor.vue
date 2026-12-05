<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import {
  thumbnailUrl,
  useDeleteArticle,
  useSaveArticle,
  type Article,
  type ArticleInput,
  type ThumbnailChange,
} from './api'
import ArticleThumbnail from './ArticleThumbnail.vue'
import { thumbnailProblem, thumbnailTypes, type ThumbnailProblem } from './thumbnail'

const props = defineProps<{ supportDeskKey: string; article: Article | null }>()
const emit = defineEmits<{ saved: [article: Article]; deleted: [] }>()

const { t } = useI18n()
const save = useSaveArticle(() => props.supportDeskKey)
const deleteArticle = useDeleteArticle(() => props.supportDeskKey)

function inputOf(article: Article | null): ArticleInput {
  return {
    title: article?.title ?? '',
    body: article?.body ?? '',
    published: article?.published ?? false,
  }
}

const input = ref<ArticleInput>(inputOf(props.article))
const thumbnail = ref<ThumbnailChange>({ kind: 'keep' })
const pickedUrl = ref<string | null>(null)
const pickProblem = ref<ThumbnailProblem | null>(null)

function changeThumbnail(change: ThumbnailChange) {
  if (pickedUrl.value !== null) URL.revokeObjectURL(pickedUrl.value)
  pickedUrl.value = change.kind === 'replace' ? URL.createObjectURL(change.file) : null
  thumbnail.value = change
}

watch(
  () => props.article,
  (article) => {
    input.value = inputOf(article)
    changeThumbnail({ kind: 'keep' })
    pickProblem.value = null
    save.reset()
    deleteArticle.reset()
  },
)
onBeforeUnmount(() => {
  changeThumbnail({ kind: 'keep' })
})

const thumbnailSrc = computed(() => {
  if (thumbnail.value.kind === 'remove') return null
  if (pickedUrl.value !== null) return pickedUrl.value
  return props.article === null ? null : thumbnailUrl(props.supportDeskKey, props.article)
})

function pickThumbnail(event: Event) {
  const picker = event.target as HTMLInputElement
  const file = picker.files?.[0]
  picker.value = ''
  if (file === undefined) return
  pickProblem.value = thumbnailProblem(file)
  if (pickProblem.value === null) changeThumbnail({ kind: 'replace', file })
}

function removeThumbnail() {
  pickProblem.value = null
  changeThumbnail(
    (props.article?.thumbnailUpdatedAt ?? null) === null ? { kind: 'keep' } : { kind: 'remove' },
  )
}

const changed = computed(
  () =>
    thumbnail.value.kind !== 'keep' ||
    JSON.stringify(input.value) !== JSON.stringify(inputOf(props.article)),
)
const complete = computed(() => input.value.title.trim() !== '' && input.value.body.trim() !== '')
const error = computed(() => {
  const failure = save.error.value ?? deleteArticle.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('common.saveFailed')
})

function submit() {
  save.mutate(
    {
      id: props.article?.id ?? null,
      input: { ...input.value, title: input.value.title.trim(), body: input.value.body.trim() },
      thumbnail: thumbnail.value,
    },
    {
      onSuccess: (article) => {
        emit('saved', article)
      },
    },
  )
}

function removeArticle() {
  const article = props.article
  if (article === null || !window.confirm(t('knowledge.deleteConfirm', { title: article.title }))) {
    return
  }
  deleteArticle.mutate(article.id, {
    onSuccess: () => {
      emit('deleted')
    },
  })
}
</script>

<template>
  <form :class="[cardClass, 'space-y-5 p-5']" @submit.prevent="submit">
    <div class="space-y-1.5">
      <label for="article-title" class="block text-sm font-medium">
        {{ t('knowledge.articleTitle') }}
      </label>
      <input id="article-title" v-model="input.title" maxlength="120" :class="inputClass" />
    </div>
    <div class="space-y-1.5">
      <label for="article-body" class="block text-sm font-medium">
        {{ t('knowledge.body') }}
      </label>
      <textarea
        id="article-body"
        v-model="input.body"
        rows="14"
        maxlength="20000"
        :class="[inputClass, 'leading-relaxed']"
      />
    </div>
    <fieldset class="space-y-1.5">
      <legend class="block text-sm font-medium">{{ t('knowledge.thumbnail.label') }}</legend>
      <div class="flex flex-wrap items-center gap-4">
        <ArticleThumbnail
          :src="thumbnailSrc"
          class="w-48 rounded-lg ring-1 ring-slate-200 dark:ring-slate-800"
          data-testid="thumbnail-preview"
        />
        <div class="space-y-2">
          <div class="flex flex-wrap gap-2">
            <label
              :class="[
                secondaryButtonClass,
                'cursor-pointer focus-within:ring-3 focus-within:ring-brand-500/20',
              ]"
            >
              {{ t('knowledge.thumbnail.choose') }}
              <input
                type="file"
                class="sr-only"
                :accept="thumbnailTypes.join(',')"
                @change="pickThumbnail"
              />
            </label>
            <button
              v-if="thumbnailSrc !== null"
              type="button"
              :class="quietButtonClass"
              @click="removeThumbnail"
            >
              {{ t('knowledge.thumbnail.remove') }}
            </button>
          </div>
          <p class="text-xs text-slate-500 dark:text-slate-400">
            {{ t('knowledge.thumbnail.hint') }}
          </p>
          <p v-if="pickProblem" role="alert" class="text-xs text-red-600 dark:text-red-400">
            {{ t(`knowledge.thumbnail.problem.${pickProblem}`) }}
          </p>
        </div>
      </div>
    </fieldset>
    <label class="flex items-start gap-2 text-sm">
      <input v-model="input.published" type="checkbox" class="mt-0.5" />
      <span>
        <span class="block font-medium">{{ t('knowledge.publish') }}</span>
        <span class="block text-slate-500 dark:text-slate-400">{{
          t('knowledge.publishHint')
        }}</span>
      </span>
    </label>
    <p v-if="error" role="alert" class="text-sm text-red-600 dark:text-red-400">{{ error }}</p>
    <div class="flex flex-wrap items-center gap-2">
      <button
        type="submit"
        :class="primaryButtonClass"
        :disabled="!complete || !changed || save.isPending.value"
      >
        {{ article === null ? t('knowledge.create') : t('common.save') }}
      </button>
      <button
        v-if="article !== null"
        type="button"
        :class="[secondaryButtonClass, 'text-red-700 dark:text-red-400']"
        :disabled="deleteArticle.isPending.value"
        @click="removeArticle"
      >
        {{ t('knowledge.delete') }}
      </button>
      <RouterLink
        v-if="article?.published"
        :to="{ name: 'portal-article', params: { supportDeskKey, articleId: article.id } }"
        class="ml-auto text-sm text-brand-600 hover:underline"
      >
        {{ t('knowledge.openInPortal') }}
      </RouterLink>
    </div>
  </form>
</template>
