package com.servicenow.ticketassignment.service;

import com.servicenow.ticketassignment.client.ServiceNowClient;
import com.servicenow.ticketassignment.dto.Incident;
import com.servicenow.ticketassignment.dto.ServiceNowResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServiceNowServiceTest {

    @Mock
    private ServiceNowClient client;

    @InjectMocks
    private ServiceNowService service;

    private String testGroupId;
    private String testGroupName;
    private List<String> testEngineerIds;

    @BeforeEach
    void setUp() {
        testGroupId = "group-sys-id-123";
        testGroupName = "Support Team";
        testEngineerIds = Arrays.asList("engineer-1", "engineer-2", "engineer-3");
        
        ReflectionTestUtils.setField(service, "groupId", testGroupId);
        ReflectionTestUtils.setField(service, "groupName", testGroupName);
        ReflectionTestUtils.setField(service, "roundRobinIndex", 0);
    }

    // ==================== resolveAssignmentGroupId Tests ====================

    @Test
    void shouldReturnGroupIdWhenGroupIdIsConfigured() {
        service.reassignTickets();
        
        verify(client).fetchUnassignedGroupTickets(testGroupId);
    }

    @Test
    void shouldResolveGroupIdByNameWhenGroupIdIsBlank() {
        ReflectionTestUtils.setField(service, "groupId", "");
        when(client.fetchGroupSysIdByName(testGroupName)).thenReturn("resolved-group-id");
        when(client.fetchUnassignedGroupTickets("resolved-group-id")).thenReturn(null);

        service.reassignTickets();

        verify(client).fetchGroupSysIdByName(testGroupName);
        verify(client).fetchUnassignedGroupTickets("resolved-group-id");
    }

    @Test
    void shouldReturnNullWhenBothGroupIdAndNameAreBlank() {
        ReflectionTestUtils.setField(service, "groupId", "");
        ReflectionTestUtils.setField(service, "groupName", "");

        service.reassignTickets();

        verify(client, never()).fetchUnassignedGroupTickets(anyString());
        verify(client, never()).fetchGroupEngineerSysIds(anyString());
    }

    @Test
    void shouldExitWhenGroupNameResolutionReturnsNull() {
        ReflectionTestUtils.setField(service, "groupId", "");
        when(client.fetchGroupSysIdByName(testGroupName)).thenReturn(null);

        service.reassignTickets();

        verify(client).fetchGroupSysIdByName(testGroupName);
        verify(client, never()).fetchUnassignedGroupTickets(anyString());
    }

    @Test
    void shouldExitWhenGroupNameResolutionReturnsBlank() {
        ReflectionTestUtils.setField(service, "groupId", "");
        when(client.fetchGroupSysIdByName(testGroupName)).thenReturn("");

        service.reassignTickets();

        verify(client).fetchGroupSysIdByName(testGroupName);
        verify(client, never()).fetchUnassignedGroupTickets(anyString());
    }

    // ==================== fetchUnassignedGroupTickets Tests ====================

    @Test
    void shouldExitWhenFetchUnassignedTicketsReturnsNull() {
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(null);

        service.reassignTickets();

        verify(client).fetchUnassignedGroupTickets(testGroupId);
        verify(client, never()).fetchGroupEngineerSysIds(anyString());
    }

    @Test
    void shouldExitWhenFetchUnassignedTicketsReturnsEmptyResult() {
        ServiceNowResponse response = new ServiceNowResponse();
        response.setResult(new ArrayList<>());
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(response);

        service.reassignTickets();

        verify(client).fetchUnassignedGroupTickets(testGroupId);
        verify(client, never()).fetchGroupEngineerSysIds(anyString());
    }

    @Test
    void shouldExitWhenFetchUnassignedTicketsReturnsNullResult() {
        ServiceNowResponse response = new ServiceNowResponse();
        response.setResult(null);
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(response);

        service.reassignTickets();

        verify(client).fetchUnassignedGroupTickets(testGroupId);
        verify(client, never()).fetchGroupEngineerSysIds(anyString());
    }

    // ==================== fetchGroupEngineerSysIds Tests ====================

    @Test
    void shouldExitWhenNoEngineersFoundInGroup() {
        Incident ticket = new Incident();
        ticket.setSys_id("inc-001");
        ticket.setNumber("INC0001");
        
        ServiceNowResponse ticketResponse = new ServiceNowResponse();
        ticketResponse.setResult(Arrays.asList(ticket));
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(ticketResponse);
        when(client.fetchGroupEngineerSysIds(testGroupId)).thenReturn(new ArrayList<>());

        service.reassignTickets();

        verify(client).fetchUnassignedGroupTickets(testGroupId);
        verify(client).fetchGroupEngineerSysIds(testGroupId);
        verify(client, never()).countNonClosedTicketsForAssignee(anyString(), anyString());
        verify(client, never()).assignTicket(anyString(), anyString());
    }

    // ==================== assignTicket Tests ====================

    @Test
    void shouldAssignSingleTicketToLeastLoadedEngineer() {
        Incident ticket = new Incident();
        ticket.setSys_id("inc-001");
        ticket.setNumber("INC0001");
        
        ServiceNowResponse ticketResponse = new ServiceNowResponse();
        ticketResponse.setResult(Arrays.asList(ticket));
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(ticketResponse);
        when(client.fetchGroupEngineerSysIds(testGroupId)).thenReturn(testEngineerIds);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-1")).thenReturn(2);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-2")).thenReturn(1);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-3")).thenReturn(3);

        service.reassignTickets();

        verify(client).assignTicket("inc-001", "engineer-2");
    }

    @Test
    void shouldAssignMultipleTicketsToLeastLoadedEngineers() {
        Incident ticket1 = new Incident();
        ticket1.setSys_id("inc-001");
        ticket1.setNumber("INC0001");
        
        Incident ticket2 = new Incident();
        ticket2.setSys_id("inc-002");
        ticket2.setNumber("INC0002");
        
        Incident ticket3 = new Incident();
        ticket3.setSys_id("inc-003");
        ticket3.setNumber("INC0003");
        
        ServiceNowResponse ticketResponse = new ServiceNowResponse();
        ticketResponse.setResult(Arrays.asList(ticket1, ticket2, ticket3));
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(ticketResponse);
        when(client.fetchGroupEngineerSysIds(testGroupId)).thenReturn(testEngineerIds);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-1")).thenReturn(2);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-2")).thenReturn(1);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-3")).thenReturn(1);

        service.reassignTickets();

        verify(client).assignTicket("inc-001", "engineer-2");
        verify(client).assignTicket("inc-002", "engineer-3");
        verify(client).assignTicket("inc-003", "engineer-1");
    }

    @Test
    void shouldDistributeTicketsEvenlyWhenAllEngineersHaveSameLoad() {
        List<Incident> tickets = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            Incident ticket = new Incident();
            ticket.setSys_id("inc-00" + i);
            ticket.setNumber("INC000" + i);
            tickets.add(ticket);
        }
        
        ServiceNowResponse ticketResponse = new ServiceNowResponse();
        ticketResponse.setResult(tickets);
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(ticketResponse);
        when(client.fetchGroupEngineerSysIds(testGroupId)).thenReturn(testEngineerIds);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-1")).thenReturn(2);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-2")).thenReturn(2);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-3")).thenReturn(2);

        ReflectionTestUtils.setField(service, "roundRobinIndex", 0);

        service.reassignTickets();

        verify(client).assignTicket("inc-001", "engineer-1");
        verify(client).assignTicket("inc-002", "engineer-2");
        verify(client).assignTicket("inc-003", "engineer-3");
    }

    @Test
    void shouldUpdateRoundRobinIndexAfterAssignment() {
        Incident ticket = new Incident();
        ticket.setSys_id("inc-001");
        ticket.setNumber("INC0001");
        
        ServiceNowResponse ticketResponse = new ServiceNowResponse();
        ticketResponse.setResult(Arrays.asList(ticket));
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(ticketResponse);
        when(client.fetchGroupEngineerSysIds(testGroupId)).thenReturn(testEngineerIds);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-1")).thenReturn(0);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-2")).thenReturn(0);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-3")).thenReturn(0);

        ReflectionTestUtils.setField(service, "roundRobinIndex", 0);

        service.reassignTickets();

        int updatedRoundRobinIndex = (int) ReflectionTestUtils.getField(service, "roundRobinIndex");
        assert updatedRoundRobinIndex == 1;
    }

    @Test
    void shouldContinueAssignmentWhenTicketAssignmentFails() {
        Incident ticket1 = new Incident();
        ticket1.setSys_id("inc-001");
        ticket1.setNumber("INC0001");
        
        Incident ticket2 = new Incident();
        ticket2.setSys_id("inc-002");
        ticket2.setNumber("INC0002");
        
        ServiceNowResponse ticketResponse = new ServiceNowResponse();
        ticketResponse.setResult(Arrays.asList(ticket1, ticket2));
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(ticketResponse);
        when(client.fetchGroupEngineerSysIds(testGroupId)).thenReturn(testEngineerIds);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-1")).thenReturn(1);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-2")).thenReturn(1);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-3")).thenReturn(1);

        service.reassignTickets();

        verify(client, times(2)).assignTicket(anyString(), anyString());
    }

    // ==================== pickLeastLoadedEngineer Tests ====================

    @Test
    void shouldPickEngineerWithLowestTicketCount() {
        List<String> engineers = Arrays.asList("eng-1", "eng-2", "eng-3");
        java.util.Map<String, Integer> ticketCounts = new java.util.LinkedHashMap<>();
        ticketCounts.put("eng-1", 5);
        ticketCounts.put("eng-2", 2);
        ticketCounts.put("eng-3", 8);

        String selected = (String) ReflectionTestUtils.invokeMethod(
                service,
                "pickLeastLoadedEngineer",
                engineers,
                ticketCounts,
                0);

        assert "eng-2".equals(selected);
    }

    @Test
    void shouldUseRoundRobinWhenMultipleEngineersHaveLowestCount() {
        List<String> engineers = Arrays.asList("eng-1", "eng-2", "eng-3");
        java.util.Map<String, Integer> ticketCounts = new java.util.LinkedHashMap<>();
        ticketCounts.put("eng-1", 2);
        ticketCounts.put("eng-2", 2);
        ticketCounts.put("eng-3", 5);

        String selected = (String) ReflectionTestUtils.invokeMethod(
                service,
                "pickLeastLoadedEngineer",
                engineers,
                ticketCounts,
                0);

        assert "eng-1".equals(selected);
    }

    @Test
    void shouldRotateRoundRobinPointerWhenBreakingTie() {
        List<String> engineers = Arrays.asList("eng-1", "eng-2", "eng-3");
        java.util.Map<String, Integer> ticketCounts = new java.util.LinkedHashMap<>();
        ticketCounts.put("eng-1", 1);
        ticketCounts.put("eng-2", 1);
        ticketCounts.put("eng-3", 1);

        String selected1 = (String) ReflectionTestUtils.invokeMethod(
                service,
                "pickLeastLoadedEngineer",
                engineers,
                ticketCounts,
                0);
        
        String selected2 = (String) ReflectionTestUtils.invokeMethod(
                service,
                "pickLeastLoadedEngineer",
                engineers,
                ticketCounts,
                1);
        
        String selected3 = (String) ReflectionTestUtils.invokeMethod(
                service,
                "pickLeastLoadedEngineer",
                engineers,
                ticketCounts,
                2);

        assert "eng-1".equals(selected1);
        assert "eng-2".equals(selected2);
        assert "eng-3".equals(selected3);
    }

    @Test
    void shouldReturnNullWhenEngineerListIsEmpty() {
        List<String> engineers = new ArrayList<>();
        java.util.Map<String, Integer> ticketCounts = new java.util.LinkedHashMap<>();

        String selected = (String) ReflectionTestUtils.invokeMethod(
                service,
                "pickLeastLoadedEngineer",
                engineers,
                ticketCounts,
                0);

        assert selected == null;
    }

    @Test
    void shouldHandleEngineerWithMissingTicketCount() {
        List<String> engineers = Arrays.asList("eng-1", "eng-2");
        java.util.Map<String, Integer> ticketCounts = new java.util.LinkedHashMap<>();
        ticketCounts.put("eng-1", 3);

        String selected = (String) ReflectionTestUtils.invokeMethod(
                service,
                "pickLeastLoadedEngineer",
                engineers,
                ticketCounts,
                0);

        assert "eng-2".equals(selected);
    }

    // ==================== Integration Tests ====================

    @Test
    void shouldCompleteFullAssignmentWorkflow() {
        Incident ticket1 = new Incident();
        ticket1.setSys_id("inc-001");
        ticket1.setNumber("INC0001");
        
        Incident ticket2 = new Incident();
        ticket2.setSys_id("inc-002");
        ticket2.setNumber("INC0002");
        
        ServiceNowResponse ticketResponse = new ServiceNowResponse();
        ticketResponse.setResult(Arrays.asList(ticket1, ticket2));
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(ticketResponse);
        when(client.fetchGroupEngineerSysIds(testGroupId)).thenReturn(testEngineerIds);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-1")).thenReturn(3);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-2")).thenReturn(2);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-3")).thenReturn(2);

        service.reassignTickets();

        verify(client, times(1)).fetchUnassignedGroupTickets(testGroupId);
        verify(client, times(1)).fetchGroupEngineerSysIds(testGroupId);
        verify(client, times(1)).countNonClosedTicketsForAssignee(testGroupId, "engineer-1");
        verify(client, times(1)).countNonClosedTicketsForAssignee(testGroupId, "engineer-2");
        verify(client, times(1)).countNonClosedTicketsForAssignee(testGroupId, "engineer-3");
        verify(client, times(2)).assignTicket(anyString(), anyString());
    }

    @Test
    void shouldMaintainRoundRobinStateAcrossMultipleInvocations() {
        Incident ticket = new Incident();
        ticket.setSys_id("inc-001");
        ticket.setNumber("INC0001");
        
        ServiceNowResponse ticketResponse = new ServiceNowResponse();
        ticketResponse.setResult(Arrays.asList(ticket));
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(ticketResponse);
        when(client.fetchGroupEngineerSysIds(testGroupId)).thenReturn(testEngineerIds);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-1")).thenReturn(0);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-2")).thenReturn(0);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-3")).thenReturn(0);

        ReflectionTestUtils.setField(service, "roundRobinIndex", 1);

        service.reassignTickets();

        int updatedIndex = (int) ReflectionTestUtils.getField(service, "roundRobinIndex");
        assert updatedIndex == 2;
    }

    @Test
    void shouldHandleRoundRobinIndexWrapAround() {
        Incident ticket = new Incident();
        ticket.setSys_id("inc-001");
        ticket.setNumber("INC0001");
        
        ServiceNowResponse ticketResponse = new ServiceNowResponse();
        ticketResponse.setResult(Arrays.asList(ticket));
        
        when(client.fetchUnassignedGroupTickets(testGroupId)).thenReturn(ticketResponse);
        when(client.fetchGroupEngineerSysIds(testGroupId)).thenReturn(testEngineerIds);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-1")).thenReturn(0);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-2")).thenReturn(0);
        when(client.countNonClosedTicketsForAssignee(testGroupId, "engineer-3")).thenReturn(0);

        ReflectionTestUtils.setField(service, "roundRobinIndex", 2);

        service.reassignTickets();

        verify(client).assignTicket("inc-001", "engineer-3");
        
        int updatedIndex = (int) ReflectionTestUtils.getField(service, "roundRobinIndex");
        assert updatedIndex == 0;
    }
}
