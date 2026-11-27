import { definePlugin } from "@halo-dev/ui-shared";
import { defineComponent, h, markRaw, onBeforeUnmount, onMounted, ref } from "vue";

const API = "/apis/console.api.grayscale.ybrc114514.halo.run/v1alpha1/overview";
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
.hg-page{max-width:1040px;margin:0 auto;padding:20px 20px 48px;display:flex;flex-direction:column;gap:16px}
.hg-title{margin:0;font-size:20px;font-weight:600}
.hg-sub{margin:4px 0 0;font-size:13px;opacity:.6}
.hg-card{border:1px solid rgba(127,127,127,.22);border-radius:10px;background:rgba(127,127,127,.05);padding:14px 16px}
.hg-label{font-size:12px;opacity:.62;margin-bottom:6px}
.hg-value{font-size:15px;font-weight:600;word-break:break-word}
.hg-muted{font-size:12px;opacity:.6;line-height:1.6}
.hg-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(168px,1fr));gap:12px}
.hg-clock{font-size:40px;font-weight:600;line-height:1.1;letter-spacing:.02em;font-variant-numeric:tabular-nums}
.hg-clock-date{font-size:13px;opacity:.68;margin-top:6px}
.hg-tag{display:inline-flex;align-items:center;gap:4px;font-size:12px;line-height:1.6;padding:0 8px;border-radius:999px;border:1px solid rgba(127,127,127,.32)}
.hg-on{border-color:rgba(230,162,60,.6);color:#e6a23c}
.hg-off{border-color:rgba(127,127,127,.32);opacity:.75}
.hg-row{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:8px 0;border-top:1px dashed rgba(127,127,127,.2);font-size:13px}
.hg-row:first-of-type{border-top:0;padding-top:0}
.hg-row-main{min-width:0}
.hg-row-name{font-weight:500;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.hg-row-hint{font-size:12px;opacity:.55;margin-top:2px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.hg-cols{display:grid;grid-template-columns:repeat(auto-fit,minmax(300px,1fr));gap:12px}
.hg-btn{font:inherit;font-size:13px;line-height:1.6;padding:5px 12px;border-radius:6px;cursor:pointer;
  border:1px solid rgba(127,127,127,.34);background:transparent;color:inherit;text-decoration:none;display:inline-flex;align-items:center;gap:6px}
.hg-btn:hover{background:rgba(127,127,127,.12)}
.hg-actions{display:flex;gap:8px;flex-wrap:wrap}
.hg-err{color:#e05252}
.hg-code{font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-size:12px;opacity:.85;word-break:break-all}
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

const MODE_TEXT = { auto: "自动（覆盖层 + 降级）", layer: "覆盖层", filter: "整站滤镜" };

const Dashboard = defineComponent({
  name: "GrayscaleDashboard",
  setup() {
    const data = ref(null);
    const error = ref("");
    const loading = ref(true);
    const nowMs = ref(0);
    let ticker = null;
    let refresher = null;

    const readClock = () => {
      if (!data.value) {
        return;
      }
      nowMs.value = data.value.serverEpochMillis + (Date.now() - data.value.clientEpoch);
    };

    const load = async () => {
      loading.value = true;
      try {
        const response = await fetch(API, {
          headers: { Accept: "application/json" },
          credentials: "same-origin",
        });
        if (!response.ok) {
          throw new Error("HTTP " + response.status);
        }
        const json = await response.json();
        json.clientEpoch = Date.now();
        data.value = json;
        error.value = "";
        readClock();
      } catch (e) {
        error.value = (e && e.message) || String(e);
      } finally {
        loading.value = false;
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

        h("div", { class: "hg-grid" }, [
          stat("当前状态", tag(d.active ? "已开启黑白" : "未开启", d.active), d.enabled ? "总开关已开启" : "总开关已关闭"),
          stat("触发原因", d.reasonType || (d.active ? d.reasonLabel : "无"), d.reasonLabel || ""),
          stat("灰度强度", d.strength + "%", "越大越接近纯黑白"),
          stat("渲染方式", MODE_TEXT[d.renderMode] || d.renderMode, "保留彩色：" + (d.keepMode === "precise" ? "精确模式" : "标准模式")),
        ]),

        h("div", { class: "hg-card" }, [
          h("div", { class: "hg-label" }, "Halo 服务器时间（不取自浏览器）"),
          h("div", { class: "hg-clock" }, fmtTime(clockMs, d.timezone)),
          h("div", { class: "hg-clock-date" }, fmtDate(clockMs, d.timezone) + " · " + d.timezone + "（" + d.zoneOffset + "）"),
          h("div", { class: "hg-muted", style: "margin-top:8px" }, driftText),
          h("div", { class: "hg-actions", style: "margin-top:12px" }, [
            h("button", { class: "hg-btn", onClick: load }, loading.value ? "同步中…" : "立即同步"),
          ]),
        ]),

        h("div", { class: "hg-card" }, [
          h("div", { class: "hg-label" }, "访客看到的提示文案"),
          h("div", { class: "hg-value" }, d.badgeText || "（当前未注入提示条）"),
          h("div", { class: "hg-muted", style: "margin-top:6px" },
            d.badge.enabled
              ? "提示条已开启 · " + (d.badge.position || "bottom-right")
              : "提示条已关闭，仅记录文案"),
          h("div", { class: "hg-muted", style: "margin-top:2px" },
            "访客关闭入口：" + (d.visitor.enabled ? "已开启（" + (d.visitor.label || "关闭黑白") + "，" + d.visitor.hours + " 小时）" : "已关闭")),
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
        ]),

        h("div", { class: "hg-card" }, [
          h("div", { class: "hg-label" }, "操作"),
          h("div", { class: "hg-actions" }, [
            h("button", { class: "hg-btn", onClick: load }, "刷新数据"),
            h("a", { class: "hg-btn", href: "/console/plugins/plugin-grayscale", target: "_blank", rel: "noopener" }, "打开插件设置"),
          ]),
          h("div", { class: "hg-muted", style: "margin-top:10px" },
            "数据每 60 秒自动刷新一次；服务器时间以返回时刻为基准在本机逐秒推进，用于对照定时规则是否生效。"),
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
