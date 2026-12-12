<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { RequestAssets } from '@/features/configuration/asset'
import { useCurrentUser } from '@/features/platform/auth'
import { ArticleFinder, CapturedArticles } from '@/features/self-service/knowledge'
import {
  ActivityTimeline,
  CommentComposer,
  isOpen,
  MailCopiesCard,
  ParticipantsCard,
  RequestDetails,
  SatisfactionCard,
  useActivity,
  useMoveRequest,
  useReplyApprovals,
  useRequest,
} from '@/features/service-desk/request'
import { useItService } from '@/features/platform/it-service'
import { ApproverCard } from '@/features/service-desk/approver'
import { ChangeRecordCard } from '@/features/itsm/change'
import { MajorIncidentCard } from '@/features/itsm/major-incident'
import { ProblemRecordCard } from '@/features/itsm/problem'
import { RequestAnnouncementsCard } from '@/features/itsm/request-announcement'
import { ReplyTemplateFinder } from '@/features/service-desk/reply-template'
import { RequestServices } from '@/features/configuration/service-catalog'
import { StaffFieldCard } from '@/features/service-desk/staff-field'
import { VendorCard } from '@/features/service-desk/vendor'
import { TasksCard } from '@/features/service-desk/task'
import { AssessmentCard } from '@/features/service-desk/triage'
import { RequestIntakeCard } from '@/features/configuration/contract'
import { WorkLogCard } from '@/features/analytics/work-log'
import QueryState from '@/shared/ui/QueryState.vue'
import ChangePlanCard from './ChangePlanCard.vue'
import LinksCard from './LinksCard.vue'
import MoveRequestCard from './MoveRequestCard.vue'
import OriginCard from './OriginCard.vue'
import RequestControls from './RequestControls.vue'
import AppPage from '@/shared/ui/AppPage.vue'
import { secondaryButtonClass } from '@/shared/ui/classes'
import { provideFolding } from '@/shared/ui/folding'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const request = useRequest(() => props.requestKey)
const activity = useActivity(() => props.requestKey)
const user = useCurrentUser()
const origin = computed(() => request.data.value?.origin ?? null)
const itService = useItService(() => request.data.value?.itServiceKey ?? '')
const replyApprovals = useReplyApprovals()
const reviewable = computed(() =>
  (replyApprovals.data.value ?? [])
    .filter((held) => held.requestKey === props.requestKey)
    .map((held) => held.id),
)
const router = useRouter()
const move = useMoveRequest(
  () => props.requestKey,
  (movedKey) => router.push({ name: 'queue-request', params: { requestKey: movedKey } }),
)
watch(
  () => props.requestKey,
  () => {
    move.reset()
  },
)
const composer = ref<InstanceType<typeof CommentComposer>>()
provideFolding('queue-request')

const replyTools = ['templates', 'articles'] as const
type ReplyTool = (typeof replyTools)[number]
const openTool = ref<ReplyTool | null>(null)
watch(
  () => props.requestKey,
  () => {
    openTool.value = null
  },
)

function toggleTool(tool: ReplyTool) {
  openTool.value = openTool.value === tool ? null : tool
}

function insert(text: string) {
  composer.value?.insert(text)
  openTool.value = null
}
</script>

