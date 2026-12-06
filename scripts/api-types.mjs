const COMPONENTS = '#/components/schemas/'
const METHODS = ['get', 'post', 'put', 'patch', 'delete']

function quoted(name) {
  return /^[A-Za-z_$][\w$]*$/.test(name) ? name : JSON.stringify(name)
}

function typeOf(schema, indent) {
  if (schema.$ref !== undefined) return `Schemas[${JSON.stringify(schema.$ref.slice(COMPONENTS.length))}]`
  if (schema.anyOf !== undefined) return union(schema.anyOf, indent)
  if (schema.oneOf !== undefined) return union(schema.oneOf, indent)
  if (schema.allOf !== undefined) {
    const own = schema.properties === undefined ? [] : [objectType(schema, indent)]
    const required = schema.required ?? []
    const parts = schema.allOf.map((part) =>
      part.properties === undefined ? part : { ...part, required: [...(part.required ?? []), ...required] },
    )
    return [...parts.map((part) => typeOf(part, indent)), ...own].join(' & ')
  }
  const types = schema.types ?? (Array.isArray(schema.type) ? schema.type : schema.type === undefined ? [] : [schema.type])
  if (types.length === 0) return schema.properties === undefined ? 'unknown' : objectType(schema, indent)
  return types.map((type) => single(type, schema, indent)).join(' | ')
}

function union(choices, indent) {
  return choices.map((choice) => typeOf(choice, indent)).join(' | ')
}

function single(type, schema, indent) {
  if (type === 'null') return 'null'
  if (type === 'boolean') return 'boolean'
  if (type === 'integer' || type === 'number') return 'number'
  if (type === 'string') return schema.enum === undefined ? 'string' : schema.enum.map((value) => JSON.stringify(value)).join(' | ')
  if (type === 'array') return `(${typeOf(schema.items ?? {}, indent)})[]`
  if (type === 'object') {
    if (schema.properties === undefined) {
      return schema.additionalProperties === undefined || schema.additionalProperties === true
        ? 'Record<string, unknown>'
        : `Record<string, ${typeOf(schema.additionalProperties, indent)}>`
    }
    return objectType(schema, indent)
  }
  throw new Error(`unknown type ${type}`)
}

function objectType(schema, indent) {
  const required = new Set(schema.required ?? [])
  const inner = `${indent}  `
  const lines = Object.entries(schema.properties).map(
    ([name, property]) => `${inner}${quoted(name)}${required.has(name) ? '' : '?'}: ${typeOf(property, inner)}`,
  )
  return `{\n${lines.join('\n')}\n${indent}}`
}

function jsonContent(content) {
  if (content === undefined) return undefined
  return content['application/json'] ?? content['*/*']
}

function isObject(schema, schemas) {
  const resolved = schema.$ref === undefined ? schema : (schemas[schema.$ref.slice(COMPONENTS.length)] ?? {})
  return resolved.properties !== undefined || resolved.type === 'object'
}

function parameters(operation, place, indent, schemas, route) {
  const found = (operation.parameters ?? []).filter((parameter) => parameter.in === place)
  const object = found.find((parameter) => isObject(parameter.schema, schemas))
  if (object !== undefined) {
    throw new Error(`${route} takes the ${place} parameter ${object.name} as one object: annotate it with @ParameterObject`)
  }
  if (found.length === 0) return 'never'
  return objectType(
    {
      properties: Object.fromEntries(found.map((parameter) => [parameter.name, parameter.schema])),
      required: found.filter((parameter) => parameter.required).map((parameter) => parameter.name),
    },
    indent,
  )
}

function response(operation, indent) {
  const ok = Object.entries(operation.responses ?? {}).find(([status]) => /^2/.test(status))
  const content = ok === undefined ? undefined : jsonContent(ok[1].content)
  return content === undefined ? 'never' : typeOf(content.schema, indent)
}

function body(operation, indent) {
  const content = jsonContent(operation.requestBody?.content)
  return content === undefined ? 'never' : typeOf(content.schema, indent)
}

export function apiTypes(spec) {
  const schemas = Object.entries(spec.components?.schemas ?? {}).map(
    ([name, schema]) => `  ${JSON.stringify(name)}: ${typeOf(schema, '  ')}`,
  )
  const operations = Object.entries(spec.paths)
    .sort(([a], [b]) => a.localeCompare(b))
    .flatMap(([path, item]) =>
      METHODS.filter((method) => item[method] !== undefined).map((method) => {
        const operation = item[method]
        const route = `${method.toUpperCase()} ${path}`
        const schemas = spec.components?.schemas ?? {}
        return [
          `  ${JSON.stringify(route)}: {`,
          `    path: ${parameters(operation, 'path', '    ', schemas, route)}`,
          `    query: ${parameters(operation, 'query', '    ', schemas, route)}`,
          `    body: ${body(operation, '    ')}`,
          `    response: ${response(operation, '    ')}`,
          '  }',
        ].join('\n')
      }),
    )
  return [
    'interface Schemas {',
    ...schemas,
    '}',
    '',
    'export interface Operations {',
    ...operations,
    '}',
    '',
  ].join('\n')
}
