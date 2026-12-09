package issue.tracker.system.api.dto;

public record CreateProject(String name, String description, Long leadUserId) {
}
