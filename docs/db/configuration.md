# 構成 (`configuration`)

提供しているサービスと顧客企業との契約、依頼に結び付ける資産 (PC やライセンスなど)。バックエンドの `configuration` グループの機能 (servicecatalog、contract、asset) が持つ。

前半の主題領域の節が論理設計 (実体・属性・関連) で、後半の「物理設計」の節が表・列・制約・索引。サービスデスク全体の方針とドメインの一覧は [DB の設計書](README.md) にある。

このファイルは `node scripts/check-db-docs.mjs --write` が生成する。手で編集しない。実体と属性の論理名と説明はマイグレーション `R__comments.sql` の `COMMENT ON` (`<論理名>: <説明>`)、ドメインと主題領域は `scripts/db-domains.json` に書く。

## サービスと契約

サービス (サービス、`services`) ごとのプランとオプション、顧客企業ごとの契約。リクエストタイプが必要とするオプションもここで決める。

```mermaid
erDiagram
    service_plans["プラン"]
    service_options["オプション"]
    service_plan_options["プランが含むオプション"]
    contracts["契約"]
    contract_options["契約で足したオプション"]
    request_type_options["リクエストタイプの必要なオプション"]
    customer_companies["顧客企業 [platform]"]
    organizations["組織 [platform]"]
    services["サービス [platform]"]
    request_types["リクエストタイプ [platform]"]
    contracts ||--o{ contract_options : "契約"
    service_options ||--o{ contract_options : "オプション"
    customer_companies |o--o{ contracts : "顧客企業"
    organizations |o--o{ contracts : "組織"
    service_plans ||--o{ contracts : "プラン"
    services ||--o{ contracts : "サービス"
    service_options ||--o{ request_type_options : "必要なオプション"
    request_types ||--o| request_type_options : "リクエストタイプ"
    services ||--o{ service_options : "サービス"
    service_options ||--o{ service_plan_options : "オプション"
    service_plans ||--o{ service_plan_options : "プラン"
    services ||--o{ service_plans : "サービス"
```

### プラン (`service_plans`)

サービスの提供の水準。サービスごとに 1 つ以上あり、契約ごとに 1 つ選ぶ。同じお客様に同じサービスの契約が複数効くときは、上位のプランが効く。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プラン ID | `id` | |
| サービス | `service_id` | サービス (サービス)。サービスを作ると「標準」のプランが 1 つできる。サービスを消すとプランも消える |
| 名前 | `name` | サービスの中で、大文字と小文字を区別せずに一意 |
| 説明 | `description` | |
| 順位 | `position` | サービスの中の並び。0 が最下位で、大きいほど上位 |
| 稼働率の目標 | `availability_target` | 月の稼働率の約束 (%)。0 より大きく 100 以下で、小数第 3 位まで。空なら目標なし。顧客のレポートで、契約の稼働率と比べる |

### オプション (`service_options`)

契約に足せる、サービスの追加の機能。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| オプション ID | `id` | |
| サービス | `service_id` | サービス (サービス)。サービスを消すとオプションも消える |
| 名前 | `name` | サービスの中で、大文字と小文字を区別せずに一意 |
| 説明 | `description` | |

### プランが含むオプション (`service_plan_options`)

プランを選んだ契約に、はじめから付いているオプション。プランと同じサービスのオプションだけを含められる。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プラン | `plan_id` | プランを消すと消える |
| オプション | `option_id` | プランに含まれているオプションは消せない |

### 契約 (`contracts`)

顧客企業か組織が、サービスを受ける期間。企業の契約はその企業のすべての組織に効き、組織の契約はそのメンバーに効く。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 契約 ID | `id` | |
| サービス | `service_id` | 契約するサービス (サービス)。このアプリのサービス (システム管理部が主管部のサービス) のほかは、契約が有効なお客様だけが使える。サービスを消すと契約も消える |
| 顧客企業 | `company_id` | 契約先が顧客企業のとき。顧客企業と組織のどちらか 1 つだけを持つ。顧客企業を消すと契約も消える |
| 組織 | `organization_id` | 契約先が組織のとき。組織を消すと契約も消える |
| 開始日 | `starts_on` | |
| 終了日 | `ends_on` | 開始日より前にはできない。空なら無期限 |
| プラン | `plan_id` | 契約のサービスのプラン。契約で選ばれているプランは消せない |

