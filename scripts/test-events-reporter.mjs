import { relative } from 'node:path'

export default async function* testEvents(source) {
  for await (const event of source) {
    if (event.type !== 'test:pass' && event.type !== 'test:fail') continue
    const { name, file, skip, todo, details } = event.data
    if (file === undefined || details?.type === 'suite') continue
    const status = event.type === 'test:fail' ? 'failed' : skip || todo ? 'skipped' : 'passed'
    yield `${JSON.stringify({ file: relative(process.cwd(), file), name, status })}\n`
  }
}
