package issue.tracker.system.api.controller;

import issue.tracker.system.config.AccountSecurity.AccountPrincipal;
import issue.tracker.system.core.model.SystemRole;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.service.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accounts;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy loginSessionStrategy;
    private final SecurityContextRepository contexts;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse register(@RequestBody Registration registration, HttpServletRequest request,
                                    HttpServletResponse response) {
        User created = accounts.register(registration.name(), registration.email(), registration.password());
        establishSession(created.getEmail(), registration.password(), request, response);
        return AccountResponse.of(created);
    }

    @PostMapping("/login")
    public AccountResponse login(@RequestBody Credentials credentials, HttpServletRequest request,
                                 HttpServletResponse response) {
        AccountPrincipal principal = establishSession(credentials.email(), credentials.password(), request, response);
        return AccountResponse.of(accounts.get(principal.getActor().getId()));
    }

    private AccountPrincipal establishSession(String email, String password, HttpServletRequest request,
                                              HttpServletResponse response) {
        var authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, password));
        loginSessionStrategy.onAuthentication(authentication, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return (AccountPrincipal) authentication.getPrincipal();
    }

    @GetMapping("/me")
    public AccountResponse me(@AuthenticationPrincipal(expression = "actor") User actor) {
        return AccountResponse.of(accounts.get(actor.getId()));
    }

    public record Registration(String name, String email, String password) {
    }

    public record Credentials(String email, String password) {
    }

    public record AccountResponse(Long id, String name, String email, SystemRole systemRole) {

        static AccountResponse of(User user) {
            return new AccountResponse(user.getId(), user.getName(), user.getEmail(), user.getSystemRole());
        }
    }
}
