package issue.tracker.system.api.controller;

import issue.tracker.system.core.model.Issue;
import issue.tracker.system.core.model.Lifecycle;
import issue.tracker.system.core.model.Membership;
import issue.tracker.system.core.model.Project;
import issue.tracker.system.core.model.ProjectRole;
import issue.tracker.system.core.model.Status;
import issue.tracker.system.core.model.SystemRole;
import issue.tracker.system.core.model.Transition;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.service.IssueService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Интеграционные тесты {@link IssueController} на реальном PostgreSQL
 * с отключённым Open Session in View: редактирование, смена статуса,
 * перенос в корзину, просмотр корзины и восстановление задач.
 */
@Testcontainers
@SpringBootTest(properties = {
        "spring.jpa.open-in-view=false",
        "spring.jpa.hibernate.ddl-auto=create"
})
@AutoConfigureMockMvc
class IssueControllerIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private IssueService issueService;

    private static final String RAW_PASSWORD = "secret";

    private record Fixture(
            Long projectId,
            Long otherProjectId,
            String devEmail,
            Long devUserId,
            String otherDevEmail,
            String qaEmail,
            String leadEmail,
            String adminEmail,
            String outsiderEmail,
            Long todoStatusId,
            Long inProgressStatusId,
            Long doneStatusId,
            Long deletedStatusId,
            Long otherProjectStatusId,
            Long devIssueId,
            Long otherDevIssueId
    ) {
    }

    private Fixture fixture;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String encoded = passwordEncoder.encode(RAW_PASSWORD);
        fixture = transactionTemplate.execute(status -> {
            User dev = persistUser("Dev", "dev-" + suffix + "@i.ly", encoded, SystemRole.USER);
            User otherDev = persistUser("Other Dev", "other-" + suffix + "@i.ly", encoded, SystemRole.USER);
            User qa = persistUser("QA", "qa-" + suffix + "@i.ly", encoded, SystemRole.USER);
            User lead = persistUser("Lead", "lead-" + suffix + "@i.ly", encoded, SystemRole.USER);
            User admin = persistUser("Admin", "admin-" + suffix + "@i.ly", encoded, SystemRole.ADMIN);
            User outsider = persistUser("Outsider", "out-" + suffix + "@i.ly", encoded, SystemRole.USER);

            Project project = Project.builder().name("Tracker " + suffix).description("Main").build();
            entityManager.persist(project);
            Project otherProject = Project.builder().name("Other " + suffix).description("Other").build();
            entityManager.persist(otherProject);

            Membership devMember = persistMembership(dev, project, ProjectRole.DEVELOPER);
            Membership otherDevMember = persistMembership(otherDev, project, ProjectRole.DEVELOPER);
            persistMembership(qa, project, ProjectRole.QA);
            persistMembership(lead, project, ProjectRole.PROJECT_LEAD);

            Lifecycle lifecycle = Lifecycle.builder().project(project).build();
            entityManager.persist(lifecycle);
            Lifecycle otherLifecycle = Lifecycle.builder().project(otherProject).build();
            entityManager.persist(otherLifecycle);

            Status todo = persistStatus("To Do", 0, project, lifecycle, null);
            Status inProgress = persistStatus("In Progress", 1, project, lifecycle, null);
            Status done = persistStatus("Done", 2, project, lifecycle, null);
            Status archived = persistStatus("Archived", 3, project, lifecycle, Instant.now());
            Status foreignStatus = persistStatus("Backlog", 0, otherProject, otherLifecycle, null);

            persistTransition(lifecycle, todo, inProgress, Set.of(ProjectRole.DEVELOPER, ProjectRole.PROJECT_LEAD));
            // Обратное ребро Done -> In Progress: проверка двунаправленности для всех ролей
            persistTransition(lifecycle, done, inProgress, Set.of(ProjectRole.DEVELOPER, ProjectRole.QA, ProjectRole.PROJECT_LEAD));
            // Прямое ребро To Do -> Done только для PROJECT_LEAD
            persistTransition(lifecycle, todo, done, Set.of(ProjectRole.PROJECT_LEAD));

            Issue devIssue = persistIssue("Fix login", "Initial", "BUG", "HIGH",
                    Instant.parse("2026-01-10T00:00:00Z"), Instant.parse("2026-01-20T00:00:00Z"),
                    devMember, devMember, project, todo);
            Issue otherDevIssue = persistIssue("Foreign task", "Desc", "TASK", "LOW",
                    Instant.parse("2026-01-11T00:00:00Z"), Instant.parse("2026-01-21T00:00:00Z"),
                    otherDevMember, null, project, todo);

            entityManager.flush();

            return new Fixture(
                    project.getId(),
                    otherProject.getId(),
                    dev.getEmail(),
                    dev.getId(),
                    otherDev.getEmail(),
                    qa.getEmail(),
                    lead.getEmail(),
                    admin.getEmail(),
                    outsider.getEmail(),
                    todo.getId(),
                    inProgress.getId(),
                    done.getId(),
                    archived.getId(),
                    foreignStatus.getId(),
                    devIssue.getId(),
                    otherDevIssue.getId()
            );
        });
    }

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/issues/{id}", fixture.devIssueId()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void editIssue_updatesFieldsUnassignsAssigneeAndTransitionsStatus() throws Exception {
        String body = """
                {
                  "title": "  Fix login flow  ",
                  "description": "**Bold** text",
                  "type": "TASK",
                  "priority": "CRITICAL",
                  "startDate": "2026-01-12T00:00:00Z",
                  "dueDate": "2026-01-25T00:00:00Z",
                  "clearAssignee": true,
                  "targetStatusId": %d
                }
                """.formatted(fixture.inProgressStatusId());

        mockMvc.perform(patch("/api/issues/{id}", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Fix login flow"))
                .andExpect(jsonPath("$.description").value("**Bold** text"))
                .andExpect(jsonPath("$.type").value("TASK"))
                .andExpect(jsonPath("$.priority").value("CRITICAL"))
                .andExpect(jsonPath("$.assignee").value(nullValue()))
                .andExpect(jsonPath("$.status.id").value(fixture.inProgressStatusId()))
                .andExpect(jsonPath("$.status.name").value("In Progress"));

        mockMvc.perform(get("/api/issues/{id}", fixture.devIssueId())
                        .with(httpBasic(fixture.otherDevEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Fix login flow"))
                .andExpect(jsonPath("$.assignee").value(nullValue()));
    }

    @Test
    void editIssue_rejectsInvalidDatesAndLeavesIssueUnchanged() throws Exception {
        String body = """
                {
                  "title": "Should not save",
                  "startDate": "2026-02-10T00:00:00Z",
                  "dueDate": "2026-02-01T00:00:00Z"
                }
                """;

        mockMvc.perform(patch("/api/issues/{id}", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("Дата окончания")));

        mockMvc.perform(get("/api/issues/{id}", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Fix login"));
    }

    @Test
    void editIssue_rejectsTextThatExceedsDatabaseColumnLength() throws Exception {
        String body = """
                {"title": "Should not save", "priority": "%s"}
                """.formatted("a".repeat(256));

        mockMvc.perform(patch("/api/issues/{id}", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("Priority")));

        mockMvc.perform(get("/api/issues/{id}", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Fix login"));
    }

    @Test
    void editIssue_doesNotOverwriteConcurrentStatusChange() throws Exception {
        TransactionTemplate concurrent = new TransactionTemplate(transactionTemplate.getTransactionManager());
        concurrent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            Issue staleIssue = entityManager.find(Issue.class, fixture.devIssueId());
            concurrent.executeWithoutResult(otherStatus -> {
                Issue currentIssue = entityManager.find(Issue.class, fixture.devIssueId());
                currentIssue.setStatus(entityManager.getReference(Status.class, fixture.inProgressStatusId()));
            });
            staleIssue.setTitle("Concurrent edit");
        })).isInstanceOf(OptimisticLockingFailureException.class);

        mockMvc.perform(get("/api/issues/{id}", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Fix login"))
                .andExpect(jsonPath("$.status.id").value(fixture.inProgressStatusId()));
    }

    @Test
    void editIssue_rejectsDeveloperOnForeignIssueAndAllowsProjectLeadAndAdmin() throws Exception {
        String devAttempt = """
                {"title": "Hijacked"}
                """;
        mockMvc.perform(patch("/api/issues/{id}", fixture.otherDevIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(devAttempt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail", containsString("только созданные ими")));

        String leadEdit = """
                {"assigneeUserId": %d, "targetStatusId": %d}
                """.formatted(fixture.devUserId(), fixture.doneStatusId());
        mockMvc.perform(patch("/api/issues/{id}", fixture.otherDevIssueId())
                        .with(httpBasic(fixture.leadEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(leadEdit))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.user.id").value(fixture.devUserId()))
                .andExpect(jsonPath("$.status.id").value(fixture.doneStatusId()));

        String adminEdit = """
                {"title": "Admin updated"}
                """;
        mockMvc.perform(patch("/api/issues/{id}", fixture.otherDevIssueId())
                        .with(httpBasic(fixture.adminEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminEdit))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Admin updated"));
    }

    @Test
    void changeStatus_returnsAllowedStatusesAndMovesAlongBidirectionalEdges() throws Exception {
        // Developer может перенести To Do -> In Progress, но не To Do -> Done
        mockMvc.perform(get("/api/issues/{id}/statuses", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(fixture.inProgressStatusId()));

        // Запрещённый для роли переход возвращает 422
        mockMvc.perform(patch("/api/issues/{id}/status", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatusId\": %d}".formatted(fixture.doneStatusId())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("DEVELOPER")));

        // Пустой targetStatusId возвращает 422, а не 500
        mockMvc.perform(patch("/api/issues/{id}/status", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("Целевой статус")));

        // Разрешённый переход To Do -> In Progress
        mockMvc.perform(patch("/api/issues/{id}/status", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatusId\": %d}".formatted(fixture.inProgressStatusId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status.id").value(fixture.inProgressStatusId()));

        // Из In Progress по двунаправленному ребру Done <-> In Progress доступен Done
        mockMvc.perform(patch("/api/issues/{id}/status", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatusId\": %d}".formatted(fixture.doneStatusId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status.id").value(fixture.doneStatusId()));

        // Статус из другого проекта отклоняется с 422
        mockMvc.perform(patch("/api/issues/{id}/status", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatusId\": %d}".formatted(fixture.otherProjectStatusId())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("lifecycle")));

        // Чужую задачу нельзя перевести другим разработчиком
        mockMvc.perform(patch("/api/issues/{id}/status", fixture.otherDevIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatusId\": %d}".formatted(fixture.inProgressStatusId())))
                .andExpect(status().isForbidden());
    }

    @Test
    void trashAndRestore_respectPermissionsVisibilityAndDeletedOriginalStatus() throws Exception {
        // Чужую задачу нельзя удалить в корзину другим разработчиком
        mockMvc.perform(delete("/api/issues/{id}", fixture.otherDevIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        // Developer удаляет свою задачу, Project Lead удаляет чужую
        mockMvc.perform(delete("/api/issues/{id}", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedAt", notNullValue()));

        mockMvc.perform(delete("/api/issues/{id}", fixture.otherDevIssueId())
                        .with(httpBasic(fixture.leadEmail(), RAW_PASSWORD))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedAt", notNullValue()));

        // Удалённая задача не возвращается на доску и при открытии даёт 404
        mockMvc.perform(get("/api/projects/{projectId}/issues", fixture.projectId())
                        .with(httpBasic(fixture.leadEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/issues/{id}", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD)))
                .andExpect(status().isNotFound());

        // Повторное удаление даёт 404
        mockMvc.perform(delete("/api/issues/{id}", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf()))
                .andExpect(status().isNotFound());

        // Developer в корзине видит только свою задачу, Lead — обе, фильтр работает
        mockMvc.perform(get("/api/projects/{projectId}/issues/trash", fixture.projectId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(fixture.devIssueId()));

        mockMvc.perform(get("/api/projects/{projectId}/issues/trash", fixture.projectId())
                        .with(httpBasic(fixture.leadEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/projects/{projectId}/issues/trash", fixture.projectId())
                        .param("titleLike", "foreign")
                        .with(httpBasic(fixture.leadEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(fixture.otherDevIssueId()));

        // Developer не может восстановить чужую задачу
        mockMvc.perform(post("/api/issues/{id}/restore", fixture.otherDevIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        // Восстановление своей задачи с живым исходным статусом (без тела запроса)
        mockMvc.perform(post("/api/issues/{id}/restore", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedAt").value(nullValue()))
                .andExpect(jsonPath("$.status.id").value(fixture.todoStatusId()));

        // Повторное восстановление активной задачи даёт 422
        mockMvc.perform(post("/api/issues/{id}/restore", fixture.devIssueId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD))
                        .with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("корзине")));

        // Задача снова видна на доске
        mockMvc.perform(get("/api/projects/{projectId}/issues", fixture.projectId())
                        .with(httpBasic(fixture.devEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(fixture.devIssueId().intValue())));

        // Сценарий UC-32 4a: исходный статус задачи был удалён
        Long archivedIssueId = transactionTemplate.execute(status -> {
            Issue archivedIssue = entityManager.find(Issue.class, fixture.otherDevIssueId());
            Status deletedStatus = entityManager.find(Status.class, fixture.deletedStatusId());
            archivedIssue.setStatus(deletedStatus);
            entityManager.flush();
            return archivedIssue.getId();
        });

        mockMvc.perform(post("/api/issues/{id}/restore", archivedIssueId)
                        .with(httpBasic(fixture.leadEmail(), RAW_PASSWORD))
                        .with(csrf()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail", containsString("выберите статус")));

        mockMvc.perform(post("/api/issues/{id}/restore", archivedIssueId)
                        .with(httpBasic(fixture.leadEmail(), RAW_PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatusId\": %d}".formatted(fixture.inProgressStatusId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedAt").value(nullValue()))
                .andExpect(jsonPath("$.status.id").value(fixture.inProgressStatusId()));
    }

    @Test
    void listIssues_supportsQueryFiltersAndBlocksNonMembers() throws Exception {
        mockMvc.perform(get("/api/projects/{projectId}/issues", fixture.projectId())
                        .with(httpBasic(fixture.outsiderEmail(), RAW_PASSWORD)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/projects/{projectId}/issues", fixture.projectId())
                        .param("titleLike", "login")
                        .param("type", "BUG")
                        .with(httpBasic(fixture.qaEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(fixture.devIssueId()));
    }

    @Test
    void listIssues_searchesForLiteralTitleCharacters() throws Exception {
        transactionTemplate.executeWithoutResult(status ->
                entityManager.find(Issue.class, fixture.devIssueId()).setTitle("Fix 50%_Login"));

        for (String query : List.of("%", "_", "  %_login  ")) {
            mockMvc.perform(get("/api/projects/{projectId}/issues", fixture.projectId())
                            .param("titleLike", query)
                            .with(httpBasic(fixture.qaEmail(), RAW_PASSWORD)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", contains(fixture.devIssueId().intValue())));
        }
    }

    @Test
    void listIssues_ignoresBlankFilterParams() throws Exception {
        mockMvc.perform(get("/api/projects/{projectId}/issues", fixture.projectId())
                        .param("priority", "   ")
                        .param("type", "")
                        .param("titleLike", " ")
                        .with(httpBasic(fixture.qaEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void trashAutoCleanup_hidesBlocksRestoreAndPurgesIssuesOlderThanSevenDays() throws Exception {
        Instant now = Instant.now();
        transactionTemplate.executeWithoutResult(status -> {
            Issue expired = entityManager.find(Issue.class, fixture.devIssueId());
            expired.setDeletedAt(now.minus(Duration.ofDays(7)).minusSeconds(60));
            Issue recent = entityManager.find(Issue.class, fixture.otherDevIssueId());
            recent.setDeletedAt(now.minus(Duration.ofDays(6)));
            entityManager.flush();
        });

        // Просроченная задача не показывается в корзине и не восстанавливается
        mockMvc.perform(get("/api/projects/{projectId}/issues/trash", fixture.projectId())
                        .with(httpBasic(fixture.leadEmail(), RAW_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(fixture.otherDevIssueId()));

        mockMvc.perform(post("/api/issues/{id}/restore", fixture.devIssueId())
                        .with(httpBasic(fixture.leadEmail(), RAW_PASSWORD))
                        .with(csrf()))
                .andExpect(status().isNotFound());

        // Плановая очистка окончательно удаляет только просроченную задачу
        int removed = issueService.purgeExpiredTrash();
        assertThat(removed).isEqualTo(1);

        Boolean expiredStillExists = transactionTemplate.execute(status ->
                entityManager.find(Issue.class, fixture.devIssueId()) != null);
        Boolean recentStillExists = transactionTemplate.execute(status ->
                entityManager.find(Issue.class, fixture.otherDevIssueId()) != null);
        assertThat(expiredStillExists).isFalse();
        assertThat(recentStillExists).isTrue();
    }

    private User persistUser(String name, String email, String encodedPassword, SystemRole role) {
        User user = User.builder().name(name).email(email).password(encodedPassword).systemRole(role).build();
        entityManager.persist(user);
        return user;
    }

    private Membership persistMembership(User user, Project project, ProjectRole role) {
        Membership membership = Membership.builder().user(user).project(project).role(role).build();
        entityManager.persist(membership);
        return membership;
    }

    private Status persistStatus(String name, int order, Project project, Lifecycle lifecycle, Instant deletedAt) {
        Status status = Status.builder()
                .name(name)
                .order(order)
                .project(project)
                .lifecycle(lifecycle)
                .deletedAt(deletedAt)
                .build();
        entityManager.persist(status);
        return status;
    }

    private void persistTransition(Lifecycle lifecycle, Status from, Status to, Set<ProjectRole> roles) {
        Transition transition = Transition.builder()
                .lifecycle(lifecycle)
                .from(from)
                .to(to)
                .allowRoles(new HashSet<>(roles))
                .build();
        entityManager.persist(transition);
    }

    private Issue persistIssue(String title, String description, String type, String priority,
                               Instant startDate, Instant dueDate, Membership author,
                               Membership assignee, Project project, Status status) {
        Issue issue = Issue.builder()
                .title(title)
                .description(description)
                .type(type)
                .priority(priority)
                .startDate(startDate)
                .dueDate(dueDate)
                .author(author)
                .assignee(assignee)
                .project(project)
                .status(status)
                .build();
        entityManager.persist(issue);
        return issue;
    }
}
