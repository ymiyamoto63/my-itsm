import type { z } from 'zod'

export class HttpError extends Error {
  constructor(readonly status: number) {
    super(`HTTP ${String(status)}`)
    this.name = 'HttpError'
  }
}

const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_HEADER = 'X-XSRF-TOKEN'

function readCsrfToken(): string | undefined {
  const entry = document.cookie
    .split('; ')
    .map((pair) => pair.split('='))
    .find(([name]) => name === CSRF_COOKIE)
  return entry?.[1] === undefined ? undefined : decodeURIComponent(entry[1])
}

async function send(path: string, init: RequestInit = {}): Promise<Response> {
  const headers = new Headers(init.headers)
  headers.set('Accept', 'application/json')
  const method = init.method ?? 'GET'
  const token = readCsrfToken()
  if (method !== 'GET' && token !== undefined) {
    headers.set(CSRF_HEADER, token)
  }
  const response = await fetch(path, { ...init, method, headers, credentials: 'same-origin' })
  if (!response.ok) {
    throw new HttpError(response.status)
  }
  return response
}

export async function getJson<T>(path: string, schema: z.ZodType<T>): Promise<T> {
  const response = await send(path)
  return schema.parse(await response.json())
}

export async function postForm(path: string, fields: Record<string, string>): Promise<void> {
  await send(path, { method: 'POST', body: new URLSearchParams(fields) })
}

export async function post(path: string): Promise<void> {
  await send(path, { method: 'POST' })
}
