SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO reply_templates (project_id, name, body)
SELECT p.id, t.name, t.body
FROM service_projects p
CROSS JOIN (VALUES
    ('受付のお知らせ', E'{報告者} 様\n\nお問い合わせ「{要約}」({依頼番号}) を受け付けました。担当の{自分}が確認し、あらためてご連絡します。'),
    ('パスワードの再設定', E'{報告者} 様\n\nパスワードは https://account.example.com/reset から再設定できます。うまくいかないときは、この依頼に返信してください。\n\n{自分}')
) AS t (name, body)
WHERE p.key = 'NET'
ON CONFLICT (project_id, name) DO NOTHING;
