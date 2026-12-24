package site.muyin.demoguard.mcp;

import site.muyin.demoguard.model.DemoGuardSetting;

import java.util.LinkedHashMap;
import java.util.Map;

/** MCP 输出的视图构造，默认值语义与 DemoGuardSetting 保持一致。 */
final class McpViews {
    private McpViews() {}

    static Map<String, Object> setting(DemoGuardSetting setting) {
        return values("enabled", setting.enabledOrDefault(),
                "blockWriteRequests", setting.blockWriteRequestsOrDefault(),
                "blockDeleteRequests", setting.blockDeleteRequestsOrDefault(),
                "demoRoleIdentifiers", setting.demoRoleIdentifierList(),
                "protectedPathPatterns", setting.protectedPathPatternList(),
                "allowedPathPatterns", setting.allowedPathPatternList());
    }

    /** 预演结果：仅当防护启用且请求被判定为受保护时，才是演示身份会被拦截的请求。 */
    static Map<String, Object> evaluate(boolean enabled, String method, String path, boolean protectedRequest) {
        return values("enabled", enabled, "method", method, "path", path,
                "protectedRequest", protectedRequest,
                "blockedForDemoPrincipal", enabled && protectedRequest);
    }

    static Map<String, Object> values(Object... pairs) {
        var map = new LinkedHashMap<String, Object>();
        for (int i = 0; i < pairs.length; i += 2) {
            if (pairs[i + 1] != null) map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
