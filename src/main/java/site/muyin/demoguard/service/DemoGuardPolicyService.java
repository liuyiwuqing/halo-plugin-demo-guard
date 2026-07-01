package site.muyin.demoguard.service;

import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import reactor.core.publisher.Mono;
import site.muyin.demoguard.model.DemoGuardSetting;

/**
 * 演示站防护策略。
 *
 * @author Lywq
 * @since 1.0.0
 */
public interface DemoGuardPolicyService {

    boolean isProtectedRequest(HttpMethod method, String rawPath, DemoGuardSetting setting);

    Mono<Boolean> isDemoPrincipal(Authentication authentication, DemoGuardSetting setting);
}