### 契約で足したオプション (`contract_options`)

契約に、プランが含むものとは別に足したオプション。契約で効くオプションは、プランが含むものとこれを合わせたもの。契約のサービスのオプションだけを足せる。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 契約 | `contract_id` | 契約を消すと消える |
| オプション | `option_id` | 契約で足されているオプションは消せない |

### リクエストタイプの必要なオプション (`request_type_options`)

リクエストタイプを出すのに要る、そのサービスのオプション。リクエストタイプごとに多くとも 1 つ。契約でこのオプションが効くお客様 (プランが含むか、契約で足した) にだけリクエストタイプを出す。このアプリのサービスでは、すべてのお客様に出す。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| リクエストタイプ | `request_type_id` | リクエストタイプを消すと消える |
| 必要なオプション | `option_id` | リクエストタイプのサービスのオプション。リクエストタイプが必要としているオプションは消せない |

## 資産

お客様と自社の資産と、その種類・関係・支えるサービス。

```mermaid
erDiagram
    asset_types["資産の種類"]
    assets["資産"]
    asset_relations["資産の関係"]
    service_assets["サービスを支える資産"]
    customer_companies["顧客企業 [platform]"]
    organizations["組織 [platform]"]
    users["利用者 [platform]"]
    services["サービス [platform]"]
    assets ||--o{ asset_relations : "依存元の資産"
    assets ||--o{ asset_relations : "依存先の資産"
    customer_companies |o--o{ assets : "顧客企業"
    organizations |o--o{ assets : "組織"
    users |o--o{ assets : "利用者"
    asset_types ||--o{ assets : "種類"
    assets ||--o{ service_assets : "資産"
    services ||--o{ service_assets : "サービス"
```

### 資産の種類 (`asset_types`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 種類 ID | `id` | |
| 名前 | `name` | 大文字と小文字を区別せずに一意 |
| 属性名 | `attributes` | この種類の資産が持つ属性の名前 (20 個まで) |
| 作成日時 | `created_at` | |

### 資産 (`assets`)

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 資産 ID | `id` | |
| 種類 | `type_id` | 資産のある種類は消せない |
| 名前 | `name` | 同じ顧客 (顧客の無い資産どうしを含む) の同じ種類の中で、大文字と小文字を区別せずに一意 |
| 利用者 | `owner_id` | 利用者を消すと空になる。顧客があるときは、その顧客の組織に入っているお客様かスタッフ |
| 属性 | `attributes` | 種類の属性名ごとの値 (名前と値の組の配列) |
| 作成日時 | `created_at` | |
| 更新日時 | `updated_at` | |
| 顧客企業 | `company_id` | 資産を持つ顧客企業。企業を消すと資産も消える |
| 組織 | `organization_id` | 資産を持つ組織。組織を消すと資産も消える。顧客企業と組織は多くとも一方 (どちらも空なら自社の資産) |

### 資産の関係 (`asset_relations`)

資産どうしの依存。依存先が止まると依存元に影響が及ぶ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 関係 ID | `id` | |
| 依存元の資産 | `from_id` | 資産を消すと関係も消える |
| 依存先の資産 | `to_id` | 依存元と異なる。同じ組は 1 度だけ (逆向きは別の関係)。資産を消すと関係も消える |
| 種類 | `kind` | `DEPENDS_ON` (依存する)・`RUNS_ON` (上で動く)・`PART_OF` (一部である) |
| 作成日時 | `created_at` | |

### サービスを支える資産 (`service_assets`)

サービスと、そのサービスが動くのに要る資産の多対多の関連。資産が止まると、サービスに影響が及ぶ。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービス | `service_id` | サービス (サービス)。サービスを消すと関連も消える |
| 資産 | `asset_id` | 資産を消すと関連も消える |

## 物理設計

この節は `node scripts/check-db-docs.mjs --write` が、Flyway のマイグレーションを使い捨ての PostgreSQL に適用し、そのカタログから生成する。手で編集しない。表と列の論理名は前半の論理設計から取る。CI はマイグレーションとこの節が食い違うと失敗する。ほかのドメインの表への参照には `[ドメイン]` を付ける。DBMS とすべての表の一覧は [DB の設計書](README.md) にある。

