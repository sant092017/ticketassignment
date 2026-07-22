package com.servicenow.ticketassignment.client;

import com.servicenow.ticketassignment.dto.Engineer;
import com.servicenow.ticketassignment.dto.GroupResponse;
import com.servicenow.ticketassignment.dto.ServiceNowResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class ServiceNowClient {

    private final RestTemplate restTemplate;

    @Value("${servicenow.url}")
    private String instanceUrl;

    @Value("${servicenow.username}")
    private String username;

    @Value("${servicenow.password}")
    private String password;

    private HttpHeaders headers() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBasicAuth(username, password);
        headers.setContentType(MediaType.APPLICATION_JSON);

        return headers;
    }

    /* Below method is used for fetching the unassigned tickets for a given assignment group. */
    public ServiceNowResponse fetchUnassignedGroupTickets(String groupId) {
        String url = instanceUrl
                + "/api/now/table/incident"
                + "?sysparm_query=assignment_group="
                + groupId
                + "^assigned_toISEMPTY"
                + "&sysparm_display_value=false"
                + "&sysparm_exclude_reference_link=true";

        log.info("ServiceNowResponse | fetchUnassignedGroupTickets :: The url generated is {}", url);

        HttpEntity<String> request = new HttpEntity<>(headers());

        ResponseEntity<ServiceNowResponse> response =
                restTemplate.exchange(
                        url,
                        HttpMethod.GET,
                        request,
                        ServiceNowResponse.class);
        log.info("ServiceNowResponse | fetchUnassignedGroupTickets :: Fetched incidents response: {}", response.getBody());

        return response.getBody();
    }

    /* Below method is used for fetching the sys_id of a group based on its name.
       This is useful when the group ID is not known but the name is available.*/

    public String fetchGroupSysIdByName(String groupName) {

        String encodedGroupName = UriUtils.encodeQueryParam(groupName, StandardCharsets.UTF_8);

        String url = instanceUrl
                + "/api/now/table/sys_user_group"
                + "?sysparm_query=name="
                + encodedGroupName
                + "&sysparm_fields=sys_id"
                + "&sysparm_limit=1"
                + "&sysparm_display_value=false"
                + "&sysparm_exclude_reference_link=true";

        HttpEntity<String> request = new HttpEntity<>(headers());

        ResponseEntity<GroupResponse> response =
                restTemplate.exchange(
                        url,
                        HttpMethod.GET,
                        request,
                        GroupResponse.class);

        if(response.getBody() == null
                || response.getBody().getResult() == null
                || response.getBody().getResult().isEmpty()
                || response.getBody().getResult().get(0) == null) {
            return null;
        }

        return response.getBody().getResult().get(0).getSys_id();
    }

    //Fetch fetchGroupEngineers names
    public List<Engineer> fetchGroupEngineers(String groupId) {

        String url = instanceUrl
                + "/api/now/table/sys_user_grmember"
                + "?sysparm_query=group="
                + groupId
                + "^user.active=true"
                + "&sysparm_fields=user"
                + "&sysparm_display_value=all"
                + "&sysparm_exclude_reference_link=true";

        HttpEntity<String> request =
                new HttpEntity<>(headers());

        ResponseEntity<Map> response =
                restTemplate.exchange(
                        url,
                        HttpMethod.GET,
                        request,
                        Map.class);

        List<Engineer> engineers = new ArrayList<>();

        if(response.getBody() == null) {
            return engineers;
        }

        List<Map<String, Object>> result =
                (List<Map<String, Object>>) response.getBody().get("result");

        if(result == null) {
            return engineers;
        }

        for(Map<String, Object> row : result) {

            Map<String, String> user =
                    (Map<String, String>) row.get("user");

            if(user != null) {

                String sysId = user.get("value");
                String name = user.get("display_value");

                if(sysId != null && !sysId.isBlank()) {
                    engineers.add(new Engineer(sysId, name));
                }
            }
        }

        return engineers;
    }





    public int countNonClosedTicketsForAssignee(
            String groupId,
            String userSysId) {

        String url = instanceUrl
                + "/api/now/table/incident"
                + "?sysparm_query=assignment_group="
                + groupId
                + "^assigned_to="
                + userSysId
                + "^active=true"
                + "&sysparm_fields=sys_id"
                + "&sysparm_display_value=false"
                + "&sysparm_exclude_reference_link=true";

        HttpEntity<String> request =
                new HttpEntity<>(headers());

        ResponseEntity<ServiceNowResponse> response =
                restTemplate.exchange(
                        url,
                        HttpMethod.GET,
                        request,
                        ServiceNowResponse.class);

        if(response.getBody() == null
                || response.getBody().getResult() == null) {
            return 0;
        }

        return response.getBody().getResult().size();
    }

    public void assignTicket(
            String incidentSysId,
            String userSysId) {

        String url =
                instanceUrl
                        + "/api/now/table/incident/"
                        + incidentSysId;

        Map<String, String> body = new HashMap<>();

        body.put("assigned_to", userSysId);

        HttpEntity<Map<String, String>> request =
                new HttpEntity<>(body, headers());

        restTemplate.exchange(
                url,
                HttpMethod.PUT,
                request,
                String.class);
    }
}
