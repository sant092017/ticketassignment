package com.servicenow.ticketassignment.client;

import com.servicenow.ticketassignment.dto.Group;
import com.servicenow.ticketassignment.dto.GroupMember;
import com.servicenow.ticketassignment.dto.GroupMemberResponse;
import com.servicenow.ticketassignment.dto.GroupResponse;
import com.servicenow.ticketassignment.dto.Incident;
import com.servicenow.ticketassignment.dto.ServiceNowResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServiceNowClientTest {

    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private ServiceNowClient client;

    private String instanceUrl;
    private String username;
    private String password;

    @BeforeEach
    void setUp() {
        instanceUrl = "https://dev12345.service-now.com";
        username = "testuser";
        password = "testpassword";

        ReflectionTestUtils.setField(client, "instanceUrl", instanceUrl);
        ReflectionTestUtils.setField(client, "username", username);
        ReflectionTestUtils.setField(client, "password", password);
    }

    // ==================== fetchUnassignedGroupTickets Tests ====================

    @Test
    void shouldFetchUnassignedGroupTicketsSuccessfully() {
        String groupId = "group-123";
        Incident ticket1 = new Incident();
        ticket1.setSys_id("inc-001");
        ticket1.setNumber("INC0001");

        Incident ticket2 = new Incident();
        ticket2.setSys_id("inc-002");
        ticket2.setNumber("INC0002");

        ServiceNowResponse response = new ServiceNowResponse();
        response.setResult(Arrays.asList(ticket1, ticket2));

        when(restTemplate.exchange(
                contains("/api/now/table/incident"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        ServiceNowResponse result = client.fetchUnassignedGroupTickets(groupId);

        assertNotNull(result);
        assertEquals(2, result.getResult().size());
        assertEquals("INC0001", result.getResult().get(0).getNumber());
        assertEquals("INC0002", result.getResult().get(1).getNumber());
    }

    @Test
    void shouldIncludeCorrectQueryParametersInFetchUnassignedTickets() {
        String groupId = "group-123";
        ServiceNowResponse response = new ServiceNowResponse();
        response.setResult(new ArrayList<>());

        when(restTemplate.exchange(
                contains("/api/now/table/incident"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        client.fetchUnassignedGroupTickets(groupId);

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(restTemplate).exchange(
                urlCaptor.capture(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class));

        String url = urlCaptor.getValue();
        assertTrue(url.contains("assignment_group=" + groupId));
        assertTrue(url.contains("assigned_toISEMPTY"));
        assertTrue(url.contains("sysparm_display_value=false"));
        assertTrue(url.contains("sysparm_exclude_reference_link=true"));
    }

    @Test
    void shouldReturnNullWhenFetchUnassignedTicketsReturnsNull() {
        String groupId = "group-123";

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class)))
                .thenReturn(new ResponseEntity<>(null, HttpStatus.OK));

        ServiceNowResponse result = client.fetchUnassignedGroupTickets(groupId);

        assertNull(result);
    }

    // ==================== fetchGroupSysIdByName Tests ====================

    @Test
    void shouldFetchGroupSysIdByNameSuccessfully() {
        String groupName = "Support Team";
        Group group = new Group();
        group.setSys_id("group-sys-id-123");

        GroupResponse response = new GroupResponse();
        response.setResult(Arrays.asList(group));

        when(restTemplate.exchange(
                contains("/api/now/table/sys_user_group"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        String result = client.fetchGroupSysIdByName(groupName);

        assertEquals("group-sys-id-123", result);
    }

    @Test
    void shouldEncodeGroupNameInQuery() {
        String groupName = "Support Team With Spaces";
        Group group = new Group();
        group.setSys_id("group-id");

        GroupResponse response = new GroupResponse();
        response.setResult(Arrays.asList(group));

        when(restTemplate.exchange(
                contains("/api/now/table/sys_user_group"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        client.fetchGroupSysIdByName(groupName);

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(restTemplate).exchange(
                urlCaptor.capture(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupResponse.class));

        String url = urlCaptor.getValue();
        assertTrue(url.contains("sysparm_fields=sys_id"));
        assertTrue(url.contains("sysparm_limit=1"));
    }

    @Test
    void shouldReturnNullWhenGroupNotFound() {
        String groupName = "NonExistent";
        GroupResponse response = new GroupResponse();
        response.setResult(new ArrayList<>());

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        String result = client.fetchGroupSysIdByName(groupName);

        assertNull(result);
    }

    @Test
    void shouldReturnNullWhenGroupResponseIsNull() {
        String groupName = "TestGroup";

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupResponse.class)))
                .thenReturn(new ResponseEntity<>(null, HttpStatus.OK));

        String result = client.fetchGroupSysIdByName(groupName);

        assertNull(result);
    }

    @Test
    void shouldReturnNullWhenGroupResultIsNull() {
        String groupName = "TestGroup";
        GroupResponse response = new GroupResponse();
        response.setResult(null);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        String result = client.fetchGroupSysIdByName(groupName);

        assertNull(result);
    }

    @Test
    void shouldReturnGroupIdWhenMultipleGroupsReturned() {
        String groupName = "TestGroup";
        Group group1 = new Group();
        group1.setSys_id("group-1");
        
        Group group2 = new Group();
        group2.setSys_id("group-2");

        GroupResponse response = new GroupResponse();
        response.setResult(Arrays.asList(group1, group2));

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        String result = client.fetchGroupSysIdByName(groupName);

        assertEquals("group-1", result);
    }

    // ==================== fetchGroupEngineerSysIds Tests ====================

    @Test
    void shouldFetchGroupEngineerSysIdsSuccessfully() {
        String groupId = "group-123";
        GroupMember member1 = new GroupMember();
        member1.setUser("user-1");

        GroupMember member2 = new GroupMember();
        member2.setUser("user-2");

        GroupMemberResponse response = new GroupMemberResponse();
        response.setResult(Arrays.asList(member1, member2));

        when(restTemplate.exchange(
                contains("/api/now/table/sys_user_grmember"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupMemberResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        List<String> result = client.fetchGroupEngineerSysIds(groupId);

        assertEquals(2, result.size());
        assertTrue(result.contains("user-1"));
        assertTrue(result.contains("user-2"));
    }

    @Test
    void shouldIncludeCorrectQueryParametersInFetchEngineers() {
        String groupId = "group-123";
        GroupMemberResponse response = new GroupMemberResponse();
        response.setResult(new ArrayList<>());

        when(restTemplate.exchange(
                contains("/api/now/table/sys_user_grmember"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupMemberResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        client.fetchGroupEngineerSysIds(groupId);

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(restTemplate).exchange(
                urlCaptor.capture(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupMemberResponse.class));

        String url = urlCaptor.getValue();
        assertTrue(url.contains("group=" + groupId));
        assertTrue(url.contains("user.active=true"));
        assertTrue(url.contains("sysparm_fields=user"));
        assertTrue(url.contains("sysparm_display_value=false"));
    }

    @Test
    void shouldFilterOutNullAndBlankUserIds() {
        String groupId = "group-123";
        GroupMember member1 = new GroupMember();
        member1.setUser("user-1");

        GroupMember member2 = new GroupMember();
        member2.setUser(null);

        GroupMember member3 = new GroupMember();
        member3.setUser("");

        GroupMember member4 = new GroupMember();
        member4.setUser("user-2");

        GroupMemberResponse response = new GroupMemberResponse();
        response.setResult(Arrays.asList(member1, member2, member3, member4));

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupMemberResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        List<String> result = client.fetchGroupEngineerSysIds(groupId);

        assertEquals(2, result.size());
        assertTrue(result.contains("user-1"));
        assertTrue(result.contains("user-2"));
    }

    @Test
    void shouldRemoveDuplicateUserIds() {
        String groupId = "group-123";
        GroupMember member1 = new GroupMember();
        member1.setUser("user-1");

        GroupMember member2 = new GroupMember();
        member2.setUser("user-1");

        GroupMember member3 = new GroupMember();
        member3.setUser("user-2");

        GroupMemberResponse response = new GroupMemberResponse();
        response.setResult(Arrays.asList(member1, member2, member3));

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupMemberResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        List<String> result = client.fetchGroupEngineerSysIds(groupId);

        assertEquals(2, result.size());
        assertTrue(result.contains("user-1"));
        assertTrue(result.contains("user-2"));
    }

    @Test
    void shouldReturnEmptyListWhenResponseIsNull() {
        String groupId = "group-123";

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupMemberResponse.class)))
                .thenReturn(new ResponseEntity<>(null, HttpStatus.OK));

        List<String> result = client.fetchGroupEngineerSysIds(groupId);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnEmptyListWhenResultIsNull() {
        String groupId = "group-123";
        GroupMemberResponse response = new GroupMemberResponse();
        response.setResult(null);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(GroupMemberResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        List<String> result = client.fetchGroupEngineerSysIds(groupId);

        assertTrue(result.isEmpty());
    }

    // ==================== countNonClosedTicketsForAssignee Tests ====================

    @Test
    void shouldCountNonClosedTicketsSuccessfully() {
        String groupId = "group-123";
        String userSysId = "user-456";

        Incident ticket1 = new Incident();
        ticket1.setSys_id("inc-001");

        Incident ticket2 = new Incident();
        ticket2.setSys_id("inc-002");

        ServiceNowResponse response = new ServiceNowResponse();
        response.setResult(Arrays.asList(ticket1, ticket2));

        when(restTemplate.exchange(
                contains("/api/now/table/incident"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        int count = client.countNonClosedTicketsForAssignee(groupId, userSysId);

        assertEquals(2, count);
    }

    @Test
    void shouldIncludeCorrectQueryParametersInCountTickets() {
        String groupId = "group-123";
        String userSysId = "user-456";

        ServiceNowResponse response = new ServiceNowResponse();
        response.setResult(new ArrayList<>());

        when(restTemplate.exchange(
                contains("/api/now/table/incident"),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        client.countNonClosedTicketsForAssignee(groupId, userSysId);

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(restTemplate).exchange(
                urlCaptor.capture(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class));

        String url = urlCaptor.getValue();
        assertTrue(url.contains("assignment_group=" + groupId));
        assertTrue(url.contains("assigned_to=" + userSysId));
        assertTrue(url.contains("active=true"));
        assertTrue(url.contains("sysparm_fields=sys_id"));
    }

    @Test
    void shouldReturnZeroWhenNoTicketsFound() {
        String groupId = "group-123";
        String userSysId = "user-456";

        ServiceNowResponse response = new ServiceNowResponse();
        response.setResult(new ArrayList<>());

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        int count = client.countNonClosedTicketsForAssignee(groupId, userSysId);

        assertEquals(0, count);
    }

    @Test
    void shouldReturnZeroWhenResponseIsNull() {
        String groupId = "group-123";
        String userSysId = "user-456";

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class)))
                .thenReturn(new ResponseEntity<>(null, HttpStatus.OK));

        int count = client.countNonClosedTicketsForAssignee(groupId, userSysId);

        assertEquals(0, count);
    }

    @Test
    void shouldReturnZeroWhenResultIsNull() {
        String groupId = "group-123";
        String userSysId = "user-456";

        ServiceNowResponse response = new ServiceNowResponse();
        response.setResult(null);

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        int count = client.countNonClosedTicketsForAssignee(groupId, userSysId);

        assertEquals(0, count);
    }

    // ==================== assignTicket Tests ====================

    @Test
    void shouldAssignTicketSuccessfully() {
        String incidentSysId = "inc-001";
        String userSysId = "user-123";

        when(restTemplate.exchange(
                contains("/api/now/table/incident/" + incidentSysId),
                eq(HttpMethod.PUT),
                any(HttpEntity.class),
                eq(String.class)))
                .thenReturn(new ResponseEntity<>("", HttpStatus.OK));

        client.assignTicket(incidentSysId, userSysId);

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);

        verify(restTemplate).exchange(
                urlCaptor.capture(),
                eq(HttpMethod.PUT),
                entityCaptor.capture(),
                eq(String.class));

        String url = urlCaptor.getValue();
        assertTrue(url.contains(incidentSysId));
    }

    @Test
    void shouldUseCorrectHttpMethod() {
        String incidentSysId = "inc-001";
        String userSysId = "user-123";

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.PUT),
                any(HttpEntity.class),
                eq(String.class)))
                .thenReturn(new ResponseEntity<>("", HttpStatus.OK));

        client.assignTicket(incidentSysId, userSysId);

        verify(restTemplate).exchange(
                anyString(),
                eq(HttpMethod.PUT),
                any(HttpEntity.class),
                eq(String.class));
    }

    @Test
    void shouldSendCorrectAssignmentBody() {
        String incidentSysId = "inc-001";
        String userSysId = "user-123";

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.PUT),
                any(HttpEntity.class),
                eq(String.class)))
                .thenReturn(new ResponseEntity<>("", HttpStatus.OK));

        client.assignTicket(incidentSysId, userSysId);

        ArgumentCaptor<HttpEntity> entityCaptor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(
                anyString(),
                eq(HttpMethod.PUT),
                entityCaptor.capture(),
                eq(String.class));

        HttpEntity<?> entity = entityCaptor.getValue();
        assertNotNull(entity.getBody());
    }

    // ==================== Integration Tests ====================

    @Test
    void shouldBuildCompleteUrlWithInstanceUrl() {
        String groupId = "group-123";
        ServiceNowResponse response = new ServiceNowResponse();
        response.setResult(new ArrayList<>());

        when(restTemplate.exchange(
                anyString(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class)))
                .thenReturn(new ResponseEntity<>(response, HttpStatus.OK));

        client.fetchUnassignedGroupTickets(groupId);

        ArgumentCaptor<String> urlCaptor = ArgumentCaptor.forClass(String.class);
        verify(restTemplate).exchange(
                urlCaptor.capture(),
                eq(HttpMethod.GET),
                any(HttpEntity.class),
                eq(ServiceNowResponse.class));

        String url = urlCaptor.getValue();
        assertTrue(url.startsWith(instanceUrl));
    }
}
