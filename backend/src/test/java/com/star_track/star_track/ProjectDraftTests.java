package com.star_track.star_track;

import com.star_track.star_track.starTrack.dto.ProjectCreateDTO;
import com.star_track.star_track.starTrack.exception.ApiRequestException;
import com.star_track.star_track.starTrack.exception.ProjectConflictException;
import com.star_track.star_track.starTrack.model.*;
import com.star_track.star_track.starTrack.registration.dto.LocalUser;
import com.star_track.star_track.starTrack.registration.exception.ResourceNotFoundException;
import com.star_track.star_track.starTrack.repo.*;
import com.star_track.star_track.starTrack.service.*;
import com.star_track.star_track.starTrack.service.ProjectDraftService.*;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProjectDraftTests {
    final ProjectDraftRepo drafts = mock(ProjectDraftRepo.class);
    final UserRepo users = mock(UserRepo.class);
    final ProjectCreateService projects = mock(ProjectCreateService.class);
    final JsonMapper mapper = JsonMapper.builder().build();
    final ProjectDraftService service = new ProjectDraftService(drafts, users, projects, mapper);
    final UUID id = UUID.fromString("133eb47c-b775-4013-b6ae-502d6c213056");
    MockedStatic<ProjectInputValidation> validation;

    @BeforeEach void setup() {
        validation = mockStatic(ProjectInputValidation.class);
        authenticate(7L, "ROLE_USER");
        when(drafts.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    }

    @AfterEach void cleanup() {
        validation.close();
        SecurityContextHolder.clearContext();
    }

    @Test void createsPrivateTypedDraftAndValidatesIncompleteData() {
        ProjectCreateDTO data = payload();
        DraftResponse result = service.create(id, data);
        assertEquals(1L, result.revision());
        assertEquals(1, result.schemaVersion());
        assertEquals("Synthetic project", result.data().getProjectName());
        var capture = org.mockito.ArgumentCaptor.forClass(ProjectDraft.class);
        verify(drafts).saveAndFlush(capture.capture());
        assertEquals(7L, capture.getValue().getOwnerId());
        assertNull(capture.getValue().getPublishedProjectId());
        validation.verify(() -> ProjectInputValidation.validate(data, false));
        verifyNoInteractions(projects);
    }

    @Test void ownerCanReloadSavedPayload() {
        ProjectDraft draft = draft();
        when(drafts.findByIdAndOwnerId(id, 7L)).thenReturn(Optional.of(draft));
        assertEquals("Synthetic project", service.get(id).data().getProjectName());
        when(drafts.findByOwnerIdAndPublishedProjectIdIsNullOrderByUpdatedAtDesc(7L)).thenReturn(List.of(draft));
        assertEquals(id, service.mine().get(0).id());
    }

    @Test void repeatedCreationReturnsSameDraftAndRejectsChangedPayloadOrOtherOwner() {
        ProjectDraft saved = draft();
        when(drafts.findById(id)).thenReturn(Optional.of(saved));
        assertEquals(id, service.create(id, payload()).id());
        assertEquals(id, service.create(id, payload()).id());
        ProjectCreateDTO changed = payload();
        changed.setProjectName("Changed request");
        assertThrows(ProjectConflictException.class, () -> service.create(id, changed));
        authenticate(9L, "ROLE_ADMIN");
        assertThrows(ProjectConflictException.class, () -> service.create(id, payload()));
        verify(drafts, never()).saveAndFlush(any());
    }

    @Test void anotherUserAndAdministratorCannotReadUpdateOrPublish() {
        for (String role : List.of("ROLE_USER", "ROLE_ADMIN")) {
            authenticate(9L, role);
            assertThrows(ResourceNotFoundException.class, () -> service.get(id));
            assertThrows(ResourceNotFoundException.class, () -> service.update(id, new DraftUpdate(1L, payload())));
            assertThrows(ResourceNotFoundException.class, () -> service.publish(id,
                    new PublishRequest(1L, UUID.randomUUID(), payload())));
        }
        verifyNoInteractions(projects);
        verify(drafts, never()).saveAndFlush(any());
    }

    @Test void anonymousAndDisabledAccountsCannotAccessDrafts() {
        SecurityContextHolder.clearContext();
        assertThrows(InsufficientAuthenticationException.class, service::mine);
        authenticate(7L, "ROLE_USER");
        User disabled = new User();
        disabled.setId(7L);
        disabled.setEnabled(false);
        when(users.findById(7L)).thenReturn(Optional.of(disabled));
        assertThrows(InsufficientAuthenticationException.class, service::mine);
        verifyNoInteractions(drafts);
    }

    @Test void updateRequiresCurrentRevisionAndPreservesPayloadOnConflict() {
        ProjectDraft draft = lockedDraft();
        String before = draft.getPayload();
        assertThrows(ProjectConflictException.class, () -> service.update(id, new DraftUpdate(2L, payload())));
        assertEquals(before, draft.getPayload());
        assertEquals(1L, draft.getRevision());
        verify(drafts, never()).saveAndFlush(any());
        ProjectCreateDTO changed = payload();
        changed.setProjectName("Changed project");
        assertEquals(2L, service.update(id, new DraftUpdate(1L, changed)).revision());
        assertEquals("Changed project", mapper.readValue(draft.getPayload(), ProjectCreateDTO.class).getProjectName());
    }

    @Test void rejectsProjectReferencesAndStatusInDraftData() {
        ProjectCreateDTO data = payload();
        data.setId(4L);
        assertThrows(ApiRequestException.class, () -> service.create(id, data));
        data.setId(null);
        data.setExpectedVersion(1);
        assertThrows(ApiRequestException.class, () -> service.create(id, data));
        data.setExpectedVersion(null);
        data.setApplyValue("ACCEPTED");
        assertThrows(ApiRequestException.class, () -> service.create(id, data));
        verifyNoInteractions(drafts, projects);
    }

    @Test void publishUsesCurrentPayloadAndSameOperationRetryReturnsOneProject() {
        ProjectDraft draft = lockedDraft();
        UUID projectId = UUID.randomUUID();
        UUID operationId = UUID.randomUUID();
        ProjectCreateDTO latest = payload();
        latest.setProjectName("Latest unsaved edit");
        ProjectCreate project = new ProjectCreate();
        project.setProjectId(projectId);
        when(projects.create(latest)).thenReturn(project);
        PublishRequest request = new PublishRequest(1L, operationId, latest);
        assertEquals(projectId, service.publish(id, request).projectId());
        assertEquals(projectId, service.publish(id, request).projectId());
        assertEquals(operationId, draft.getPublishOperationId());
        assertEquals("Latest unsaved edit", mapper.readValue(draft.getPayload(), ProjectCreateDTO.class).getProjectName());
        verify(projects, times(1)).create(latest);
        validation.verify(() -> ProjectInputValidation.validate(latest, true));
        assertThrows(ProjectConflictException.class, () -> service.publish(id,
                new PublishRequest(1L, UUID.randomUUID(), latest)));
        assertThrows(ProjectConflictException.class, () -> service.update(id, new DraftUpdate(2L, latest)));
    }

    @Test void validationFailureDoesNotMutateDraftOrCreateProject() {
        ProjectDraft draft = lockedDraft();
        ProjectCreateDTO incomplete = payload();
        validation.when(() -> ProjectInputValidation.validate(incomplete, true))
                .thenThrow(new ApiRequestException("Required fields are missing"));
        String before = draft.getPayload();
        assertThrows(ApiRequestException.class, () -> service.publish(id,
                new PublishRequest(1L, UUID.randomUUID(), incomplete)));
        assertEquals(before, draft.getPayload());
        assertNull(draft.getPublishedProjectId());
        verifyNoInteractions(projects);
        verify(drafts, never()).saveAndFlush(any());
    }

    @Test void failedProjectCreationLeavesDraftUnchanged() {
        ProjectDraft draft = lockedDraft();
        when(projects.create(any())).thenThrow(new IllegalStateException("Synthetic persistence failure"));
        String before = draft.getPayload();
        assertThrows(IllegalStateException.class, () -> service.publish(id,
                new PublishRequest(1L, UUID.randomUUID(), payload())));
        assertEquals(before, draft.getPayload());
        assertEquals(1L, draft.getRevision());
        assertNull(draft.getPublishedProjectId());
        verify(drafts, never()).saveAndFlush(any());
    }

    private ProjectDraft lockedDraft() {
        ProjectDraft draft = draft();
        when(drafts.lockOwned(id, 7L)).thenReturn(Optional.of(draft));
        return draft;
    }

    private ProjectDraft draft() {
        ProjectDraft draft = new ProjectDraft();
        draft.setId(id);
        draft.setOwnerId(7L);
        draft.setRevision(1);
        draft.setSchemaVersion(1);
        draft.setPayload(mapper.writeValueAsString(payload()));
        draft.setCreatedAt(Instant.parse("2026-09-28T12:00:00Z"));
        draft.setUpdatedAt(draft.getCreatedAt());
        return draft;
    }

    private ProjectCreateDTO payload() {
        ProjectCreateDTO data = new ProjectCreateDTO();
        data.setProjectName("Synthetic project");
        return data;
    }

    private void authenticate(Long id, String role) {
        User actor = new User();
        actor.setId(id);
        actor.setEnabled(true);
        actor.setEmail("synthetic@startrack.test");
        var authorities = List.of(new SimpleGrantedAuthority(role));
        LocalUser principal = new LocalUser(actor.getEmail(), "Synthetic", "Actor", "synthetic-password",
                true, false, true, true, true, authorities, actor);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
        when(users.findById(id)).thenReturn(Optional.of(actor));
        when(users.lockForDraftCreation(id)).thenReturn(Optional.of(actor));
    }
}
