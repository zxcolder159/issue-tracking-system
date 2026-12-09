package issue.tracker.system.api.dto;

import issue.tracker.system.core.model.ProjectRole;
import issue.tracker.system.core.model.Transition;

import java.util.Set;

public record TransitionResponse(Long id, Long fromStatusId, Long toStatusId, Set<ProjectRole> allowedRoles) {

    public static TransitionResponse of(Transition transition) {
        return new TransitionResponse(transition.getId(), transition.getFrom().getId(), transition.getTo().getId(),
                Set.copyOf(transition.getAllowRoles()));
    }
}
