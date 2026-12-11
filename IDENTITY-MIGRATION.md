# Identity uniqueness deployment prerequisite

The application serializes registration and profile email changes by locking the existing admin user row for the transaction. All application instances must run this version. This does not protect against old application instances, manual writes, or other database clients. A database-level shared identifier namespace with a unique normalized identifier and a foreign key to users is required for a durable cross-writer guarantee; deploy it only after review, with all writers updated to maintain it atomically.

Before any migration, run a read-only collision audit on a protected copy, never against production from a development test:

```sql
SELECT normalized_identifier, COUNT(DISTINCT user_id)
FROM (
  SELECT lower(trim(username)) AS normalized_identifier, id AS user_id FROM users
  UNION ALL
  SELECT lower(trim(email)), id FROM users WHERE email IS NOT NULL AND trim(email) <> ''
) identities
GROUP BY normalized_identifier
HAVING COUNT(DISTINCT user_id) > 1;
```

Resolve any returned collisions with the affected users before enabling a unique shared namespace. Do not automatically rename, merge, or remove accounts. Review PostgreSQL collation and Unicode case-folding against application and database behavior. Restrict direct database writes and stop old application versions during rollout. Keep a verified backup and a reviewed rollback plan. No migration is executed by this repository.

Production startup requires `DDL_AUTO=validate`, `APP_ENVIRONMENT=production`, exact HTTPS CORS origins, and a PostgreSQL JDBC URL using `sslmode=verify-full`. Verify the existing schema and trusted CA setup in a protected staging environment before deploying; `validate` may prevent startup if the schema is incompatible.
