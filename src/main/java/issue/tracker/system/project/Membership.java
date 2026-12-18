package issue.tracker.system.project;

import issue.tracker.system.account.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Участие пользователя в проекте с ролью в рамках этого проекта. Один человек
 * может иметь разные роли в разных проектах.
 *
 * <p>Удаление участника — soft delete: пользователь теряет доступ сразу,
 * но созданные им issues продолжают ссылаться на это участие. Из-за
 * уникального ограничения на (user, project) удалённый участник возвращается
 * повторной активацией той же строки, а не вставкой новой.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "memberships", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "project_id"}))
public class Membership {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "membership_seq_gen")
    @SequenceGenerator(name = "membership_seq_gen", sequenceName = "membership_seq")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    /** Права пользователя внутри данного проекта. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProjectRole role;

    /** Признак soft delete; не null означает, что пользователь удалён из проекта. */
    private Instant deletedAt;
}
