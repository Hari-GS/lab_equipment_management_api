Run migrations manually through PowerShell
Now you control migrations through the CLI.

From your project root, execute these commands.

First, inspect migration status:
flyway `  -url="jdbc:postgresql://localhost:5433/labvault"`
-user="YOUR_USERNAME" `  -password="YOUR_PASSWORD"`
-locations="filesystem:src/main/resources/db/migration" `
info

Second, validate migrations:
flyway `  -url="jdbc:postgresql://localhost:5433/labvault"`
-user="YOUR_USERNAME" `  -password="YOUR_PASSWORD"`
-locations="filesystem:src/main/resources/db/migration" `
validate

Third, execute pending migrations:
flyway `  -url="jdbc:postgresql://localhost:5433/labvault"`
-user="YOUR_USERNAME" `  -password="YOUR_PASSWORD"`
-locations="filesystem:src/main/resources/db/migration" `
migrate

Only migrate actually executes pending SQL migrations.