<template>
  <AppPage
    width="wide"
    :heading="request.data.value ? `${request.data.value.key} ${request.data.value.summary}` : ''"
    :back="{ to: { name: 'queue' }, label: t('queue.back') }"
  >
    <QueryState :queries="[request, activity]" :not-found="t('queue.notFound')">
      <p
        v-if="move.isPending.value || move.isSuccess.value"
        role="status"
        class="mt-6 text-sm text-muted"
      >
        {{ t('queue.move.moving') }}
      </p>
      <div
        v-else-if="request.data.value"
        class="mt-4 grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_20rem]"
      >
        <div class="space-y-6">
          <RequestDetails :request="request.data.value" staff-view />
          <TasksCard
            v-if="!origin"
            :key="`tasks-${request.data.value.key}`"
            :request-key="request.data.value.key"
            :it-service-key="request.data.value.itServiceKey"
          />
          <section>
            <h2 class="mb-3 text-sm font-semibold">{{ t('request.activity.title') }}</h2>
            <ActivityTimeline
              v-if="activity.data.value"
              :activities="activity.data.value"
              show-rule-names
              :reviewable="reviewable"
              :editor="
                user.data.value
                  ? {
                      requestKey,
                      userId: user.data.value.id,
                      admin: user.data.value.role === 'ADMIN',
                    }
                  : undefined
              "
            />
          </section>
          <div class="space-y-3">
            <div
              v-if="!origin"
              role="toolbar"
              :aria-label="t('queue.replyTools.label')"
              class="flex flex-wrap gap-2"
            >
              <button
                v-for="tool in replyTools"
                :key="tool"
                type="button"
                :class="[
                  secondaryButtonClass,
                  openTool === tool ? 'border-primary text-primary-strong' : '',
                ]"
                :aria-expanded="openTool === tool"
                @click="toggleTool(tool)"
              >
                {{ t(`queue.replyTools.${tool}`) }}
              </button>
            </div>
            <ReplyTemplateFinder
              v-if="openTool === 'templates'"
              :request-key="request.data.value.key"
              :it-service-key="request.data.value.itServiceKey"
              @pick="insert"
            />
            <ArticleFinder
              v-if="openTool === 'articles'"
              :it-service-key="request.data.value.itServiceKey"
              @pick="insert"
            />
            <CommentComposer
              ref="composer"
              :request-key="requestKey"
              author="staff"
              :notes-only="origin !== null"
              :needs-approval="itService.data.value?.repliesNeedApproval === true"
            />
          </div>
        </div>
        <div class="flex flex-col gap-3">
          <OriginCard v-if="origin" :origin="origin" />
          <template v-else>
            <RequestControls :request="request.data.value" />
            <AssessmentCard :key="`assessment-${requestKey}`" :request="request.data.value" />
            <ApproverCard :request="request.data.value" />
          </template>
          <MajorIncidentCard
            v-if="!origin && request.data.value.workCategory === 'INCIDENT'"
            :request="request.data.value"
          />
          <ChangePlanCard
            v-if="!origin && request.data.value.workCategory === 'CHANGE'"
            :request="request.data.value"
          />
          <ChangeRecordCard
            v-if="!origin && request.data.value.workCategory === 'CHANGE'"
            :change-key="request.data.value.key"
            :resolved="!isOpen(request.data.value.status.category)"
          />
          <ProblemRecordCard
            v-if="!origin && request.data.value.workCategory === 'PROBLEM'"
            :problem-key="request.data.value.key"
          />
          <LinksCard :request="request.data.value" />
          <RequestAssets
            v-if="!origin"
            :key="`assets-${request.data.value.key}`"
            :request-key="request.data.value.key"
          />
          <RequestServices
            v-if="!origin"
            :key="`services-${request.data.value.key}`"
            :request-key="request.data.value.key"
          />
          <ParticipantsCard
            v-if="!origin && user.data.value"
            :request="request.data.value"
            can-manage
            :viewer-id="user.data.value.id"
          />
          <MailCopiesCard v-if="!origin" :request-key="request.data.value.key" can-manage />
          <template v-if="!origin">
            <StaffFieldCard :request-key="request.data.value.key" />
            <VendorCard :request-key="request.data.value.key" />
            <WorkLogCard
              :request-key="request.data.value.key"
              :it-service-key="request.data.value.itServiceKey"
            />
            <RequestIntakeCard :request-key="requestKey" />
          </template>
          <RequestAnnouncementsCard
            v-if="
              !origin &&
              (request.data.value.workCategory === 'INCIDENT' ||
                request.data.value.workCategory === 'CHANGE')
            "
            :request="request.data.value"
            :admin="user.data.value?.role === 'ADMIN'"
          />
          <SatisfactionCard
            v-if="!origin && !isOpen(request.data.value.status.category)"
            :request-key="request.data.value.key"
            :can-rate="false"
          />
          <CapturedArticles
            :key="`captured-${request.data.value.key}`"
            :request="request.data.value"
          />
          <MoveRequestCard
            v-if="!origin"
            :key="`move-${request.data.value.key}`"
            :request="request.data.value"
            :failed="move.isError.value"
            @move="(destination) => move.mutate(destination)"
          />
        </div>
      </div>
    </QueryState>
  </AppPage>
</template>
