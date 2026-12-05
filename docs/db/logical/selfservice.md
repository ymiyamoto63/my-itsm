# 論理設計書: セルフサービス

お客様が自分で解決するための記事と、ポータルに出すお知らせ。バックエンドの `selfservice` グループの機能 (knowledge、helpcenter、announcement) が持つ。

表の型、制約、索引は [物理設計書](../physical/selfservice.md) にある。サービスデスク全体の方針とドメインの一覧は [DB の設計書](../README.md) にある。

## ナレッジベース

お客様が自分で解決するための記事と、その評価・サムネイル。

```mermaid
erDiagram
    articles["記事"]
    article_feedback["記事の評価"]
    article_thumbnails["記事のサムネイル"]
    users["利用者 [platform]"]
    service_projects["サービスプロジェクト [platform]"]
    articles ||--o{ article_feedback : "記事"
    users ||--o{ article_feedback : "利用者"
    articles ||--o| article_thumbnails : "記事"
    service_projects ||--o{ articles : "プロジェクト"
```

### 記事 (`articles`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 ID | `id` | |
| プロジェクト | `project_id` | |
| 題名 | `title` | |
| 本文 | `body` | |
| 公開 | `published` | 偽なら下書きで、エージェントだけが見る |
| 更新日時 | `updated_at` | |

### 記事の評価 (`article_feedback`)

記事が役に立ったかどうかの、利用者ごとの評価。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 | `article_id` | |
| 利用者 | `user_id` | |
| 役に立った | `helpful` | |
| 更新日時 | `updated_at` | |

### 記事のサムネイル (`article_thumbnails`)

記事の一覧に出す画像。記事ごとに 1 つまで。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 | `article_id` | |
| 画像 | `image` | |
| 更新日時 | `updated_at` | |

## お知らせ

期間を決めてポータルに出す知らせ。

```mermaid
erDiagram
    announcements["お知らせ"]
    service_projects["サービスプロジェクト [platform]"]
    service_projects |o--o{ announcements : "プロジェクト"
```

### お知らせ (`announcements`)

ポータルやヘルプセンターに期間を決めて出すお知らせ。プロジェクトを決めないものはすべてのポータルに出る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| お知らせ ID | `id` | |
| プロジェクト | `project_id` | 空ならサイト全体 |
| 題名 | `title` | |
| 本文 | `body` | |
| 種類 | `tone` | `INFO` (お知らせ)・`MAINTENANCE` (保守)・`OUTAGE` (障害) |
| 表示の開始日時 | `starts_at` | |
| 表示の終了日時 | `ends_at` | 空なら終わりなし。開始より後 |
