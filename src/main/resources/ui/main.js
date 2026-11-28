import { definePlugin } from "@halo-dev/ui-shared";
import { defineComponent, h, markRaw, onBeforeUnmount, onMounted, ref } from "vue";

const BASE = "/apis/console.api.grayscale.ybrc114514.halo.run/v1alpha1";
const OVERVIEW_URL = BASE + "/overview";
const SETTINGS_URL = BASE + "/settings";
const STYLE_ID = "halo-grayscale-console-style";

const ICON = markRaw({
  name: "GrayscaleIcon",
  render() {
    return h(
      "svg",
      {
        viewBox: "0 0 24 24",
        width: "1.1em",
        height: "1.1em",
        fill: "none",
        stroke: "currentColor",
        "stroke-width": "1.8",
        "stroke-linecap": "round",
        "stroke-linejoin": "round",
      },
      [
        h("circle", { cx: 12, cy: 12, r: 9 }),
        h("path", { d: "M12 3a9 9 0 0 1 0 18z", fill: "currentColor", stroke: "none" }),
      ]
    );
  },
});

const CSS = `
/* The dashboard always fills whatever width the Console gives it, then reflows by breakpoint. */
.hg-page{width:100%;max-width:100%;min-width:0;margin:0 auto;padding:20px 20px 48px;
  box-sizing:border-box;display:flex;flex-direction:column;gap:16px}
.hg-page *,.hg-page *::before,.hg-page *::after{box-sizing:border-box}
.hg-title{margin:0;font-size:20px;font-weight:600}
.hg-sub{margin:4px 0 0;font-size:13px;opacity:.6}
.hg-card{border:1px solid rgba(127,127,127,.22);border-radius:10px;background:rgba(127,127,127,.05);
  padding:14px 16px;min-width:0}
.hg-label{font-size:12px;opacity:.62;margin-bottom:6px}
.hg-value{font-size:15px;font-weight:600;overflow-wrap:anywhere}
.hg-muted{font-size:12px;opacity:.6;line-height:1.6;overflow-wrap:anywhere}
.hg-grid{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px}
.hg-clock{font-size:clamp(30px,4.2vw,46px);font-weight:600;line-height:1.1;letter-spacing:.02em;
  font-variant-numeric:tabular-nums;white-space:nowrap}
.hg-clock-date{font-size:13px;opacity:.68;margin-top:6px;overflow-wrap:anywhere}
.hg-tag{display:inline-flex;align-items:center;gap:4px;font-size:12px;line-height:1.6;padding:0 8px;border-radius:999px;border:1px solid rgba(127,127,127,.32)}
.hg-on{border-color:rgba(230,162,60,.6);color:#e6a23c}
.hg-off{border-color:rgba(127,127,127,.32);opacity:.75}
.hg-row{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:8px 0;border-top:1px dashed rgba(127,127,127,.2);font-size:13px}
.hg-row:first-of-type{border-top:0;padding-top:0}
.hg-row-main{min-width:0}
.hg-row-name{font-weight:500;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.hg-row-hint{font-size:12px;opacity:.55;margin-top:2px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.hg-cols{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}
.hg-btn{font:inherit;font-size:13px;line-height:1.6;padding:5px 12px;border-radius:6px;cursor:pointer;
  border:1px solid rgba(127,127,127,.34);background:transparent;color:inherit;text-decoration:none;display:inline-flex;align-items:center;gap:6px}
.hg-btn:hover{background:rgba(127,127,127,.12)}
.hg-actions{display:flex;gap:8px;flex-wrap:wrap;align-items:center}
.hg-err{color:#e05252}
.hg-code{font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-size:12px;opacity:.85;overflow-wrap:anywhere}
.hg-field{display:flex;align-items:center;justify-content:space-between;gap:10px;margin-top:10px;font-size:12px;min-width:0}
.hg-field-label{opacity:.62;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.hg-select{flex:0 1 auto;min-width:0;max-width:62%;font:inherit;font-size:12px;line-height:1.6;padding:3px 6px;border-radius:6px;
  border:1px solid rgba(127,127,127,.34);background:transparent;color:inherit;cursor:pointer}
.hg-select:disabled{opacity:.55;cursor:progress}
.hg-dot{display:inline-block;width:12px;height:12px;border-radius:50%;border:1px solid rgba(127,127,127,.5);vertical-align:-2px}
.hg-saved{font-size:12px;color:#4caf7d}

/* Mid width: two stat cards per row, stacked rule columns. */
@media (max-width:1279px){
  .hg-grid{grid-template-columns:repeat(2,minmax(0,1fr))}
}
@media (max-width:899px){
  .hg-cols{grid-template-columns:minmax(0,1fr)}
}
/* Narrow: everything single column, dropdowns get their own row so labels stay readable. */
@media (max-width:719px){
  .hg-page{padding:16px 14px 40px;gap:12px}
  .hg-grid{grid-template-columns:minmax(0,1fr)}
  .hg-card{padding:12px 14px}
  .hg-field{flex-wrap:wrap;align-items:flex-start}
  .hg-field-label{white-space:normal;overflow:visible}
  .hg-select{flex:1 1 100%;max-width:100%}
  .hg-clock{font-size:clamp(28px,9vw,38px)}
}
`;

