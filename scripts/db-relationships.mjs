const ON_ACTION = { a: 'NO ACTION', r: 'RESTRICT', c: 'CASCADE', n: 'SET NULL', d: 'SET DEFAULT' }

const within = (columns, others) => columns.length > 0 && columns.every((column) => others.includes(column))

function isUniqueOn(table, columns) {
  return table.indexes.some((index) => index.unique && !index.partial && !index.expression && within(index.columns, columns))
}

export function relationshipsOf(tables) {
  const byName = new Map(tables.map((table) => [table.name, table]))
  return tables.flatMap((table) =>
    table.constraints
      .filter((constraint) => constraint.kind === 'f')
      .map((constraint) => {
        const optional = constraint.columns.some(
          (name) => !table.columns.find((column) => column.name === name)?.notNull,
        )
        const unique = isUniqueOn(table, constraint.columns)
        return {
          name: constraint.name,
          child: table.name,
          columns: constraint.columns,
          parent: constraint.references.table,
          parentColumns: constraint.references.columns,
          parentEnd: optional ? 'zeroOrOne' : 'one',
          childEnd: unique ? 'zeroOrOne' : 'zeroOrMany',
          onDelete: ON_ACTION[constraint.references.onDelete] ?? constraint.references.onDelete,
          known: byName.has(constraint.references.table),
        }
      }),
  )
}
