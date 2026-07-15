# AGENTS.md — ticketassignment

## Project Purpose
A Spring Boot headless daemon that **auto-assigns unassigned ServiceNow incidents** in a given group to a fixed target user. There is no REST controller or UI — the application entry point is a scheduled job.

## Architecture Overview

```
TicketAssignmentScheduler (cron every 3 min)
  └── ServiceNowService.reassignTickets()
        └── ServiceNowClient
              ├── GET  /api/now/table/incident  (fetch unassigned tickets in group)
              └── PUT  /api/now/table/incident/{sys_id}  (assign ticket to user)
```

- **`scheduler/`** — triggers the job; single `@Scheduled(cron = "0 */3 * * * *")` method.
- **`service/`** — business logic; reads config values and iterates tickets.
- **`client/`** — all HTTP calls to ServiceNow REST Table API; builds Basic-Auth headers and URLs.
- **`dto/`** — `ServiceNowResponse` wraps a `List<Incident>`; `Incident` uses snake_case field names (`sys_id`, `assigned_to`) to match ServiceNow JSON directly.
- **`config/RestTemplateConfig`** — provides a `RestTemplate` bean backed by Apache `HttpClient5` (required for PUT support).

## Key Configuration (`application.yaml`)
All ServiceNow-specific values live under the `servicenow:` key:

| Property | Purpose |
|---|---|
| `servicenow.url` | Base URL of the ServiceNow developer instance |
| `servicenow.username` / `password` | Basic Auth credentials |
| `servicenow.assignment-group-id` | sys_id of the group whose unassigned tickets are fetched |
| `servicenow.target-user-sys-id` | sys_id of the user tickets get assigned to |
| `servicenow.target-user-email` | Informational only; not used in logic |

## Developer Workflows

**Build:**
```bash
./mvnw clean package
```

**Run:**
```bash
./mvnw spring-boot:run
# or
java -jar target/ticketassignment-0.0.1-SNAPSHOT.jar
```

**Test:**
```bash
./mvnw test
```

> On corporate machines with custom TLS, pass `-Djavax.net.ssl.trustStore=<path>`. On a personal/local machine this is not needed (see comment in `TicketassignmentApplication.java`).

## Project-Specific Conventions

- **Lombok everywhere** — all beans use `@RequiredArgsConstructor` for constructor injection; DTOs use `@Data`. Never add manual constructors or getters/setters.
- **`@Value` injection** — config is injected directly on fields in `ServiceNowService` and `ServiceNowClient`, not via a `@ConfigurationProperties` class.
- **DTO field naming** — `Incident` fields deliberately use ServiceNow's snake_case (`sys_id`, `assigned_to`, `assignment_group`). Do not rename them to camelCase; `@JsonIgnoreProperties(ignoreUnknown = true)` suppresses all other response fields.
- **No web layer** — `spring-boot-starter-webmvc` is commented out in `pom.xml`. Do not add controllers without also re-enabling that starter.
- **Query parameters** — `ServiceNowClient.fetchUnassignedGroupTickets` always appends `sysparm_display_value=false` and `sysparm_exclude_reference_link=true` so reference fields return raw sys_ids, not display values.

## Integration Points

- **ServiceNow Table API** — `/api/now/table/incident` (GET with `sysparm_query`, PUT with body `{"assigned_to": "<sys_id>"}`).
- **Apache HttpClient5** (`httpclient5` artifact) — wired into `RestTemplate` via `HttpComponentsClientHttpRequestFactory`; required for HTTP methods beyond GET/POST.
- **Spring `@EnableScheduling`** — declared on the main application class; do not remove it or the cron job will not fire.

## Key Files
- `src/main/resources/application.yaml` — all external config
- `src/main/java/.../client/ServiceNowClient.java` — all ServiceNow HTTP calls
- `src/main/java/.../scheduler/TicketAssignmentScheduler.java` — job entry point
- `src/main/java/.../dto/Incident.java` — ServiceNow field mapping

