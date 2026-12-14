package com.star_track.star_track.starTrack.resource;

import com.star_track.star_track.starTrack.dto.ProjectCreateDTO;
import com.star_track.star_track.starTrack.service.ProjectDraftService;
import com.star_track.star_track.starTrack.service.ProjectDraftService.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/project-drafts")
public class ProjectDraftResource {
    private final ProjectDraftService service;

    public ProjectDraftResource(ProjectDraftService service) { this.service = service; }

    @GetMapping
    public List<DraftSummary> mine() { return service.mine(); }

    @GetMapping("/{id}")
    public DraftResponse get(@PathVariable UUID id) { return service.get(id); }

    @PostMapping
    public ResponseEntity<DraftResponse> create(@RequestHeader("Idempotency-Key") UUID creationId,
                                               @RequestBody ProjectCreateDTO data) {
        DraftResponse draft = service.create(creationId, data);
        return ResponseEntity.created(URI.create("/api/project-drafts/" + draft.id())).body(draft);
    }

    @PutMapping("/{id}")
    public DraftResponse update(@PathVariable UUID id, @RequestBody DraftUpdate request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/publish")
    public PublishResult publish(@PathVariable UUID id, @RequestBody PublishRequest request) {
        return service.publish(id, request);
    }
}
