package issue.tracker.system.api.controller;

import issue.tracker.system.core.model.SystemRole;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Locale;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers
@SpringBootTest(properties = {
        "spring.jpa.open-in-view=false",
        "spring.jpa.hibernate.ddl-auto=create"
})
@AutoConfigureMockMvc
class ProjectManagementIntegrationTest {

    private static final String PASSWORD = "test-password";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder passwords;

    private User admin;
    private User lead;
    private User member;

    @BeforeEach
    void createUsers() {
        String hash = passwords.encode(PASSWORD);
        admin = saveUser("Admin", hash, SystemRole.ADMIN);
        lead = saveUser("Lead", hash, SystemRole.USER);
        member = saveUser("Member", hash, SystemRole.USER);
    }

    @Test
    void registrationAndLoginRotateCsrfAndLogoutInvalidatesSession() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String registration = """
                {"name":"New User","email":"%s","password":"%s","systemRole":"ADMIN"}
                """.formatted(email.toUpperCase(Locale.ROOT), PASSWORD);

        mvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(registration))
                .andExpect(status().isForbidden());
        MvcResult csrfResult = mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andReturn();
        MockHttpSession session = (MockHttpSession) csrfResult.getRequest().getSession(false);
        JsonNode token = body(csrfResult);
        String oldSessionId = session.getId();

        mvc.perform(post("/api/auth/register").session(session)
                        .header(token.get("headerName").asString(), token.get("token").asString())
                        .contentType(MediaType.APPLICATION_JSON).content(registration))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.systemRole").value("USER"))
                .andExpect(jsonPath("$.password").doesNotExist());
        User registered = users.findByEmail(email).orElseThrow();
        assertThat(registered.getPassword()).isNotEqualTo(PASSWORD);
        assertThat(passwords.matches(PASSWORD, registered.getPassword())).isTrue();
        assertThat(session.getId()).isNotEqualTo(oldSessionId);
        // UC-1: пользователь сразу вошёл в систему после регистрации
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
        mvc.perform(get("/api/projects").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Старый CSRF-токен недействителен после ротации при регистрации
        mvc.perform(post("/api/auth/logout").session(session)
                        .header(token.get("headerName").asString(), token.get("token").asString()))
                .andExpect(status().isForbidden());
        JsonNode postRegisterToken = body(mvc.perform(get("/api/csrf").session(session)).andReturn());
        mvc.perform(post("/api/auth/logout").session(session)
                        .header(postRegisterToken.get("headerName").asString(), postRegisterToken.get("token").asString()))
                .andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();

        mvc.perform(post("/api/auth/register").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(registration)).andExpect(status().isConflict());
        mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"wrong-password"}
                                """.formatted(email))).andExpect(status().isUnauthorized());

        MvcResult loginCsrfResult = mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andReturn();
        MockHttpSession loginSession = (MockHttpSession) loginCsrfResult.getRequest().getSession(false);
        JsonNode loginToken = body(loginCsrfResult);
        String beforeLoginSessionId = loginSession.getId();

        mvc.perform(post("/api/auth/login").session(loginSession)
                        .header(loginToken.get("headerName").asString(), loginToken.get("token").asString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(registered.getId()));
        assertThat(loginSession.getId()).isNotEqualTo(beforeLoginSessionId);
        mvc.perform(get("/api/auth/me").session(loginSession)).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        mvc.perform(post("/api/auth/logout").session(loginSession)
                        .header(loginToken.get("headerName").asString(), loginToken.get("token").asString()))
                .andExpect(status().isForbidden());
        JsonNode freshToken = body(mvc.perform(get("/api/csrf").session(loginSession)).andReturn());
        mvc.perform(post("/api/auth/logout").session(loginSession)
                        .header(freshToken.get("headerName").asString(), freshToken.get("token").asString()))
                .andExpect(status().isNoContent());
        assertThat(loginSession.isInvalid()).isTrue();
    }

    @Test
    void membershipsControlProjectVisibilityAndReactivationPreservesIdentity() throws Exception {
        String creation = projectRequest();
        mvc.perform(post("/api/projects").with(httpBasic(lead.getEmail(), PASSWORD)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(creation))
                .andExpect(status().isForbidden());
        long projectId = createProject();
        String path = "/api/projects/" + projectId;
        mvc.perform(get(path + "/member-candidates").param("q", member.getEmail())
                        .with(httpBasic(lead.getEmail(), PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(member.getId()))
                .andExpect(jsonPath("$[0].password").doesNotExist());
        mvc.perform(get(path).with(httpBasic(member.getEmail(), PASSWORD))).andExpect(status().isForbidden());

        long membershipId = addMember(path);
        mvc.perform(get("/api/projects").with(httpBasic(member.getEmail(), PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].id", contains((int) projectId)));
        mvc.perform(get(path + "/members").with(httpBasic(member.getEmail(), PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].role", contains("PROJECT_LEAD", "DEVELOPER")));
        mvc.perform(put(path).with(httpBasic(member.getEmail(), PASSWORD)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Updated\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(put(path + "/members/" + membershipId).with(httpBasic(lead.getEmail(), PASSWORD)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"PROJECT_LEAD\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("PROJECT_LEAD"));
        mvc.perform(put(path).with(httpBasic(member.getEmail(), PASSWORD)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Updated\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Updated"));
        mvc.perform(delete(path + "/members/" + membershipId)
                        .with(httpBasic(lead.getEmail(), PASSWORD)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get(path + "/issues").with(httpBasic(member.getEmail(), PASSWORD)))
                .andExpect(status().isForbidden());
        assertThat(addMember(path)).isEqualTo(membershipId);

        mvc.perform(delete(path).with(httpBasic(lead.getEmail(), PASSWORD)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete(path).with(httpBasic(admin.getEmail(), PASSWORD)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get(path + "/issues").with(httpBasic(admin.getEmail(), PASSWORD)))
                .andExpect(status().isNotFound());
        mvc.perform(get(path + "/lifecycle").with(httpBasic(lead.getEmail(), PASSWORD)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/projects").with(httpBasic(member.getEmail(), PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void workflowSettingsControlIssuePlacementTransitionsAndMigration() throws Exception {
        long projectId = createProject();
        String path = "/api/projects/" + projectId;
        addMember(path);
        var leadAuth = httpBasic(lead.getEmail(), PASSWORD);
        var memberAuth = httpBasic(member.getEmail(), PASSWORD);
        JsonNode workflow = body(mvc.perform(get(path + "/lifecycle").with(memberAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statuses[*].name", contains("To Do", "In Progress", "In Review", "Done")))
                .andExpect(jsonPath("$.transitions", hasSize(3))).andReturn());
        JsonNode statuses = workflow.get("statuses");
        long todo = statuses.get(0).get("id").asLong();
        long progress = statuses.get(1).get("id").asLong();
        long review = statuses.get(2).get("id").asLong();
        long done = statuses.get(3).get("id").asLong();

        mvc.perform(post(path + "/statuses").with(memberAuth).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Blocked\"}")).andExpect(status().isForbidden());
        long blocked = body(mvc.perform(post(path + "/statuses").with(leadAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Blocked\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.projectId").value(projectId))
                .andReturn()).get("id").asLong();
        mvc.perform(put(path + "/statuses/" + blocked).with(leadAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Waiting\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Waiting"));
        mvc.perform(put(path + "/statuses/order").with(leadAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"statusIds":[%d,%d,%d,%d,%d]}
                                """.formatted(blocked, todo, progress, review, done)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(blocked));
        long issueId = body(mvc.perform(post(path + "/issues").with(memberAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"title":"Test","type":"BUG","priority":"HIGH",
                                 "startDate":"2026-01-10T00:00:00Z","dueDate":"2026-01-20T00:00:00Z"}
                                """))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status.id").value(blocked))
                .andReturn()).get("id").asLong();

        long edge = body(mvc.perform(post(path + "/transitions").with(leadAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"fromStatusId":%d,"toStatusId":%d,"allowedRoles":["QA"]}
                                """.formatted(todo, blocked)))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        String issuePath = "/api/issues/" + issueId;
        String move = "{\"targetStatusId\":%d}".formatted(todo);
        mvc.perform(patch(issuePath + "/status").with(memberAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(move))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(put(path + "/transitions/" + edge).with(leadAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"allowedRoles\":[\"DEVELOPER\"]}"))
                .andExpect(status().isOk());
        mvc.perform(patch(issuePath + "/status").with(memberAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(move))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status.id").value(todo));
        mvc.perform(delete(path + "/transitions/" + edge).with(leadAuth).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(delete(path + "/statuses/" + todo).with(leadAuth).with(csrf()))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(delete(path + "/statuses/" + todo).param("migrationTargetId", Long.toString(progress))
                        .with(leadAuth).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get(issuePath).with(memberAuth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status.id").value(progress));
        mvc.perform(get(path + "/lifecycle").with(memberAuth)).andExpect(status().isOk())
                .andExpect(jsonPath("$.transitions", hasSize(2)));
    }

    @Test
    void adminCreatesIssueWithoutMembershipStatusDeletePreviewBulkOpsAndSseWork() throws Exception {
        long projectId = createProject();
        String path = "/api/projects/" + projectId;
        var adminAuth = httpBasic(admin.getEmail(), PASSWORD);
        var leadAuth = httpBasic(lead.getEmail(), PASSWORD);
        var memberAuth = httpBasic(member.getEmail(), PASSWORD);

        // SSE stream requires project access
        mvc.perform(get(path + "/events").with(memberAuth)).andExpect(status().isForbidden());
        addMember(path);
        mvc.perform(get(path + "/events").with(memberAuth)).andExpect(status().isOk());

        // UC-26: Admin creates issue without being a project member
        String issueBody = """
                {"title":"Admin issue","type":"TASK","priority":"MEDIUM",
                 "startDate":"2026-01-10T00:00:00Z","dueDate":"2026-01-20T00:00:00Z"}
                """;
        long adminIssueId = body(mvc.perform(post(path + "/issues").with(adminAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(issueBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.author.user.id").value(admin.getId()))
                .andReturn()).get("id").asLong();
        // Admin is still not added to members list
        mvc.perform(get(path + "/members").with(leadAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // UC-20 (2b): delete-preview detects graph disconnection on In Progress, not on Done
        JsonNode statuses = body(mvc.perform(get(path + "/lifecycle").with(leadAuth)).andReturn()).get("statuses");
        long todoId = statuses.get(0).get("id").asLong();
        long inProgressId = statuses.get(1).get("id").asLong();
        long inReviewId = statuses.get(2).get("id").asLong();
        long doneId = statuses.get(3).get("id").asLong();

        mvc.perform(get(path + "/statuses/" + inProgressId + "/delete-preview").with(leadAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canDelete").value(true))
                .andExpect(jsonPath("$.issueCount").value(0))
                .andExpect(jsonPath("$.disconnectsGraph").value(true));
        mvc.perform(get(path + "/statuses/" + doneId + "/delete-preview").with(leadAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canDelete").value(true))
                .andExpect(jsonPath("$.disconnectsGraph").value(false));
        mvc.perform(get(path + "/statuses/" + todoId + "/delete-preview").with(leadAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.issueCount").value(1));

        // UC-28: bulk edit with scenario 6a (partial status transition skip)
        long memberIssue1 = body(mvc.perform(post(path + "/issues").with(memberAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"title":"Dev 1","type":"BUG","priority":"LOW",
                                 "startDate":"2026-01-10T00:00:00Z","dueDate":"2026-01-20T00:00:00Z"}
                                """))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        long memberIssue2 = body(mvc.perform(post(path + "/issues").with(memberAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"title":"Dev 2","type":"BUG","priority":"LOW",
                                 "startDate":"2026-01-10T00:00:00Z","dueDate":"2026-01-20T00:00:00Z"}
                                """))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();

        // Move memberIssue1 to In Progress; memberIssue2 stays in To Do.
        mvc.perform(patch("/api/issues/" + memberIssue1 + "/status").with(memberAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStatusId\":%d}".formatted(inProgressId)))
                .andExpect(status().isOk());

        // Bulk edit both to In Review + priority HIGH:
        // memberIssue1 can move (In Progress -> In Review), memberIssue2 cannot (To Do -/-> In Review) and stays untouched!
        mvc.perform(patch(path + "/issues/bulk").with(memberAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"issueIds":[%d,%d],"priority":"HIGH","targetStatusId":%d}
                                """.formatted(memberIssue1, memberIssue2, inReviewId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated", hasSize(1)))
                .andExpect(jsonPath("$.updated[0].id").value(memberIssue1))
                .andExpect(jsonPath("$.updated[0].priority").value("HIGH"))
                .andExpect(jsonPath("$.updated[0].status.id").value(inReviewId))
                .andExpect(jsonPath("$.skippedCount").value(1))
                .andExpect(jsonPath("$.skippedIssueIds[0]").value(memberIssue2));

        // Verify skipped issue was not changed at all
        mvc.perform(get("/api/issues/" + memberIssue2).with(memberAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("LOW"))
                .andExpect(jsonPath("$.status.id").value(todoId));

        // Developer cannot bulk edit someone else's issue
        mvc.perform(patch(path + "/issues/bulk").with(memberAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"issueIds":[%d,%d],"priority":"HIGH"}
                                """.formatted(memberIssue1, adminIssueId)))
                .andExpect(status().isForbidden());

        // UC-30: bulk move to trash
        mvc.perform(post(path + "/issues/bulk/trash").with(leadAuth).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"issueIds\":[%d,%d]}".formatted(memberIssue1, memberIssue2)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get(path + "/issues/trash").with(leadAuth))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    private User saveUser(String name, String hash, SystemRole role) {
        return users.save(User.builder().name(name).email(UUID.randomUUID() + "@example.test")
                .password(hash).systemRole(role).build());
    }

    private String projectRequest() {
        return "{\"name\":\"Tracker\",\"leadUserId\":%d}".formatted(lead.getId());
    }

    private long createProject() throws Exception {
        return body(mvc.perform(post("/api/projects").with(httpBasic(admin.getEmail(), PASSWORD)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(projectRequest()))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }

    private long addMember(String path) throws Exception {
        return body(mvc.perform(post(path + "/members").with(httpBasic(lead.getEmail(), PASSWORD)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":%d,\"role\":\"DEVELOPER\"}".formatted(member.getId())))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }

    private JsonNode body(MvcResult result) throws Exception {
        return json.readTree(result.getResponse().getContentAsByteArray());
    }
}
