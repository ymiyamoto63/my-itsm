import type { z } from 'zod'
import type { Operations } from './api-types'

type Method = 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'

type Route = keyof Operations

export type ApiPath<M extends Method> = Route extends infer R
  ? R extends `${M} ${infer P}`
    ? P
    : never
  : never

type Operation<M extends Method, P extends string> = Operations[`${M} ${P}` & Route]

export type BodyOf<M extends Method, P extends string> = Operation<M, P>['body']

type QueryValue = string | number | boolean | null | undefined | readonly string[]

type Query<Q> = { [K in keyof Q]?: Q[K] extends QueryValue ? Q[K] : string }

export type QueryOf<M extends Method, P extends string> = Query<Operation<M, P>['query']>

type PathOption<O> = [O] extends [never] ? { path?: undefined } : { path: O }

type QueryOption<O> = [O] extends [never] ? { query?: undefined } : { query?: Query<O> }

type Options<M extends Method, P extends string> = PathOption<Operation<M, P>['path']> &
  QueryOption<Operation<M, P>['query']>

export type OptionsArgument<M extends Method, P extends string> = [
  Operation<M, P>['path'],
] extends [never]
  ? [options?: Options<M, P>]
  : [options: Options<M, P>]

type Members<R> = R extends unknown ? R : never

type KeysOf<R> = Members<R> extends infer M ? (M extends object ? keyof M : never) : never

type PropertyOf<R, K extends PropertyKey> =
  Members<R> extends infer M
    ? M extends object
      ? K extends keyof M
        ? M[K]
        : never
      : never
    : never

type NullMismatch<R, I> = null extends R
  ? null extends I
    ? never
    : 'the API may send null'
  : never

type ObjectMismatch<R, I> = [Exclude<KeysOf<I>, KeysOf<NonNullable<R>>>] extends [never]
  ? {
      [
        K in KeysOf<I> as [Mismatch<PropertyOf<NonNullable<R>, K>, PropertyOf<I, K>>] extends [
          never,
        ]
          ? never
          : K
      ]: Mismatch<PropertyOf<NonNullable<R>, K>, PropertyOf<I, K>>
    } extends infer Found
    ? keyof Found extends never
      ? never
      : Found
    : never
  : { notInTheApi: Exclude<KeysOf<I>, KeysOf<NonNullable<R>>> }

type ShapeMismatch<R, I> = [I] extends [readonly (infer IE)[]]
  ? [NonNullable<R>] extends [readonly (infer RE)[]]
    ? Mismatch<RE, IE>
    : { api: R; schema: I }
  : [NonNullable<I>] extends [object]
    ? ObjectMismatch<R, NonNullable<I>>
    : never

export type Mismatch<R, I> = unknown extends I
  ? never
  : NullMismatch<R, I> | ShapeMismatch<R, I> extends infer Found
    ? [Found] extends [never]
      ? [R] extends [I]
        ? never
        : { api: R; schema: I }
      : Found
    : never

type Sent<T> = T extends readonly (infer E)[]
  ? Sent<E>[]
  : T extends object
    ? { [K in keyof T]-?: Sent<T[K]> }
    : T

export type ResponseOf<M extends Method, P extends string> = Sent<Operation<M, P>['response']>

export type FittingSchema<R, S extends z.ZodType> = S &
  ([Mismatch<R, z.input<S>>] extends [never]
    ? unknown
    : { readonly schemaDoesNotMatchTheApi: Mismatch<R, z.input<S>> })

export function urlOf(
  path: string,
  options?: {
    path?: Record<string, string>
    query?: Record<string, QueryValue>
  },
): string {
  const filled = path.replace(/\{(\w+)\}/g, (_, name: string) => {
    const value = options?.path?.[name]
    if (value === undefined) throw new Error(`no value for {${name}} in ${path}`)
    return encodeURIComponent(value)
  })
  const query = new URLSearchParams()
  for (const [name, value] of Object.entries(options?.query ?? {})) {
    if (value === undefined || value === null) continue
    if (typeof value === 'object') {
      for (const each of value) query.append(name, each)
    } else {
      query.append(name, String(value))
    }
  }
  const search = query.toString()
  return search === '' ? filled : `${filled}?${search}`
}