function ensureStyle() {
  if (document.getElementById(STYLE_ID)) {
    return;
  }
  const style = document.createElement("style");
  style.id = STYLE_ID;
  style.textContent = CSS;
  document.head.appendChild(style);
}

/**
 * Halo guards state changing requests with a cookie-to-header CSRF token, exactly like the
 * console's own axios instance; a bare fetch would be rejected with 403.
 */
function xsrfToken() {
  const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]+)/);
  return match ? decodeURIComponent(match[1]) : "";
}

/**
 * Reads a JSON API and turns the two failure modes people actually hit into readable text:
 * a non JSON body (usually a cached page or a proxy interception) and an error payload.
 */
async function request(url, init) {
  const method = ((init && init.method) || "GET").toUpperCase();
  const options = Object.assign({ credentials: "same-origin" }, init || {});
  options.headers = Object.assign({ Accept: "application/json" }, (init && init.headers) || {});
  if (method !== "GET" && method !== "HEAD") {
    options.headers["X-XSRF-TOKEN"] = xsrfToken();
  }
  const response = await fetch(url, options);
  const raw = await response.text();
  let json = null;
  if (raw) {
    try {
      json = JSON.parse(raw);
    } catch (e) {
      const type = response.headers.get("content-type") || "未知类型";
      throw new Error(
        "接口 " + url + " 返回的不是 JSON（HTTP " + response.status + "，" + type +
        "），通常是浏览器缓存了旧版页面，请按 Ctrl+F5 强制刷新后再试"
      );
    }
  }
  if (!response.ok) {
    throw new Error((json && (json.message || json.detail)) || "HTTP " + response.status);
  }
  return json;
}

function tag(text, on) {
  return h("span", { class: ["hg-tag", on ? "hg-on" : "hg-off"] }, text);
}

function stat(label, value, hint) {
  return h("div", { class: "hg-card" }, [
    h("div", { class: "hg-label" }, label),
    h("div", { class: "hg-value" }, value == null || value === "" ? "—" : value),
    hint ? h("div", { class: "hg-muted", style: "margin-top:6px" }, hint) : null,
  ]);
}

function ruleRow(name, hint, active) {
  return h("div", { class: "hg-row" }, [
    h("div", { class: "hg-row-main" }, [
      h("div", { class: "hg-row-name" }, name || "（未命名）"),
      h("div", { class: "hg-row-hint" }, hint || ""),
    ]),
    tag(active ? "生效中" : "未生效", active),
  ]);
}

function ruleCard(title, rows, emptyText) {
  return h("div", { class: "hg-card" }, [
    h("div", { class: "hg-label" }, title),
    rows.length ? h("div", {}, rows) : h("div", { class: "hg-muted" }, emptyText),
  ]);
}

/** A settings form field rendered as a native dropdown, so it matches the plugin settings. */
function field(label, value, options, onPick, disabled) {
  return h("label", { class: "hg-field" }, [
    h("span", { class: "hg-field-label" }, label),
    h(
      "select",
      {
        class: "hg-select",
        disabled: Boolean(disabled),
        onChange: (event) => onPick(event.target.value),
      },
      options.map((option) =>
        h(
          "option",
          { value: option.value, selected: String(option.value) === String(value) },
          option.label
        )
      )
    ),
  ]);
}

function optionsWith(current, options, labelOf) {
  if (current == null || current === "") {
    return options;
  }
  if (options.some((option) => String(option.value) === String(current))) {
    return options;
  }
  // Keep a value that is not in the preset list selectable, but label it like the others.
  return [{ value: current, label: labelOf ? labelOf(current) : String(current) }].concat(options);
}

