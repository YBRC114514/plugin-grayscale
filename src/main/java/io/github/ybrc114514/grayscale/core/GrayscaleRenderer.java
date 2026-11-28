package io.github.ybrc114514.grayscale.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.ybrc114514.grayscale.config.GrayscaleSettings;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Builds the small CSS + JavaScript snippet injected into the theme {@code <head>}.
 *
 * <p>Default strategy is a fixed overlay with {@code backdrop-filter: grayscale()}. Compared to
 * {@code html { filter: ... }} this keeps {@code position: fixed} elements (sticky header, back to
 * top button) working and allows single elements to stay colored by lifting them above the
 * overlay. Browsers without {@code backdrop-filter} fall back to the classic filter through
 * {@code @supports}.
 */
public final class GrayscaleRenderer {

    public static final String STYLE_ID = "halo-grayscale-style";
    public static final String OVERLAY_Z_INDEX = "2147483000";
    public static final String KEEP_Z_INDEX = "2147483001";

    /** Cookie holding the moment (epoch millis) until which the visitor opted out. */
    public static final String VISITOR_COOKIE = "halo_grayscale_off";
    /** Cookie used by the hint itself, so a visitor can hide the hint without leaving grayscale. */
    public static final String BADGE_COOKIE = "halo_grayscale_badge";

    private static final int MAX_SELECTORS = 60;
    private static final int MAX_SELECTOR_LENGTH = 240;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String DEFAULT_BUTTON_BG = "rgba(0,0,0,.55)";
    private static final String DEFAULT_BUTTON_FG = "#ffffff";
    private static final Pattern HEX_COLOR =
        Pattern.compile("^#(?:[0-9a-fA-F]{3,4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$");
    private static final Pattern FUNC_COLOR =
        Pattern.compile("^(?:rgb|rgba|hsl|hsla)\\([0-9.,%\\s/]{1,64}\\)$");
    private static final Pattern VAR_COLOR =
        Pattern.compile("^var\\(--[A-Za-z0-9_-]{1,48}(?:,\\s*[#A-Za-z0-9.,%()\\s/-]{1,80})?\\)$");

    private GrayscaleRenderer() {
    }

    public record Plan(boolean active, String css, String script, String reasonCode,
                       String reasonLabel, String badgeText) {

        public static Plan inactive(GrayscaleStatus status) {
            return new Plan(false, "", "", status.code(), status.label(), "");
        }

        /**
         * The visitor opted out: no stylesheet at all, only the entry that turns grayscale back on.
         */
        public static Plan visitorOptOut(GrayscaleStatus status, String script) {
            return new Plan(false, "", script, status.code(), status.label(), "");
        }
    }

    public static Plan render(GrayscaleSettings settings, GrayscaleStatus status,
        ZonedDateTime now) {
        if (!status.active()) {
            return Plan.inactive(status);
        }
        return new Plan(true, buildCss(settings), buildScript(settings, status, now), status.code(),
            status.label(), badgeText(settings, status, now));
    }

    public static String mode(GrayscaleSettings settings) {
        var raw = settings.getGeneral().renderMode;
        if (raw == null) {
            return "auto";
        }
        var value = raw.trim().toLowerCase();
        return switch (value) {
            case "filter", "layer" -> value;
            default -> "auto";
        };
    }

    public static int strength(GrayscaleSettings settings) {
        var value = settings.getGeneral().strength;
        if (value <= 0) {
            return 100;
        }
        return Math.min(100, value);
    }

