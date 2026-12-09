package issue.tracker.system.api.dto;

import issue.tracker.system.core.model.ProjectRole;

import java.util.Set;

public record UpdateTransition(Set<ProjectRole> allowedRoles) {
}
