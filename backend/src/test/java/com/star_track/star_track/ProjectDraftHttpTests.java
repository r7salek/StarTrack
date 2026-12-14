package com.star_track.star_track;

import com.star_track.star_track.starTrack.exception.ApiExceptionHandler;
import com.star_track.star_track.starTrack.model.ProjectDraft;
import com.star_track.star_track.starTrack.model.User;
import com.star_track.star_track.starTrack.registration.config.WebConfig;
import com.star_track.star_track.starTrack.registration.config.WebSecurityConfig;
import com.star_track.star_track.starTrack.registration.dto.LocalUser;
import com.star_track.star_track.starTrack.registration.exception.handler.RestResponseEntityExceptionHandler;
import com.star_track.star_track.starTrack.registration.security.oauth2.*;
import com.star_track.star_track.starTrack.registration.service.LocalUserDetailService;
import com.star_track.star_track.starTrack.repo.ProjectDraftRepo;
import com.star_track.star_track.starTrack.repo.UserRepo;
import com.star_track.star_track.starTrack.resource.ProjectDraftResource;
import com.star_track.star_track.starTrack.service.ProjectCreateService;
import com.star_track.star_track.starTrack.service.ProjectDraftService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ProjectDraftResource.class)
@ContextConfiguration(classes = {ProjectDraftResource.class, ProjectDraftService.class,
        WebConfig.class, WebSecurityConfig.class, PropertyPlaceholderAutoConfiguration.class,
        ProductionSecurityTests.TokenConfiguration.class, ApiExceptionHandler.class,
        RestResponseEntityExceptionHandler.class})