### 表の一覧

| 表 | 論理名 | 主題領域 | 作成したマイグレーション |
| --- | --- | --- | --- |
| [`service_plans`](#service_plans) | プラン | サービスと契約 | `V93__offer_plans_and_options.sql` |
| [`service_options`](#service_options) | オプション | サービスと契約 | `V93__offer_plans_and_options.sql` |
| [`service_plan_options`](#service_plan_options) | プランが含むオプション | サービスと契約 | `V93__offer_plans_and_options.sql` |
| [`contracts`](#contracts) | 契約 | サービスと契約 | `V89__add_contracts.sql` |
| [`contract_options`](#contract_options) | 契約で足したオプション | サービスと契約 | `V94__choose_plans_in_contracts.sql` |
| [`request_type_options`](#request_type_options) | リクエストタイプの必要なオプション | サービスと契約 | `V104__merge_services_into_support_desks.sql` |
| [`asset_types`](#asset_types) | 資産の種類 | 資産 | `V20__create_assets.sql` |
| [`assets`](#assets) | 資産 | 資産 | `V20__create_assets.sql` |
| [`asset_relations`](#asset_relations) | 資産の関係 | 資産 | `V81__create_asset_relations.sql` |
| [`service_assets`](#service_assets) | サービスを支える資産 | 資産 | `V82__create_service_assets.sql` |

### サービスと契約 の表

#### service_plans

論理名: プラン / 主題領域: サービスと契約 / 作成したマイグレーション: `V93__offer_plans_and_options.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | プラン ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `description` | 説明 | `text` | NOT NULL |  |  |
| 5 | `position` | 順位 | `integer` | NOT NULL |  |  |
| 6 | `availability_target` | 稼働率の目標 | `numeric(6,3)` | NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `service_plans_availability_target_fits` | 検査 |  | `CHECK (((availability_target > (0)::numeric) AND (availability_target <= (100)::numeric)))` |
| `service_plans_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `service_plans_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_plans_name_key` | 一意 |  | `btree (service_id, lower(name))` |
| `service_plans_pkey` | 一意 | 制約 | `btree (id)` |

#### service_options

論理名: オプション / 主題領域: サービスと契約 / 作成したマイグレーション: `V93__offer_plans_and_options.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | オプション ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `description` | 説明 | `text` | NOT NULL |  |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `service_options_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `service_options_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_options_name_key` | 一意 |  | `btree (service_id, lower(name))` |
| `service_options_pkey` | 一意 | 制約 | `btree (id)` |

#### service_plan_options

論理名: プランが含むオプション / 主題領域: サービスと契約 / 作成したマイグレーション: `V93__offer_plans_and_options.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `plan_id` | プラン | `uuid` | NOT NULL |  | FK, PK |
| 2 | `option_id` | オプション | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `service_plan_options_option_id_fkey` | 外部キー | [`service_options`](#service_options) | `FOREIGN KEY (option_id) REFERENCES service_options(id)` |
| `service_plan_options_plan_id_fkey` | 外部キー | [`service_plans`](#service_plans) | `FOREIGN KEY (plan_id) REFERENCES service_plans(id) ON DELETE CASCADE` |
| `service_plan_options_pkey` | 主キー |  | `PRIMARY KEY (plan_id, option_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_plan_options_option` |  |  | `btree (option_id)` |
| `service_plan_options_pkey` | 一意 | 制約 | `btree (plan_id, option_id)` |

#### contracts

論理名: 契約 / 主題領域: サービスと契約 / 作成したマイグレーション: `V89__add_contracts.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 契約 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `service_id` | サービス | `uuid` | NOT NULL |  | FK |
| 3 | `company_id` | 顧客企業 | `uuid` | NULL |  | FK |
| 4 | `organization_id` | 組織 | `uuid` | NULL |  | FK |
| 5 | `starts_on` | 開始日 | `date` | NOT NULL |  |  |
| 6 | `ends_on` | 終了日 | `date` | NULL |  |  |
| 7 | `plan_id` | プラン | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `contracts_party_is_one` | 検査 |  | `CHECK ((num_nonnulls(company_id, organization_id) = 1))` |
| `contracts_period_is_ordered` | 検査 |  | `CHECK (((ends_on IS NULL) OR (ends_on >= starts_on)))` |
| `contracts_company_id_fkey` | 外部キー | [`customer_companies`](platform.md#customer_companies) [platform] | `FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE` |
| `contracts_organization_id_fkey` | 外部キー | [`organizations`](platform.md#organizations) [platform] | `FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE` |
| `contracts_plan_id_fkey` | 外部キー | [`service_plans`](#service_plans) | `FOREIGN KEY (plan_id) REFERENCES service_plans(id)` |
| `contracts_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `contracts_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `contracts_company` |  |  | `btree (company_id)` |
| `contracts_organization` |  |  | `btree (organization_id)` |
| `contracts_pkey` | 一意 | 制約 | `btree (id)` |
| `contracts_plan` |  |  | `btree (plan_id)` |
| `contracts_service` |  |  | `btree (service_id)` |

#### contract_options

論理名: 契約で足したオプション / 主題領域: サービスと契約 / 作成したマイグレーション: `V94__choose_plans_in_contracts.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `contract_id` | 契約 | `uuid` | NOT NULL |  | FK, PK |
| 2 | `option_id` | オプション | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `contract_options_contract_id_fkey` | 外部キー | [`contracts`](#contracts) | `FOREIGN KEY (contract_id) REFERENCES contracts(id) ON DELETE CASCADE` |
| `contract_options_option_id_fkey` | 外部キー | [`service_options`](#service_options) | `FOREIGN KEY (option_id) REFERENCES service_options(id)` |
| `contract_options_pkey` | 主キー |  | `PRIMARY KEY (contract_id, option_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `contract_options_option` |  |  | `btree (option_id)` |
| `contract_options_pkey` | 一意 | 制約 | `btree (contract_id, option_id)` |

#### request_type_options

論理名: リクエストタイプの必要なオプション / 主題領域: サービスと契約 / 作成したマイグレーション: `V104__merge_services_into_support_desks.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `request_type_id` | リクエストタイプ | `uuid` | NOT NULL |  | FK, PK |
| 2 | `option_id` | 必要なオプション | `uuid` | NOT NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `request_type_services_option_id_fkey` | 外部キー | [`service_options`](#service_options) | `FOREIGN KEY (option_id) REFERENCES service_options(id)` |
| `request_type_services_request_type_id_fkey` | 外部キー | [`request_types`](platform.md#request_types) [platform] | `FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE` |
| `request_type_options_pkey` | 主キー |  | `PRIMARY KEY (request_type_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `request_type_options_option` |  |  | `btree (option_id)` |
| `request_type_options_pkey` | 一意 | 制約 | `btree (request_type_id)` |

### 資産 の表

#### asset_types

論理名: 資産の種類 / 主題領域: 資産 / 作成したマイグレーション: `V20__create_assets.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 種類 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `name` | 名前 | `text` | NOT NULL |  |  |
| 3 | `attributes` | 属性名 | `text[]` | NOT NULL | `'{}'::text[]` |  |
| 4 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `asset_types_attributes_are_few` | 検査 |  | `CHECK ((cardinality(attributes) <= 20))` |
| `asset_types_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `asset_types_name_key` | 一意 |  | `btree (lower(name))` |
| `asset_types_pkey` | 一意 | 制約 | `btree (id)` |

#### assets

論理名: 資産 / 主題領域: 資産 / 作成したマイグレーション: `V20__create_assets.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 資産 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `type_id` | 種類 | `uuid` | NOT NULL |  | FK |
| 3 | `name` | 名前 | `text` | NOT NULL |  |  |
| 4 | `owner_id` | 利用者 | `uuid` | NULL |  | FK |
| 5 | `attributes` | 属性 | `jsonb` | NOT NULL | `'[]'::jsonb` |  |
| 6 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 7 | `updated_at` | 更新日時 | `timestamp with time zone` | NOT NULL | `now()` |  |
| 8 | `company_id` | 顧客企業 | `uuid` | NULL |  | FK |
| 9 | `organization_id` | 組織 | `uuid` | NULL |  | FK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `assets_attributes_is_array` | 検査 |  | `CHECK ((jsonb_typeof(attributes) = 'array'::text))` |
| `assets_customer_is_one` | 検査 |  | `CHECK ((num_nonnulls(company_id, organization_id) <= 1))` |
| `assets_company_id_fkey` | 外部キー | [`customer_companies`](platform.md#customer_companies) [platform] | `FOREIGN KEY (company_id) REFERENCES customer_companies(id)` |
| `assets_organization_id_fkey` | 外部キー | [`organizations`](platform.md#organizations) [platform] | `FOREIGN KEY (organization_id) REFERENCES organizations(id)` |
| `assets_owner_id_fkey` | 外部キー | [`users`](platform.md#users) [platform] | `FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE SET NULL (owner_id)` |
| `assets_type_id_fkey` | 外部キー | [`asset_types`](#asset_types) | `FOREIGN KEY (type_id) REFERENCES asset_types(id)` |
| `assets_pkey` | 主キー |  | `PRIMARY KEY (id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `assets_company` |  |  | `btree (company_id)` |
| `assets_organization` |  |  | `btree (organization_id)` |
| `assets_owner_id_idx` |  |  | `btree (owner_id)` |
| `assets_pkey` | 一意 | 制約 | `btree (id)` |
| `assets_type_customer_name_key` | 一意 |  | `btree (type_id, COALESCE(company_id, organization_id), lower(name)) NULLS NOT DISTINCT` |

#### asset_relations

論理名: 資産の関係 / 主題領域: 資産 / 作成したマイグレーション: `V81__create_asset_relations.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `id` | 関係 ID | `uuid` | NOT NULL | `uuidv7()` | PK |
| 2 | `from_id` | 依存元の資産 | `uuid` | NOT NULL |  | FK, UQ |
| 3 | `to_id` | 依存先の資産 | `uuid` | NOT NULL |  | FK, UQ |
| 4 | `kind` | 種類 | `text` | NOT NULL |  |  |
| 5 | `created_at` | 作成日時 | `timestamp with time zone` | NOT NULL | `now()` |  |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `asset_relations_join_two_assets` | 検査 |  | `CHECK ((from_id <> to_id))` |
| `asset_relations_kind_is_known` | 検査 |  | `CHECK ((kind = ANY (ARRAY['DEPENDS_ON'::text, 'RUNS_ON'::text, 'PART_OF'::text])))` |
| `asset_relations_from_id_fkey` | 外部キー | [`assets`](#assets) | `FOREIGN KEY (from_id) REFERENCES assets(id) ON DELETE CASCADE` |
| `asset_relations_to_id_fkey` | 外部キー | [`assets`](#assets) | `FOREIGN KEY (to_id) REFERENCES assets(id) ON DELETE CASCADE` |
| `asset_relations_pkey` | 主キー |  | `PRIMARY KEY (id)` |
| `asset_relations_once` | 一意 |  | `UNIQUE (from_id, to_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `asset_relations_once` | 一意 | 制約 | `btree (from_id, to_id)` |
| `asset_relations_pkey` | 一意 | 制約 | `btree (id)` |
| `asset_relations_to_id_idx` |  |  | `btree (to_id)` |

#### service_assets

論理名: サービスを支える資産 / 主題領域: 資産 / 作成したマイグレーション: `V82__create_service_assets.sql`

| # | 列 | 論理名 | 型 | NULL | 既定値 | キー |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `service_id` | サービス | `uuid` | NOT NULL |  | FK, PK |
| 2 | `asset_id` | 資産 | `uuid` | NOT NULL |  | FK, PK |

制約

| 名前 | 種類 | 参照先 | 定義 |
| --- | --- | --- | --- |
| `service_assets_asset_id_fkey` | 外部キー | [`assets`](#assets) | `FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE` |
| `service_assets_service_id_fkey` | 外部キー | [`services`](platform.md#services) [platform] | `FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE` |
| `service_assets_pkey` | 主キー |  | `PRIMARY KEY (service_id, asset_id)` |

索引

| 名前 | 一意 | 制約の索引 | 定義 |
| --- | --- | --- | --- |
| `service_assets_asset_id_idx` |  |  | `btree (asset_id)` |
| `service_assets_pkey` | 一意 | 制約 | `btree (service_id, asset_id)` |
