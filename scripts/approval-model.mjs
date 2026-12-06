export const NEEDED = 2
export const APPROVERS = ['a1', 'a2', 'a3']
export const STAFF = ['s1', 's2']

const initial = { pending: true, approvers: APPROVERS, approvedBy: [], reading: {} }

const awaits = (state, approver) => state.approvers.includes(approver) && !state.approvedBy.includes(approver)
const removable = (state, approver) => awaits(state, approver) && state.approvers.length - 1 >= NEEDED

function decide(state, approver, decision, seenApprovals) {
  if (decision === 'DECLINED' || seenApprovals + 1 >= NEEDED) return { ...state, pending: false }
  if (!state.pending || !state.approvers.includes(approver)) return state
  return { ...state, approvedBy: [...state.approvedBy, approver] }
}

const remove = (state, approver) => ({ ...state, approvers: state.approvers.filter((name) => name !== approver) })

function intents(state) {
  const found = []
  if (!state.pending) return found
  for (const approver of APPROVERS) {
    if (!awaits(state, approver)) continue
    for (const decision of ['APPROVED', 'DECLINED']) {
      found.push({ actor: approver, label: `${approver} ${decision}`, check: () => awaits(state, approver), apply: (now) => decide(now, approver, decision, state.approvedBy.length) })
    }
  }
  for (const staff of STAFF) {
    for (const approver of APPROVERS) {
      if (removable(state, approver)) found.push({ actor: staff, label: `${staff} removes ${approver}`, apply: (now) => remove(now, approver) })
    }
  }
  return found
}

function nextStates(state, locked) {
  const moves = []
  for (const [actor, write] of Object.entries(state.reading)) {
    const reading = { ...state.reading }
    delete reading[actor]
    moves.push([`${write.label} (writes)`, { ...write.apply(state), reading, finished: [...(state.finished ?? []), actor] }])
  }
  if (Object.keys(state.reading).length > 0 && locked) return moves
  for (const intent of intents(state)) {
    if (intent.actor in state.reading || (state.finished ?? []).includes(intent.actor)) continue
    if (locked) {
      moves.push([intent.label, { ...intent.apply(state), finished: [...(state.finished ?? []), intent.actor] }])
    } else {
      moves.push([`${intent.label} (reads)`, { ...state, reading: { ...state.reading, [intent.actor]: { label: intent.label, apply: intent.apply } } }])
    }
  }
  return moves
}

export function stuckReason(state) {
  if (!state.pending || Object.keys(state.reading).length > 0) return null
  if (state.approvedBy.length >= NEEDED) return `${state.approvedBy.length} approvals of ${NEEDED} needed, still waiting`
  const waiting = state.approvers.filter((name) => !state.approvedBy.includes(name)).length
  if (state.approvedBy.length + waiting < NEEDED) return `${state.approvers.length} approvers left for ${NEEDED} approvals`
  return null
}

const keyOf = (state) =>
  JSON.stringify([state.pending, state.approvers, state.approvedBy, Object.entries(state.reading).map(([actor, write]) => [actor, write.label]).sort(), [...(state.finished ?? [])].sort()])

export function explore({ locked }) {
  const start = { ...initial, finished: [] }
  const parents = new Map([[keyOf(start), null]])
  const queue = [start]
  const problems = new Map()
  while (queue.length > 0) {
    const state = queue.shift()
    const reason = stuckReason(state)
    if (reason !== null && !problems.has(reason)) {
      const trace = []
      for (let key = keyOf(state); parents.get(key) !== null; key = parents.get(key)[1]) trace.unshift(parents.get(key)[0])
      problems.set(reason, trace)
    }
    for (const [label, next] of nextStates(state, locked)) {
      const key = keyOf(next)
      if (!parents.has(key)) {
        parents.set(key, [label, keyOf(state)])
        queue.push(next)
      }
    }
  }
  return { states: parents.size, problems: [...problems].map(([reason, trace]) => ({ reason, trace })) }
}
