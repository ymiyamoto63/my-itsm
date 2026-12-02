const ON_ACTION = { a: 'NO ACTION', r: 'RESTRICT', c: 'CASCADE', n: 'SET NULL', d: 'SET DEFAULT' }
const CONSTRAINT_KIND = { p: '主キー', u: '一意', f: '外部キー', c: '検査', x: '排他' }

const HEADER_HEIGHT = 30
const ROW_HEIGHT = 18
const CHARACTER_WIDTH = 7.25
const BADGE_WIDTH = 26
const BOX_PADDING = 12

export const h = (value) =>
  String(value ?? '')
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')

export const TENANT_COLUMN = 'tenant_id'

const within = (columns, others) => columns.length > 0 && columns.every((column) => others.includes(column))

function isUniqueOn(table, columns) {
  return table.indexes.some((index) => index.unique && !index.partial && !index.expression && within(index.columns, columns))
}

export const isTenantOwnership = (relationship) =>
  relationship.columns.length === 1 && relationship.columns[0] === TENANT_COLUMN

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

export function isAssociation(table) {
  const primary = table.constraints.find((constraint) => constraint.kind === 'p')
  const foreign = table.constraints.filter((constraint) => constraint.kind === 'f')
  return (
    primary !== undefined &&
    foreign.length >= 2 &&
    foreign.every((constraint) => constraint.columns.every((column) => primary.columns.includes(column))) &&
    primary.columns.every((column) => foreign.some((constraint) => constraint.columns.includes(column)))
  )
}

export function keysOf(table) {
  const primary = new Set(table.constraints.filter((c) => c.kind === 'p').flatMap((c) => c.columns))
  const foreign = new Set(table.constraints.filter((c) => c.kind === 'f').flatMap((c) => c.columns))
  return Object.fromEntries(
    table.columns.map((column) => {
      const isPrimary = primary.has(column.name)
      const isForeign = foreign.has(column.name)
      return [column.name, isPrimary && isForeign ? 'PF' : isPrimary ? 'PK' : isForeign ? 'FK' : '']
    }),
  )
}

function boxWidth(table) {
  const longest = Math.max(table.name.length + 2, ...table.columns.map((column) => column.name.length + 1))
  return Math.ceil(BADGE_WIDTH + longest * CHARACTER_WIDTH + BOX_PADDING * 2)
}

export function erGraph(tables) {
  return {
    id: 'schema',
    layoutOptions: {
      'elk.algorithm': 'layered',
      'elk.direction': 'RIGHT',
      'elk.edgeRouting': 'ORTHOGONAL',
      'elk.layered.spacing.nodeNodeBetweenLayers': '70',
      'elk.spacing.nodeNode': '28',
      'elk.layered.spacing.edgeNodeBetweenLayers': '24',
      'elk.spacing.edgeEdge': '8',
      'elk.layered.nodePlacement.strategy': 'NETWORK_SIMPLEX',
      'elk.padding': '[top=24,left=24,bottom=24,right=24]',
    },
    children: tables.map((table) => ({
      id: table.name,
      width: boxWidth(table),
      height: HEADER_HEIGHT + table.columns.length * ROW_HEIGHT + 8,
    })),
    edges: relationshipsOf(tables)
      .filter((relationship) => relationship.known && !isTenantOwnership(relationship))
      .map((relationship) => ({ id: relationship.name, sources: [relationship.parent], targets: [relationship.child] })),
  }
}

const round = (value) => Math.round(value * 10) / 10

function pathOf(edge) {
  const points = edge.sections.flatMap((section) => [section.startPoint, ...(section.bendPoints ?? []), section.endPoint])
  return points.map((point, index) => `${index === 0 ? 'M' : 'L'}${round(point.x)} ${round(point.y)}`).join(' ')
}

const MARKERS = `<defs>
<marker id="end-one" viewBox="0 0 20 20" refX="20" refY="10" markerWidth="20" markerHeight="20" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><path d="M11 3v14M15 3v14" class="mark"/></marker>
<marker id="end-zeroOrOne" viewBox="0 0 20 20" refX="20" refY="10" markerWidth="20" markerHeight="20" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><circle cx="8" cy="10" r="3.5" class="mark hollow"/><path d="M15 3v14" class="mark"/></marker>
<marker id="end-zeroOrMany" viewBox="0 0 20 20" refX="20" refY="10" markerWidth="20" markerHeight="20" markerUnits="userSpaceOnUse" orient="auto-start-reverse"><circle cx="5" cy="10" r="3.5" class="mark hollow"/><path d="M11 10L20 3M11 10L20 17M11 10H20" class="mark"/></marker>
</defs>`

