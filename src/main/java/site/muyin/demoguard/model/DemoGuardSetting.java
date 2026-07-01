package site.muyin.demoguard.model;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 演示站防护设置。
 *
 * @author Lywq
 * @since 1.0.0
 */
@Data
@Accessors(chain = true)
public class DemoGuardSetting {

    public static final String GROUP = "general";

    private Boolean enabled;

    private Object demoRoleIdentifiers;

    private Boolean blockWriteRequests;

    private Boolean blockDeleteRequests;

    private String protectedPathPatterns;

    private String allowedPathPatterns;

    public static DemoGuardSetting defaults() {
        return new DemoGuardSetting()
            .setEnabled(false)
            .setDemoRoleIdentifiers(List.of("demo", "ROLE_demo", "role:demo"))
            .setBlockWriteRequests(true)
            .setBlockDeleteRequests(true)
            .setProtectedPathPatterns("/apis/**")
            .setAllowedPathPatterns("/apis/console.demoguard.muyin.site/**");
    }

    public boolean enabledOrDefault() {
        return Boolean.TRUE.equals(enabled);
    }

    public boolean blockWriteRequestsOrDefault() {
        return blockWriteRequests == null || Boolean.TRUE.equals(blockWriteRequests);
    }

    public boolean blockDeleteRequestsOrDefault() {
        return blockDeleteRequests == null || Boolean.TRUE.equals(blockDeleteRequests);
    }

    public List<String> demoRoleIdentifierList() {
        return splitValues(demoRoleIdentifiers);
    }

    public List<String> protectedPathPatternList() {
        return splitLines(protectedPathPatterns);
    }

    public List<String> allowedPathPatternList() {
        return splitLines(allowedPathPatterns);
    }

    private static List<String> splitLines(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split("[,;\\s]+"))
            .map(String::trim)
            .filter(item -> !item.isBlank())
            .distinct()
            .toList();
    }

    private static List<String> splitValues(Object value) {
        if (value == null) {
            return List.of();
        }
        if (value instanceof Collection<?> collection) {
            return collection.stream()
                .flatMap(item -> splitLines(item == null ? null : item.toString()).stream())
                .distinct()
                .toList();
        }
        return splitLines(value.toString());
    }
}
