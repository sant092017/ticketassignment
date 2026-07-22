package com.servicenow.ticketassignment.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.servicenow.ticketassignment.service.ServiceNowService;

@Component
@RequiredArgsConstructor
@Slf4j
public class TicketAssignmentScheduler{

    private final ServiceNowService serviceNowService;

    @Scheduled(cron = "0 */1 * * * *")
    public void execute() {
        log.info("Starting ServiceNow auto assignment job");
        serviceNowService.reassignTickets();
        log.info("Completed ServiceNow auto assignment job");
    }
}