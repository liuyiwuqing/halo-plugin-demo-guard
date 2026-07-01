package site.muyin.demoguard.service.impl;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.util.pattern.PatternParseException;
import org.springframework.web.util.pattern.PathPatternParser;
import reactor.core.publisher.Mono;
import run.halo.app.core.user.service.RoleService;
import site.muyin.demoguard.model.DemoGuardSetting;
import site.muyin.demoguard.service.DemoGuardPolicyService;

/**
 * 默认演示站防护策略。
 *
 * @author Lywq
 * @since 1.0.0
 */
@Service
@RequiredArgsConstructor
public class DefaultDemoGuardPolicyService implements DemoGuardPolicyService {

    private final RoleService roleService;

    private final PathPatternParser pathPatternParser = PathPatternParser.defaultInstance;

    @Override
    public boolean isProtectedRequest(HttpMethod method, String rawPath, DemoGuardSetting setting) {
        if (method == null || rawPath == null || setting == null) {
            return false;
        }
        if (!isDangerousMethod(method, setting)) {
            return false;
        }
        if (matches(rawPath, setting.allowedPathPatternList())) {
            return false;
        }
        return matches(rawPath, setting.protectedPathPatternList());
    }

    @Override
    public Mono<Boolean> isDemoPrincipal(Authentication authentication, DemoGuardSetting setting) {
        if (authentication == null || !authentication.isAuthenticated() || setting == null) {
            return Mono.just(false);
        }
        var identifiers = setting.demoRoleIdentifierList().stream()
            .map(String::trim)
            .filter(identifier -> !identifier.isBlank())
            .toList();
        if (identifiers.isEmpty()) {
            return Mono.just(false);
        }
        if (matchesAnyIdentifier(identifiers, authorityNames(authentication))) {
            return Mono.just(true);
        }
        var username = authentication.getName();
        if (username == null || username.isBlank()) {
            return Mono.just(false);
        }
        return roleService.getRolesByUsername(username)
            .collect(Collectors.toCollection(HashSet::new))
            .map(roleNames -> matchesAnyIdentifier(identifiers, roleNames))
            .onErrorReturn(false);
    }

    private boolean isDangerousMethod(HttpMethod method, DemoGuardSetting setting) {
        if (HttpMethod.DELETE.equals(method)) {
            return setting.blockDeleteRequestsOrDefault();
        }
        return setting.blockWriteRequestsOrDefault()
            && (HttpMethod.POST.equals(method)
            || HttpMethod.PUT.equals(method)
            || HttpMethod.PATCH.equals(method));
    }

    private boolean matches(String rawPath, Iterable<String> patterns) {
        var path = PathContainer.parsePath(rawPath);
        for (var pattern : patterns) {
            if (matchesPattern(pattern, path)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesPattern(String pattern, PathContainer path) {
        try {
            return pathPatternParser.parse(pattern).matches(path);
        } catch (PatternParseException ignored) {
            return false;
        }
    }

    private Set<String> authorityNames(Authentication authentication) {
        var authorities = new HashSet<String>();
        authentication.getAuthorities()
            .forEach(authority -> authorities.add(authority.getAuthority()));
        return authorities;
    }

    private boolean matchesAnyIdentifier(Collection<String> identifiers, Set<String> actualValues) {
        return identifiers.stream()
            .anyMatch(identifier -> matchesIdentifier(identifier, actualValues));
    }

    private boolean matchesIdentifier(String identifier, Set<String> actualValues) {
        var aliases = new HashSet<String>();
        aliases.add(identifier);
        aliases.add("ROLE_" + identifier);
        aliases.add("role:" + identifier);
        if (identifier.startsWith("ROLE_")) {
            aliases.add(identifier.substring("ROLE_".length()));
        }
        if (identifier.startsWith("role:")) {
            aliases.add(identifier.substring("role:".length()));
        }
        return aliases.stream().anyMatch(actualValues::contains);
    }
}