    public static String buildCss(GrayscaleSettings settings) {
        var gray = "grayscale(" + strength(settings) + "%)";
        var mode = mode(settings);
        var css = new StringBuilder(720);

        if ("filter".equals(mode)) {
            css.append("html{filter:").append(gray).append(" !important}");
            return css.toString();
        }

        css.append("html::after{content:\"\"!important;position:fixed!important;")
            .append("top:0!important;right:0!important;bottom:0!important;left:0!important;")
            .append("z-index:").append(OVERLAY_Z_INDEX).append("!important;")
            .append("pointer-events:none!important;")
            .append("-webkit-backdrop-filter:").append(gray).append("!important;")
            .append("backdrop-filter:").append(gray).append("!important}");

        if ("auto".equals(mode)) {
            css.append("@supports not ((backdrop-filter:")
                .append(gray)
                .append(") or (-webkit-backdrop-filter:")
                .append(gray)
                .append(")){html{filter:")
                .append(gray)
                .append(" !important}}");
        }

        // In "precise" mode the browser script clones the element instead, so the plain
        // z-index lift must not be emitted: it would override the clone's own fixed positioning.
        if (!"precise".equalsIgnoreCase(settings.getExclusion().keepMode)) {
            var selectors = keepSelectors(settings);
            if (!selectors.isEmpty()) {
                css.append(String.join(",", selectors))
                    .append("{position:relative!important;z-index:")
                    .append(KEEP_Z_INDEX)
                    .append("!important}");
            }
        }

        var badge = badgeCss(settings);
        if (!badge.isEmpty()) {
            css.append(badge);
        }
        if (settings.getVisitor().enabled) {
            css.append(switchCss());
        }
        return css.toString();
    }

    /**
     * Keeps the configured elements (usually logos or the avatar of the departed) in full color.
     * Invalid lines are dropped so a typo cannot break the whole stylesheet.
     */
    public static List<String> keepSelectors(GrayscaleSettings settings) {
        var result = new ArrayList<String>();
        var raw = settings.getExclusion().keepSelectors;
        if (raw == null || raw.isBlank()) {
            return result;
        }
        for (var line : raw.split("\\R")) {
            if (result.size() >= MAX_SELECTORS) {
                break;
            }
            var selector = line.trim();
            if (selector.isEmpty() || selector.startsWith("#") || selector.startsWith("//")) {
                continue;
            }
            if (selector.length() > MAX_SELECTOR_LENGTH) {
                continue;
            }
            if (!isSafeSelector(selector)) {
                continue;
            }
            result.add(selector);
        }
        return result;
    }

    private static boolean isSafeSelector(String selector) {
        for (var c : new char[] {'<', '>', '{', '}', ';', '@', '\\'}) {
            if (selector.indexOf(c) >= 0) {
                return false;
            }
        }
        return true;
    }

    /**
     * CSS anchor for a corner name, e.g. {@code bottom-left} becomes {@code left:16px;bottom:16px}.
     */
    public static String anchorOf(String position) {
        var value = position == null ? "" : position.trim();
        return switch (value) {
            case "bottom-left" -> "left:16px;bottom:16px";
            case "top-right" -> "right:16px;top:16px";
            case "top-left" -> "left:16px;top:16px";
            case "bottom" -> "left:50%;bottom:16px;transform:translateX(-50%)";
            case "top" -> "left:50%;top:16px;transform:translateX(-50%)";
            default -> "right:16px;bottom:16px";
        };
    }

    public static String badgeCss(GrayscaleSettings settings) {
        var badge = settings.getBadge();
        if (!badge.enabled) {
            return "";
        }
        var anchor = anchorOf(badge.position);
        var css = "#halo-grayscale-badge{position:fixed!important;z-index:2147483600!important;" + anchor
            + "!important;display:flex;align-items:center;gap:6px;max-width:min(320px,80vw);"
            + "padding:6px 10px;border-radius:6px;background:rgba(0,0,0,.72);color:#fff;"
            + "font-size:12px;line-height:1.4;box-shadow:0 2px 8px rgba(0,0,0,.18)}"
            + "#halo-grayscale-badge .hg-badge-close{all:unset;cursor:pointer;font-size:14px;"
            + "line-height:1;padding:0 2px;opacity:.75}"
            + "#halo-grayscale-badge .hg-badge-close:hover{opacity:1}";
        var seconds = Math.min(Math.max(badge.autoHideSeconds, 0), 300);
        if (seconds > 0) {
            // The hint fades on its own so it never sits on top of the page for long; the last
            // keyframe also drops pointer events, otherwise the invisible box would eat clicks.
            css += "#halo-grayscale-badge{animation:halo-grayscale-badge-fade " + seconds
                + "s ease-in forwards}"
                + "@keyframes halo-grayscale-badge-fade{0%{opacity:1}88%{opacity:1}"
                + "100%{opacity:0;visibility:hidden;pointer-events:none}}";
        }
        return css;
    }

