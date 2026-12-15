CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE FUNCTION request_search_text(
    summary text,
    details text,
    original_key text,
    original_reporter text,
    original_customer text,
    original_assignee text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE
    RETURN lower(normalize(
        summary || E'\n' || details
            || E'\n' || coalesce(original_key, '')
            || E'\n' || coalesce(original_reporter, '')
            || E'\n' || coalesce(original_customer, '')
            || E'\n' || coalesce(original_assignee, ''),
        NFKC));

CREATE INDEX service_requests_search_idx ON service_requests USING gin (
    request_search_text(summary, details, original_key, original_reporter, original_customer, original_assignee)
        gin_trgm_ops);

CREATE INDEX request_comments_search_idx ON request_comments USING gin ((lower(normalize(body, NFKC))) gin_trgm_ops);
