package issue.tracker.system.core.service;

import issue.tracker.system.core.exception.ForbiddenOperationException;
import issue.tracker.system.core.exception.NotFoundException;
import issue.tracker.system.core.exception.RuleViolationException;
import issue.tracker.system.core.model.Issue;
import issue.tracker.system.core.model.Lifecycle;
import issue.tracker.system.core.model.Membership;
import issue.tracker.system.core.model.Project;
import issue.tracker.system.core.model.ProjectRole;
import issue.tracker.system.core.model.Status;
import issue.tracker.system.core.model.SystemRole;
import issue.tracker.system.core.model.Transition;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.repository.IssueRepository;
import issue.tracker.system.core.repository.LifecycleRepository;
import issue.tracker.system.core.repository.MembershipRepository;
import issue.tracker.system.core.repository.ProjectRepository;
import issue.tracker.system.core.repository.StatusRepository;
import issue.tracker.system.core.repository.TransitionRepository;
import issue.tracker.system.core.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit-тесты для {@link IssueService}: создание в первом статусе, матрица прав
 * для редактирования и смены статусов и правила видимости корзины.
 */
@ExtendWith(MockitoExtension.class)
class IssueServiceTest {

    @Mock
    private IssueRepository issueRepository;
    @Mock
    private LifecycleRepository lifecycleRepository;
    @Mock
    private StatusRepository statusRepository;
    @Mock
    private TransitionRepository transitionRepository;
    @Mock
    private MembershipRepository membershipRepository;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private static final Instant NOW = Instant.parse("2026-01-15T12:00:00Z");
    private static final Clock FIXED_CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private IssueService issueService;

    @BeforeEach
    void setUp() {
        lenient().when(projectRepository.lockForIssueCreation(1L)).thenReturn(Optional.of(project));
        lenient().when(projectRepository.lockForIssueChange(300L)).thenReturn(Optional.of(project));
        lenient().when(projectRepository.findByIdAndDeletedAtNull(1L)).thenReturn(Optional.of(project));
        AccessService accessService = new AccessService(membershipRepository, projectRepository);
        issueService = new IssueService(
                issueRepository, lifecycleRepository, statusRepository, transitionRepository,
                membershipRepository, userRepository, accessService, eventPublisher, FIXED_CLOCK);
    }

    private final User developer = User.builder().id(100L).name("Dev").email("d@i.ly").password("x")
            .systemRole(SystemRole.USER).build();
    private final User stranger = User.builder().id(777L).name("Stranger").email("s@i.ly").password("x")
            .systemRole(SystemRole.USER).build();
    private final Project project = Project.builder().id(1L).name("Project").build();
    private final Membership devMembership = Membership.builder().id(200L).user(developer).project(project)
            .role(ProjectRole.DEVELOPER).build();
    private final Membership leadMembership = Membership.builder().id(201L).user(developer).project(project)
            .role(ProjectRole.PROJECT_LEAD).build();
    private final Lifecycle lifecycle = Lifecycle.builder().id(2L).project(project).build();
    private final Status todo = Status.builder().id(11L).name("To Do").order(0).lifecycle(lifecycle).build();
    private final Status done = Status.builder().id(12L).name("Done").order(1).lifecycle(lifecycle).build();

    private Issue issue(Membership author, Status status) {
        return Issue.builder().id(300L).title("  Fix login  ").description("d").type("BUG").priority("HIGH")
                .startDate(Instant.parse("2026-01-10T00:00:00Z"))
                .dueDate(Instant.parse("2026-01-20T00:00:00Z"))
                .author(author).assignee(null).project(project).status(status).build();
    }