    /**
     * Style of the visitor switch. Opacity lives here so the hover rule can win over the inline
     * positioning written by the script.
     */
    public static String switchCss() {
        return "#halo-grayscale-toggle,#halo-grayscale-restore{opacity:.72;transition:opacity .2s}"
            + "#halo-grayscale-toggle:hover,#halo-grayscale-restore:hover{opacity:1}";
    }

    /**
     * Background of the two visitor buttons. The value ends up inside an inline style, so only
     * plain colors and theme variables are accepted: anything else could break out of the script.
     */
    public static String buttonBackground(GrayscaleSettings settings) {
        return safeColor(settings.getVisitor().buttonColor, DEFAULT_BUTTON_BG);
    }

    /**
     * Text color of the two visitor buttons: explicit setting first, otherwise black or white
     * depending on how dark the configured background is.
     */
    public static String buttonForeground(GrayscaleSettings settings) {
        var explicit = safeColor(settings.getVisitor().buttonTextColor, "");
        if (!explicit.isEmpty()) {
            return explicit;
        }
        return contrastColor(buttonBackground(settings));
    }

    static String safeColor(String raw, String fallback) {
        if (raw == null) {
            return fallback;
        }
        var value = raw.trim();
        if (value.isEmpty()) {
            return fallback;
        }
        if (HEX_COLOR.matcher(value).matches() || FUNC_COLOR.matcher(value).matches()
            || VAR_COLOR.matcher(value).matches()) {
            return value;
        }
        return fallback;
    }

    static String contrastColor(String background) {
        if (background == null || !HEX_COLOR.matcher(background).matches()) {
            return DEFAULT_BUTTON_FG;
        }
        var hex = background.substring(1);
        if (hex.length() <= 4) {
            var expanded = new StringBuilder();
            for (var c : hex.toCharArray()) {
                expanded.append(c).append(c);
            }
            hex = expanded.toString();
        }
        var r = Integer.parseInt(hex.substring(0, 2), 16);
        var g = Integer.parseInt(hex.substring(2, 4), 16);
        var b = Integer.parseInt(hex.substring(4, 6), 16);
        var luminance = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255;
        return luminance > 0.62 ? "#1f1f1f" : DEFAULT_BUTTON_FG;
    }

    /**
     * Text of the hint, with the {@link BadgeText} placeholders filled in.
     */    public static String badgeText(GrayscaleSettings settings, GrayscaleStatus status,
        ZonedDateTime now) {
        if (status == null || !status.active()) {
            return "";
        }
        var values = BadgeText.values(status.label(), BadgeText.typeOf(status.code()), now,
            strength(settings));
        var memorial = "memorial".equals(status.code());
        return BadgeText.render(memorial ? settings.getBadge().text : settings.getBadge().otherText,
            values, memorial ? BadgeText.DEFAULT_MEMORIAL : BadgeText.DEFAULT_OTHER);
    }

