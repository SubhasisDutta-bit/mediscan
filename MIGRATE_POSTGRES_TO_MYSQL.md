# Migrate PostgreSQL -> MySQL (recommended steps)

This guide explains a safe way to migrate your existing PostgreSQL database to MySQL while keeping the application code unchanged.

Prerequisites
- `pgloader` installed (recommended) or access to both Postgres and MySQL servers
- MySQL server with a new, empty database created (e.g., `mediscan`)
- Credentials for Postgres and MySQL

1) Create a backup of your Postgres database (optional but recommended)

```bash
pg_dump -U <pg_user> -d <pg_db> --format=custom -f mediscan.dump
```

2) Use `pgloader` to migrate schema + data from Postgres to MySQL

Install pgloader (https://pgloader.io/) and run:

```bash
pgloader postgresql://<pg_user>:<pg_password>@<pg_host>:5432/<pg_db> mysql://<mysql_user>:<mysql_password>@<mysql_host>:3306/<mysql_db>
```

pgloader will convert data types and recreate tables in MySQL, including copying data. Review its output for any conversion warnings.

3) If you prefer SQL dumps + manual conversion
- Export schema only and data-only dumps from Postgres:

```bash
pg_dump -U <pg_user> -d <pg_db> --schema-only > schema_pg.sql
pg_dump -U <pg_user> -d <pg_db> --data-only --inserts > data_pg.sql
```

- Convert schema_pg.sql to MySQL-compatible SQL. Tools: `pg2mysql`, `mysql-workbench`, or manual edits for types (SERIAL -> AUTO_INCREMENT, BOOLEAN, ARRAYs, etc.).
- Import converted schema into MySQL and then import data.

4) Update application config
- We've added a MySQL template `src/main/resources/db.properties` and backed up Postgres config at `src/main/resources/db.properties.postgres`.
- Set `db.url`, `db.username`, `db.password` in `db.properties` to point to your MySQL instance.

5) Add MySQL JDBC dependency
- The Maven `pom.xml` has been updated to include `mysql-connector-j` so no code changes are required.

6) Verify runtime migrations
- Start the application and watch logs. The app runs `DatabaseMigrationUtil` on startup; ensure any DDL the app executes is valid on MySQL. The current migration uses common types (DOUBLE PRECISION, VARCHAR) that are accepted by MySQL.

7) Testing
- Run the app and exercise functionality thoroughly.
- Verify data integrity: row counts, key constraints, important queries.

Notes & caveats
- Differences between Postgres and MySQL SQL dialects (e.g., `SERIAL`, sequences, `ILIKE`, `ARRAY`, `JSONB`) may require manual fixes.
- Stored procedures, triggers or advanced Postgres-only features will need manual porting.
- If you hit SQL errors from app migrations, capture the failing SQL and adjust types/DDL accordingly.

If you want, I can:
- Provide a `pgloader` command tailored to your server details.
- Attempt an automated conversion of your `src/main/resources/db.properties` (already done) and run a quick scan of migration SQL in code to highlight possible incompatibilities.
