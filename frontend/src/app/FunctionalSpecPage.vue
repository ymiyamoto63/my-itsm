<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass, tableHeadClass } from '@/shared/ui/classes'
import AppPage from '@/shared/ui/AppPage.vue'
import { functionalSpec, functionalSpecWrittenOn } from './functional-spec'

const { t } = useI18n()
const chapterId = (index: number) => `spec-${String(index)}`
</script>

<template>
  <AppPage
    :title="t('functionalSpec.title')"
    :lead="t('functionalSpec.lead', { date: functionalSpecWrittenOn })"
  >
    <div class="mt-6 space-y-6">
      <nav :aria-label="t('functionalSpec.contents')" :class="[cardClass, 'p-4']">
        <ul class="grid gap-x-6 gap-y-1 text-sm sm:grid-cols-2">
          <li v-for="(chapter, index) in functionalSpec" :key="chapter.title">
            <a :href="`#${chapterId(index)}`" class="text-primary hover:underline">{{
              chapter.title
            }}</a>
          </li>
        </ul>
      </nav>
      <article
        v-for="(chapter, index) in functionalSpec"
        :id="chapterId(index)"
        :key="chapter.title"
        :aria-labelledby="`${chapterId(index)}-title`"
        :class="[cardClass, 'scroll-mt-20 space-y-4 p-5']"
      >
        <h2 :id="`${chapterId(index)}-title`" class="text-lg font-semibold">
          {{ chapter.title }}
        </h2>
        <section
          v-for="part in [{ title: '', blocks: chapter.blocks }, ...chapter.subsections]"
          :key="part.title"
          class="space-y-3"
        >
          <h3 v-if="part.title" class="font-semibold">{{ part.title }}</h3>
          <template v-for="(block, blockIndex) in part.blocks" :key="blockIndex">
            <p v-if="block.kind === 'paragraph'" class="text-sm">{{ block.text }}</p>
            <ul v-else-if="block.kind === 'list'" class="list-disc space-y-1 pl-5 text-sm">
              <li v-for="item in block.items" :key="item">{{ item }}</li>
            </ul>
            <div v-else class="overflow-x-auto">
              <table class="w-full text-left text-sm wrap-anywhere">
                <thead :class="tableHeadClass">
                  <tr>
                    <th
                      v-for="header in block.headers"
                      :key="header"
                      scope="col"
                      class="px-3 py-2 font-medium"
                    >
                      {{ header }}
                    </th>
                  </tr>
                </thead>
                <tbody>
                  <tr
                    v-for="(row, rowIndex) in block.rows"
                    :key="rowIndex"
                    class="border-t border-line"
                  >
                    <td v-for="(cell, cellIndex) in row" :key="cellIndex" class="px-3 py-2">
                      {{ cell }}
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </template>
        </section>
      </article>
    </div>
  </AppPage>
</template>
