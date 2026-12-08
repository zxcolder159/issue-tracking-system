package issue.tracker.system.config;

import issue.tracker.system.core.model.SystemRole;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.repository.UserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Подключает аккаунты из базы данных к Spring Security через вход по email и проверку BCrypt-хеша. */
@Configuration(proxyBeanMethods = false)
public class AccountSecurity {

    /**
     * Загружает данные аккаунта по email для проверки учётных данных.
     *
     * @param users репозиторий аккаунтов
     * @return загрузчик аккаунтов для Spring Security
     */
    @Bean
    UserDetailsService userDetailsService(UserRepository users) {
        return email -> {
            String login = email.strip();
            if (login.isEmpty() || login.length() > 255 || login.indexOf('\0') >= 0) {
                throw new UsernameNotFoundException("Пользователь не найден");
            }
            String normalized = login.toLowerCase(Locale.ROOT);
            return users.findByEmail(login)
                    .or(() -> login.equals(normalized) ? Optional.empty() : users.findByEmail(normalized))
                    .map(AccountPrincipal::new)
                    .orElseThrow(() -> new UsernameNotFoundException("Пользователь не найден"));
        };
    }

    /**
     * Задаёт формат хешей паролей аккаунтов.
     *
     * @return кодировщик BCrypt
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService users, PasswordEncoder passwords) {
        var provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(passwords);
        return new ProviderManager(provider);
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        return new HttpSessionCsrfTokenRepository();
    }

    @Bean
    SessionAuthenticationStrategy loginSessionStrategy(CsrfTokenRepository csrfTokens) {
        return new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(csrfTokens)));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AuthenticationManager authentication,
                                            SecurityContextRepository contexts, CsrfTokenRepository csrfTokens) {
        return http.authenticationManager(authentication)
                .securityContext(security -> security.securityContextRepository(contexts))
                .csrf(csrf -> csrf.csrfTokenRepository(csrfTokens))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, "/api/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults())
                .logout(logout -> logout.logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
                .build();
    }

    /** Представляет аккаунт в Spring Security и хранит id и системную роль для проверок доступа. */
    public static final class AccountPrincipal extends org.springframework.security.core.userdetails.User {

        /** Идентификатор аккаунта для проверки участия и авторства задач. */
        private final Long userId;
        /** Системная роль аккаунта для проверки административных прав. */
        private final SystemRole systemRole;

        private AccountPrincipal(User account) {
            super(account.getEmail(), account.getPassword(),
                    AuthorityUtils.createAuthorityList("ROLE_" + account.getSystemRole().name()));
            userId = account.getId();
            systemRole = account.getSystemRole();
        }

        /**
         * Предоставляет контроллеру данные действующего пользователя из контекста безопасности.
         *
         * @return пользователь с заполненными id и системной ролью
         */
        public User getActor() {
            return User.builder().id(userId).systemRole(systemRole).build();
        }
    }
}
