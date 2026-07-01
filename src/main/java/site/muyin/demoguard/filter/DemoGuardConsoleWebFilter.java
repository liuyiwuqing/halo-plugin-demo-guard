package site.muyin.demoguard.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import run.halo.app.plugin.ReactiveSettingFetcher;
import run.halo.app.security.AfterSecurityWebFilter;
import site.muyin.demoguard.model.DemoGuardSetting;
import site.muyin.demoguard.service.DemoGuardPolicyService;

/**
 * 控制台危险操作防护过滤器。
 *
 * @author Lywq
 * @since 1.0.0
 */
@Component
@RequiredArgsConstructor
public class DemoGuardConsoleWebFilter implements AfterSecurityWebFilter {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final String FORBIDDEN_MESSAGE = "当前演示用户禁止操作";

    private final ReactiveSettingFetcher settingFetcher;

    private final DemoGuardPolicyService policyService;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var request = exchange.getRequest();
        var rawPath = request.getURI().getRawPath();
        return settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class)
            .defaultIfEmpty(DemoGuardSetting.defaults())
            .flatMap(setting -> {
                if (!setting.enabledOrDefault()
                    || !policyService.isProtectedRequest(request.getMethod(), rawPath, setting)) {
                    return chain.filter(exchange);
                }
                return currentAuthentication(exchange)
                    .flatMap(authentication -> policyService.isDemoPrincipal(authentication, setting))
                    .defaultIfEmpty(false)
                    .flatMap(isDemoPrincipal -> isDemoPrincipal
                        ? reject(exchange)
                        : chain.filter(exchange));
            });
    }

    private Mono<Authentication> currentAuthentication(ServerWebExchange exchange) {
        return exchange.getPrincipal()
            .ofType(Authentication.class)
            .switchIfEmpty(ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication));
    }

    private Mono<Void> reject(ServerWebExchange exchange) {
        var response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.empty();
        }
        response.setStatusCode(HttpStatus.FORBIDDEN);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        var buffer = response.bufferFactory()
            .wrap(errorBodyBytes());
        return response.writeWith(Mono.just(buffer));
    }

    private byte[] errorBodyBytes() {
        try {
            return OBJECT_MAPPER.writeValueAsBytes(Map.of(
                "status", HttpStatus.FORBIDDEN.value(),
                "title", FORBIDDEN_MESSAGE,
                "detail", FORBIDDEN_MESSAGE,
                "message", FORBIDDEN_MESSAGE
            ));
        } catch (JsonProcessingException ignored) {
            return FORBIDDEN_MESSAGE.getBytes(StandardCharsets.UTF_8);
        }
    }

}
