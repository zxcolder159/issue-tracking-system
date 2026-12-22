package issue.tracker.system.api.controller;

import issue.tracker.system.api.dto.StatusDto;
import issue.tracker.system.api.mapper.IssueMapper;
import issue.tracker.system.core.model.ProjectRole;
import issue.tracker.system.core.model.Transition;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.service.LifecycleService;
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
import java.util.Set;

@RestController
@RequestMapping("/api/projects/{projectId}")
@RequiredArgsConstructor
public class LifecycleController {

    private final LifecycleService lifecycle;
    private final IssueMapper mapper;

    @GetMapping("/lifecycle")
    public WorkflowResponse getWorkflow(@AuthenticationPrincipal(expression = "actor") User actor,
                                        @PathVariable Long projectId) {
        var workflow = lifecycle.getWorkflow(actor, projectId);
        return new WorkflowResponse(mapper.toStatusDtos(workflow.statuses()),
                workflow.transitions().stream().map(TransitionResponse::of).toList());
    }

    @PostMapping("/statuses")
    @ResponseStatus(HttpStatus.CREATED)
    public StatusDto createStatus(@AuthenticationPrincipal(expression = "actor") User actor,
                                  @PathVariable Long projectId, @RequestBody CreateStatus request) {
        return mapper.toStatusDto(lifecycle.createStatus(actor, projectId, request.name(),
                request.connectToStatusIds(), request.allowedRoles()));
    }

    @PutMapping("/statuses/{statusId}")
    public StatusDto renameStatus(@AuthenticationPrincipal(expression = "actor") User actor,
                                  @PathVariable Long projectId, @PathVariable Long statusId,
                                  @RequestBody RenameStatus request) {
        return mapper.toStatusDto(lifecycle.renameStatus(actor, projectId, statusId, request.name()));
    }

    @PutMapping("/statuses/order")
    public List<StatusDto> reorderStatuses(@AuthenticationPrincipal(expression = "actor") User actor,
                                          @PathVariable Long projectId, @RequestBody ReorderStatuses request) {
        return mapper.toStatusDtos(lifecycle.reorderStatuses(actor, projectId, request.statusIds()));
    }

    @GetMapping("/statuses/{statusId}/delete-preview")
    public StatusDeletionPreviewResponse previewDeleteStatus(@AuthenticationPrincipal(expression = "actor") User actor,
                                                             @PathVariable Long projectId,
                                                             @PathVariable Long statusId) {
        var preview = lifecycle.previewDeleteStatus(actor, projectId, statusId);
        return new StatusDeletionPreviewResponse(preview.statusId(), preview.canDelete(),
                preview.issueCount(), preview.disconnectsGraph());
    }

    @DeleteMapping("/statuses/{statusId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteStatus(@AuthenticationPrincipal(expression = "actor") User actor,
                             @PathVariable Long projectId, @PathVariable Long statusId,
                             @RequestParam(required = false) Long migrationTargetId) {
        lifecycle.deleteStatus(actor, projectId, statusId, migrationTargetId);
    }

    @PostMapping("/transitions")
    @ResponseStatus(HttpStatus.CREATED)
    public TransitionResponse addTransition(@AuthenticationPrincipal(expression = "actor") User actor,
                                            @PathVariable Long projectId, @RequestBody CreateTransition request) {
        return TransitionResponse.of(lifecycle.addTransition(actor, projectId, request.fromStatusId(),
                request.toStatusId(), request.allowedRoles()));
    }

    @PutMapping("/transitions/{transitionId}")
    public TransitionResponse updateTransition(@AuthenticationPrincipal(expression = "actor") User actor,
                                               @PathVariable Long projectId, @PathVariable Long transitionId,
                                               @RequestBody UpdateTransition request) {
        return TransitionResponse.of(lifecycle.updateTransitionRoles(actor, projectId, transitionId,
                request.allowedRoles()));
    }

    @DeleteMapping("/transitions/{transitionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTransition(@AuthenticationPrincipal(expression = "actor") User actor,
                                 @PathVariable Long projectId, @PathVariable Long transitionId) {
        lifecycle.deleteTransition(actor, projectId, transitionId);
    }

    public record CreateStatus(String name, Set<Long> connectToStatusIds, Set<ProjectRole> allowedRoles) {
    }

    public record RenameStatus(String name) {
    }

    public record ReorderStatuses(List<Long> statusIds) {
    }

    public record CreateTransition(Long fromStatusId, Long toStatusId, Set<ProjectRole> allowedRoles) {
    }

    public record UpdateTransition(Set<ProjectRole> allowedRoles) {
    }

    public record WorkflowResponse(List<StatusDto> statuses, List<TransitionResponse> transitions) {
    }

    public record StatusDeletionPreviewResponse(Long statusId, boolean canDelete, int issueCount,
                                                boolean disconnectsGraph) {
    }

    public record TransitionResponse(Long id, Long fromStatusId, Long toStatusId, Set<ProjectRole> allowedRoles) {

        static TransitionResponse of(Transition transition) {
            return new TransitionResponse(transition.getId(), transition.getFrom().getId(), transition.getTo().getId(),
                    Set.copyOf(transition.getAllowRoles()));
        }
    }
}
