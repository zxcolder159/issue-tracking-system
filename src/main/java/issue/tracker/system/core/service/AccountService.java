package issue.tracker.system.core.service;

import issue.tracker.system.core.exception.ConflictException;
import issue.tracker.system.core.exception.NotFoundException;
import issue.tracker.system.core.exception.RuleViolationException;
import issue.tracker.system.core.model.SystemRole;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AccountService {

    private static final Pattern EMAIL = Pattern.compile("[^\\s@:\\p{Cntrl}]+@[^\\s@:\\p{Cntrl}]+\\.[^\\s@:\\p{Cntrl}]+");

    private final UserRepository users;
    private final PasswordEncoder passwords;

    @Transactional
    public User register(String name, String email, String password) {
        String displayName = name == null ? "" : name.strip();
        if (displayName.isBlank() || displayName.indexOf('\0') >= 0
                || displayName.codePointCount(0, displayName.length()) > 255) {
            throw new RuleViolationException("Введите имя длиной до 255 символов");
        }
        String login = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (login.length() > 255 || !EMAIL.matcher(login).matches()) {
            throw new RuleViolationException("Введите корректный email");
        }
        if (password == null || password.isBlank() || password.indexOf('\0') >= 0
                || password.codePointCount(0, password.length()) < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new RuleViolationException("Пароль должен содержать минимум 8 символов и занимать до 72 байт");
        }
        if (users.existsByEmailIgnoreCase(login)) {
            throw emailTaken();
        }
        User user = User.builder().name(displayName).email(login)
                .password(passwords.encode(password)).systemRole(SystemRole.USER).build();
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && "23505".equals(violation.getSQLState())) {
                throw emailTaken();
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public User get(Long userId) {
        return users.findById(userId).orElseThrow(() -> new NotFoundException("Пользователь не найден"));
    }

    private static ConflictException emailTaken() {
        return new ConflictException("Этот email уже используется");
    }
}
