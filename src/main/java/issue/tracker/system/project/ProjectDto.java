package issue.tracker.system.project;

import issue.tracker.system.model.Project;

/**
 * Сведения о проекте в карточке задачи.
 *
 * @param id id проекта
 * @param name название проекта
 * @param description описание проекта, может быть {@code null}
 */
public record ProjectDto(Long id, String name, String description) {
    public static ProjectDto of(Project project) {
        return project == null ? null : new ProjectDto(project.getId(), project.getName(), project.getDescription());
    }
}
