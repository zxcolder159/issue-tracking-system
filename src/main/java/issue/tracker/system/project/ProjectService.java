package issue.tracker.system.project;

import issue.tracker.system.access.AccessService;
import issue.tracker.system.error.ConflictException;
import issue.tracker.system.error.NotFoundException;
import issue.tracker.system.error.RuleViolationException;
import issue.tracker.system.lifecycle.LifecycleService;
import issue.tracker.system.model.Membership;
import issue.tracker.system.model.Project;
import issue.tracker.system.model.ProjectRole;
import issue.tracker.system.model.SystemRole;
import issue.tracker.system.model.User;
import issue.tracker.system.repository.MembershipRepository;
import issue.tracker.system.repository.ProjectRepository;
import issue.tracker.system.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {

    private final ProjectRepository projects;
    private final MembershipRepository memberships;
    private final UserRepository users;
    private final LifecycleService lifecycle;
    private final AccessService access;

    public List<Project> list(User actor) {
        return actor.getSystemRole() == SystemRole.ADMIN
                ? projects.findByDeletedAtNullOrderByNameAscIdAsc()
                : projects.findAccessibleByUserId(actor.getId());
    }

    public Project get(User actor, Long projectId) {
        return access.requireProjectAccess(actor, projectId);
    }

    @Transactional
    public Project create(User actor, String name, String description, Long leadUserId) {
        access.requireAdmin(actor);
        User lead = requireUser(leadUserId);
        Project project = projects.save(Project.builder()
                .name(normalizeName(name))
                .description(validateDescription(description))
                .build());
        memberships.save(Membership.builder().project(project).user(lead).role(ProjectRole.PROJECT_LEAD).build());
        lifecycle.initialize(project);
        return project;
    }

    @Transactional
    public Project update(User actor, Long projectId, String name, String description) {
        Project project = lockManagedProject(actor, projectId);
        project.setName(normalizeName(name));
        project.setDescription(validateDescription(description));
        return project;
    }

    @Transactional
    public void delete(User actor, Long projectId) {
        access.requireAdmin(actor);
        access.lockProjectForSettings(projectId).setDeletedAt(Instant.now());
    }

    public List<Membership> listMembers(User actor, Long projectId) {
        access.requireProjectAccess(actor, projectId);
        return memberships.findByProjectIdAndDeletedAtNullOrderByUserNameAscIdAsc(projectId);
    }

    public List<User> searchAccounts(User actor, Long projectId, String search) {
        if (projectId == null) {
            access.requireAdmin(actor);
        } else {
            access.requireLead(actor, projectId);
        }
        String query = search.strip();
        if (query.isBlank() || query.length() > 255 || query.indexOf('\0') >= 0) {
            throw new RuleViolationException("Введите имя или email для поиска");
        }
        return users.searchAccounts(query, PageRequest.ofSize(20));
    }

    @Transactional
    public Membership addMember(User actor, Long projectId, Long userId, ProjectRole role) {
        Project project = lockManagedProject(actor, projectId);
        User user = requireUser(userId);
        ProjectRole newRole = requireRole(role);
        Membership member = memberships.findByUserIdAndProjectId(userId, projectId).orElse(null);
        if (member == null) {
            return memberships.save(Membership.builder().project(project).user(user).role(newRole).build());
        }
        if (member.getDeletedAt() == null) {
            throw new ConflictException("Пользователь уже состоит в проекте");
        }
        member.setRole(newRole);
        member.setDeletedAt(null);
        return member;
    }

    @Transactional
    public Membership changeRole(User actor, Long projectId, Long membershipId, ProjectRole role) {
        lockManagedProject(actor, projectId);
        Membership member = requireActiveMembership(projectId, membershipId);
        member.setRole(requireRole(role));
        return member;
    }

    @Transactional
    public void removeMember(User actor, Long projectId, Long membershipId) {
        lockManagedProject(actor, projectId);
        requireActiveMembership(projectId, membershipId).setDeletedAt(Instant.now());
    }

    private Project lockManagedProject(User actor, Long projectId) {
        Project project = access.lockProjectForSettings(projectId);
        access.requireLead(actor, projectId);
        return project;
    }

    private Membership requireActiveMembership(Long projectId, Long membershipId) {
        return memberships.findByIdAndProjectIdAndDeletedAtNull(membershipId, projectId)
                .orElseThrow(() -> new NotFoundException("Участник проекта не найден"));
    }

    private User requireUser(Long userId) {
        if (userId == null) {
            throw new RuleViolationException("Выберите пользователя");
        }
        return users.findById(userId).orElseThrow(() -> new NotFoundException("Пользователь не найден"));
    }

    private static ProjectRole requireRole(ProjectRole role) {
        if (role == null) {
            throw new RuleViolationException("Выберите роль участника");
        }
        return role;
    }

    private static String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new RuleViolationException("Название проекта обязательно");
        }
        String normalized = name.strip();
        if (normalized.indexOf('\0') >= 0 || normalized.codePointCount(0, normalized.length()) > 255) {
            throw new RuleViolationException("Название проекта должно содержать не более 255 допустимых символов");
        }
        return normalized;
    }

    private static String validateDescription(String description) {
        if (description != null && description.indexOf('\0') >= 0) {
            throw new RuleViolationException("Описание проекта содержит недопустимый символ");
        }
        return description;
    }
}
