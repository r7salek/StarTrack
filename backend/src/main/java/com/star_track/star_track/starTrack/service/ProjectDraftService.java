package com.star_track.star_track.starTrack.service;

import com.star_track.star_track.starTrack.dto.ProjectCreateDTO;
import com.star_track.star_track.starTrack.exception.ApiRequestException;
import com.star_track.star_track.starTrack.exception.ProjectConflictException;
import com.star_track.star_track.starTrack.model.ProjectDraft;
import com.star_track.star_track.starTrack.registration.dto.LocalUser;
import com.star_track.star_track.starTrack.registration.exception.ResourceNotFoundException;
import com.star_track.star_track.starTrack.repo.ProjectDraftRepo;
import com.star_track.star_track.starTrack.repo.UserRepo;
import jakarta.transaction.Transactional;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ProjectDraftService {
    public record DraftSummary(UUID id, long revision, String projectName, Instant updatedAt) {}
    public record DraftResponse(UUID id, long revision, int schemaVersion, Instant updatedAt,
                                ProjectCreateDTO data) {}
    public record DraftUpdate(Long expectedRevision, ProjectCreateDTO data) {}
    public record PublishRequest(Long expectedRevision, UUID operationId, ProjectCreateDTO data) {}
    public record PublishResult(UUID projectId) {}

    private final ProjectDraftRepo drafts;
    private final UserRepo users;
    private final ProjectCreateService projects;
    private final ObjectMapper mapper;

    public ProjectDraftService(ProjectDraftRepo drafts, UserRepo users,
                               ProjectCreateService projects, ObjectMapper mapper) {
        this.drafts = drafts;
        this.users = users;
        this.projects = projects;
        this.mapper = mapper;
    }

    public List<DraftSummary> mine() {
        return drafts.findByOwnerIdAndPublishedProjectIdIsNullOrderByUpdatedAtDesc(actorId()).stream()
                .map(d -> new DraftSummary(d.getId(), d.getRevision(), decode(d).getProjectName(), d.getUpdatedAt()))
                .toList();
    }

    public DraftResponse get(UUID id) {
        ProjectDraft draft = drafts.findByIdAndOwnerId(id, actorId()).orElseThrow(() -> missing(id));
        if (draft.getPublishedProjectId() != null) throw missing(id);
        return response(draft);
    }

    public DraftResponse create(UUID creationId, ProjectCreateDTO data) {
        Long ownerId = actorId();
        if (creationId == null) throw new ApiRequestException("Draft creation ID is required");
        validate(data, false);
        users.lockForDraftCreation(ownerId).orElseThrow(() -> new InsufficientAuthenticationException("Authentication required"));
        String payload = mapper.writeValueAsString(data);
        var existing = drafts.findById(creationId);
        if (existing.isPresent()) {
            ProjectDraft previous = existing.get();
            if (!ownerId.equals(previous.getOwnerId()) || previous.getPublishedProjectId() != null
                    || previous.getRevision() != 1
                    || !mapper.readTree(previous.getPayload()).equals(mapper.readTree(payload))) {
                throw new ProjectConflictException();
            }
            return response(previous);
        }
        ProjectDraft draft = new ProjectDraft();
        draft.setId(creationId);
        draft.setOwnerId(ownerId);
        draft.setRevision(1);
        draft.setSchemaVersion(1);
        draft.setPayload(payload);
        draft.setCreatedAt(Instant.now());
        draft.setUpdatedAt(draft.getCreatedAt());
        return response(drafts.saveAndFlush(draft));
    }

    public DraftResponse update(UUID id, DraftUpdate request) {
        ProjectDraft draft = ownedLock(id);
        if (request == null) throw new ApiRequestException("Draft update is required");
        editable(draft, request.expectedRevision());
        validate(request.data(), false);
        draft.setPayload(mapper.writeValueAsString(request.data()));
        draft.setRevision(draft.getRevision() + 1);
        draft.setUpdatedAt(Instant.now());
        return response(drafts.saveAndFlush(draft));
    }

    public PublishResult publish(UUID id, PublishRequest request) {
        ProjectDraft draft = ownedLock(id);
        if (request == null || request.operationId() == null) {
            throw new ApiRequestException("Publish operation ID is required");
        }
        if (draft.getPublishedProjectId() != null) {
            if (!request.operationId().equals(draft.getPublishOperationId())) throw new ProjectConflictException();
            return new PublishResult(draft.getPublishedProjectId());
        }
        editable(draft, request.expectedRevision());
        validate(request.data(), true);
        String publishedPayload = mapper.writeValueAsString(request.data());
        UUID projectId = projects.create(request.data()).getProjectId();
        draft.setPayload(publishedPayload);
        draft.setPublishedProjectId(projectId);
        draft.setPublishOperationId(request.operationId());
        draft.setRevision(draft.getRevision() + 1);
        draft.setUpdatedAt(Instant.now());
        drafts.saveAndFlush(draft);
        return new PublishResult(projectId);
    }

    private void validate(ProjectCreateDTO data, boolean complete) {
        if (data == null) throw new ApiRequestException("Draft data is required");
        if (data.getId() != null || data.getExpectedVersion() != null || data.getApplyValue() != null) {
            throw new ApiRequestException("Draft data cannot reference a project version or status");
        }
        ProjectInputValidation.validate(data, complete);
    }

    private void editable(ProjectDraft draft, Long expectedRevision) {
        if (draft.getPublishedProjectId() != null || expectedRevision == null || expectedRevision < 1
                || expectedRevision != draft.getRevision() || draft.getRevision() == Long.MAX_VALUE) {
            throw new ProjectConflictException();
        }
        if (draft.getSchemaVersion() != 1) throw new ApiRequestException("Unsupported draft format");
    }

    private ProjectDraft ownedLock(UUID id) {
        return drafts.lockOwned(id, actorId()).orElseThrow(() -> missing(id));
    }

    private ResourceNotFoundException missing(UUID id) {
        return new ResourceNotFoundException("Draft", "id", id);
    }

    private ProjectCreateDTO decode(ProjectDraft draft) {
        if (draft.getSchemaVersion() != 1) throw new ApiRequestException("Unsupported draft format");
        return mapper.readValue(draft.getPayload(), ProjectCreateDTO.class);
    }

    private DraftResponse response(ProjectDraft draft) {
        return new DraftResponse(draft.getId(), draft.getRevision(), draft.getSchemaVersion(),
                draft.getUpdatedAt(), decode(draft));
    }

    private Long actorId() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof LocalUser principal)) {
            throw new InsufficientAuthenticationException("Authentication required");
        }
        var user = users.findById(principal.getUser().getId())
                .orElseThrow(() -> new InsufficientAuthenticationException("Authentication required"));
        if (!user.isEnabled()) throw new InsufficientAuthenticationException("Authentication required");
        return user.getId();
    }
}
