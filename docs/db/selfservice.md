# セルフサービス (`selfservice`)

お客様が自分で解決するための記事と、ポータルに出すお知らせ。バックエンドの `selfservice` グループの機能 (knowledge、helpcenter、announcement) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

このファイルは `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。実体と属性の論理名と説明はマイグレーション `R__comments.sql` の `COMMENT ON` (`<論理名>: <説明>`)、ドメインと主題領域は `scripts/db-domains.json` に書く。

## ナレッジ

お客様が自分で解決するための記事と、その評価・サムネイル。

```mermaid
erDiagram
    articles["記事"]
    article_customers["記事の顧客"]
    article_feedback["記事の評価"]
    article_thumbnails["記事のサムネイル"]
    customer_companies["顧客企業 [platform]"]
    organizations["組織 [platform]"]
    users["利用者 [platform]"]
    services["サービス [platform]"]
    articles ||--o{ article_customers : "記事"
    customer_companies |o--o{ article_customers : "顧客企業"
    organizations |o--o{ article_customers : "組織"
    articles ||--o{ article_feedback : "記事"
    users ||--o{ article_feedback : "利用者"
    articles ||--o| article_thumbnails : "記事"
    services ||--o{ articles : "サービス"
```

### 記事 (`articles`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 ID | `id` | |
| サービス | `service_id` | |
| 題名 | `title` | |
| 本文 | `body` | |
| 公開 | `published` | 偽なら下書きで、エージェントだけが見る |
| 更新日時 | `updated_at` | |
| 公開範囲 | `audience` | `PUBLIC` (一般公開)・`CONTRACTED` (サービスを契約している顧客)・`CUSTOMERS` (指定した顧客)・`STAFF` (スタッフだけ) |

### 記事の顧客 (`article_customers`)

公開範囲が「指定した顧客」の記事を読める顧客企業か組織。その顧客がサービスを契約している間だけ読める。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 記事 | `article_id` | |
| 顧客企業 | `company_id` | 企業全体に見せるとき。組織とどちらか一方 |
| 組織 | `organization_id` | 組織に見せるとき。顧客企業とどちらか一方 |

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
    announcement_customers["お知らせの顧客"]
    customer_companies["顧客企業 [platform]"]
    organizations["組織 [platform]"]
    services["サービス [platform]"]
    announcements ||--o{ announcement_customers : "お知らせ"
    customer_companies |o--o{ announcement_customers : "顧客企業"
    organizations |o--o{ announcement_customers : "組織"
    services |o--o{ announcements : "サービス"
```

### お知らせ (`announcements`)

ポータルやヘルプセンターに期間を決めて出すお知らせ。サービスを決めないものはすべてのポータルに出る。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| お知らせ ID | `id` | |
| サービス | `service_id` | 空ならサイト全体 |
| 題名 | `title` | |
| 本文 | `body` | |
| 種類 | `tone` | `INFO` (お知らせ)・`MAINTENANCE` (保守)・`OUTAGE` (障害) |
| 表示の開始日時 | `starts_at` | |
| 表示の終了日時 | `ends_at` | 空なら終わりなし。開始より後 |
| メールで知らせた日時 | `notified_at` | 最後にお客様へメールで送った日時。空なら送っていない |

### お知らせの顧客 (`announcement_customers`)

サービスのお知らせを見せる顧客企業か組織。無ければ、そのサービスを使えるすべてのお客様に見せる。サービスの稼働状況も、見せる顧客のメンバーにだけ影響する。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| お知らせ | `announcement_id` | |
| 顧客企業 | `company_id` | 企業全体に見せるとき。組織とどちらか一方 |
| 組織 | `organization_id` | 組織に見せるとき。顧客企業とどちらか一方 |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`articles`](#articles) | 記事 | ナレッジ | `V14__create_articles.sql` |
| [`article_customers`](#article_customers) | 記事の顧客 | ナレッジ | `V117__add_article_audiences.sql` |
| [`article_feedback`](#article_feedback) | 記事の評価 | ナレッジ | `V15__create_article_feedback.sql` |
| [`article_thumbnails`](#article_thumbnails) | 記事のサムネイル | ナレッジ | `V21__create_article_thumbnails.sql` |
| [`announcements`](#announcements) | お知らせ | お知らせ | `V52__create_announcements.sql` |
| [`announcement_customers`](#announcement_customers) | お知らせの顧客 | お知らせ | `V114__add_announcement_customers.sql` |

### ナレッジ の表

#### articles

論理名: 記事 / 主題領域: ナレッジ / 作成したマイグレーション: `V14__create_articles.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 記事 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `title` | 題名 | `text` | NOT NULL |  |  |
| 4 | `body` | 本文 | `text` | NOT NULL |  |  |
| 5 | `published` | 公開 | `boolean` | NOT NULL | `false` |  |
| 6 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 7 | `audience` | 公開範囲 | `text` | NOT NULL | `'CONTRACTED'::text` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `articles_audience_is_known` | 検査 |  | `CHECK ((audience = ANY (ARRAY['PUBLIC'::text, 'CONTRACTED'::text, 'CUSTOMERS'::text, 'STAFF'::text])))` |
| `articles_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `articles_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `articles_pkey` | 一意 | 制約 | `btree (id)` |
| `articles_service` |  |  | `btree (service_id, updated_at DESC)` |

#### article_customers

論理名: 記事の顧客 / 主題領域: ナレッジ / 作成したマイグレーション: `V117__add_article_audiences.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `article_id` | 記事 | `uuid` | NOT NULL |  | FK |
| 2 | `company_id` | 顧客企業 | `uuid` | NULL |  | FK |
| 3 | `organization_id` | 組織 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `article_customers_customer_is_one` | 検査 |  | `CHECK ((num_nonnulls(company_id, organization_id) = 1))` |
| `article_customers_article_id_fkey` | 外部キー | [`articles`](#articles) | `FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE` |
| `article_customers_company_id_fkey` | 外部キー | [`customer_companies`](platform.md#customer_companies) [platform] | `FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE` |
| `article_customers_organization_id_fkey` | 外部キー | [`organizations`](platform.md#organizations) [platform] | `FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `article_customers_company` |  |  | `btree (company_id)` |
| `article_customers_key` | 一意 |  | `btree (article_id, COALESCE(company_id, organization_id))` |
| `article_customers_organization` |  |  | `btree (organization_id)` |

#### article_feedback

論理名: 記事の評価 / 主題領域: ナレッジ / 作成したマイグレーション: `V15__create_article_feedback.sql`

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

論理名: 記事のサムネイル / 主題領域: ナレッジ / 作成したマイグレーション: `V21__create_article_thumbnails.sql`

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
| 2 | `service_id` | サービス | `uuid` | NULL |  | FK |
| 3 | `title` | 題名 | `text` | NOT NULL |  |  |
| 4 | `body` | 本文 | `text` | NOT NULL |  |  |
| 5 | `tone` | 種類 | `text` | NOT NULL |  |  |
| 6 | `starts_at` | 表示の開始日時 | `timestamp with time zone` | NOT NULL |  |  |
| 7 | `ends_at` | 表示の終了日時 | `timestamp with time zone` | NULL |  |  |
| 8 | `notified_at` | メールで知らせた日時 | `timestamp with time zone` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `announcements_ends_after_start` | 検査 |  | `CHECK (((ends_at IS NULL) OR (ends_at > starts_at)))` |
| `announcements_tone_is_known` | 検査 |  | `CHECK ((tone = ANY (ARRAY['INFO'::text, 'MAINTENANCE'::text, 'OUTAGE'::text])))` |
| `announcements_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `announcements_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `announcements_pkey` | 一意 | 制約 | `btree (id)` |
| `announcements_service_id_idx` |  |  | `btree (service_id)` |

#### announcement_customers

論理名: お知らせの顧客 / 主題領域: お知らせ / 作成したマイグレーション: `V114__add_announcement_customers.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `announcement_id` | お知らせ | `uuid` | NOT NULL |  | FK |
| 2 | `company_id` | 顧客企業 | `uuid` | NULL |  | FK |
| 3 | `organization_id` | 組織 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `announcement_customers_customer_is_one` | 検査 |  | `CHECK ((num_nonnulls(company_id, organization_id) = 1))` |
| `announcement_customers_announcement_id_fkey` | 外部キー | [`announcements`](#announcements) | `FOREIGN KEY (announcement_id) REFERENCES announcements(id) ON DELETE CASCADE` |
| `announcement_customers_company_id_fkey` | 外部キー | [`customer_companies`](platform.md#customer_companies) [platform] | `FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE` |
| `announcement_customers_organization_id_fkey` | 外部キー | [`organizations`](platform.md#organizations) [platform] | `FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `announcement_customers_company` |  |  | `btree (company_id)` |
| `announcement_customers_key` | 一意 |  | `btree (announcement_id, COALESCE(company_id, organization_id))` |
| `announcement_customers_organization` |  |  | `btree (organization_id)` |