    public static String buildScript(GrayscaleSettings settings, GrayscaleStatus status,
        ZonedDateTime now) {
        var config = new LinkedHashMap<String, Object>();
        config.put("paths", PathRules.toRegexList(settings.getExclusion().paths));
        var bypass = settings.getExclusion().bypassQuery;
        config.put("bypass", bypass == null ? "" : bypass.trim());
        if ("precise".equalsIgnoreCase(settings.getExclusion().keepMode)) {
            var keep = keepSelectors(settings);
            if (!keep.isEmpty()) {
                config.put("keep", keep);
            }
        }
        if (settings.getBadge().enabled) {
            var badge = new LinkedHashMap<String, Object>();
            badge.put("text", badgeText(settings, status, now));
            badge.put("pos", settings.getBadge().position == null ? "bottom-right"
                : settings.getBadge().position);
            badge.put("close", settings.getBadge().closable);
            config.put("badge", badge);
        }
        var visitor = settings.getVisitor();
        if (visitor.enabled) {
            var switchConfig = new LinkedHashMap<String, Object>();
            switchConfig.put("label", text(visitor.label, "关闭黑白"));
            switchConfig.put("restore", text(visitor.restoreLabel, "恢复黑白"));
            switchConfig.put("pos", anchorOf(visitor.position));
            switchConfig.put("hours", visitor.hours <= 0 ? 24 : Math.min(visitor.hours, 24 * 30));
            switchConfig.put("back", visitor.showRestore);
            switchConfig.put("bg", buttonBackground(settings));
            switchConfig.put("fg", buttonForeground(settings));
            config.put("vis", switchConfig);
        }
        return SCRIPT_TEMPLATE.replace("__CONFIG__", toJson(config, "{\"paths\":[],\"bypass\":\"\"}"));
    }

    /**
     * Entry shown to a visitor who already opted out: it must work without any stylesheet.
     */
    public static String buildRestoreScript(GrayscaleSettings settings) {
        var visitor = settings.getVisitor();
        if (!visitor.enabled || !visitor.showRestore) {
            return "";
        }
        var config = new LinkedHashMap<String, Object>();
        var bypass = settings.getExclusion().bypassQuery;
        config.put("bypass", bypass == null ? "" : bypass.trim());
        config.put("label", text(visitor.restoreLabel, "恢复黑白"));
        config.put("pos", anchorOf(visitor.position));
        config.put("bg", buttonBackground(settings));
        config.put("fg", buttonForeground(settings));
        return RESTORE_TEMPLATE.replace("__CONFIG__", toJson(config, "{\"bypass\":\"\"}"));
    }

