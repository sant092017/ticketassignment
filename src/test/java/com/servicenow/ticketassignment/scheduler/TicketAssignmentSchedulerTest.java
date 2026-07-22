package com.servicenow.ticketassignment.scheduler;

import com.servicenow.ticketassignment.service.ServiceNowService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TicketAssignmentSchedulerTest {

    @Mock
    private ServiceNowService serviceNowService;

    @InjectMocks
    private TicketAssignmentScheduler scheduler;

    @Test
    void shouldCallServiceNowServiceReassignTicketsOnExecute() {
        scheduler.execute();

        verify(serviceNowService, times(1)).reassignTickets();
    }

    @Test
    void shouldNotSwallowExceptionsFromService() {
        org.mockito.Mockito.doThrow(new RuntimeException("ServiceNow error"))
                .when(serviceNowService).reassignTickets();

        try {
            scheduler.execute();
            throw new AssertionError("Expected exception to be thrown");
        } catch (RuntimeException e) {
            assert e.getMessage().contains("ServiceNow error");
        }
    }

    @Test
    void shouldInvokeServiceExactlyOnce() {
        scheduler.execute();
        scheduler.execute();

        verify(serviceNowService, times(2)).reassignTickets();
    }
}

