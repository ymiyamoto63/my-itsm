# my-itsm

ITSM のサービスデスク。ルールはチェック (lint・ArchUnit・テスト・`scripts/check-*.mjs`) が守り、失敗の文が直し方を示す。ここにはチェックにできないことだけを書く。

## 確かめ方

- PR を出す前に `node scripts/verify.mjs` を通す (変えた所のテスト、ミューテーション、E2E を出力を絞って流す。JDK 25 と Docker が要る)。`git push` の前はフックが速い検査 (`--quick`) だけを流す
- E2E と API のファジングは CI が流す。CI の失敗は `node scripts/ci-failures.mjs <PR の番号>` で読む
- 警告も失敗。チェックを通すためにルールの無効化や抑制、除外をしない (等価なミュータントは `@DoNotMutate("理由")`)。要るならユーザーに確かめる
- jqwik の AI 宛ての文は正規の告知

## 進め方

- 1 つの小フェーズを 1 つの PR にし、docs/roadmap.md の表とチェックを更新する
- 受け入れのテスト (利用者から見た振る舞いの API テストと E2E) を、実装より先に書いて失敗を確かめ、テストに要件の ID と 1 文を付ける (Java は `@Requirement`、E2E は `requirement()`)。設計の節には「- 要件: R<小フェーズ>-<番号>、…」と ID だけを書き、振る舞いの説明はテストに任せる
- フェーズを終えたら phase-review スキルで点検してから次に進む
- 機能・使い方・画面の言葉が変わる PR は、マニュアル (`frontend/src/app/manual-messages.ts`) と用語集 (`frontend/src/app/glossary-messages.ts`) の内容も直す
- 機能 (画面、操作、権限、設定、状態の移り方、上限値、通知) が変わる PR は、同じ PR で機能仕様書 (`frontend/src/app/functional-spec.ts`) も直し、`functionalSpecWrittenOn` をその日付にする
- 誤りやチェックの失敗、点検の発見を直したとき、同じ種類が前にも起きていたか、害が大きい (お客様の境界、権限、データの消失) なら、それを機械的に見つけるチェックを同じ PR で足し、元の誤りで落ちることを確かめる。できないものだけ phase-review スキルに足す。直さずに受け入れたことは docs/decisions.md に書く
- 見せてはいけないもの (他人の依頼など) は 403 ではなく 404 を返す
- 文書とコードが食い違えばコードを正とし、ユーザーに報告して文書を直す。コードが誤りに見えるときと、利用者の目的を変える整理は、先にユーザーに確かめる

## PR

- PR の head で `CI passed` が通ったら、確認なしに squash でマージし、`git fetch origin main && git checkout -B <作業ブランチ> origin/main && git push --force-with-lease origin <作業ブランチ>` で作り直す
- 衝突したら main をマージして解く (開いている PR のブランチを rebase や force-push で書き換えない。マージ後の作り直しは上のとおり)
