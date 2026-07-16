# ticketassignment

Headless Spring Boot scheduler that auto-assigns unassigned ServiceNow incidents inside one assignment group.

## 1) Functionality

- Runs every 3 minutes using Spring `@Scheduled`.
- Reads assignment group from config (`assignment-group-id`, or fallback `assignment-group-name`).
- Fetches incidents where `assignment_group=<group>` and `assigned_to` is empty.
- Fetches active engineers from the same group.
- Calculates each engineer's current active/non-closed load.
- Assigns each unassigned ticket to the least-loaded engineer.
- Uses round-robin only when multiple engineers have the same minimum load.

## 2) Technical details

### Architecture

```text
TicketAssignmentScheduler (@Scheduled every 3 min)
	|
	v
ServiceNowService.reassignTickets()
	|- resolveAssignmentGroupId()
	|    |- use servicenow.assignment-group-id
	|    \- else resolve via group name (sys_user_group)
	|
	|- fetchUnassignedGroupTickets(groupId)
	|- fetchGroupEngineerSysIds(groupId)
	|- countNonClosedTicketsForAssignee(groupId, engineer)
	\- assignTicket(incidentSysId, selectedEngineer)
		   (least-load + round-robin tie-break)
```

### Data flow diagram

```text
[application.yaml]
	  |
	  v
[ServiceNowService]
	  |
	  +--> GET /api/now/table/incident
	  |      query: assignment_group=<id>^assigned_toISEMPTY
	  |      result: unassigned incidents
	  |
	  +--> GET /api/now/table/sys_user_grmember
	  |      query: group=<id>^user.active=true
	  |      result: engineer sys_ids
	  |
	  +--> GET /api/now/table/incident (per engineer)
	  |      query: assignment_group=<id>^assigned_to=<user>^active=true
	  |      result: current open load
	  |
	  \--> PUT /api/now/table/incident/{sys_id}
			 body: {"assigned_to":"<selected_user_sys_id>"}
```

## Configuration

Update `src/main/resources/application.yaml`:

- `servicenow.url` - ServiceNow instance base URL
- `servicenow.username` / `servicenow.password` - Basic Auth credentials
- `servicenow.assignment-group-id` - primary assignment group sys_id
- `servicenow.assignment-group-name` - optional fallback to resolve group sys_id by name

## Build and run

### Bash

```bash
./mvnw test
./mvnw spring-boot:run
```

### Windows PowerShell

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

## File-by-file usage

- `src/main/java/com/servicenow/ticketassignment/TicketassignmentApplication.java`  
  Bootstraps Spring app and enables scheduling with `@EnableScheduling`.

- `src/main/java/com/servicenow/ticketassignment/scheduler/TicketAssignmentScheduler.java`  
  Cron entry point (`0 */3 * * * *`) that triggers assignment cycle.

- `src/main/java/com/servicenow/ticketassignment/service/ServiceNowService.java`  
  Core orchestration: group resolution, ticket fetch, load map build, least-load selection, round-robin tie-break.

- `src/main/java/com/servicenow/ticketassignment/client/ServiceNowClient.java`  
  All ServiceNow REST calls (incident read/update, group lookup, group member lookup) and auth headers.

- `src/main/java/com/servicenow/ticketassignment/config/RestTemplateConfig.java`  
  Creates `RestTemplate` using Apache HttpClient5 for PUT support.

- `src/main/java/com/servicenow/ticketassignment/dto/Incident.java`  
  Incident mapping (`sys_id`, `number`, `assigned_to`, `assignment_group`).

- `src/main/java/com/servicenow/ticketassignment/dto/ServiceNowResponse.java`  
  Generic wrapper for ServiceNow `result` array of incidents.

- `src/main/java/com/servicenow/ticketassignment/dto/Group.java` and `src/main/java/com/servicenow/ticketassignment/dto/GroupResponse.java`  
  DTOs for resolving group sys_id from group name.

- `src/main/java/com/servicenow/ticketassignment/dto/GroupMember.java` and `src/main/java/com/servicenow/ticketassignment/dto/GroupMemberResponse.java`  
  DTOs for extracting engineer `user` sys_ids from group membership API.

- `src/main/resources/application.yaml`  
  Runtime configuration for ServiceNow URL, credentials, and assignment-group values.

