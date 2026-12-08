package issue.tracker.system.api.controller;

import issue.tracker.system.api.dto.ProjectDto;
import issue.tracker.system.api.mapper.IssueMapper;
import issue.tracker.system.core.model.Membership;
import issue.tracker.system.core.model.ProjectRole;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.service.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projects;
    private final IssueMapper mapper;

    @GetMapping("/projects")
    public List<ProjectDto> list(@AuthenticationPrincipal(expression = "actor") User actor) {
        return projects.list(actor).stream().map(mapper::toProjectDto).toList();
    }

    @GetMapping("/projects/{projectId}")
    public ProjectDto get(@AuthenticationPrincipal(expression = "actor") User actor, @PathVariable Long projectId) {
        return mapper.toProjectDto(projects.get(actor, projectId));
    }

    @PostMapping("/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public ProjectDto create(@AuthenticationPrincipal(expression = "actor") User actor,
                             @RequestBody CreateProject request) {
        return mapper.toProjectDto(projects.create(actor, request.name(), request.description(), request.leadUserId()));
    }

    @PutMapping("/projects/{projectId}")
    public ProjectDto update(@AuthenticationPrincipal(expression = "actor") User actor, @PathVariable Long projectId,
                             @RequestBody UpdateProject request) {
        return mapper.toProjectDto(projects.update(actor, projectId, request.name(), request.description()));
    }

    @DeleteMapping("/projects/{projectId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal(expression = "actor") User actor, @PathVariable Long projectId) {
        projects.delete(actor, projectId);
    }

    @GetMapping("/projects/{projectId}/members")
    public List<MemberResponse> members(@AuthenticationPrincipal(expression = "actor") User actor,
                                        @PathVariable Long projectId) {
        return projects.listMembers(actor, projectId).stream().map(MemberResponse::of).toList();
    }

    @GetMapping("/users")
    public List<UserResponse> searchUsers(@AuthenticationPrincipal(expression = "actor") User actor,
                                          @RequestParam String q) {
        return search(actor, null, q);
    }

    @GetMapping("/projects/{projectId}/member-candidates")
    public List<UserResponse> searchCandidates(@AuthenticationPrincipal(expression = "actor") User actor,
                                               @PathVariable Long projectId, @RequestParam String q) {
        return search(actor, projectId, q);
    }

    @PostMapping("/projects/{projectId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse addMember(@AuthenticationPrincipal(expression = "actor") User actor,
                                    @PathVariable Long projectId, @RequestBody AddMember request) {
        return MemberResponse.of(projects.addMember(actor, projectId, request.userId(), request.role()));
    }

    @PutMapping("/projects/{projectId}/members/{membershipId}")
    public MemberResponse changeRole(@AuthenticationPrincipal(expression = "actor") User actor,
                                      @PathVariable Long projectId, @PathVariable Long membershipId,
                                      @RequestBody ChangeRole request) {
        return MemberResponse.of(projects.changeRole(actor, projectId, membershipId, request.role()));
    }

    @DeleteMapping("/projects/{projectId}/members/{membershipId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@AuthenticationPrincipal(expression = "actor") User actor, @PathVariable Long projectId,
                             @PathVariable Long membershipId) {
        projects.removeMember(actor, projectId, membershipId);
    }

    private List<UserResponse> search(User actor, Long projectId, String query) {
        return projects.searchAccounts(actor, projectId, query).stream().map(UserResponse::of).toList();
    }

    public record CreateProject(String name, String description, Long leadUserId) {
    }

    public record UpdateProject(String name, String description) {
    }

    public record AddMember(Long userId, ProjectRole role) {
    }

    public record ChangeRole(ProjectRole role) {
    }

    public record UserResponse(Long id, String name, String email) {

        static UserResponse of(User user) {
            return new UserResponse(user.getId(), user.getName(), user.getEmail());
        }
    }

    public record MemberResponse(Long id, ProjectRole role, UserResponse user, Long projectId) {

        static MemberResponse of(Membership member) {
            return new MemberResponse(member.getId(), member.getRole(), UserResponse.of(member.getUser()),
                    member.getProject().getId());
        }
    }
}