    @Test
    void create_putsIssueInFirstStatusWithAuthorMembership() {
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));
        when(lifecycleRepository.findByProjectId(1L)).thenReturn(Optional.of(lifecycle));
        when(statusRepository.findByLifecycleIdAndDeletedAtNullOrderByOrderAscIdAsc(2L))
                .thenReturn(List.of(todo, done));
        when(issueRepository.save(any(Issue.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Issue created = issueService.create(developer, new IssueService.CreateCommand(
                1L, "  Fix login  ", "d", "BUG", "HIGH",
                Instant.parse("2026-01-10T00:00:00Z"), Instant.parse("2026-01-20T00:00:00Z"), null));

        assertThat(created.getStatus()).isEqualTo(todo);
        assertThat(created.getAuthor()).isEqualTo(devMembership);
        assertThat(created.getTitle()).isEqualTo("Fix login");
    }

    @Test
    void create_allowsAdminWithoutMembershipToAuthorIssue() {
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(101L, 1L))
                .thenReturn(Optional.empty());
        User admin = User.builder().id(101L).name("Admin").email("a@i.ly").password("x")
                .systemRole(SystemRole.ADMIN).build();
        when(userRepository.findById(101L)).thenReturn(Optional.of(admin));
        when(lifecycleRepository.findByProjectId(1L)).thenReturn(Optional.of(lifecycle));
        when(statusRepository.findByLifecycleIdAndDeletedAtNullOrderByOrderAscIdAsc(2L))
                .thenReturn(List.of(todo, done));
        when(issueRepository.save(any(Issue.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Issue created = issueService.create(admin, new IssueService.CreateCommand(
                1L, "Fix", null, "BUG", "HIGH",
                Instant.parse("2026-01-10T00:00:00Z"), Instant.parse("2026-01-20T00:00:00Z"), null));

        assertThat(created.getAuthor()).isNull();
        assertThat(created.getAuthorUser()).isEqualTo(admin);
        assertThat(created.resolveAuthorUser()).isEqualTo(admin);
        assertThat(created.getStatus()).isEqualTo(todo);
    }

    @Test
    void create_rejectsDueDateBeforeStartDate() {
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));

        assertThatThrownBy(() -> issueService.create(developer, new IssueService.CreateCommand(
                1L, "Fix", null, "BUG", "HIGH",
                Instant.parse("2026-01-20T00:00:00Z"), Instant.parse("2026-01-10T00:00:00Z"), null)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("окончания");
    }

    @Test
    void create_rejectsAssigneeOutsideProject() {
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(777L, 1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> issueService.create(developer, new IssueService.CreateCommand(
                1L, "Fix", null, "BUG", "HIGH",
                Instant.parse("2026-01-10T00:00:00Z"), Instant.parse("2026-01-20T00:00:00Z"), 777L)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("assignee");
    }

    @Test
    void changeStatus_usesReverseEdgeAndChecksRole() {
        Issue own = issue(devMembership, todo);
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(own));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));
        when(statusRepository.findByIdAndDeletedAtNull(12L)).thenReturn(Optional.of(done));
        when(transitionRepository.findByLifecycleIdAndFromIdAndToId(2L, 11L, 12L)).thenReturn(List.of());
        Transition edge = Transition.builder().lifecycle(lifecycle).from(done).to(todo)
                .allowRoles(Set.of(ProjectRole.DEVELOPER)).build();
        when(transitionRepository.findByLifecycleIdAndFromIdAndToId(2L, 12L, 11L)).thenReturn(List.of(edge));

        issueService.changeStatus(developer, 300L, 12L);

        assertThat(own.getStatus()).isEqualTo(done);
    }

    @Test
    void changeStatus_rejectsMoveWithoutEdge() {
        Issue own = issue(devMembership, todo);
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(own));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));
        when(statusRepository.findByIdAndDeletedAtNull(12L)).thenReturn(Optional.of(done));
        when(transitionRepository.findByLifecycleIdAndFromIdAndToId(2L, 11L, 12L)).thenReturn(List.of());
        when(transitionRepository.findByLifecycleIdAndFromIdAndToId(2L, 12L, 11L)).thenReturn(List.of());

        assertThatThrownBy(() -> issueService.changeStatus(developer, 300L, 12L))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("не разрешён");
    }

    @Test
    void changeStatus_rejectsRoleMissingInAllowRoles() {
        Membership qaAuthor = Membership.builder().id(202L).user(developer).project(project)
                .role(ProjectRole.QA).build();
        Issue own = issue(qaAuthor, todo);
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(qaAuthor));
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(own));
        when(statusRepository.findByIdAndDeletedAtNull(12L)).thenReturn(Optional.of(done));
        when(transitionRepository.findByLifecycleIdAndFromIdAndToId(2L, 11L, 12L))
                .thenReturn(List.of(Transition.builder().lifecycle(lifecycle).from(todo).to(done)
                        .allowRoles(Set.of(ProjectRole.PROJECT_LEAD)).build()));

        assertThatThrownBy(() -> issueService.changeStatus(developer, 300L, 12L))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("QA");
    }

    @Test
    void edit_developerCannotEditForeignIssue() {
        Membership foreignAuthor = Membership.builder().id(203L).user(stranger).project(project)
                .role(ProjectRole.DEVELOPER).build();
        Issue foreign = issue(foreignAuthor, todo);
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(foreign));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));

        assertThatThrownBy(() -> issueService.edit(developer, 300L, new IssueService.EditCommand(
                "New title", null, null, null, null, null, null, null, null)))
                .isInstanceOf(ForbiddenOperationException.class)
                .hasMessageContaining("только созданные ими");
    }

    @Test
    void edit_projectLeadEditsAnyIssueAndMovesItAlongTransition() {
        Membership foreignAuthor = Membership.builder().id(203L).user(stranger).project(project)
                .role(ProjectRole.DEVELOPER).build();
        Issue foreign = issue(foreignAuthor, todo);
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(foreign));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(leadMembership));
        when(statusRepository.findByIdAndDeletedAtNull(12L)).thenReturn(Optional.of(done));
        when(transitionRepository.findByLifecycleIdAndFromIdAndToId(2L, 11L, 12L))
                .thenReturn(List.of(Transition.builder().lifecycle(lifecycle).from(todo).to(done)
                        .allowRoles(Set.of(ProjectRole.PROJECT_LEAD)).build()));

        Issue edited = issueService.edit(developer, 300L, new IssueService.EditCommand(
                "New title", null, null, null, null, null, null, 12L, null));

        assertThat(edited.getTitle()).isEqualTo("New title");
        assertThat(edited.getStatus()).isEqualTo(done);
    }

    @Test
    void edit_clearsAssigneeWhenRequested() {
        Issue own = issue(devMembership, todo);
        own.setAssignee(devMembership);
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(own));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));

        Issue edited = issueService.edit(developer, 300L, new IssueService.EditCommand(
                null, null, null, null, null, null, null, null, true));

        assertThat(edited.getAssignee()).isNull();
    }

    @Test
    void edit_rejectsSettingAndClearingAssigneeTogether() {
        Issue own = issue(devMembership, todo);
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(own));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));

        assertThatThrownBy(() -> issueService.edit(developer, 300L, new IssueService.EditCommand(
                null, null, null, null, null, null, 100L, null, true)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("одновременно");
    }

    @Test
    void edit_validatesTransitionBeforeMutatingIssueFields() {
        Issue own = issue(devMembership, todo);
        own.setTitle("Original");
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(own));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));
        when(statusRepository.findByIdAndDeletedAtNull(12L)).thenReturn(Optional.of(done));
        when(transitionRepository.findByLifecycleIdAndFromIdAndToId(2L, 11L, 12L)).thenReturn(List.of());
        when(transitionRepository.findByLifecycleIdAndFromIdAndToId(2L, 12L, 11L)).thenReturn(List.of());

        assertThatThrownBy(() -> issueService.edit(developer, 300L, new IssueService.EditCommand(
                "Changed", null, null, null, null, null, null, 12L, null)))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("не разрешён");
        assertThat(own.getTitle()).isEqualTo("Original");
    }

    @Test
    void changeStatus_rejectsNullTargetStatus() {
        Issue own = issue(devMembership, todo);
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(own));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));

        assertThatThrownBy(() -> issueService.changeStatus(developer, 300L, null))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("Целевой статус");
    }

    @Test
    void changeStatus_keepsSameStatusWithoutTransitionEdge() {
        Issue own = issue(devMembership, todo);
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(own));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));

        Issue updated = issueService.changeStatus(developer, 300L, 11L);

        assertThat(updated.getStatus()).isEqualTo(todo);
    }

    @Test
    void trash_filtersByTitleLikeAndShowsLeadAllIssues() {
        Membership foreignAuthor = Membership.builder().id(203L).user(stranger).project(project)
                .role(ProjectRole.DEVELOPER).build();
        Issue own = issue(devMembership, todo);
        own.setTitle("Fix login");
        own.setDeletedAt(Instant.parse("2026-01-11T00:00:00Z"));
        Issue foreign = issue(foreignAuthor, todo);
        foreign.setId(301L);
        foreign.setTitle("Update login screen");
        foreign.setDeletedAt(Instant.parse("2026-01-12T00:00:00Z"));
        Issue other = issue(foreignAuthor, todo);
        other.setId(302L);
        other.setTitle("Database index");
        other.setDeletedAt(Instant.parse("2026-01-13T00:00:00Z"));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(leadMembership));
        when(issueRepository.findByProjectIdAndDeletedAtNotNull(1L)).thenReturn(List.of(own, foreign, other));

        List<Issue> visible = issueService.trash(developer, 1L, "LOGIN");

        assertThat(visible).containsExactly(foreign, own);
    }

    @Test
    void restore_rejectsUnauthorizedUserBeforeCheckingTrashState() {
        Issue own = issue(devMembership, todo);
        when(issueRepository.findById(300L)).thenReturn(Optional.of(own));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(777L, 1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> issueService.restore(stranger, 300L, null))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void trash_showsDeveloperOnlyOwnIssues() {
        Membership foreignAuthor = Membership.builder().id(203L).user(stranger).project(project)
                .role(ProjectRole.DEVELOPER).build();
        Issue own = issue(devMembership, todo);
        Issue foreign = issue(foreignAuthor, todo);
        own.setDeletedAt(NOW.minusSeconds(60));
        foreign.setDeletedAt(NOW.minusSeconds(30));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));
        when(issueRepository.findByProjectIdAndDeletedAtNotNull(1L)).thenReturn(List.of(own, foreign));

        List<Issue> visible = issueService.trash(developer, 1L);

        assertThat(visible).containsExactly(own);
    }

    @Test
    void moveToTrash_softDeletesIssue() {
        Issue own = issue(devMembership, todo);
        when(issueRepository.findByIdAndDeletedAtNull(300L)).thenReturn(Optional.of(own));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));

        issueService.moveToTrash(developer, 300L);

        assertThat(own.getDeletedAt()).isNotNull();
    }

    @Test
    void restore_requiresTargetStatusWhenOriginalWasDeleted() {
        Issue own = issue(devMembership, todo);
        own.setDeletedAt(NOW.minusSeconds(60));
        todo.setDeletedAt(NOW.minusSeconds(30));
        when(issueRepository.findById(300L)).thenReturn(Optional.of(own));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));

        assertThatThrownBy(() -> issueService.restore(developer, 300L, null))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("выберите статус");

        when(statusRepository.findByIdAndDeletedAtNull(12L)).thenReturn(Optional.of(done));
        issueService.restore(developer, 300L, 12L);

        assertThat(own.getDeletedAt()).isNull();
        assertThat(own.getStatus()).isEqualTo(done);
    }

    @Test
    void restore_rejectsIssueOutsideTrash() {
        Issue own = issue(devMembership, todo);
        when(issueRepository.findById(300L)).thenReturn(Optional.of(own));
        lenient().when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));

        assertThatThrownBy(() -> issueService.restore(developer, 300L, null))
                .isInstanceOf(RuleViolationException.class)
                .hasMessageContaining("корзине");
    }

    @Test
    void trash_excludesIssuesExpiredAfterSevenDays() {
        Issue recent = issue(devMembership, todo);
        recent.setId(301L);
        recent.setDeletedAt(NOW.minus(IssueService.TRASH_RETENTION).plusSeconds(1));
        Issue expired = issue(devMembership, todo);
        expired.setId(302L);
        expired.setDeletedAt(NOW.minus(IssueService.TRASH_RETENTION));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));
        when(issueRepository.findByProjectIdAndDeletedAtNotNull(1L)).thenReturn(List.of(recent, expired));

        List<Issue> visible = issueService.trash(developer, 1L);

        assertThat(visible).containsExactly(recent);
    }

    @Test
    void restore_rejectsIssueExpiredAfterSevenDays() {
        Issue expired = issue(devMembership, todo);
        expired.setDeletedAt(NOW.minus(IssueService.TRASH_RETENTION));
        when(issueRepository.findById(300L)).thenReturn(Optional.of(expired));
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));

        assertThatThrownBy(() -> issueService.restore(developer, 300L, null))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("7 дней");
    }

    @Test
    void purgeExpiredTrash_deletesIssuesOlderThanSevenDays() {
        Instant expectedCutoff = NOW.minus(IssueService.TRASH_RETENTION);
        when(issueRepository.deleteExpiredTrash(expectedCutoff)).thenReturn(3);

        int removed = issueService.purgeExpiredTrash();

        assertThat(removed).isEqualTo(3);
        verify(issueRepository).deleteExpiredTrash(expectedCutoff);
    }

    @Test
    void findIssues_treatsBlankFilterValuesAsNull() {
        when(membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(100L, 1L))
                .thenReturn(Optional.of(devMembership));
        when(issueRepository.findActive(1L, null, null, null, null)).thenReturn(List.of());

        issueService.findIssues(developer, 1L, new IssueService.Filter(null, "   ", "", "  "));

        verify(issueRepository).findActive(1L, null, null, null, null);
    }
}
