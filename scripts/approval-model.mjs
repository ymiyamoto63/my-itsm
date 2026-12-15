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

function search(start, keyOf, nextStates, problemsOf) {
  const parents = new Map([[keyOf(start), null]])
  const queue = [start]
  const found = new Map()
  const graph = new Map()
  while (queue.length > 0) {
    const state = queue.shift()
    const moves = nextStates(state)
    graph.set(keyOf(state), { state, nexts: moves.map(([, next]) => keyOf(next)) })
    for (const reason of problemsOf(state)) {
      if (found.has(reason)) continue
      const trace = []
      for (let key = keyOf(state); parents.get(key) !== null; key = parents.get(key)[1]) trace.unshift(parents.get(key)[0])
      found.set(reason, trace)
    }
    for (const [label, next] of moves) {
      const key = keyOf(next)
      if (!parents.has(key)) {
        parents.set(key, [label, keyOf(state)])
        queue.push(next)
      }
    }
  }
  return { states: parents.size, problems: [...found].map(([reason, trace]) => ({ reason, trace })), graph }
}

export function explore({ locked }) {
  const reasons = (state) => {
    const reason = stuckReason(state)
    return reason === null ? [] : [reason]
  }
  const { states, problems } = search({ ...initial, finished: [] }, keyOf, (state) => nextStates(state, locked), reasons)
  return { states, problems }
}

export const ROSTER = { needed: 2, approvers: ['a1', 'a2'], others: ['d', 'x'], maxApprovers: 3 }

const PEOPLE = [...ROSTER.approvers, ...ROSTER.others]

const rosterStart = { outcome: null, approvers: ROSTER.approvers, approvedBy: [], decisions: [], delegations: {} }

const waitsOn = (state, person) => state.approvers.includes(person) && !state.approvedBy.includes(person)

export function slotFor(state, person) {
  if (state.decisions.some((decision) => decision.person === person)) return null
  if (state.approvers.includes(person)) return waitsOn(state, person) ? person : null
  return (
    Object.entries(state.delegations)
      .filter(([, deputy]) => deputy === person)
      .map(([delegator]) => delegator)
      .find((delegator) => waitsOn(state, delegator)) ?? null
  )
}

const involves = (state, person) =>
  state.approvers.includes(person) ||
  Object.entries(state.delegations).some(([delegator, deputy]) => deputy === person && state.approvers.includes(delegator))

function rosterMoves(state) {
  if (state.outcome !== null) return []
  const moves = []
  for (const person of PEOPLE) {
    const slot = slotFor(state, person)
    if (slot !== null) {
      const decisions = [...state.decisions, { person, slot }]
      const enough = state.approvedBy.length + 1 >= ROSTER.needed
      moves.push([
        `${person} approves for ${slot}`,
        enough ? { ...state, outcome: 'APPROVED', decisions } : { ...state, approvedBy: [...state.approvedBy, slot], decisions },
      ])
      moves.push([`${person} declines for ${slot}`, { ...state, outcome: 'DECLINED', decisions }])
    }
    if (!involves(state, person) && state.approvers.length < ROSTER.maxApprovers) {
      moves.push([`staff adds ${person}`, { ...state, approvers: [...state.approvers, person] }])
    }
    if (waitsOn(state, person) && state.approvers.length - 1 >= ROSTER.needed) {
      moves.push([`staff removes ${person}`, { ...state, approvers: state.approvers.filter((name) => name !== person) }])
    }
    for (const deputy of PEOPLE) {
      if (deputy !== person && state.delegations[person] !== deputy) {
        moves.push([`${person} delegates to ${deputy}`, { ...state, delegations: { ...state.delegations, [person]: deputy } }])
      }
    }
    if (person in state.delegations) {
      const delegations = { ...state.delegations }
      delete delegations[person]
      moves.push([`${person} clears the delegation`, { ...state, delegations }])
    }
  }
  return moves
}

const rosterKey = (state) =>
  JSON.stringify([
    state.outcome,
    [...state.approvers].sort(),
    [...state.approvedBy].sort(),
    state.decisions.map(({ person, slot }) => `${person}:${slot}`).sort(),
    Object.entries(state.delegations).sort(),
  ])

export function rosterProblems(state) {
  const found = []
  if (new Set(state.approvedBy).size !== state.approvedBy.length) found.push('a slot counted twice')
  const people = new Set(state.decisions.map(({ person }) => person)).size
  if (state.outcome === 'APPROVED' && people < ROSTER.needed) {
    found.push(`approved by ${people} person for ${ROSTER.needed} approvals`)
  }
  if (state.outcome === null && state.approvers.length < ROSTER.needed) found.push('fewer approvers than approvals needed')
  return found
}

function cannotReach(graph, isGoal) {
  const reaching = new Set([...graph].filter(([, { state }]) => isGoal(state)).map(([key]) => key))
  let grew = true
  while (grew) {
    grew = false
    for (const [key, { nexts }] of graph) {
      if (!reaching.has(key) && nexts.some((next) => reaching.has(next))) {
        reaching.add(key)
        grew = true
      }
    }
  }
  return graph.size - reaching.size
}

export function exploreRoster() {
  const { states, problems, graph } = search(rosterStart, rosterKey, rosterMoves, rosterProblems)
  return { states, problems, undecidable: cannotReach(graph, (state) => state.outcome !== null) }
}

const BACKEND = 'backend/src/main/java/com/example/backend/servicedesk'

export const COVERED = [
  { file: `${BACKEND}/approval/application/ApprovalDesk.java`, method: 'decide', first: /^ServiceRequest request = locks\.lock\(/, assumes: '決裁は依頼の行をロックしてから読み直す' },
  { file: `${BACKEND}/approver/application/ApproverRoster.java`, method: 'add', first: /^ServiceRequest request = changes\.editable\(/, assumes: '承認者の追加は依頼の行をロックしてから読み直す' },
  { file: `${BACKEND}/approver/application/ApproverRoster.java`, method: 'remove', first: /^ServiceRequest request = changes\.editable\(/, assumes: '承認者の削除は依頼の行をロックしてから読み直す' },
  { file: `${BACKEND}/request/domain/PendingApproval.java`, method: 'slotFor', first: /^if \(voters\.contains\(user\.id\(\)\)\)/, assumes: '決裁した人には枠を渡さない (1 人 1 票)' },
]

export function firstStatement(source, method) {
  const start = source.search(new RegExp(`\\n    public [^\\n(]*\\b${method}\\(`))
  if (start < 0) return null
  const open = source.indexOf('{', source.indexOf(')', start))
  return source.slice(open + 1).trimStart()
}

export function codeProblems(read) {
  return COVERED.filter(({ file, method, first }) => {
    const statement = firstStatement(read(file), method)
    return statement === null || !first.test(statement)
  }).map(({ file, method, assumes }) => `${file} の ${method} がモデルの前提 (${assumes}) から外れた: コードを戻すか、モデルを直してから COVERED を更新する`)
}
