package io.github.ybrc114514.grayscale.console;

import static org.springframework.http.MediaType.APPLICATION_JSON;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.ybrc114514.grayscale.core.GrayscaleService;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.extension.GroupVersion;

/**
 * Endpoints backing the Console dashboard.
 *
 * <p>The Console cannot ask Halo for "the server time" anywhere else, so the clock shown in the
 * dashboard comes from here: it is the moment the Halo JVM produced the response, in the time zone
 * the plugin uses to evaluate the schedules. It is therefore authoritative for the rules, unlike
 * the browser clock.
 */
@Component
public class GrayscaleConsoleEndpoint implements CustomEndpoint {

    static final String GROUP = "console.api.grayscale.ybrc114514.halo.run";
    static final String VERSION = "v1alpha1";

    private final GrayscaleService service;

    public GrayscaleConsoleEndpoint(GrayscaleService service) {
        this.service = service;
    }

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        return RouterFunctions.route()
            .GET("/overview", this::overview)
            .PUT("/settings", this::updateSettings)
            .build();
    }

    private Mono<ServerResponse> overview(ServerRequest request) {
        return service.overview()
            .flatMap(body -> ServerResponse.ok()
                .contentType(APPLICATION_JSON)
                // The clock is only meaningful if no intermediate cache replays it.
                .header("Cache-Control", "no-store")
                .bodyValue(body));
    }

    /**
     * Saves the dropdowns of the dashboard. The payload is a flat map of {@code group.field} keys,
     * e.g. {@code {"general.renderMode": "layer"}}; unknown keys are rejected instead of ignored.
     */
    private Mono<ServerResponse> updateSettings(ServerRequest request) {
        return request.bodyToMono(JsonNode.class)
            .switchIfEmpty(Mono.error(new IllegalArgumentException("请求体为空")))
            .flatMap(service::updateSettings)
            .flatMap(body -> ServerResponse.ok()
                .contentType(APPLICATION_JSON)
                .header("Cache-Control", "no-store")
                .bodyValue(body))
            .onErrorResume(IllegalArgumentException.class, e -> badRequest(e.getMessage()))
            .onErrorResume(IllegalStateException.class, e -> badRequest(e.getMessage()));
    }

    private Mono<ServerResponse> badRequest(String message) {
        return ServerResponse.badRequest()
            .contentType(APPLICATION_JSON)
            .bodyValue(Map.of("message", message == null ? "保存失败" : message));
    }

    @Override
    public GroupVersion groupVersion() {
        return new GroupVersion(GROUP, VERSION);
    }
}