const ON_OFF = [
  { value: "true", label: "开启" },
  { value: "false", label: "关闭" },
];

const MANUAL = [
  { value: "false", label: "跟随规则" },
  { value: "true", label: "强制开启" },
];

const RENDER_MODES = [
  { value: "auto", label: "自动（推荐）" },
  { value: "layer", label: "覆盖层" },
  { value: "filter", label: "整站滤镜" },
];

const STRENGTHS = [100, 95, 90, 85, 80, 75, 70, 65, 60, 50, 40, 30, 20, 10].map((value) => ({
  value: String(value),
  label: value + "%",
}));

const BADGE_POSITIONS = [
  { value: "bottom-right", label: "右下角" },
  { value: "bottom-left", label: "左下角" },
  { value: "top-right", label: "右上角" },
  { value: "top-left", label: "左上角" },
  { value: "bottom", label: "底部居中" },
];

const HIDE_SECONDS = [0, 3, 5, 8, 10, 15, 30, 60].map((value) => ({
  value: String(value),
  label: value === 0 ? "不自动淡出" : value + " 秒",
}));

const VISITOR_POSITIONS = [  { value: "bottom-left", label: "左下角" },
  { value: "bottom-right", label: "右下角" },
  { value: "top-left", label: "左上角" },
  { value: "top-right", label: "右上角" },
];

const VISITOR_HOURS = [1, 2, 4, 8, 12, 24, 48, 72, 168, 336, 720].map((value) => ({
  value: String(value),
  label: value >= 24 ? value / 24 + " 天" : value + " 小时",
}));

const KEEP_MODES = [
  { value: "css", label: "标准（纯 CSS）" },
  { value: "precise", label: "精确（克隆元素）" },
];

const MODE_TEXT = { auto: "自动（覆盖层 + 降级）", layer: "覆盖层", filter: "整站滤镜" };

