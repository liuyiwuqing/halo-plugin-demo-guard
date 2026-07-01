package site.muyin.demoguard.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import reactor.core.publisher.Flux;
import run.halo.app.core.user.service.RoleService;
import site.muyin.demoguard.model.DemoGuardSetting;

class DefaultDemoGuardPolicyServiceTest {

    private final RoleService roleService = org.mockito.Mockito.mock(RoleService.class);

    private final DefaultDemoGuardPolicyService policyService =
        new DefaultDemoGuardPolicyService(roleService);

    @Test
    void protectsConfiguredWriteApiPath() {
        var setting = DemoGuardSetting.defaults()
            .setEnabled(true)
            .setProtectedPathPatterns("/apis/**")
            .setAllowedPathPatterns("/apis/console.demoguard.muyin.site/**");

        assertThat(policyService.isProtectedRequest(
            HttpMethod.POST,
            "/apis/api.console.halo.run/v1alpha1/posts",
            setting
        )).isTrue();
    }

    @Test
    void protectsConsolePostPublishApiPath() {
        var setting = DemoGuardSetting.defaults()
            .setEnabled(true)
            .setProtectedPathPatterns("/apis/**")
            .setAllowedPathPatterns("/apis/console.demoguard.muyin.site/**");

        assertThat(policyService.isProtectedRequest(
            HttpMethod.PUT,
            "/apis/api.console.halo.run/v1alpha1/posts/019f1b47-2f0e-75fa-a868-d5231f673d24/publish",
            setting
        )).isTrue();
    }

    @Test
    void protectsSpaceSeparatedPathPatternsFromJsonConfig() {
        var setting = DemoGuardSetting.defaults()
            .setEnabled(true)
            .setProtectedPathPatterns(
                "/apis/api.console.halo.run/v1alpha1/posts/*/publish "
                    + "/apis/api.console.halo.run/v1alpha1/posts/*/unpublish "
                    + "/apis/content.halo.run/v1alpha1/posts/**"
            )
            .setAllowedPathPatterns("/apis/console.demoguard.muyin.site/**");

        assertThat(policyService.isProtectedRequest(
            HttpMethod.PUT,
            "/apis/api.console.halo.run/v1alpha1/posts/019f1b47-2f0e-75fa-a868-d5231f673d24/publish",
            setting
        )).isTrue();
    }

    @Test
    void allowsConfiguredAllowPath() {
        var setting = DemoGuardSetting.defaults()
            .setEnabled(true)
            .setProtectedPathPatterns("/apis/**")
            .setAllowedPathPatterns("/apis/console.demoguard.muyin.site/**");

        assertThat(policyService.isProtectedRequest(
            HttpMethod.POST,
            "/apis/console.demoguard.muyin.site/v1alpha1/status",
            setting
        )).isFalse();
    }

    @Test
    void ignoresReadRequests() {
        var setting = DemoGuardSetting.defaults().setEnabled(true);

        assertThat(policyService.isProtectedRequest(
            HttpMethod.GET,
            "/apis/api.console.halo.run/v1alpha1/posts",
            setting
        )).isFalse();
    }

    @Test
    void ignoresInvalidPathPatterns() {
        var setting = DemoGuardSetting.defaults()
            .setProtectedPathPatterns("[broken\n/apis/**")
            .setAllowedPathPatterns("[broken");

        assertThat(policyService.isProtectedRequest(
            HttpMethod.POST,
            "/apis/api.console.halo.run/v1alpha1/posts",
            setting
        )).isTrue();
    }

    @Test
    void matchesDemoAuthority() {
        var setting = DemoGuardSetting.defaults().setDemoRoleIdentifiers(List.of("demo"));
        var authentication = new TestingAuthenticationToken(
            "demo-user",
            "n/a",
            List.of(new SimpleGrantedAuthority("ROLE_demo"))
        );

        assertThat(policyService.isDemoPrincipal(authentication, setting).block()).isTrue();
    }

    @Test
    void matchesDemoAuthorityFromLegacyTextValue() {
        var setting = DemoGuardSetting.defaults().setDemoRoleIdentifiers("demo\nviewer");
        var authentication = new TestingAuthenticationToken(
            "demo-user",
            "n/a",
            List.of(new SimpleGrantedAuthority("ROLE_demo"))
        );

        assertThat(policyService.isDemoPrincipal(authentication, setting).block()).isTrue();
    }

    @Test
    void matchesHaloRoleNameForCurrentUser() {
        var setting = DemoGuardSetting.defaults()
            .setDemoRoleIdentifiers(List.of("role-setuf06c"));
        var authentication = new TestingAuthenticationToken(
            "demo",
            "n/a",
            List.of(new SimpleGrantedAuthority("system:posts:manage"))
        );
        when(roleService.getRolesByUsername("demo"))
            .thenReturn(Flux.just("super-role", "role-setuf06c"));

        assertThat(policyService.isDemoPrincipal(authentication, setting).block()).isTrue();
    }
}
