<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import {
  useAnnouncements,
  useDeleteAnnouncement,
  useMailAnnouncement,
  useSaveAnnouncement,
  type ManagedAnnouncement as Announcement,
  type AnnouncementBody,
} from './api'
import { formatInstant, formatPeriod } from './announcement-time'
import AnnouncementForm from './AnnouncementForm.vue'
import { useCustomerNames } from './customer-names'
import AppPage from '@/shared/ui/AppPage.vue'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const MAX_ANNOUNCEMENTS = 200

const { t } = useI18n()
const announcements = useAnnouncements()
const save = useSaveAnnouncement()
const deletion = useDeleteAnnouncement()
const customerNames = useCustomerNames()
const mailing = useMailAnnouncement()
const mailed = ref<{ id: string; recipients: number } | null>(null)

async function mailAnnouncement(announcement: Announcement) {
  const confirmed = await confirmAction({
    message: t('announcement.mailConfirm', { title: announcement.title }),
    action: t('announcement.mail'),
  })
  if (!confirmed) return
  mailing.mutate(announcement.id, {
    onSuccess: (result) => {
      mailed.value = { id: announcement.id, recipients: result.recipients }
    },
  })
}
const editing = ref<string | null>(null)
const adding = ref(false)
const full = computed(() => (announcements.data.value?.length ?? 0) >= MAX_ANNOUNCEMENTS)

function blank(): AnnouncementBody {
  return {
    itServiceKey: null,
    customers: [],
    title: '',
    body: '',
    tone: 'INFO',
    startsAt: new Date().toISOString(),
    endsAt: null,
  }
}

function state(announcement: Announcement): 'upcoming' | 'shown' | 'ended' {
  const now = Date.now()
  if (Date.parse(announcement.startsAt) > now) return 'upcoming'
  if (announcement.endsAt !== null && Date.parse(announcement.endsAt) <= now) return 'ended'
  return 'shown'
}

function startAdding() {
  save.reset()
  editing.value = null
  adding.value = true
}

function startEditing(announcement: Announcement) {
  save.reset()
  adding.value = false
  editing.value = announcement.id
}

function submit(id: string | null, body: AnnouncementBody) {
  save.mutate(
    { id, body },
    {
      onSuccess: () => {
        adding.value = false
        editing.value = null
      },
    },
  )
}

async function removeAnnouncement(announcement: Announcement) {
  const confirmed = await confirmAction({
    message: t('announcement.deleteConfirm', { title: announcement.title }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deletion.mutate(announcement.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: announcement.title }))
    },
  })
}
</script>

<template>
  <AppPage :title="t('announcement.title')" :lead="t('announcement.lead')">
    <template v-if="!adding && !full" #actions>
      <button type="button" :class="primaryButtonClass" @click="startAdding">
        {{ t('announcement.add') }}
      </button>
    </template>
    <div class="mt-6 space-y-4">
      <p v-if="full" class="text-sm text-slate-500 dark:text-slate-400">
        {{ t('announcement.full', { count: MAX_ANNOUNCEMENTS }) }}
      </p>
      <div v-if="adding" :class="[cardClass, 'p-5']">
        <AnnouncementForm
          :initial="blank()"
          :saving="save.isPending.value"
          :failed="save.isError.value"
          @save="(body) => submit(null, body)"
          @cancel="adding = false"
        />
      </div>
      <QueryState :queries="[announcements]">
        <EmptyState
          v-if="announcements.data.value?.length === 0 && !adding"
          class="mt-6"
          :message="t('announcement.empty')"
        />
        <ul v-else class="space-y-3">
          <li
            v-for="announcement in announcements.data.value"
            :key="announcement.id"
            :class="[cardClass, 'p-5']"
          >
            <AnnouncementForm
              v-if="editing === announcement.id"
              :initial="announcement"
              :saving="save.isPending.value"
              :failed="save.isError.value"
              @save="(body) => submit(announcement.id, body)"
              @cancel="editing = null"
            />
            <div v-else class="flex items-start gap-3">
              <div class="min-w-0 flex-1">
                <h2 class="font-semibold">{{ announcement.title }}</h2>
                <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
                  {{ t(`announcement.tones.${announcement.tone}`) }} ·
                  {{ announcement.itServiceKey ?? t('announcement.everywhere') }} ·
                  {{ formatPeriod(announcement.startsAt, announcement.endsAt) }} ·
                  {{ t(`announcement.states.${state(announcement)}`) }}
                </p>
                <p
                  v-if="announcement.customers.length > 0"
                  class="mt-1 text-xs text-slate-500 dark:text-slate-400"
                >
                  {{
                    t('announcement.customersOnly', {
                      names: announcement.customers
                        .map((customer) => customerNames.nameOf(customer.id))
                        .join('、'),
                    })
                  }}
                </p>
                <p
                  v-if="announcement.notifiedAt"
                  class="mt-1 text-xs text-slate-500 dark:text-slate-400"
                >
                  {{ t('announcement.notifiedAt', { at: formatInstant(announcement.notifiedAt) }) }}
                </p>
                <p
                  v-if="mailed?.id === announcement.id"
                  role="status"
                  class="mt-1 text-sm text-emerald-700 dark:text-emerald-300"
                >
                  {{ t('announcement.mailed', { count: mailed.recipients }) }}
                </p>
                <p
                  v-if="mailing.isError.value && mailing.variables.value === announcement.id"
                  role="alert"
                  class="mt-1 text-sm text-red-600 dark:text-red-400"
                >
                  {{ t('announcement.mailFailed') }}
                </p>
              </div>
              <button
                v-if="announcement.itServiceKey"
                type="button"
                :class="quietButtonClass"
                :disabled="mailing.isPending.value"
                :aria-label="t('announcement.mailLabel', { title: announcement.title })"
                @click="mailAnnouncement(announcement)"
              >
                {{ t('announcement.mail') }}
              </button>
              <button
                type="button"
                :class="quietButtonClass"
                :aria-label="t('announcement.editLabel', { title: announcement.title })"
                @click="startEditing(announcement)"
              >
                {{ t('announcement.edit') }}
              </button>
              <button
                type="button"
                :class="quietButtonClass"
                :disabled="deletion.isPending.value"
                :aria-label="t('announcement.deleteLabel', { title: announcement.title })"
                @click="removeAnnouncement(announcement)"
              >
                {{ t('announcement.delete') }}
              </button>
            </div>
          </li>
        </ul>
        <p
          v-if="deletion.isError.value"
          role="alert"
          class="text-sm text-red-600 dark:text-red-400"
        >
          {{ t('common.deleteFailed') }}
        </p>
      </QueryState>
    </div>
  </AppPage>
</template>
