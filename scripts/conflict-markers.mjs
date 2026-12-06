const MARKER = /^(<{7}|>{7}|\|{7})( |$)/

export function conflictMarkers(path, source) {
  return source
    .split('\n')
    .flatMap((line, index) => (MARKER.test(line) ? [`${path}:${String(index + 1)}: 衝突を解いたときの印が残っている`] : []))
}
