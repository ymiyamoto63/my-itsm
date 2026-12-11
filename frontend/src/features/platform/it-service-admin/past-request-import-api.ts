import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { toValue, type MaybeRefOrGetter } from 'vue'
import { z } from 'zod'
import { sendJson } from '@/shared/api/http'
import type { PastRequestImportRow } from './past-request-import'

const pastRequestImportProblems = [
  'ORIGINAL_KEY_MISSING',
  'ORIGINAL_KEY_TOO_LONG',
  'ORIGINAL_KEY_IMPORTED',
  'ORIGINAL_KEY_REPEATED',
  'SUMMARY_MISSING',
  'SUMMARY_TOO_LONG',
  'DETAILS_TOO_LONG',
  'CREATED_AT_MISSING',
  'CREATED_AT_INVALID',
  'CREATED_AT_IN_FUTURE',
  'CLOSED_AT_INVALID',
  'CLOSED_AT_IN_FUTURE',
  'CLOSED_BEFORE_CREATED',
  'ORIGINAL_REPORTER_TOO_LONG',
  'ORIGINAL_CUSTOMER_TOO_LONG',
  'ORIGINAL_ASSIGNEE_TOO_LONG',
  'LOG_TOO_LONG',
] as const

const pastRequestImportResultSchema = z.object({
  rows: z.number(),
  imported: z.boolean(),
  problems: z.array(z.object({ row: z.number(), problem: z.enum(pastRequestImportProblems) })),
})
export type PastRequestImportResult = z.infer<typeof pastRequestImportResultSchema>

function bodyOf(rows: PastRequestImportRow[]) {
  return { zone: Intl.DateTimeFormat().resolvedOptions().timeZone, rows }
}

export function useCheckPastRequestImport(key: MaybeRefOrGetter<string>) {
  return useMutation({
    mutationFn: (rows: PastRequestImportRow[]) =>
      sendJson(
        'POST',
        '/api/services/{key}/past-requests/import/check',
        bodyOf(rows),
        pastRequestImportResultSchema,
        { path: { key: toValue(key) } },
      ),
  })
}

export function useApplyPastRequestImport(key: MaybeRefOrGetter<string>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (rows: PastRequestImportRow[]) =>
      sendJson(
        'POST',
        '/api/services/{key}/past-requests/import',
        bodyOf(rows),
        pastRequestImportResultSchema,
        { path: { key: toValue(key) } },
      ),
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ['queue'] })
    },
  })
}
