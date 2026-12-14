package com.star_track.star_track;

import com.star_track.star_track.starTrack.dto.ProjectCreateDTO;
import com.star_track.star_track.starTrack.exception.ProjectConflictException;
import com.star_track.star_track.starTrack.model.*;
import com.star_track.star_track.starTrack.registration.dto.LocalUser;
import com.star_track.star_track.starTrack.repo.*;
import com.star_track.star_track.starTrack.service.ProjectCreateService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProjectHistoryTests {
    final UserRepo users = mock(UserRepo.class);
    final ProjectRepo roots = mock(ProjectRepo.class);
    final ProjectCreateRepo versions = mock(ProjectCreateRepo.class);
    final ProjectCreateService service = new ProjectCreateService(users, versions, roots);
    final UUID projectId = UUID.fromString("133eb47c-b775-4013-b6ae-502d6c213056");

    @BeforeEach void authenticate() {
        User actor = new User();
        actor.setId(7L);
        actor.setEnabled(true);
        actor.setEmail("actor@startrack.test");
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
        LocalUser principal = new LocalUser(actor.getEmail(), "Synthetic", "Actor", "synthetic-password",
                true, false, true, true, true, authorities, actor);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, authorities));
        when(users.findById(7L)).thenReturn(Optional.of(actor));
        when(versions.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach void clearAuthentication() { SecurityContextHolder.clearContext(); }

    @Test void newProjectsHaveIndependentIdsEvenWhenNamesMatchAndIgnoreLegacyUrlEmail() {
        ProjectCreate first = service.AddToProjectCreate("forged@startrack.test", payload());
        ProjectCreate second = service.AddToProjectCreate("forged@startrack.test", payload());
        assertNotNull(first.getProjectId());
        assertNotEquals(first.getProjectId(), second.getProjectId());
        assertEquals(first.getProjectName(), second.getProjectName());
        assertEquals(1, first.getVersionNumber());
        assertEquals(7L, first.getCreatedBy());
        assertEquals(7L, first.getModifiedBy());
        assertEquals("actor@startrack.test", first.getCreatedEmail());
        var rootCaptor = org.mockito.ArgumentCaptor.forClass(Project.class);
        verify(roots, times(2)).saveAndFlush(rootCaptor.capture());
        assertEquals(7L, rootCaptor.getAllValues().get(0).getCreatedBy());
        verify(users, never()).findByEmail(anyString());
    }

    @Test void appendLocksPermanentRootChecksExpectedVersionAndPreservesOldSnapshot() {
        Project root = root(false);
        ProjectCreate previous = previous(2);
        previous.setProjectName("Before rename");
        previous.setApplyValue(ProjectCreate.ACCEPTED);
        when(roots.lockById(projectId)).thenReturn(Optional.of(root));
        when(versions.findFirstByProjectIdOrderByVersionNumberDesc(projectId)).thenReturn(Optional.of(previous));
        ProjectCreateDTO dto = payload();
        dto.setProjectName("After rename");
        ProjectCreate next = service.append(projectId, 2, dto);
        assertEquals(projectId, next.getProjectId());
        assertEquals(3, next.getVersionNumber());
        assertEquals("After rename", next.getProjectName());
        assertEquals(ProjectCreate.ACCEPTED, next.getApplyValue());
        assertEquals("Before rename", previous.getProjectName());
        assertEquals(2, previous.getVersionNumber());
        var order = inOrder(roots, versions);
        order.verify(roots).lockById(projectId);
        order.verify(versions, times(2)).findFirstByProjectIdOrderByVersionNumberDesc(projectId);
        order.verify(versions).saveAndFlush(next);
    }

    @Test void staleOrArchivedProjectRejectsAppendBeforeSavingAnything() {
        Project root = root(false);
        when(roots.lockById(projectId)).thenReturn(Optional.of(root));
        when(versions.findFirstByProjectIdOrderByVersionNumberDesc(projectId)).thenReturn(Optional.of(previous(3)));
        assertThrows(ProjectConflictException.class, () -> service.append(projectId, 2, payload()));
        root.setArchived(true);
        assertThrows(ProjectConflictException.class, () -> service.append(projectId, 3, payload()));
        verify(versions, never()).saveAndFlush(any());
    }

    @Test void editingPreservesAcquiredFundingWithoutReusingHistoricalChildIds() {
        ProjectCreate previous = previous(1);
        FundingRows funding = new FundingRows();
        funding.setId(71L);
        funding.setFunding("UKRI-MRC");
        funding.setScheme("DPFS");
        funding.setValue(12000);
        previous.setFundingRows(Set.of(funding));
        when(roots.lockById(projectId)).thenReturn(Optional.of(root(false)));
        when(versions.findFirstByProjectIdOrderByVersionNumberDesc(projectId)).thenReturn(Optional.of(previous));

        ProjectCreate next = service.append(projectId, 1, payload());

        assertEquals(1, next.getFundingRows().size());
        FundingRows retained = next.getFundingRows().iterator().next();
        assertEquals("DPFS", retained.getScheme());
        assertEquals(12000, retained.getValue());
        assertNull(retained.getId());
        assertNotSame(funding, retained);
        assertEquals(71L, funding.getId());
    }

    @Test void suppliedLegacyVersionCannotReferToAnotherPermanentProject() {
        when(roots.lockById(projectId)).thenReturn(Optional.of(root(false)));
        when(versions.findFirstByProjectIdOrderByVersionNumberDesc(projectId)).thenReturn(Optional.of(previous(1)));
        ProjectCreate foreign = previous(1);
        foreign.setProjectId(UUID.randomUUID());
        when(versions.findById(99L)).thenReturn(Optional.of(foreign));
        ProjectCreateDTO dto = payload();
        dto.setId(99L);
        assertThrows(ProjectConflictException.class, () -> service.append(projectId, 1, dto));
        verify(versions, never()).saveAndFlush(any());
    }

    @Test void statusUpdateAppendsFreshChildRecordsWithoutHistoricBackReferences() {
        ProjectCreate previous = previous(1);
        GroupMemberRows member = new GroupMemberRows();
        member.setId(31L);
        member.setFirstNamePostDoc("Historic member");
        member.setProjectCreate(Set.of(previous));
        previous.setGroupMemberRows(Set.of(member));
        when(versions.findById(10L)).thenReturn(Optional.of(previous));
        when(roots.lockById(projectId)).thenReturn(Optional.of(root(false)));
        when(versions.findFirstByProjectIdOrderByVersionNumberDesc(projectId)).thenReturn(Optional.of(previous));
        ProjectCreate next = service.updateUserPerm(10L, ProjectCreate.ACCEPTED);
        assertEquals(2, next.getVersionNumber());
        assertEquals(ProjectCreate.ACCEPTED, next.getApplyValue());
        assertEquals(ProjectCreate.SUBMITTED, previous.getApplyValue());
        GroupMemberRows copy = next.getGroupMemberRows().iterator().next();
        assertNotSame(member, copy);
        assertNull(copy.getId());
        assertEquals("Historic member", copy.getFirstNamePostDoc());
        assertTrue(copy.getProjectCreate() == null || copy.getProjectCreate().isEmpty());
        assertEquals(31L, member.getId());
        assertEquals(Set.of(previous), member.getProjectCreate());
    }

    @Test void archiveRetainsVersionsAndRecordsActorOnce() {
        Project root = root(false);
        when(roots.lockById(projectId)).thenReturn(Optional.of(root));
        service.archive(projectId);
        assertTrue(root.isArchived());
        assertEquals(7L, root.getArchivedBy());
        assertNotNull(root.getArchivedAt());
        Date archivedAt = root.getArchivedAt();
        service.archive(projectId);
        assertSame(archivedAt, root.getArchivedAt());
        verify(roots).save(root);
        verifyNoInteractions(versions);
        verify(roots, never()).delete(any());
    }

    @Test void statusCopyPreservesDistinctHistoricRowsWithIdenticalBusinessValues() {
        ProjectCreate previous = previous(1);
        GroupMemberRows first = new GroupMemberRows();
        first.setId(31L);
        first.setFirstNamePostDoc("Identical value");
        GroupMemberRows second = new GroupMemberRows();
        second.setId(32L);
        second.setFirstNamePostDoc("Identical value");
        previous.setGroupMemberRows(new HashSet<>(List.of(first, second)));
        when(versions.findById(10L)).thenReturn(Optional.of(previous));
        when(roots.lockById(projectId)).thenReturn(Optional.of(root(false)));
        when(versions.findFirstByProjectIdOrderByVersionNumberDesc(projectId)).thenReturn(Optional.of(previous));

        ProjectCreate next = service.updateUserPerm(10L, ProjectCreate.ACCEPTED);

        assertEquals(2, next.getGroupMemberRows().size(), "Distinct old rows must not collapse when fresh IDs are assigned");
        var copies = new ArrayList<>(next.getGroupMemberRows());
        assertNotSame(copies.get(0), copies.get(1));
        for (GroupMemberRows copy : copies) {
            assertNull(copy.getId());
            assertEquals("Identical value", copy.getFirstNamePostDoc());
            assertNotSame(first, copy);
            assertNotSame(second, copy);
        }
        assertEquals(31L, first.getId());
        assertEquals(32L, second.getId());
        assertEquals(2, previous.getGroupMemberRows().size());
    }

    @Test void identicalInputRowsRemainDistinctNewChildSnapshots() {
        ProjectCreateDTO dto = payload();
        var first = new com.star_track.star_track.starTrack.dto.GroupMemberRowsResponse();
        first.setFirstNamePostDoc("Identical input");
        var second = new com.star_track.star_track.starTrack.dto.GroupMemberRowsResponse();
        second.setFirstNamePostDoc("Identical input");
        dto.setGroupMemberRows(List.of(first, second));

        ProjectCreate created = service.create(dto);

        assertEquals(2, created.getGroupMemberRows().size());
        var copies = new ArrayList<>(created.getGroupMemberRows());
        assertNotSame(copies.get(0), copies.get(1));
        assertEquals("Identical input", copies.get(0).getFirstNamePostDoc());
        assertEquals("Identical input", copies.get(1).getFirstNamePostDoc());
    }

    @Test void knowledgeOutputMetadataPersistsAndStatusCopiesPreserveTwoPublications() {
        ProjectCreateDTO dto = payload();
        var first = new com.star_track.star_track.starTrack.dto.OutputRowsResponse();
        first.setOutputType("academic-publication");
        first.setTitle("First publication");
        first.setReference("10.1234/first");
        first.setOutputQuantity(1L);
        first.setOutputDate(java.time.LocalDate.of(2026, 10, 2));
        var second = new com.star_track.star_track.starTrack.dto.OutputRowsResponse();
        second.setOutputType("academic-publication");
        second.setTitle("Second publication");
        second.setReference("10.1234/second");
        second.setOutputQuantity(1L);
        dto.setOutputRows(List.of(first, second));
        ProjectCreate created = service.create(dto);
        assertEquals(2, created.getOutputRows().size());
        assertEquals(Set.of("10.1234/first", "10.1234/second"),
                created.getOutputRows().stream().map(OutputRows::getReference).collect(java.util.stream.Collectors.toSet()));
        assertEquals(2L, created.getOutputRows().stream().mapToLong(OutputRows::getOutputQuantity).sum());
        created.setId(10L);
        created.setProjectId(projectId);
        created.setVersionNumber(1);
        when(versions.findById(10L)).thenReturn(Optional.of(created));
        when(roots.lockById(projectId)).thenReturn(Optional.of(root(false)));
        when(versions.findFirstByProjectIdOrderByVersionNumberDesc(projectId)).thenReturn(Optional.of(created));
        ProjectCreate next = service.updateUserPerm(10L, ProjectCreate.ACCEPTED);
        assertEquals(2, next.getOutputRows().size());
        assertEquals(Set.of("10.1234/first", "10.1234/second"),
                next.getOutputRows().stream().map(OutputRows::getReference).collect(java.util.stream.Collectors.toSet()));
        for (OutputRows copy : next.getOutputRows()) {
            assertNull(copy.getId());
            assertEquals("academic-publication", copy.getOutputType());
            assertEquals(1L, copy.getOutputQuantity());
            assertTrue(created.getOutputRows().stream().noneMatch(old -> old == copy));
        }
    }

    @Test void otrPersonnelFundingPeriodsAndDistinctRowsSurviveCreationAndHistoryCopies() {
        ProjectCreateDTO dto = payload();
        var first = OtrPersonnelTests.complete();
        first.setFte(new java.math.BigDecimal("0.20"));
        first.setFundingReference("Project grant A");
        var second = OtrPersonnelTests.complete();
        second.setFundingSource("otr-internal");
        second.setFundingReference("OTR grant B");
        second.setAllocatedAmount(new java.math.BigDecimal("2400.50"));
        second.setInvolvementStartDate(java.time.LocalDate.of(2027, 6, 2));
        dto.setOtrRows(List.of(first, second, OtrPersonnelTests.complete()));
        ProjectCreate created = service.create(dto);
        assertEquals(3, created.getOtrRows().size());
        assertEquals(Set.of("project-grant", "otr-internal"), created.getOtrRows().stream()
                .map(OtrRows::getFundingSource).collect(java.util.stream.Collectors.toSet()));
        assertEquals(3, created.getOtrRows().stream().filter(row -> "Alex Smith".equals(row.getOtrTeamMember())).count());
        assertTrue(created.getOtrRows().stream().anyMatch(row -> "OTR grant B".equals(row.getFundingReference())
                && new java.math.BigDecimal("2400.50").equals(row.getAllocatedAmount())
                && java.time.LocalDate.of(2027, 6, 2).equals(row.getInvolvementStartDate())));
        created.setId(10L);
        created.setProjectId(projectId);
        created.setVersionNumber(1);
        when(versions.findById(10L)).thenReturn(Optional.of(created));
        when(roots.lockById(projectId)).thenReturn(Optional.of(root(false)));
        when(versions.findFirstByProjectIdOrderByVersionNumberDesc(projectId)).thenReturn(Optional.of(created));
        ProjectCreate next = service.updateUserPerm(10L, ProjectCreate.ACCEPTED);
        assertEquals(3, next.getOtrRows().size());
        for (OtrRows copy : next.getOtrRows()) {
            assertNull(copy.getId());
            assertEquals(List.of("project-manager"), copy.getRoles());
            assertEquals(java.time.LocalDate.of(2028, 10, 2), copy.getInvolvementEndDate());
            assertTrue(created.getOtrRows().stream().noneMatch(old -> old == copy));
            copy.setRoles(List.of("regulatory-adviser"));
        }
        assertTrue(created.getOtrRows().stream().allMatch(old -> List.of("project-manager").equals(old.getRoles())));

        dto.setOtrRows(List.of(first, first));
        assertEquals(2, service.create(dto).getOtrRows().size());
    }

    @Test void ambiguousLegacyNameNeverCombinesIndependentHistories() {
        ProjectCreate first = previous(1);
        ProjectCreate second = previous(1);
        second.setProjectId(UUID.randomUUID());
        when(versions.findByProjectName("Same title")).thenReturn(List.of(first, second));
        assertThrows(ProjectConflictException.class, () -> service.getCreateProjectDataHistory("Same title"));
        verify(versions, never()).findByProjectIdOrderByVersionNumberDesc(any());
    }

    private Project root(boolean archived) {
        Project root = new Project();
        root.setId(projectId);
        root.setArchived(archived);
        return root;
    }

    private ProjectCreate previous(int number) {
        ProjectCreate entity = new ProjectCreate();
        entity.setId(10L);
        entity.setProjectId(projectId);
        entity.setVersionNumber(number);
        entity.setApplyValue(ProjectCreate.SUBMITTED);
        entity.setGroupMemberRows(new HashSet<>());
        entity.setOutputRows(new HashSet<>());
        entity.setCollaborationRows(new HashSet<>());
        entity.setExternalAdvisorsRows(new HashSet<>());
        entity.setSubContractorsRows(new HashSet<>());
        entity.setPpiRows(new HashSet<>());
        entity.setOtrRows(new HashSet<>());
        entity.setFundingRows(new HashSet<>());
        entity.setFundingOverviewRows(new HashSet<>());
        return entity;
    }

    static ProjectCreateDTO payload() {
        ProjectCreateDTO dto = new ProjectCreateDTO();
        dto.setProjectName("Same title");
        dto.setFirstNamePI("Synthetic");
        dto.setLastNamePI("Researcher");
        dto.setEmailPI("synthetic@example.test");
        dto.setDepartmentPI("Department 1");
        dto.setCrsidPI("sr123");
        dto.setModality(List.of("Diagnostic"));
        dto.setAreaOfExpertise(List.of("Cancer"));
        dto.setGroupMemberRows(List.of());
        dto.setOutputRows(List.of());
        var collaboration = new com.star_track.star_track.starTrack.dto.CollaborationRowsResponse();
        collaboration.setCollaboration("None");
        dto.setCollaborationRows(List.of(collaboration));
        dto.setExternalAdvisorsRows(List.of());
        dto.setSubContractorsRows(List.of());
        dto.setPpiRows(List.of());
        dto.setOtrRows(List.of());
        dto.setFundingRows(List.of());
        var funding = new com.star_track.star_track.starTrack.dto.FundingOverviewRowsResponse();
        funding.setFundingOverview(List.of("NIHR"));
        funding.setSchemeOverview("i4i Connect");
        dto.setFundingOverviewRows(List.of(funding));
        return dto;
    }
}
