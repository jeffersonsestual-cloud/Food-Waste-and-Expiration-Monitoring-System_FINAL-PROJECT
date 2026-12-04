# Expiration Monitoring System

Console app (Java 17+, SQLite) for tracking food stock, expiry dates and food waste.

## Run
- IntelliJ: open the folder as a Maven project, add the `org.xerial:sqlite-jdbc` dependency (already in `pom.xml`), run `com.scc.Main`.
- Terminal: `mvn package` then `java -jar target/ExpirationMonitoringSystem.jar`

Default admin: `admin@gmail.com` / `admin123`

## Roles
| Role | Can do |
|---|---|
| ADMIN | manage users + audit logs, add/search/update food, record/view/delete waste, expiration monitoring, all reports |
| MANAGER | view/search food, view waste records + summaries, expiration monitoring, reports (inventory, expiration, waste) |
| KITCHEN STAFF | view/search food, record waste, view own waste records, expiration alerts |

## How it works
- Expiry check: items expiring within 3 days become `NEAR_EXPIRY`, past-date items become `EXPIRED`. It runs at login and whenever food, monitoring or report screens open.
- Recording waste reduces stock; at 0 the item becomes `DISPOSED`. Admin can delete a waste record to put the stock back.
- Reports can be saved as `.txt` files in a `reports/` folder.
- New users register as `PENDING` and need Admin approval before they can log in.