function entitySvg(node, table) {
  const keys = keysOf(table)
  const rows = table.columns
    .map((column, index) => {
      const y = round(node.y + HEADER_HEIGHT + index * ROW_HEIGHT + 13)
      const key = keys[column.name]
      const badge = key === '' ? '' : `<text x="${round(node.x + BOX_PADDING)}" y="${y}" class="badge ${key.toLowerCase()}">${key}</text>`
      const optional = column.notNull ? '' : ' optional'
      return `${badge}<text x="${round(node.x + BOX_PADDING + BADGE_WIDTH)}" y="${y}" class="column${optional}">${h(column.name)}</text>`
    })
    .join('')
  const kind = isAssociation(table) ? ' association' : ''
  return `<a href="#table-${h(table.name)}" class="entity${kind}" data-table="${h(table.name)}"><rect x="${round(node.x)}" y="${round(node.y)}" width="${node.width}" height="${node.height}" rx="6" class="box"/><path d="M${round(node.x)} ${round(node.y + HEADER_HEIGHT)}h${node.width}" class="divider"/><text x="${round(node.x + BOX_PADDING)}" y="${round(node.y + 20)}" class="title">${h(table.name)}</text>${rows}</a>`
}

export function erSvg(tables, layout) {
  const byName = new Map(tables.map((table) => [table.name, table]))
  const relationships = new Map(relationshipsOf(tables).map((relationship) => [relationship.name, relationship]))
  const edges = layout.edges
    .map((edge) => {
      const relationship = relationships.get(edge.id)
      return `<path d="${pathOf(edge)}" class="relation" data-parent="${h(relationship.parent)}" data-child="${h(relationship.child)}" marker-start="url(#end-${relationship.parentEnd})" marker-end="url(#end-${relationship.childEnd})"><title>${h(`${relationship.child}.${relationship.columns.join(', ')} → ${relationship.parent}`)}</title></path>`
    })
    .join('')
  const entities = layout.children.map((node) => entitySvg(node, byName.get(node.id))).join('')
  const width = Math.ceil(layout.width)
  const height = Math.ceil(layout.height)
  return `<svg id="er" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${width} ${height}" width="${width}" height="${height}" data-width="${width}" role="img" aria-label="ER 図">${MARKERS}<g class="relations">${edges}</g><g class="entities">${entities}</g></svg>`
}

const CARDINALITY = { one: '1', zeroOrOne: '0..1', zeroOrMany: '0..*' }

function relationshipRows(relationships) {
  return relationships
    .map(
      (relationship) =>
        `<tr><td><a href="#table-${h(relationship.parent)}">${h(relationship.parent)}</a></td><td class="num">${CARDINALITY[relationship.parentEnd]}</td><td class="num">${CARDINALITY[relationship.childEnd]}</td><td><a href="#table-${h(relationship.child)}">${h(relationship.child)}</a></td><td><code>${h(relationship.columns.join(', '))}</code> → <code>${h(relationship.parentColumns.join(', '))}</code></td><td><code>${h(relationship.onDelete)}</code></td></tr>`,
    )
    .join('')
}

function keyLabel(table, column, relationships) {
  const labels = []
  const key = keysOf(table)[column.name]
  if (key === 'PK' || key === 'PF') labels.push('PK')
  for (const relationship of relationships) {
    if (relationship.child === table.name && relationship.columns.includes(column.name)) {
      labels.push(`FK → <a href="#table-${h(relationship.parent)}">${h(relationship.parent)}</a>`)
    }
  }
  if (isUniqueOn(table, [column.name]) && key !== 'PK') labels.push('UQ')
  return labels.join('<br>')
}

const withoutSchema = (definition) => definition.replaceAll(' ON public.', ' ON ')

