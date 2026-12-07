import { z } from 'zod'
import {
  urlOf,
  type ApiPath,
  type BodyOf,
  type FittingSchema,
  type OptionsArgument,
  type ResponseOf,
} from './contract'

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

async function send(
  path: string,
  init: RequestInit = {},
  accept = 'application/json',
): Promise<Response> {
  const headers = new Headers(init.headers)
  headers.set('Accept', accept)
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

type Sending = 'POST' | 'PUT' | 'PATCH' | 'DELETE'

function jsonInit(method: Sending, body: unknown): RequestInit {
  return { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
}

export function linkTo<P extends ApiPath<'GET'>>(
  path: P,
  ...[options]: OptionsArgument<'GET', P>
): string {
  return urlOf(path, options)
}

export async function getJson<P extends ApiPath<'GET'>, S extends z.ZodType>(
  path: P,
  schema: FittingSchema<ResponseOf<'GET', P>, S>,
  ...[options]: OptionsArgument<'GET', P>
): Promise<z.output<S>> {
  const response = await send(urlOf(path, options))
  return schema.parse(await response.json())
}

export async function getOptionalJson<P extends ApiPath<'GET'>, S extends z.ZodType>(
  path: P,
  schema: FittingSchema<ResponseOf<'GET', P>, S>,
  ...[options]: OptionsArgument<'GET', P>
): Promise<z.output<S> | null> {
  const response = await send(urlOf(path, options))
  return response.status === 204 ? null : schema.parse(await response.json())
}

export async function sendJson<M extends Sending, P extends ApiPath<M>, S extends z.ZodType>(
  method: M,
  path: P,
  body: BodyOf<M, P>,
  schema: FittingSchema<ResponseOf<M, P>, S>,
  ...[options]: OptionsArgument<M, P>
): Promise<z.output<S>> {
  const response = await send(urlOf(path, options), jsonInit(method, body))
  return schema.parse(await response.json())
}

export async function sendForJson<M extends Sending, P extends ApiPath<M>, S extends z.ZodType>(
  method: M,
  path: P,
  schema: FittingSchema<ResponseOf<M, P>, S>,
  ...[options]: OptionsArgument<M, P>
): Promise<z.output<S>> {
  const response = await send(urlOf(path, options), { method })
  return schema.parse(await response.json())
}

export async function putJson<P extends ApiPath<'PUT'>>(
  path: P,
  body: BodyOf<'PUT', P>,
  ...[options]: OptionsArgument<'PUT', P>
): Promise<void> {
  await send(urlOf(path, options), jsonInit('PUT', body))
}

export async function postJson<P extends ApiPath<'POST'>>(
  path: P,
  body: BodyOf<'POST', P>,
  ...[options]: OptionsArgument<'POST', P>
): Promise<void> {
  await send(urlOf(path, options), jsonInit('POST', body))
}

export async function sendFile<P extends ApiPath<'POST'>, S extends z.ZodType>(
  path: P,
  field: string,
  file: File,
  schema: FittingSchema<ResponseOf<'POST', P>, S>,
  ...[options]: OptionsArgument<'POST', P>
): Promise<z.output<S>> {
  const body = new FormData()
  body.append(field, file)
  const response = await send(urlOf(path, options), { method: 'POST', body })
  return schema.parse(await response.json())
}

export async function sendBlob<
  M extends 'PUT' | 'DELETE',
  P extends ApiPath<M>,
  S extends z.ZodType,
>(
  method: M,
  path: P,
  body: Blob | null,
  schema: FittingSchema<ResponseOf<M, P>, S>,
  ...[options]: OptionsArgument<M, P>
): Promise<z.output<S>> {
  const response = await send(
    urlOf(path, options),
    body === null ? { method } : { method, headers: { 'Content-Type': body.type }, body },
  )
  return schema.parse(await response.json())
}

export async function putBlob<P extends ApiPath<'PUT'>>(
  path: P,
  body: Blob,
  ...[options]: OptionsArgument<'PUT', P>
): Promise<void> {
  await send(urlOf(path, options), { method: 'PUT', headers: { 'Content-Type': body.type }, body })
}

export async function signIn(fields: Record<string, string>): Promise<void> {
  await send('/api/auth/login', { method: 'POST', body: new URLSearchParams(fields) })
}

export async function signOut(): Promise<void> {
  await send('/api/auth/logout', { method: 'POST' })
}

export async function remove<P extends ApiPath<'DELETE'>>(
  path: P,
  ...[options]: OptionsArgument<'DELETE', P>
): Promise<void> {
  await send(urlOf(path, options), { method: 'DELETE' })
}

export interface ServerEvent {
  name: string
  data: string
}

export function parseServerEvents(text: string): { events: ServerEvent[]; rest: string } {
  const blocks = text.replaceAll('\r\n', '\n').split('\n\n')
  const rest = blocks.pop() ?? ''
  const events = blocks.flatMap((block) => {
    let name = 'message'
    const data: string[] = []
    for (const line of block.split('\n')) {
      if (line.startsWith('event:')) name = line.slice('event:'.length).trim()
      else if (line.startsWith('data:')) data.push(line.slice('data:'.length).replace(/^ /, ''))
    }
    return block.trim() === '' ? [] : [{ name, data: data.join('\n') }]
  })
  return { events, rest }
}

export async function postForEvents<P extends ApiPath<'POST'>>(
  path: P,
  body: BodyOf<'POST', P>,
  onEvent: (event: ServerEvent) => void,
  ...[options]: OptionsArgument<'POST', P>
): Promise<void> {
  const response = await send(urlOf(path, options), jsonInit('POST', body), 'text/event-stream')
  if (!response.body) return
  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader()
  let buffered = ''
  for (;;) {
    const { done, value } = await reader.read()
    buffered += done ? '\n\n' : value
    const { events, rest } = parseServerEvents(buffered)
    buffered = rest
    events.forEach(onEvent)
    if (done) return
  }
}
