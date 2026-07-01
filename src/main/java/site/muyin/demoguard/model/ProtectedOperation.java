package site.muyin.demoguard.model;

import org.springframework.http.HttpMethod;

/**
 * 被防护的请求操作。
 *
 * @author Lywq
 * @since 1.0.0
 */
public record ProtectedOperation(HttpMethod method, String path) {
}
