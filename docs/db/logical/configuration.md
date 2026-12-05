# 論理設計書: 構成

提供しているサービスと顧客企業との契約、依頼に結び付ける資産 (PC やライセンスなど)。バックエンドの `configuration` グループの機能 (servicecatalog、contract、asset) が持つ。

表の型、制約、索引は [物理設計書](../physical/configuration.md) にある。サービスデスク全体の方針とドメインの一覧は [DB の設計書](../README.md) にある。

## サービスと契約

提供しているサービスと、そのプランとオプション、顧客企業ごとの契約。依頼タイプがどのサービスの依頼を受け付けるかもここで決める。

```mermaid
erDiagram
    services["サービス"]
    service_plans["プラン"]
    service_options["オプション"]
    service_plan_options["プランが含むオプション"]
    contracts["契約"]
    contract_options["契約で足したオプション"]
    request_type_services["依頼タイプの受け付けるサービス"]
    customer_companies["顧客企業 [platform]"]
    organizations["組織 [platform]"]
    request_types["依頼タイプ [platform]"]
    service_projects["サービスプロジェクト [platform]"]
    users["利用者 [platform]"]
    contracts ||--o{ contract_options : "契約"
    service_options ||--o{ contract_options : "オプション"
    customer_companies |o--o{ contracts : "顧客企業"
    organizations |o--o{ contracts : "組織"
    service_plans ||--o{ contracts : "プラン"
    services ||--o{ contracts : "サービス"
    service_options |o--o{ request_type_services : "必要なオプション"
    request_types ||--o| request_type_services : "依頼タイプ"
    services ||--o{ request_type_services : "サービス"
    services ||--o{ service_options : "サービス"
    service_options ||--o{ service_plan_options : "オプション"
    service_plans ||--o{ service_plan_options : "プラン"
    services ||--o{ service_plans : "サービス"
    service_projects |o--o{ services : "受け付けるヘルプデスク"
    users |o--o{ services : "責任者"
```

### サービス (`services`)

サービスカタログに載せる、組織が提供するサービス。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| サービス ID | `id` | |
| 名前 | `name` | 大文字と小文字を区別せずに一意 |
| 説明 | `description` | |
| 重要度 | `tier` | `TIER_1` (最も重要) から `TIER_4` |
| 責任者 | `owner_id` | 選ぶときはエージェントか管理者。後でロールが変わっても、管理者が変えるまで残る。利用者を消すと空になる。空でもよい |
| 受け付けるヘルプデスク | `help_desk_id` | このサービスの依頼を受け付けるプロジェクト。1 つのサービスは多くとも 1 つのヘルプデスクが受け付ける。プロジェクトを消すと空になる。空でもよい (契約はできるが依頼は受け付けない) |

### プラン (`service_plans`)

サービスの提供の水準。サービスごとに 1 つ以上あり、契約ごとに 1 つ選ぶ。同じお客様に同じサービスの契約が複数効くときは、上位のプランが効く。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| プラン ID | `id` | |
| サービス | `service_id` | サービスを消すとプランも消える |
| 名前 | `name` | サービスの中で、大文字と小文字を区別せずに一意 |
| 説明 | `description` | |
| 順位 | `position` | サービスの中の並び。0 が最下位で、大きいほど上位 |

### オプション (`service_options`)

契約に足せる、サービスの追加の機能。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| オプション ID | `id` | |
| サービス | `service_id` | サービスを消すとオプションも消える |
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
| サービス | `service_id` | サービスを消すと契約も消える |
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

### 依頼タイプの受け付けるサービス (`request_type_services`)

依頼タイプで受け付けるサービス。依頼タイプごとに多くとも 1 つ。ポータルが `CONTRACTED` のプロジェクトでは、このサービスの契約が有効なお客様にだけ依頼タイプを出す。

| 属性 | 列 | 説明 |
| --- | --- | --- |
| 依頼タイプ | `request_type_id` | 依頼タイプを消すと消える |
| サービス | `service_id` | サービスを消すと消える |
| 必要なオプション | `option_id` | このサービスのオプション。空でなければ、契約でこのオプションが効くお客様 (プランが含むか、契約で足した) にだけ依頼タイプを出す。依頼タイプが必要としているオプションは消せない |

## 資産

組織の資産と、その種類・関係・支えるサービス。

```mermaid
erDiagram
    asset_types["資産の種類"]
    assets["資産"]
    asset_relations["資産の関係"]
    service_assets["サービスを支える資産"]
    users["利用者 [platform]"]
    services["サービス"]
    assets ||--o{ asset_relations : "依存元の資産"
    assets ||--o{ asset_relations : "依存先の資産"
    users |o--o{ assets : "持ち主"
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
| 名前 | `name` | 種類の中で大文字と小文字を区別せずに一意 |
| 持ち主 | `owner_id` | 利用者を消すと空になる |
| 属性 | `attributes` | 種類の属性名ごとの値 (名前と値の組の配列) |
| 作成日時 | `created_at` | |
| 更新日時 | `updated_at` | |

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
| サービス | `service_id` | サービスを消すと関連も消える |
| 資産 | `asset_id` | 資産を消すと関連も消える |
