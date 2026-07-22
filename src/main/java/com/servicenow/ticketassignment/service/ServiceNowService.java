package com.servicenow.ticketassignment.service;

import com.servicenow.ticketassignment.client.ServiceNowClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.servicenow.ticketassignment.dto.ServiceNowResponse;
import com.servicenow.ticketassignment.dto.Engineer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ServiceNowService {

    private final ServiceNowClient client;

    @Value("${servicenow.assignment-group-id:}")
    private String groupId;

    @Value("${servicenow.assignment-group-name:}")
    private String groupName;

    private int roundRobinIndex;

    public void reassignTickets() {

        String effectiveGroupId = resolveAssignmentGroupId();
        // log.info("Using assignment group sys_id {}", effectiveGroupId);
        log.info("Using assignment group {}", groupName);

        if(effectiveGroupId == null || effectiveGroupId.isBlank()) {
            log.warn("Assignment group could not be resolved. Check configuration.");
            return;
        }

       /* Below method(client.fetchUnassignedGroupTickets) is used to fetch the unassigned tickets
         for the given assignment group from ServiceNow */
        ServiceNowResponse response = client.fetchUnassignedGroupTickets(effectiveGroupId);

        if(response == null || response.getResult() == null || response.getResult().isEmpty()) {
            //log.info("No unassigned tickets found for assignment group {}", effectiveGroupId);
            log.info(
                    "No unassigned tickets found for assignment group {}",
                    groupName);
            return;
        }
        // log.info("Found {} unassigned tickets for assignment group {}",response.getResult().size(),effectiveGroupId);
        log.info("Found {} unassigned tickets for assignment group {}",response.getResult().size(),groupName);


        /* Below method(client.fetchGroupEngineerSysIds) is used to fetch the active engineers
           for the given assignment group from ServiceNow */
        //List<String> engineerSysIds = client.fetchGroupEngineerSysIds(effectiveGroupId);
        List<Engineer> engineers = client.fetchGroupEngineers(effectiveGroupId);

        //if(engineerSysIds.isEmpty()) {
        if(engineers.isEmpty()){
            log.warn("No engineers found in assignment group {}", effectiveGroupId);
            return;
        }

        // log.info("Found {} active engineers in assignment group {}", engineerSysIds.size(), effectiveGroupId);
        log.info("Found {} active engineers in assignment group {}", engineers.size(), groupName);

        //Below code snippet is used to fetch the current open-ticket load for each engineer
        //============================New Code===========
        Map<String,String> engineerNames = new LinkedHashMap<>();

        for(Engineer engineer : engineers) {
            engineerNames.put(
                    engineer.getSysId(),
                    engineer.getName());
        }

        List<String> engineerSysIds =
                engineers.stream()
                        .map(Engineer::getSysId)
                        .toList();

        //======================================
        Map<String, Integer> openTicketCountByEngineer = new LinkedHashMap<>();
        engineerSysIds.forEach(engineerSysId -> openTicketCountByEngineer.put(engineerSysId, client.countNonClosedTicketsForAssignee(effectiveGroupId,engineerSysId)));

        // log.info("Current open-ticket load by engineer: {}", openTicketCountByEngineer);
        Map<String,Integer> readableLoad = new LinkedHashMap<>();

        openTicketCountByEngineer.forEach(
                (sysId,count) ->
                        readableLoad.put(
                                engineerNames.getOrDefault(sysId, sysId),
                                count));

        log.info(
                "Current open-ticket load by engineer: {}",
                readableLoad);

        //Below code snippet is used to assign the unassigned tickets to the engineers in a round-robin fashion, while also considering their current load
        int nextStartIndex = Math.floorMod(roundRobinIndex, engineerSysIds.size());
        for(var ticket : response.getResult()) {
            String selectedEngineer = pickLeastLoadedEngineer(engineerSysIds,openTicketCountByEngineer,nextStartIndex);

            if(selectedEngineer == null) {
                continue;
            }

            int selectedIndex = engineerSysIds.indexOf(selectedEngineer);

            client.assignTicket(ticket.getSys_id(),selectedEngineer);

            openTicketCountByEngineer.computeIfPresent(selectedEngineer,(key, count) -> count + 1);

            // Move pointer so equal-load ties rotate fairly.
            nextStartIndex = (selectedIndex + 1) % engineerSysIds.size();

            /*log.info(
                    "Ticket {} assigned to user {} (open non-closed tickets: {})",
                    ticket.getNumber(),
                    selectedEngineer,
                    openTicketCountByEngineer.get(selectedEngineer));*/
            log.info(
                    "Ticket {} assigned to {} (open non-closed tickets: {})",
                    ticket.getNumber(),
                    engineerNames.get(selectedEngineer),
                    openTicketCountByEngineer.get(selectedEngineer));
        }

        roundRobinIndex = nextStartIndex;
    }

    private String resolveAssignmentGroupId() {

        if(groupId != null && !groupId.isBlank()) {
            return groupId;
        }

        if(groupName == null || groupName.isBlank()) {
            return null;
        }

        String resolvedGroupId = client.fetchGroupSysIdByName(groupName);

        if(resolvedGroupId == null || resolvedGroupId.isBlank()) {
            log.warn("No assignment group found for name {}", groupName);
            return null;
        }

        log.info(
                "Resolved assignment-group-name {} to sys_id {}",
                groupName,
                resolvedGroupId);
        return resolvedGroupId;
    }

    private String pickLeastLoadedEngineer(
            List<String> engineerSysIds,
            Map<String, Integer> openTicketCountByEngineer,
            int startIndex) {

        if(engineerSysIds.isEmpty()) {
            return null;
        }

        int leastCount = engineerSysIds.stream()
                .mapToInt(engineerSysId ->
                        openTicketCountByEngineer.getOrDefault(
                                engineerSysId,
                                0))
                .min()
                .orElse(0);

        for(int offset = 0; offset < engineerSysIds.size(); offset++) {
            int index = (startIndex + offset) % engineerSysIds.size();
            String engineerSysId = engineerSysIds.get(index);

            if(openTicketCountByEngineer.getOrDefault(engineerSysId, 0)
                    == leastCount) {
                return engineerSysId;
            }
        }

        return engineerSysIds.get(startIndex % engineerSysIds.size());
    }
}