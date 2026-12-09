package issue.tracker.system.api.dto;

import issue.tracker.system.core.model.ProjectRole;

import java.util.Set;

public record CreateStatus(String name, Set<Long> connectToStatusIds, Set<ProjectRole> allowedRoles) {
}
