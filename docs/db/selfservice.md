# セルフサービス (`selfservice`)

お客様が自分で解決するための記事と、ポータルに出すお知らせ。バックエンドの `selfservice` グループの機能 (knowledge、helpcenter、announcement) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

## ナレッジベース

お客様が自分で解決するための記事と、その評価・サムネイル。

```mermaid
erDiagram
    articles["記事"]
    article_feedback["記事の評価"]
    article_thumbnails["記事のサムネイル"]
    users["利用者 [platform]"]
    support_desks["サポート窓口 [platform]"]
    articles ||--o{ article_feedback : "記事"
    users ||--o{ article_feedback : "利用者"
    articles ||--o| article_thumbnails : "記事"
    support_desks ||--o{ articles : "サポート窓口"
```

### 記事 (`articles`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 ID | `id` | |
| サポート窓口 | `support_desk_id` | |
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
    support_desks["サポート窓口 [platform]"]
    support_desks |o--o{ announcements : "サポート窓口"
```

### お知らせ (`announcements`)

ポータルやヘルプセンターに期間を決めて出すお知らせ。サポート窓口を決めないものはすべてのポータルに出る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| お知らせ ID | `id` | |
| サポート窓口 | `support_desk_id` | 空ならサイト全体 |
| 題名 | `title` | |
| 本文 | `body` | |
| 種類 | `tone` | `INFO` (お知らせ)・`MAINTENANCE` (保守)・`OUTAGE` (障害) |
| 表示の開始日時 | `starts_at` | |
| 表示の終了日時 | `ends_at` | 空なら終わりなし。開始より後 |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`articles`](#articles) | 記事 | ナレッジベース | `V14__create_articles.sql` |
| [`article_feedback`](#article_feedback) | 記事の評価 | ナレッジベース | `V15__create_article_feedback.sql` |
| [`article_thumbnails`](#article_thumbnails) | 記事のサムネイル | ナレッジベース | `V21__create_article_thumbnails.sql` |
| [`announcements`](#announcements) | お知らせ | お知らせ | `V52__create_announcements.sql` |

### ナレッジベース の表

#### articles

論理名: 記事 / 主題領域: ナレッジベース / 作成したマイグレーション: `V14__create_articles.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 記事 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `support_desk_id` | サポート窓口 | `uuid` | NOT NULL |  | FK |
| 3 | `title` | 題名 | `text` | NOT NULL |  |  |
| 4 | `body` | 本文 | `text` | NOT NULL |  |  |
| 5 | `published` | 公開 | `boolean` | NOT NULL | `false` |  |
| 6 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `articles_support_desk_id_fkey` | 外部キー | [`support_desks`](platform.md#support_desks) [platform] | `FOREIGN KEY (support_desk_id) REFERENCES support_desks(id) ON DELETE CASCADE` |
| `articles_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `articles_pkey` | 一意 | 制約 | `btree (id)` |
| `articles_support_desk` |  |  | `btree (support_desk_id, updated_at DESC)` |

#### article_feedback

論理名: 記事の評価 / 主題領域: ナレッジベース / 作成したマイグレーション: `V15__create_article_feedback.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `article_id` | 記事 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `user_id` | 利用者 | `uuid` | NOT NULL |  | FK, PK |
| 3 | `helpful` | 役に立った | `boolean` | NOT NULL |  |  |
| 4 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `article_feedback_article_id_fkey` | 外部キー | [`articles`](#articles) | `FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE` |
| `article_feedback_user_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE` |
| `article_feedback_pkey` | 主キー |  | `PRIMARY KEY (article_id, user_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `article_feedback_pkey` | 一意 | 制約 | `btree (article_id, user_id)` |
| `article_feedback_user_id_idx` |  |  | `btree (user_id)` |

#### article_thumbnails

論理名: 記事のサムネイル / 主題領域: ナレッジベース / 作成したマイグレーション: `V21__create_article_thumbnails.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `article_id` | 記事 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `image` | 画像 | `bytea` | NOT NULL |  |  |
| 3 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `article_thumbnails_article_id_fkey` | 外部キー | [`articles`](#articles) | `FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE` |
| `article_thumbnails_pkey` | 主キー |  | `PRIMARY KEY (article_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `article_thumbnails_pkey` | 一意 | 制約 | `btree (article_id)` |

### お知らせ の表

#### announcements

論理名: お知らせ / 主題領域: お知らせ / 作成したマイグレーション: `V52__create_announcements.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | お知らせ ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `support_desk_id` | サポート窓口 | `uuid` | NULL |  | FK |
| 3 | `title` | 題名 | `text` | NOT NULL |  |  |
| 4 | `body` | 本文 | `text` | NOT NULL |  |  |
| 5 | `tone` | 種類 | `text` | NOT NULL |  |  |
| 6 | `starts_at` | 表示の開始日時 | `timestamp with time zone` | NOT NULL |  |  |
| 7 | `ends_at` | 表示の終了日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `announcements_ends_after_start` | 検査 |  | `CHECK (((ends_at IS NULL) OR (ends_at > starts_at)))` |
| `announcements_tone_is_known` | 検査 |  | `CHECK ((tone = ANY (ARRAY['INFO'::text, 'MAINTENANCE'::text, 'OUTAGE'::text])))` |
| `announcements_support_desk_id_fkey` | 外部キー | [`support_desks`](platform.md#support_desks) [platform] | `FOREIGN KEY (support_desk_id) REFERENCES support_desks(id) ON DELETE CASCADE` |
| `announcements_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `announcements_pkey` | 一意 | 制約 | `btree (id)` |
| `announcements_support_desk_id_idx` |  |  | `btree (support_desk_id)` |
