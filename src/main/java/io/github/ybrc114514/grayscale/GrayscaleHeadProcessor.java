package io.github.ybrc114514.grayscale;

import io.github.ybrc114514.grayscale.core.GrayscaleRenderer;
import io.github.ybrc114514.grayscale.core.GrayscaleService;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.thymeleaf.context.IWebContext;
import org.thymeleaf.context.ITemplateContext;
import org.thymeleaf.model.AttributeValueQuotes;
import org.thymeleaf.model.IModel;
import org.thymeleaf.processor.element.IElementModelStructureHandler;
import run.halo.app.theme.dialect.TemplateHeadProcessor;
import reactor.core.publisher.Mono;

/**
 * Injects the grayscale stylesheet (and a tiny helper script) into the theme {@code <head>}.
 *
 * <p>Only theme rendered HTML is touched: the console is a separate SPA and is therefore never
 * affected. When grayscale is not active nothing is injected at all, so an idle site pays nothing.
 */
@Component
@Order(0)
public class GrayscaleHeadProcessor implements TemplateHeadProcessor {

    private static final Logger log = LoggerFactory.getLogger(GrayscaleHeadProcessor.class);

    private final GrayscaleService service;

    public GrayscaleHeadProcessor(GrayscaleService service) {
        this.service = service;
    }

    @Override
    public Mono<Void> process(ITemplateContext context, IModel model,
        IElementModelStructureHandler structureHandler) {
        var path = currentPath(context);
        var optOutUntil = visitorOptOutUntil(context);
        return service.plan(path, optOutUntil)
            .doOnNext(plan -> {
                if (!plan.active()) {
                    log.debug("Grayscale inactive ({}), path={}", plan.reasonCode(), path);
                }
                if (plan.css().isBlank() && plan.script().isBlank()) {
                    return;
                }
                try {
                    append(context, model, plan);
                } catch (Exception e) {
                    log.warn("Failed to inject grayscale snippet: {}", e.toString());
                }
            })
            .then();
    }

    private void append(ITemplateContext context, IModel model, GrayscaleRenderer.Plan plan) {
        var factory = context.getModelFactory();

        if (!plan.css().isBlank()) {
            Map<String, String> styleAttributes = new LinkedHashMap<>();
            styleAttributes.put("id", GrayscaleRenderer.STYLE_ID);
            styleAttributes.put("data-halo-grayscale", plan.reasonCode()
                + (plan.reasonLabel().isBlank() ? "" : ":" + plan.reasonLabel()));
            model.add(factory.createOpenElementTag("style", styleAttributes,
                AttributeValueQuotes.DOUBLE, false));
            model.add(factory.createText(plan.css()));
            model.add(factory.createCloseElementTag("style"));
        }

        if (!plan.script().isBlank()) {
            Map<String, String> scriptAttributes = new LinkedHashMap<>();
            scriptAttributes.put("id", "halo-grayscale-script");
            model.add(factory.createOpenElementTag("script", scriptAttributes,
                AttributeValueQuotes.DOUBLE, false));
            model.add(factory.createText(plan.script()));
            model.add(factory.createCloseElementTag("script"));
        }
    }

    /**
     * Reads the visitor opt out cookie, so the stylesheet can be skipped on the server and the page
     * never flashes gray before the browser removes it.
     */
    private static Long visitorOptOutUntil(ITemplateContext context) {
        if (!(context instanceof IWebContext webContext)) {
            return null;
        }
        try {
            var exchange = webContext.getExchange();
            if (exchange == null || exchange.getRequest() == null) {
                return null;
            }
            var raw = exchange.getRequest().getCookieValue(GrayscaleRenderer.VISITOR_COOKIE);
            if (raw == null || raw.isBlank()) {
                return null;
            }
            return Long.parseLong(raw.trim());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Resolves the current request path from the Thymeleaf web exchange, so whole pages can be
     * excluded on the server side without shipping any rule to the browser.
     */
    private static String currentPath(ITemplateContext context) {
        if (!(context instanceof IWebContext webContext)) {
            return null;
        }
        try {
            var exchange = webContext.getExchange();
            if (exchange == null) {
                return null;
            }
            var request = exchange.getRequest();
            if (request == null) {
                return null;
            }
            var path = request.getPathWithinApplication();
            return path == null || path.isEmpty() ? "/" : path;
        } catch (Exception e) {
            log.debug("Unable to resolve request path from template context: {}", e.toString());
            return null;
        }
    }
}
