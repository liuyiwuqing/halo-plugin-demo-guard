package site.muyin.demoguard.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import run.halo.app.plugin.ReactiveSettingFetcher;
import run.halo.app.security.AdditionalWebFilter;
import run.halo.app.security.AfterSecurityWebFilter;
import site.muyin.demoguard.model.DemoGuardSetting;
import site.muyin.demoguard.service.DemoGuardPolicyService;

@ExtendWith(MockitoExtension.class)
class DemoGuardConsoleWebFilterTest {

    private static final String PUBLISH_PATH =
        "/apis/api.console.halo.run/v1alpha1/posts/019f1b47-2f0e-75fa-a868-d5231f673d24/publish";

    @Mock
    ReactiveSettingFetcher settingFetcher;

    @Mock
    DemoGuardPolicyService policyService;

    @Mock
    WebFilterChain chain;

    @InjectMocks
    DemoGuardConsoleWebFilter filter;

    @Test
    void runsAfterHaloSecuritySoAuthenticatedPrincipalIsAvailable() {
        assertThat(filter).isInstanceOf(AfterSecurityWebFilter.class);
        assertThat(filter).isNotInstanceOf(AdditionalWebFilter.class);
    }

    @Test
    void rejectsProtectedRequestFromDemoPrincipal() {
        var setting = DemoGuardSetting.defaults()
            .setEnabled(true)
            .setProtectedPathPatterns("/apis/**")
            .setAllowedPathPatterns("/apis/console.demoguard.muyin.site/**");
        var authentication = new TestingAuthenticationToken("demo", "n/a");
        var exchange = MockServerWebExchange.builder(MockServerHttpRequest.put(PUBLISH_PATH))
            .principal(authentication)
            .build();

        when(settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class))
            .thenReturn(Mono.just(setting));
        when(policyService.isProtectedRequest(HttpMethod.PUT, PUBLISH_PATH, setting))
            .thenReturn(true);
        when(policyService.isDemoPrincipal(any(TestingAuthenticationToken.class), same(setting)))
            .thenReturn(Mono.just(true));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange.getResponse().getHeaders().getContentType())
            .isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(exchange.getResponse().getBodyAsString().block())
            .contains("\"detail\":\"当前演示用户禁止操作\"")
            .contains("\"message\":\"当前演示用户禁止操作\"");
        verify(policyService).isDemoPrincipal(authentication, setting);
        verify(chain, never()).filter(exchange);
    }

    @Test
    void continuesWhenAuthenticatedPrincipalIsMissing() {
        var setting = DemoGuardSetting.defaults()
            .setEnabled(true)
            .setProtectedPathPatterns("/apis/**")
            .setAllowedPathPatterns("/apis/console.demoguard.muyin.site/**");
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.put(PUBLISH_PATH));

        when(settingFetcher.fetch(DemoGuardSetting.GROUP, DemoGuardSetting.class))
            .thenReturn(Mono.just(setting));
        when(policyService.isProtectedRequest(HttpMethod.PUT, PUBLISH_PATH, setting))
            .thenReturn(true);
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        filter.filter(exchange, chain).block();

        verify(policyService, never()).isDemoPrincipal(any(), same(setting));
        verify(chain).filter(exchange);
    }
}