function tableSection(table, relationships) {
  const columns = table.columns
    .map(
      (column, index) =>
        `<tr><td class="num">${index + 1}</td><td><code>${h(column.name)}</code></td><td><code>${h(column.type)}</code></td><td class="num">${column.notNull ? 'NOT NULL' : ''}</td><td><code>${h(column.default ?? '')}</code></td><td>${keyLabel(table, column, relationships)}</td></tr>`,
    )
    .join('')
  const constraints = table.constraints
    .map(
      (constraint) =>
        `<tr><td><code>${h(constraint.name)}</code></td><td>${CONSTRAINT_KIND[constraint.kind] ?? h(constraint.kind)}</td><td><code>${h(constraint.definition)}</code></td></tr>`,
    )
    .join('')
  const indexes = table.indexes
    .map(
      (index) =>
        `<tr><td><code>${h(index.name)}</code></td><td>${index.unique ? '一意' : ''}${index.constraint ? '<span class="sub">制約による</span>' : ''}</td><td><code>${h(withoutSchema(index.definition))}</code></td></tr>`,
    )
    .join('')
  const parents = relationships.filter((r) => r.child === table.name).map((r) => r.parent)
  const children = relationships.filter((r) => r.parent === table.name).map((r) => r.child)
  const links = (names) =>
    [...new Set(names)].map((name) => `<a href="#table-${h(name)}">${h(name)}</a>`).join('、') || 'なし'
  return `<section class="table" id="table-${h(table.name)}">
<h3><code>${h(table.name)}</code>${isAssociation(table) ? '<span class="tag">中間テーブル</span>' : ''}</h3>
<p class="meta">作成: <code>${h(table.createdBy ?? '不明')}</code> · 参照先: ${links(parents)} · 参照元: ${links(children)}</p>
<div class="scroll"><table><thead><tr><th class="num">#</th><th>列</th><th>型</th><th>NULL</th><th>既定値</th><th>キー</th></tr></thead><tbody>${columns}</tbody></table></div>
<h4>制約</h4>
<div class="scroll"><table><thead><tr><th>名前</th><th>種類</th><th>定義</th></tr></thead><tbody>${constraints}</tbody></table></div>
<h4>索引</h4>
<div class="scroll"><table><thead><tr><th>名前</th><th>種類</th><th>定義</th></tr></thead><tbody>${indexes}</tbody></table></div>
</section>`
}

const STYLE = `
:root{color-scheme:light;--bg:#f7f7f5;--surface:#fff;--text:#1d1d1f;--text-2:#5a5a60;--line:#d9d9de;--accent:#1f5fd6;--pk:#a8710c;--fk:#0b7f6b;--assoc:#f1ecfb;--hl:#c43a85}
@media (prefers-color-scheme:dark){:root:not([data-theme=light]){color-scheme:dark;--bg:#151517;--surface:#1f1f23;--text:#ececef;--text-2:#a2a2aa;--line:#3a3a41;--accent:#7aa7ff;--pk:#f0c36b;--fk:#63d2b8;--assoc:#2a2338;--hl:#f19ac7}}
:root[data-theme=dark]{color-scheme:dark;--bg:#151517;--surface:#1f1f23;--text:#ececef;--text-2:#a2a2aa;--line:#3a3a41;--accent:#7aa7ff;--pk:#f0c36b;--fk:#63d2b8;--assoc:#2a2338;--hl:#f19ac7}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--text);font:14px/1.6 system-ui,-apple-system,"Segoe UI","Hiragino Sans","Noto Sans JP",sans-serif}
main{max-width:1200px;margin:0 auto;padding:24px 16px 64px}
a{color:var(--accent)}
code{font:12.5px/1.5 ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;overflow-wrap:anywhere}
h1{font-size:24px;margin:0 0 4px}
h2{font-size:19px;margin:40px 0 8px;padding-top:8px;border-top:1px solid var(--line)}
h3{font-size:16px;margin:0 0 4px;display:flex;gap:8px;align-items:center}
h4{font-size:13px;margin:16px 0 4px;color:var(--text-2)}
.lead,.meta{color:var(--text-2);margin:4px 0 12px}
.meta{font-size:13px}
nav.toc{display:flex;flex-wrap:wrap;gap:6px 14px;margin:8px 0 0;font-size:13px}
.tag{font-size:11px;font-weight:600;padding:1px 8px;border-radius:99px;background:var(--assoc);color:var(--text-2)}
.sub{display:block;font-size:11px;color:var(--text-2)}
.toolbar{display:flex;gap:8px;align-items:center;margin:8px 0;flex-wrap:wrap}
.toolbar button{font:inherit;font-size:13px;padding:4px 12px;border:1px solid var(--line);border-radius:6px;background:var(--surface);color:var(--text);cursor:pointer}
.legend{display:flex;gap:16px;flex-wrap:wrap;font-size:12.5px;color:var(--text-2)}
.legend svg{vertical-align:middle}
.canvas{overflow:auto;border:1px solid var(--line);border-radius:8px;background:var(--surface);max-height:80vh}
#er{display:block}
#er .box{fill:var(--surface);stroke:var(--line);stroke-width:1.2}
#er .association .box{fill:var(--assoc)}
#er .divider{stroke:var(--line)}
#er .title{font:600 13px ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;fill:var(--text)}
#er .column{font:12px ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;fill:var(--text)}
#er .column.optional{fill:var(--text-2)}
#er .badge{font:700 10px ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;fill:var(--fk)}
#er .badge.pk,#er .badge.pf{fill:var(--pk)}
#er .relation{fill:none;stroke:var(--text-2);stroke-width:1.2;opacity:.75}
.mark{fill:none;stroke:var(--text-2);stroke-width:1.4}
.mark.hollow{fill:var(--surface)}
#er.focus .relation{opacity:.12}
#er.focus .relation.on{opacity:1;stroke:var(--hl);stroke-width:2}
#er.focus .entity{opacity:.35}
#er.focus .entity.on{opacity:1}
#er .entity:hover .box{stroke:var(--accent);stroke-width:2}
.scroll{overflow-x:auto}
table{border-collapse:collapse;width:100%;background:var(--surface);border:1px solid var(--line);border-radius:6px;font-size:13px}
th,td{text-align:left;padding:5px 10px;border-bottom:1px solid var(--line);vertical-align:top}
th{font-size:12px;color:var(--text-2);font-weight:600;white-space:nowrap}
td.num,th.num{white-space:nowrap}
section.table{margin:28px 0;scroll-margin-top:16px}
section.table:target h3 code{background:var(--assoc);padding:0 4px;border-radius:4px}
`

