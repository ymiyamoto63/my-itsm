# pstack の poteto-mode を使う場面

- ある程度複雑なタスクでは、pstack の poteto-mode に従って進める。複雑とは、次のどれかに当たるもの: 複数の層 (domain・application・infrastructure・web・フロントエンド) にまたがる変更、設計の判断が要る変更、小フェーズ 1 つ分の実装、原因の分からない不具合の調査。
- 1 ファイルで済む小さな修正、文言の直し、質問への答えには使わない。
- poteto-mode はモデルからは Skill ツールで呼べないので、`~/.claude/plugins/cache/cursor-plugins/pstack/<版>/skills/poteto-mode/SKILL.md` を Read して従う (版は `ls ~/.claude/plugins/cache/cursor-plugins/pstack/` で分かる)。
- AGENTS.md・リポジトリのスキル (`.claude/skills/`)・ユーザーの指示が poteto-mode と食い違うときは、そちらを正とする (PR の進め方、確かめ方、言語など)。
