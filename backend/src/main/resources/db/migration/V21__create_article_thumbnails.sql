CREATE TABLE article_thumbnails (
    article_id uuid        PRIMARY KEY REFERENCES articles (id) ON DELETE CASCADE,
    image      bytea       NOT NULL,
    updated_at timestamptz NOT NULL DEFAULT now()
);