    private static String text(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String toJson(Object config, String fallback) {
        try {
            // Escaping "<" keeps a stray "</script>" in user input from breaking the document.
            return MAPPER.writeValueAsString(config).replace("<", "\\u003c");
        } catch (Exception e) {
            return fallback;
        }
    }

    private static final String SCRIPT_TEMPLATE = """
        (function(){try{
        var c=__CONFIG__,OFF='halo_grayscale_off';
        function cookie(n){return ('; '+document.cookie).indexOf('; '+n+'=')>-1;}
        function kill(id){var el=document.getElementById(id);if(el&&el.parentNode){el.parentNode.removeChild(el);}}
        function off(){
          kill('halo-grayscale-style');kill('halo-grayscale-badge');kill('halo-grayscale-toggle');
        }
        function styleBtn(b){b.type='button';b.style.cssText='position:fixed;z-index:2147483600;'+
          'display:inline-flex;align-items:center;gap:4px;padding:4px 10px;border:0;'+
          'border-radius:999px;background:'+c.vis.bg+';color:'+c.vis.fg+';font-size:12px;'+
          'line-height:1.7;cursor:pointer;font-family:inherit;'+c.vis.pos;}
        function optOut(hours){
          var ms=Date.now()+hours*3600000;
          document.cookie=OFF+'='+ms+';path=/;max-age='+Math.floor(hours*3600)+';SameSite=Lax'+
            (location.protocol==='https:'?';Secure':'');
          off();
          if(c.vis.back){mountRestore();}
        }
        function mountRestore(){
          if(document.getElementById('halo-grayscale-restore')){return;}
          var b=document.createElement('button');
          b.id='halo-grayscale-restore';b.textContent=c.vis.restore;
          b.setAttribute('aria-label',c.vis.restore);
          b.onclick=function(){document.cookie=OFF+'=;path=/;max-age=0';location.reload();};
          styleBtn(b);document.body.appendChild(b);
        }
        function mountSwitch(){
          if(document.getElementById('halo-grayscale-toggle')){return;}
          var b=document.createElement('button');
          b.id='halo-grayscale-toggle';b.textContent=c.vis.label;
          b.setAttribute('aria-label',c.vis.label);
          b.onclick=function(){optOut(c.vis.hours);};
          styleBtn(b);document.body.appendChild(b);
        }
        if(c.bypass){
          var re=new RegExp('[?&]'+c.bypass+'=([^&]*)'),m=re.exec(location.search);
          if(m&&m[1]==='off'){optOut(0.5);return;}
        }
        if(c.paths&&c.paths.length){
          for(var i=0;i<c.paths.length;i++){
            try{if(new RegExp(c.paths[i]).test(location.pathname)){off();return;}}catch(e){}
          }
        }
        if(c.keep&&c.keep.length){
          var mount=function(el){try{
            var b=el.getBoundingClientRect();
            if(!b.width||!b.height){return;}
            var n=el.cloneNode(true);
            if(n.removeAttribute){n.removeAttribute('id');}
            var s=n.style;
            s.position='fixed';s.left='0';s.top='0';s.margin='0';s.zIndex='2147483002';
            s.pointerEvents='none';s.width=b.width+'px';s.height=b.height+'px';
            var upd=function(){var r=el.getBoundingClientRect();
              s.transform='translate('+r.left+'px,'+r.top+'px)';
              s.width=r.width+'px';s.height=r.height+'px';
              s.display=(r.bottom<0||r.top>window.innerHeight)?'none':'block';};
            upd();
            document.body.appendChild(n);
            el.style.visibility='hidden';
            document.addEventListener('scroll',upd,true);
            window.addEventListener('resize',upd);
          }catch(e){}};
          var run=function(){
            for(var i=0;i<c.keep.length;i++){
              var list=null;
              try{list=document.querySelectorAll(c.keep[i]);}catch(e){continue;}
              for(var j=0;j<list.length&&j<12;j++){mount(list[j]);}
            }
          };
          if(document.body){run();}else{document.addEventListener('DOMContentLoaded',run);}
        }
        var boot=function(){
          if(c.badge&&!cookie('halo_grayscale_badge')){
            try{
              var d=document.createElement('div');
              d.id='halo-grayscale-badge';
              var s=document.createElement('span');s.textContent=c.badge.text;d.appendChild(s);
              if(c.badge.close){
                var x=document.createElement('button');x.type='button';x.className='hg-badge-close';
                x.setAttribute('aria-label','\\u5173\\u95ed');x.textContent='\\u00d7';
                x.onclick=function(){if(d.parentNode){d.parentNode.removeChild(d);}
                  document.cookie='halo_grayscale_badge=1;path=/;max-age=604800';};
                d.appendChild(x);
              }
              document.body.appendChild(d);
            }catch(e){}
          }
          if(c.vis){mountSwitch();}
        };
        if(document.body){boot();}else{document.addEventListener('DOMContentLoaded',boot);}
        }catch(e){}})();
        """;

    private static final String RESTORE_TEMPLATE = """
        (function(){try{
        var c=__CONFIG__,OFF='halo_grayscale_off';
        var del=function(){document.cookie=OFF+'=;path=/;max-age=0';};
        if(c.bypass){
          var m=new RegExp('[?&]'+c.bypass+'=([^&]*)').exec(location.search);
          if(m&&m[1]==='on'){del();location.reload();return;}
        }
        var add=function(){try{
          if(document.getElementById('halo-grayscale-restore')){return;}
          var b=document.createElement('button');
          b.id='halo-grayscale-restore';b.type='button';b.textContent=c.label;
          b.setAttribute('aria-label',c.label);
          b.style.cssText='position:fixed;z-index:2147483600;display:inline-flex;align-items:center;'+
            'gap:4px;padding:4px 10px;border:0;border-radius:999px;background:'+c.bg+';'+
            'color:'+c.fg+';font-size:12px;line-height:1.7;cursor:pointer;font-family:inherit;'+
            'opacity:.72;'+c.pos;
          b.onmouseenter=function(){b.style.opacity='1';};
          b.onmouseleave=function(){b.style.opacity='.72';};
          b.onclick=function(){del();location.reload();};
          document.body.appendChild(b);
        }catch(e){}};
        if(document.body){add();}else{document.addEventListener('DOMContentLoaded',add);}
        }catch(e){}})();
        """;
}