const Dashboard = defineComponent({
  name: "GrayscaleDashboard",
  setup() {
    const data = ref(null);
    const error = ref("");
    const loading = ref(true);
    const saving = ref(false);
    const savedTip = ref("");
    const nowMs = ref(0);
    let ticker = null;
    let refresher = null;

    const readClock = () => {
      if (!data.value) {
        return;
      }
      nowMs.value = data.value.serverEpochMillis + (Date.now() - data.value.clientEpoch);
    };

    const apply = (json) => {
      if (!json) {
        return;
      }
      json.clientEpoch = Date.now();
      data.value = json;
      error.value = "";
      readClock();
    };

    const load = async () => {
      loading.value = true;
      try {
        apply(await request(OVERVIEW_URL));
      } catch (e) {
        error.value = (e && e.message) || String(e);
      } finally {
        loading.value = false;
      }
    };

    const save = async (patch) => {
      saving.value = true;
      savedTip.value = "";
      try {
        const json = await request(SETTINGS_URL, {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(patch),
        });
        apply(json);
        savedTip.value = "已保存 " + new Date().toLocaleTimeString("zh-CN", { hour12: false });
      } catch (e) {
        // Keep the message on screen: reloading right away would wipe it out again.
        error.value = (e && e.message) || String(e);
      } finally {
        saving.value = false;
      }
    };

    onMounted(() => {
      load();
      ticker = setInterval(readClock, 1000);
      refresher = setInterval(load, 60000);
    });
    onBeforeUnmount(() => {
      clearInterval(ticker);
      clearInterval(refresher);
    });

    const fmtTime = (ms, zone) => {
      try {
        return new Intl.DateTimeFormat("zh-CN", {
          timeZone: zone,
          hour12: false,
          hour: "2-digit",
          minute: "2-digit",
          second: "2-digit",
        }).format(new Date(ms));
      } catch (e) {
        return new Date(ms).toLocaleTimeString();
      }
    };

    const fmtDate = (ms, zone) => {
      try {
        return new Intl.DateTimeFormat("zh-CN", {
          timeZone: zone,
          year: "numeric",
          month: "long",
          day: "numeric",
          weekday: "long",
        }).format(new Date(ms));
      } catch (e) {
        return new Date(ms).toLocaleDateString();
      }
    };

    return () => {
      ensureStyle();
      const d = data.value;
      const locked = saving.value;

      if (!d) {
        return h("div", { class: "hg-page" }, [
          h("div", { class: "hg-card" }, [
            h("div", { class: "hg-value" }, loading.value ? "正在读取服务器数据…" : "无法读取插件数据"),
            error.value ? h("div", { class: "hg-muted hg-err" }, error.value) : null,
            loading.value
              ? null
              : h("button", { class: "hg-btn", style: "margin-top:10px", onClick: load }, "重试"),
          ]),
        ]);
      }

      const clockMs = nowMs.value || d.serverEpochMillis;
      const drift = d.serverEpochMillis - d.clientEpoch;
      const driftText =
        Math.abs(drift) < 1000
          ? "本机时钟与服务器一致"
          : "本机时间比服务器" + (drift > 0 ? "慢 " : "快 ") + (Math.abs(drift) / 1000).toFixed(1) + " 秒";

      const windows = (d.windows || []).map((w) =>
        ruleRow(w.name || "定时日程", [w.start, w.end].filter(Boolean).join(" → ") + (w.yearly ? "（每年重复）" : ""), w.active)
      );
      const memorials = (d.memorials || []).map((m) =>
        ruleRow(m.name || "纪念日", m.date + (m.preset ? "（内置）" : "（自定义）"), m.active)
      );

      return h("div", { class: "hg-page" }, [
        h("div", {}, [
          h("h1", { class: "hg-title" }, "灰度模式"),
          h("p", { class: "hg-sub" }, "全站黑白（默哀模式）· 状态、规则与 Halo 服务器时间"),
        ]),

        error.value ? h("div", { class: "hg-card hg-err" }, error.value) : null,

        h("div", { class: "hg-grid" }, [
          h("div", { class: "hg-card" }, [
            h("div", { class: "hg-label" }, "当前状态"),
            h("div", { class: "hg-value" }, tag(d.active ? "已开启黑白" : "未开启", d.active)),
            field(
              "总开关",
              String(d.enabled),
              ON_OFF,
              (value) => save({ "general.enabled": value === "true" }),
              locked
            ),
          ]),
          h("div", { class: "hg-card" }, [
            h("div", { class: "hg-label" }, "触发原因"),
            h("div", { class: "hg-value" }, d.reasonType || (d.active ? d.reasonLabel : "无")),
            field(
              "手动开关",
              String(Boolean(d.manual && d.manual.forceOn)),
              MANUAL,
              (value) => save({ "manual.forceOn": value === "true" }),
              locked
            ),
          ]),
          h("div", { class: "hg-card" }, [
            h("div", { class: "hg-label" }, "灰度强度"),
            h("div", { class: "hg-value" }, d.strength + "%"),
            field(
              "强度",
              String(d.strength),
              optionsWith(d.strength, STRENGTHS, (value) => value + "%"),
              (value) => save({ "general.strength": Number(value) }),
              locked
            ),
          ]),
          h("div", { class: "hg-card" }, [
            h("div", { class: "hg-label" }, "渲染方式"),
            h("div", { class: "hg-value" }, MODE_TEXT[d.renderMode] || d.renderMode),
            field(
              "方式",
              d.renderMode,
              RENDER_MODES,
              (value) => save({ "general.renderMode": value }),
              locked
            ),
          ]),
        ]),

        h("div", { class: "hg-card" }, [
          h("div", { class: "hg-label" }, "Halo 服务器时间"),
          h("div", { class: "hg-clock" }, fmtTime(clockMs, d.timezone)),
          h("div", { class: "hg-clock-date" }, fmtDate(clockMs, d.timezone) + " · " + d.timezone + "（" + d.zoneOffset + "）"),
          h("div", { class: "hg-muted", style: "margin-top:8px" }, driftText),
          h("div", { class: "hg-actions", style: "margin-top:12px" }, [
            h("button", { class: "hg-btn", onClick: load }, loading.value ? "同步中…" : "立即同步"),
            savedTip.value ? h("span", { class: "hg-saved" }, savedTip.value) : null,
          ]),
        ]),

        h("div", { class: "hg-cols" }, [
          h("div", { class: "hg-card" }, [
            h("div", { class: "hg-label" }, "页面提示条"),
            h("div", { class: "hg-value" }, d.badgeText || "（当前未注入提示条）"),
            field(
              "显示提示条",
              String(Boolean(d.badge.enabled)),
              ON_OFF,
              (value) => save({ "badge.enabled": value === "true" }),
              locked
            ),
            field(
              "显示位置",
              d.badge.position || "bottom-right",
              optionsWith(d.badge.position, BADGE_POSITIONS),
              (value) => save({ "badge.position": value }),
              locked
            ),
            field(
              "自动淡出",
              String(d.badge.autoHideSeconds == null ? 8 : d.badge.autoHideSeconds),
              optionsWith(d.badge.autoHideSeconds, HIDE_SECONDS, (value) =>
                Number(value) === 0 ? "不自动淡出" : value + " 秒"
              ),
              (value) => save({ "badge.autoHideSeconds": Number(value) }),
              locked
            ),
            h("div", { class: "hg-muted", style: "margin-top:8px" }, "提示文案与占位符请在插件设置中修改。"),
          ]),
          h("div", { class: "hg-card" }, [
            h("div", { class: "hg-label" }, "访客自主关闭"),
            h("div", { class: "hg-value" }, [
              h("span", { class: "hg-dot", style: "background:" + d.visitor.buttonColor }),
              " ",
              d.visitor.enabled ? d.visitor.label || "关闭黑白" : "已关闭",
            ]),
            field(
              "显示入口",
              String(Boolean(d.visitor.enabled)),
              ON_OFF,
              (value) => save({ "visitor.enabled": value === "true" }),
              locked
            ),
            field(
              "位置",
              d.visitor.position || "bottom-left",
              optionsWith(d.visitor.position, VISITOR_POSITIONS),
              (value) => save({ "visitor.position": value }),
              locked
            ),
            field(
              "记忆时长",
              String(d.visitor.hours),
              optionsWith(d.visitor.hours, VISITOR_HOURS, (value) =>
                Number(value) >= 24 ? Number(value) / 24 + " 天" : value + " 小时"
              ),
              (value) => save({ "visitor.hours": Number(value) }),
              locked
            ),
            h("div", { class: "hg-muted", style: "margin-top:8px" }, "按钮颜色与文案请在插件设置中修改。"),
          ]),
        ]),

        h("div", { class: "hg-cols" }, [
          ruleCard("定时时间段", windows, "没有配置定时时间段"),
          ruleCard("公祭日与纪念日", memorials, "没有勾选或添加纪念日"),
        ]),

        h("div", { class: "hg-card" }, [
          h("div", { class: "hg-label" }, "例外设置"),
          h("div", { class: "hg-muted" }, "保持原样的页面"),
          h("div", { class: "hg-code" },
            (d.excludedPaths || []).length ? d.excludedPaths.join("  ·  ") : "（无）"),
          h("div", { class: "hg-muted", style: "margin-top:8px" }, "保持彩色的元素"),
          h("div", { class: "hg-code" },
            (d.keepSelectors || []).length ? d.keepSelectors.join("  ·  ") : "（无）"),
          field(
            "保留彩色方式",
            d.keepMode || "css",
            KEEP_MODES,
            (value) => save({ "exclusion.keepMode": value }),
            locked
          ),
        ]),

        h("div", { class: "hg-card" }, [
          h("div", { class: "hg-label" }, "操作"),
          h("div", { class: "hg-actions" }, [
            h("button", { class: "hg-btn", onClick: load }, "刷新数据"),
            h("a", { class: "hg-btn", href: "/console/plugins/plugin-grayscale", target: "_blank", rel: "noopener" }, "打开插件设置"),
            savedTip.value ? h("span", { class: "hg-saved" }, savedTip.value) : null,
          ]),
          h("div", { class: "hg-muted", style: "margin-top:10px" },
            "上方的下拉框与插件设置里的同一项等价，选择后立即写入配置，约 5 秒内对全站生效；时间段、路径、文案与按钮颜色等文字类配置请在插件设置中修改。数据每 60 秒自动刷新一次。"),
        ]),
      ]);
    };
  },
});

export default definePlugin({
  routes: [
    {
      parentName: "Root",
      route: {
        path: "/grayscale",
        name: "GrayscaleDashboard",
        component: markRaw(Dashboard),
        meta: {
          title: "灰度模式",
          searchable: true,
          permissions: ["*"],
          menu: {
            name: "灰度模式",
            group: "tool",
            icon: ICON,
            priority: 10,
          },
        },
      },
    },
  ],
});