@TestPropertySource(properties = {"startrack.oauth.enabled=false", "startrack.cors.allowed-origins=http://127.0.0.1:4200"})
class ProjectDraftHttpTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @MockitoBean ProjectDraftRepo drafts;
    @MockitoBean UserRepo users;
    @MockitoBean ProjectCreateService projects;
    @MockitoBean LocalUserDetailService details;
    @MockitoBean CustomOAuth2UserService oauth;
    @MockitoBean CustomOidcUserService oidc;
    @MockitoBean OAuth2AuthenticationSuccessHandler success;
    @MockitoBean OAuth2AuthenticationFailureHandler failure;
    final UUID id = UUID.fromString("133eb47c-b775-4013-b6ae-502d6c213056");
    final String base = "/api/project-drafts";
    LocalUser owner;
    ProjectDraft saved;

    @BeforeEach void setup() {
        owner = principal(7L, "ROLE_USER");
        saved = new ProjectDraft();
        saved.setId(id);
        saved.setOwnerId(7L);
        saved.setRevision(1L);
        saved.setSchemaVersion(1);
        saved.setPayload(mapper.writeValueAsString(ProjectInputValidationTests.draft()));
        saved.setCreatedAt(Instant.parse("2026-09-28T12:00:00Z"));
        saved.setUpdatedAt(saved.getCreatedAt());
        when(drafts.findByIdAndOwnerId(id, 7L)).thenReturn(Optional.of(saved));
        when(drafts.lockOwned(id, 7L)).thenReturn(Optional.of(saved));
        when(drafts.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test void anonymousRequestsAreRejectedOnEveryRoute() throws Exception {
        mvc.perform(get(base)).andExpect(status().isUnauthorized());
        mvc.perform(get(base + "/" + id)).andExpect(status().isUnauthorized());
        mvc.perform(post(base).contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(base + "/" + id).contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(base + "/" + id + "/publish").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(drafts, projects);
    }

    @Test void ownerCanCreateListReadAndUpdateIncompleteDraft() throws Exception {
        String data = mapper.writeValueAsString(ProjectInputValidationTests.draft());
        mvc.perform(post(base).header("Idempotency-Key", id).with(user(owner)).contentType("application/json").content(data))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.data.projectName").value("Product 123"))
                .andExpect(jsonPath("$.payload").doesNotExist()).andExpect(jsonPath("$.ownerId").doesNotExist());
        when(drafts.findByOwnerIdAndPublishedProjectIdIsNullOrderByUpdatedAtDesc(7L)).thenReturn(List.of(saved));
        mvc.perform(get(base).with(user(owner))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id.toString()));
        mvc.perform(get(base + "/" + id).with(user(owner))).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectName").value("Product 123"));
        ObjectNode request = updateRequest();
        ((ObjectNode) request.get("data")).put("projectName", "Changed 123");
        mvc.perform(put(base + "/" + id).with(user(owner)).contentType("application/json")
                .content(mapper.writeValueAsString(request))).andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(2))
                .andExpect(jsonPath("$.data.projectName").value("Changed 123"));
        verifyNoInteractions(projects);
    }

    @Test void ordinaryUserAndAdministratorCannotAccessAnotherOwnersDraft() throws Exception {
        for (String role : List.of("ROLE_USER", "ROLE_ADMIN")) {
            LocalUser other = principal(9L, role);
            mvc.perform(get(base).with(user(other))).andExpect(status().isOk())
                    .andExpect(content().json("[]"));
            mvc.perform(get(base + "/" + id).with(user(other))).andExpect(status().isNotFound());
            mvc.perform(put(base + "/" + id).with(user(other)).contentType("application/json")
                    .content(mapper.writeValueAsString(updateRequest()))).andExpect(status().isNotFound());
            mvc.perform(post(base + "/" + id + "/publish").with(user(other)).contentType("application/json")
                    .content(mapper.writeValueAsString(updateRequest()))).andExpect(status().isNotFound());
        }
        verify(drafts, never()).saveAndFlush(any());
        verifyNoInteractions(projects);
    }

    @Test void rawImpossibleDatesFailBeforeDraftPersistenceOnAllWrites() throws Exception {
        for (String date : List.of("2026-02-30", "2026-13-01", "2025-02-29", "not-a-date")) {
            ObjectNode data = mapper.valueToTree(ProjectInputValidationTests.draft());
            data.putArray("fundingOverviewRows").addObject().put("fundingOverviewStartDate", date);
            mvc.perform(post(base).header("Idempotency-Key", id).with(user(owner)).contentType("application/json")
                    .content(mapper.writeValueAsString(data))).andExpect(status().isBadRequest());
            ObjectNode request = updateRequest();
            request.set("data", data);
            mvc.perform(put(base + "/" + id).with(user(owner)).contentType("application/json")
                    .content(mapper.writeValueAsString(request))).andExpect(status().isBadRequest());
            mvc.perform(post(base + "/" + id + "/publish").with(user(owner)).contentType("application/json")
                    .content(mapper.writeValueAsString(request))).andExpect(status().isBadRequest());
        }
        verify(drafts, never()).saveAndFlush(any());
        verifyNoInteractions(projects);
    }

    @Test void leapDayIsAcceptedAndIncompletePublicationIsRejected() throws Exception {
        ObjectNode data = mapper.valueToTree(ProjectInputValidationTests.draft());
        data.putArray("fundingOverviewRows").addObject().put("fundingOverviewStartDate", "2024-02-29");
        mvc.perform(post(base).header("Idempotency-Key", id).with(user(owner)).contentType("application/json")
                .content(mapper.writeValueAsString(data))).andExpect(status().isCreated());
        mvc.perform(post(base + "/" + id + "/publish").with(user(owner)).contentType("application/json")
                .content(mapper.writeValueAsString(updateRequest()))).andExpect(status().isBadRequest());
        verifyNoInteractions(projects);
    }

    @Test void nullBodiesAndNullDataAreRejected() throws Exception {
        mvc.perform(post(base).header("Idempotency-Key", id).with(user(owner)).contentType("application/json").content("null"))
                .andExpect(status().isBadRequest());
        for (String body : List.of("null", "{\"expectedRevision\":1,\"data\":null}")) {
            mvc.perform(put(base + "/" + id).with(user(owner)).contentType("application/json").content(body))
                    .andExpect(status().isBadRequest());
            mvc.perform(post(base + "/" + id + "/publish").with(user(owner)).contentType("application/json").content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(drafts, never()).saveAndFlush(any());
    }

    @Test void fractionalIntegersAreRejectedWithoutRounding() throws Exception {
        ObjectNode revision = updateRequest();
        revision.put("expectedRevision", 1.9);
        mvc.perform(put(base + "/" + id).with(user(owner)).contentType("application/json")
                .content(mapper.writeValueAsString(revision))).andExpect(status().isBadRequest());
        for (String field : List.of("valueOverview", "outputQuantity")) {
            ObjectNode data = mapper.valueToTree(ProjectInputValidationTests.draft());
            data.putArray(field.equals("valueOverview") ? "fundingOverviewRows" : "outputRows")
                    .addObject().put(field, 1.9);
            mvc.perform(post(base).header("Idempotency-Key", id).with(user(owner))
                    .contentType("application/json").content(mapper.writeValueAsString(data)))
                    .andExpect(status().isBadRequest());
        }
        verify(drafts, never()).saveAndFlush(any());
    }

    @Test void creatingDraftRequiresAValidRetryKey() throws Exception {
        String data = mapper.writeValueAsString(ProjectInputValidationTests.draft());
        mvc.perform(post(base).with(user(owner)).contentType("application/json").content(data))
                .andExpect(status().isBadRequest());
        mvc.perform(post(base).header("Idempotency-Key", "not-a-uuid").with(user(owner))
                .contentType("application/json").content(data)).andExpect(status().isBadRequest());
        verify(drafts, never()).saveAndFlush(any());
    }

    @Test void malformedRevisionIsBadRequestAndStaleRevisionHasSafeConflict() throws Exception {
        ObjectNode malformed = updateRequest();
        malformed.put("expectedRevision", "not-a-number");
        mvc.perform(put(base + "/" + id).with(user(owner)).contentType("application/json")
                .content(mapper.writeValueAsString(malformed))).andExpect(status().isBadRequest());
        ObjectNode stale = updateRequest();
        stale.put("expectedRevision", 8);
        var result = mvc.perform(put(base + "/" + id).with(user(owner)).contentType("application/json")
                        .content(mapper.writeValueAsString(stale))).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFLICT"))
                .andExpect(content().string(not(containsString("ProjectConflictException"))))
                .andExpect(content().string(not(containsString("star_track")))).andReturn();
        String requestId = mapper.readTree(result.getResponse().getContentAsString()).get("requestId").asString();
        assertEquals(requestId, result.getResponse().getHeader("X-Request-ID"));
        UUID.fromString(requestId);
        assertEquals(1L, saved.getRevision());
        verify(drafts, never()).saveAndFlush(any());
    }

    private ObjectNode updateRequest() {
        ObjectNode request = mapper.createObjectNode();
        request.put("expectedRevision", 1);
        request.put("operationId", "682ff3bc-1369-4485-a34f-2e10ca6c5530");
        request.set("data", mapper.valueToTree(ProjectInputValidationTests.draft()));
        return request;
    }

    private LocalUser principal(Long id, String role) {
        User account = new User();
        account.setId(id);
        account.setEnabled(true);
        account.setEmail("synthetic" + id + "@startrack.test");
        when(users.findById(id)).thenReturn(Optional.of(account));
        when(users.lockForDraftCreation(id)).thenReturn(Optional.of(account));
        return new LocalUser(account.getEmail(), "Synthetic", "User", "synthetic-password",
                true, false, true, true, true, List.of(new SimpleGrantedAuthority(role)), account);
    }
}
