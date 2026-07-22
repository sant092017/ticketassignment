# AGENTS.md — ticketassignment

## Project Purpose
A Spring Boot headless daemon that **auto-assigns unassigned ServiceNow incidents** in a given group to engineers from that same group. There is no REST controller or UI — the application entry point is a scheduled job.

## Architecture Overview

```
TicketAssignmentScheduler (cron every 1 min)
  └── ServiceNowService.reassignTickets()
        ├── resolve assignment group id
        ├── ServiceNowClient.fetchGroupEngineers()
        ├── ServiceNowClient.countNonClosedTicketsForAssignee()
        └── ServiceNowClient.assignTicket()
```

- **`scheduler/`** — triggers the job; single `@Scheduled(cron = "0 */1 * * * *")` method.
- **`service/`** — orchestrates group resolution, ticket fetching, engineer load calculation, and round-robin tie-breaking.
- **`client/`** — all ServiceNow REST Table API calls; builds Basic-Auth headers and URLs.
- **`dto/`** — `ServiceNowResponse` wraps incidents, `GroupResponse` wraps group name resolution, and `Engineer` holds the engineer `sysId` plus display name; snake_case fields like `sys_id` and `assigned_to` are preserved on `Incident`.
- **`config/RestTemplateConfig`** — provides a `RestTemplate` bean backed by Apache `HttpClient5` (required for PUT support).

## Key Configuration (`application.yaml`)
All ServiceNow-specific values live under the `servicenow:` key:

| Property | Purpose |
|---|---|
| `servicenow.url` | Base URL of the ServiceNow developer instance |
| `servicenow.username` / `password` | Basic Auth credentials |
| `servicenow.assignment-group-id` | Primary group sys_id used for fetching unassigned tickets and engineer membership |
| `servicenow.assignment-group-name` | Optional fallback; resolved to sys_id when `assignment-group-id` is blank |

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
- **Headless app** — there is no controller layer. Keep changes focused on scheduler/service/client code paths.
- **Assignment strategy** — `ServiceNowService` balances assignments by current non-closed ticket count and uses round-robin only to break ties.
- **Query parameters** — `ServiceNowClient.fetchUnassignedGroupTickets` always appends `sysparm_display_value=false` and `sysparm_exclude_reference_link=true` so reference fields return raw sys_ids, not display values. `fetchGroupEngineers` uses `sysparm_display_value=all` so the response can include both the engineer `user` sys_id and display value for logging.

## Integration Points

- **ServiceNow Table API** — `/api/now/table/incident` (GET with `sysparm_query`, PUT with body `{"assigned_to": "<sys_id>"}`).
- **ServiceNow group APIs** — `/api/now/table/sys_user_group` is used for optional group-name resolution; `/api/now/table/sys_user_grmember` fetches active engineers in the assignment group and returns the `user` field together with its display value for name mapping.
- **Apache HttpClient5** (`httpclient5` artifact) — wired into `RestTemplate` via `HttpComponentsClientHttpRequestFactory`; required for HTTP methods beyond GET/POST.
- **Spring `@EnableScheduling`** — declared on the main application class; do not remove it or the cron job will not fire.

## Key Files
- `src/main/resources/application.yaml` — all external config
- `src/main/java/.../client/ServiceNowClient.java` — all ServiceNow HTTP calls
- `src/main/java/.../scheduler/TicketAssignmentScheduler.java` — job entry point
- `src/main/java/.../service/ServiceNowService.java` — assignment orchestration and load balancing logic
- `src/main/java/.../dto/Incident.java` — ServiceNow field mapping
- `src/main/java/.../dto/Engineer.java` — engineer info used for user-friendly assignment logging

