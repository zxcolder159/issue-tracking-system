package issue.tracker.system.issue;

import issue.tracker.system.account.User;

import issue.tracker.system.lifecycle.Status;
import issue.tracker.system.lifecycle.StatusUsage;
import issue.tracker.system.project.Membership;
import issue.tracker.system.project.Project;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.OptimisticLockType;
import org.hibernate.annotations.OptimisticLocking;

import java.time.Instant;

/**
 * Рабочий элемент проекта. Автор и assignee — участия (пользователь в
 * проекте), поэтому сохраняют смысл даже после того, как assignee покидает
 * проект. Удаление — soft delete: issue попадает в корзину на 7 дней.
 * При сохранении Hibernate сверяет исходные значения полей, чтобы
 * параллельный запрос не применил изменения к устаревшему состоянию.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "issues")
@DynamicUpdate
@OptimisticLocking(type = OptimisticLockType.ALL)
public class Issue implements StatusUsage.Assignment {

    public static final int SHORT_TEXT_LIMIT = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "issue_seq_gen")
    @SequenceGenerator(name = "issue_seq_gen", sequenceName = "issue_seq")
    private Long id;

    @Column(nullable = false, length = SHORT_TEXT_LIMIT)
    private String title;

    /** Свободное описание с ограниченным Markdown (жирный, курсив, ссылки). */
    @Column(columnDefinition = "text")
    private String description;

    /** Значение типа (Bug, Task, Story...); словарь значений — вопрос конкретного заказчика. */
    @Column(nullable = false, length = SHORT_TEXT_LIMIT)
    private String type;

    /** Значение приоритета (Critical, High...); словарь значений — вопрос конкретного заказчика. */
    @Column(nullable = false, length = SHORT_TEXT_LIMIT)
    private String priority;

    /** Начало рабочего окна; {@link #dueDate} не может быть раньше него. */
    @Column(nullable = false)
    private Instant startDate;

    @Column(nullable = false)
    private Instant dueDate;

    /**
     * Участие пользователя, создавшего issue; определяет права на редактирование
     * для Developer и QA. Может быть {@code null}, если задачу создал системный Admin
     * без участия в проекте — в этом случае автор хранится в {@link #authorUser}.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id")
    private Membership author;

    /** Пользователь, создавший issue (заполняется для всех задач, включая созданные Admin). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_user_id")
    private User authorUser;

    /** Участие пользователя, на которого назначен issue; необязательное. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private Membership assignee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    /** Текущая колонка доски; меняется только по допустимым переходам. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "status_id", nullable = false)
    private Status status;

    /** Проставляется автоматически при первой вставке и больше не меняется. */
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    /** Признак soft delete; не null означает, что issue находится в корзине. */
    private Instant deletedAt;

    /** Возвращает пользователя-автора задачи независимо от наличия у него участия в проекте. */
    public User resolveAuthorUser() {
        return author != null ? author.getUser() : authorUser;
    }
}