const SCRIPT = `
const svg = document.getElementById('er');
const full = Number(svg.dataset.width);
let scale = 1;
const zoom = (next) => { scale = Math.min(2, Math.max(0.2, next)); svg.setAttribute('width', String(Math.round(full * scale))); svg.removeAttribute('height'); };
document.getElementById('zoom-in').addEventListener('click', () => zoom(scale * 1.25));
document.getElementById('zoom-out').addEventListener('click', () => zoom(scale / 1.25));
document.getElementById('zoom-fit').addEventListener('click', () => zoom(svg.parentElement.clientWidth / full));
for (const entity of svg.querySelectorAll('.entity')) {
  const name = entity.dataset.table;
  entity.addEventListener('mouseenter', () => {
    svg.classList.add('focus');
    entity.classList.add('on');
    for (const relation of svg.querySelectorAll('.relation')) {
      if (relation.dataset.parent !== name && relation.dataset.child !== name) continue;
      relation.classList.add('on');
      for (const other of [relation.dataset.parent, relation.dataset.child]) svg.querySelector('.entity[data-table="' + other + '"]').classList.add('on');
    }
  });
  entity.addEventListener('mouseleave', () => { svg.classList.remove('focus'); for (const on of svg.querySelectorAll('.on')) on.classList.remove('on'); });
}
`

const legendMark = (marker) =>
  `<svg width="44" height="20" viewBox="0 0 44 20" aria-hidden="true"><path d="M2 10H42" class="mark" marker-end="url(#end-${marker})"/></svg>`

export function renderDbDesign(schema, layout) {
  const relationships = relationshipsOf(schema.tables)
  const toc = schema.tables.map((table) => `<a href="#table-${h(table.name)}">${h(table.name)}</a>`).join('')
  return `<!doctype html>
<html lang="ja">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>my-itsm DB 設計</title>
<style>${STYLE}</style>
</head>
<body>
<main>
<p class="meta"><a href="./">← アーキテクチャ図</a></p>
<h1>DB 設計</h1>
<p class="lead">Flyway のマイグレーション (<code>${h(schema.migration ?? '')}</code> まで) を PostgreSQL に適用し、そのカタログから生成した。テーブル ${schema.tables.length}、リレーション ${relationships.length}。</p>
<nav class="toc"><a href="#logical">論理設計 (ER 図)</a><a href="#relationships">リレーション一覧</a><a href="#physical">物理設計</a></nav>

<h2 id="logical">論理設計 (ER 図)</h2>
<p class="lead">エンティティと属性、リレーションと多重度。親を左に、参照する子を右に置く。灰色の属性は NULL を許す。エンティティにカーソルを載せると、つながるリレーションが強調され、クリックすると物理設計に移る。</p>
<div class="toolbar"><button type="button" id="zoom-out">縮小</button><button type="button" id="zoom-in">拡大</button><button type="button" id="zoom-fit">幅に合わせる</button>
<div class="legend"><span>${legendMark('one')} ちょうど 1</span><span>${legendMark('zeroOrOne')} 0 または 1</span><span>${legendMark('zeroOrMany')} 0 以上</span><span><b style="color:var(--pk)">PK</b> 主キー · <b style="color:var(--fk)">FK</b> 外部キー · <b style="color:var(--pk)">PF</b> 主キーかつ外部キー</span></div></div>
<div class="canvas">${erSvg(schema.tables, layout)}</div>

<h2 id="relationships">リレーション一覧</h2>
<div class="scroll"><table><thead><tr><th>親</th><th>親側</th><th>子側</th><th>子</th><th>外部キー列 → 参照列</th><th>親の削除時</th></tr></thead><tbody>${relationshipRows(relationships)}</tbody></table></div>

<h2 id="physical">物理設計</h2>
<p class="lead">テーブルごとの列、型、NULL 制約、既定値、制約、索引。</p>
<nav class="toc">${toc}</nav>
${schema.tables.map((table) => tableSection(table, relationships)).join('\n')}
</main>
<script>${SCRIPT}</script>
</body>
</html>
`
}
