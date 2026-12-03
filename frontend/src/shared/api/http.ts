import { z } from 'zod'

export class HttpError extends Error {
  constructor(
    readonly status: number,
    readonly detail?: string,
  ) {
    super(detail ?? `HTTP ${String(status)}`)
    this.name = 'HttpError'
  }
}

const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_HEADER = 'X-XSRF-TOKEN'
const problemSchema = z.object({ detail: z.string().optional() })

function readCsrfToken(): string | undefined {
  const entry = document.cookie
    .split('; ')
    .map((pair) => pair.split('='))
    .find(([name]) => name === CSRF_COOKIE)
  return entry?.[1] === undefined ? undefined : decodeURIComponent(entry[1])
}

async function problemDetail(response: Response): Promise<string | undefined> {
  if (!(response.headers.get('Content-Type') ?? '').includes('json')) return undefined
  const parsed = problemSchema.safeParse(await response.json().catch(() => null))
  return parsed.success ? parsed.data.detail : undefined
}

const headerProviders: (() => Record<string, string>)[] = []

export function addRequestHeaders(provider: () => Record<string, string>): void {
  headerProviders.push(provider)
}

async function send(path: string, init: RequestInit = {}): Promise<Response> {
  const headers = new Headers(init.headers)
  headers.set('Accept', 'application/json')
  for (const provider of headerProviders) {
    for (const [name, value] of Object.entries(provider())) headers.set(name, value)
  }
  const method = init.method ?? 'GET'
  const token = readCsrfToken()
  if (method !== 'GET' && token !== undefined) {
    headers.set(CSRF_HEADER, token)
  }
  const response = await fetch(path, { ...init, method, headers, credentials: 'same-origin' })
  if (!response.ok) {
    throw new HttpError(response.status, await problemDetail(response))
  }
  return response
}

export async function getJson<T>(path: string, schema: z.ZodType<T>): Promise<T> {
  const response = await send(path)
  return schema.parse(await response.json())
}

export async function getOptionalJson<T>(path: string, schema: z.ZodType<T>): Promise<T | null> {
  const response = await send(path)
  return response.status === 204 ? null : schema.parse(await response.json())
}

export async function sendJson<T>(
  method: 'POST' | 'PUT',
  path: string,
  body: unknown,
  schema: z.ZodType<T>,
): Promise<T> {
  const response = await send(path, {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  return schema.parse(await response.json())
}

export async function putJson(path: string, body: unknown): Promise<void> {
  await send(path, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

export async function postJson(path: string, body: unknown): Promise<void> {
  await send(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
}

export async function sendFile<T>(
  path: string,
  field: string,
  file: File,
  schema: z.ZodType<T>,
): Promise<T> {
  const body = new FormData()
  body.append(field, file)
  const response = await send(path, { method: 'POST', body })
  return schema.parse(await response.json())
}

export async function sendBlob<T>(
  method: 'PUT' | 'DELETE',
  path: string,
  body: Blob | null,
  schema: z.ZodType<T>,
): Promise<T> {
  const response = await send(
    path,
    body === null ? { method } : { method, headers: { 'Content-Type': body.type }, body },
  )
  return schema.parse(await response.json())
}

export async function putBlob(path: string, body: Blob): Promise<void> {
  await send(path, { method: 'PUT', headers: { 'Content-Type': body.type }, body })
}

export async function postForm(path: string, fields: Record<string, string>): Promise<void> {
  await send(path, { method: 'POST', body: new URLSearchParams(fields) })
}

export async function post(path: string): Promise<void> {
  await send(path, { method: 'POST' })
}

export async function remove(path: string): Promise<void> {
  await send(path, { method: 'DELETE' })
}
