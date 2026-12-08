package issue.tracker.system.core.repository;

import issue.tracker.system.core.model.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/** Хранилище зарегистрированных аккаунтов. */
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Ищет аккаунт по точному значению email, которое служит логином.
     *
     * @param email email аккаунта
     * @return найденный аккаунт или пустой результат
     */
    Optional<User> findByEmail(String email);

    boolean existsByEmailIgnoreCase(String email);

    @Query("""
            select u from User u
            where locate(lower(:search), lower(u.name)) > 0 or locate(lower(:search), lower(u.email)) > 0
            order by u.name, u.id
            """)
    List<User> searchAccounts(String search, Pageable limit);
}
