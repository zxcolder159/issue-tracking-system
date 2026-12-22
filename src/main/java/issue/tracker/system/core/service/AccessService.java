package issue.tracker.system.core.service;

import issue.tracker.system.core.exception.ForbiddenOperationException;
import issue.tracker.system.core.exception.NotFoundException;
import issue.tracker.system.core.model.Issue;
import issue.tracker.system.core.model.Membership;
import issue.tracker.system.core.model.Project;
import issue.tracker.system.core.model.ProjectRole;
import issue.tracker.system.core.model.SystemRole;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.repository.MembershipRepository;
import issue.tracker.system.core.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Центральное место проверок прав доступа.
 *
 * <p>Права определяются в контексте конкретного проекта, а не глобально:
 * один и тот же пользователь может быть Project Lead в одном проекте
 * и Developer в другом. Системный Admin неявно обладает правами Project Lead
 * в каждом проекте, даже без участия в нём. Project Lead может изменять
 * любую issue, Developer и QA — только созданные ими сами.
 */
@Service
@RequiredArgsConstructor
public class AccessService {

    private final MembershipRepository membershipRepository;
    private final ProjectRepository projectRepository;

    public void requireAdmin(User actor) {
        if (actor.getSystemRole() != SystemRole.ADMIN) {
            throw new ForbiddenOperationException("Действие доступно только системному администратору");
        }
    }

    public Project lockProjectForSettings(Long projectId) {
        return projectRepository.lockForSettings(projectId).orElseThrow(() -> projectNotFound(projectId));
    }

    public void lockProjectForIssueCreation(Long projectId) {
        projectRepository.lockForIssueCreation(projectId).orElseThrow(() -> projectNotFound(projectId));
    }

    public void lockProjectForIssueChange(Long issueId) {
        projectRepository.lockForIssueChange(issueId)
                .orElseThrow(() -> new NotFoundException("Issue %d не найдена".formatted(issueId)));
    }

    /**
     * Возвращает активное участие пользователя в проекте.
     *
     * @param actor     действующий пользователь
     * @param projectId id проекта
     * @return участие, в котором хранится роль пользователя в проекте
     * @throws ForbiddenOperationException когда пользователь не активный участник
     *         (участия с установленным {@code deletedAt} игнорируются)
     */
    public Membership requireMember(User actor, Long projectId) {
        Membership member = membershipRepository.findByUserIdAndProjectIdAndDeletedAtNull(actor.getId(), projectId)
                .orElseThrow(() -> new ForbiddenOperationException(
                        "Пользователь не состоит в этом проекте"));
        requireActive(member.getProject());
        return member;
    }

    /**
     * Проверяет, что actor может читать содержимое проекта: любой участник
     * проекта или системный Admin.
     *
     * @param actor     действующий пользователь
     * @param projectId id проекта
     * @return доступный проект
     * @throws ForbiddenOperationException когда actor не участник и не admin
     */
    public Project requireProjectAccess(User actor, Long projectId) {
        return actor.getSystemRole() == SystemRole.ADMIN
                ? projectRepository.findByIdAndDeletedAtNull(projectId).orElseThrow(() -> projectNotFound(projectId))
                : requireMember(actor, projectId).getProject();
    }

    /**
     * Проверяет права Project Lead: либо роль участия, либо системный Admin.
     *
     * @param actor     действующий пользователь
     * @param projectId id проекта
     * @throws ForbiddenOperationException когда actor не admin, а его роль
     *         в проекте отличается от {@code PROJECT_LEAD}
     */
    public void requireLead(User actor, Long projectId) {
        ProjectRole role = requireProjectRole(actor, projectId);
        if (role != ProjectRole.PROJECT_LEAD) {
            throw new ForbiddenOperationException(
                    "Действие доступно только Project Lead, текущая роль: " + role);
        }
    }

    /**
     * Возвращает эффективную роль actor в проекте; admin всегда действует
     * как Project Lead, даже без участия в проекте.
     *
     * @param actor     действующий пользователь
     * @param projectId id проекта
     * @return роль, на которой основаны права actor
     * @throws ForbiddenOperationException когда actor не участник и не admin
     */
    public ProjectRole requireProjectRole(User actor, Long projectId) {
        if (actor.getSystemRole() == SystemRole.ADMIN) {
            requireProjectAccess(actor, projectId);
            return ProjectRole.PROJECT_LEAD;
        }
        return requireMember(actor, projectId).getRole();
    }

    /**
     * Проверяет, что actor может редактировать issue: Project Lead и admin
     * могут изменять любую issue, Developer и QA — только созданные ими.
     *
     * @param actor действующий пользователь
     * @param issue issue, которую нужно изменить
     * @throws ForbiddenOperationException когда actor не участник проекта
     *         этой issue или не имеет прав именно на эту issue
     */
    public void requireCanEditIssue(User actor, Issue issue) {
        requireActive(issue.getProject());
        if (actor.getSystemRole() == SystemRole.ADMIN) {
            return;
        }
        Membership membership = requireMember(actor, issue.getProject().getId());
        if (membership.getRole() == ProjectRole.PROJECT_LEAD) {
            return;
        }
        User authorUser = issue.resolveAuthorUser();
        if (authorUser != null && authorUser.getId().equals(actor.getId())) {
            return;
        }
        throw new ForbiddenOperationException(
                "Developer и QA могут изменять только созданные ими issues");
    }

    private static void requireActive(Project project) {
        if (project.getDeletedAt() != null) {
            throw projectNotFound(project.getId());
        }
    }

    private static NotFoundException projectNotFound(Long projectId) {
        return new NotFoundException("Проект %d не найден".formatted(projectId));
    }
}
