import type { CustomerReport } from './api'

type SlaResult = CustomerReport['contracts'][number]['sla'][number]

export interface CustomerTotals {
  created: number
  resolved: number
  sla: SlaResult[]
  ratings: number[]
  availability: { met: number; missed: number }
}

export function monthPeriod(month: string): { from: string; to: string } {
  const [year = 0, monthNumber = 1] = month.split('-').map(Number)
  const lastDay = new Date(Date.UTC(year, monthNumber, 0)).getUTCDate()
  return { from: `${month}-01`, to: `${month}-${String(lastDay).padStart(2, '0')}` }
}

export function currentMonth(today: Date): string {
  return `${String(today.getFullYear())}-${String(today.getMonth() + 1).padStart(2, '0')}`
}

export function ratingAverage(ratings: number[]): { count: number; average: number | null } {
  const count = ratings.reduce((sum, value) => sum + value, 0)
  const total = ratings.reduce((sum, value, index) => sum + value * (index + 1), 0)
  return { count, average: count === 0 ? null : total / count }
}

export function totalsOf(report: CustomerReport): CustomerTotals {
  const sla = new Map<string, SlaResult>()
  for (const row of report.contracts.flatMap((contract) => contract.sla)) {
    const known = sla.get(row.metric) ?? { metric: row.metric, met: 0, breached: 0 }
    sla.set(row.metric, {
      metric: row.metric,
      met: known.met + row.met,
      breached: known.breached + row.breached,
    })
  }
  return {
    created: report.contracts.reduce((sum, contract) => sum + contract.created, 0),
    resolved: report.contracts.reduce((sum, contract) => sum + contract.resolved, 0),
    sla: [...sla.values()],
    availability: {
      met: report.contracts.filter((contract) => contract.availability?.met === true).length,
      missed: report.contracts.filter((contract) => contract.availability?.met === false).length,
    },
    ratings: [0, 1, 2, 3, 4].map((index) =>
      report.contracts.reduce((sum, contract) => sum + (contract.ratings[index] ?? 0), 0),
    ),
  }
}
