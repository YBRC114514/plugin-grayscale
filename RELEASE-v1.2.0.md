# 全站黑白（默哀模式）v1.2.0

[![Version](https://img.shields.io/badge/version-1.2.0-blue)](https://github.com/YBRC114514/plugin-grayscale/releases/tag/v1.2.0)
[![Halo](https://img.shields.io/badge/Halo-%3E%3D2.26.0-4C6EF5)](https://halo.run)
[![License](https://img.shields.io/badge/license-GPL--3.0-green)](https://github.com/YBRC114514/plugin-grayscale/blob/main/LICENSE)
[![Downloads](https://img.shields.io/github/downloads/YBRC114514/plugin-grayscale/v1.2.0/total)](https://github.com/YBRC114514/plugin-grayscale/releases/tag/v1.2.0)

为 Halo 站点提供**手动 / 定时 / 公祭日自动**的全站黑白处理。适用于国家公祭日、全国哀悼日、站点纪念日等场景，也可以随时在后台一键开启。

无需改造主题、不改文章内容、不写业务数据 —— 是否变灰完全由「插件设置 + 当前时间」推导；不符合任何规则时，页面**不会注入任何标签**。

---

## 安装

1. 下载下方 `plugin-grayscale-1.2.0.jar`
2. 进入 Halo Console → **插件** → 右上角「安装」→ 上传 JAR
3. 启用插件，按需在「插件设置」中配置

**要求**：Halo `>= 2.26.0`、Java 21+。低于 2.26.0 的版本无法加载侧边栏面板（`ui/` 扩展为该版本起支持），插件会直接拒绝启用。

---

## 本版亮点

- **Console 概览面板**（侧边栏「工具 → 灰度模式」）：一屏看清当前是否生效、由谁触发、Halo 服务器时间与各规则命中情况，并用下拉框直接修改常用设置，不必再翻设置页
- **访客自助关闭**：前台角落「关闭黑白 / 恢复黑白」入口，Cookie 记忆时长可配；服务端读到 Cookie 后**完全不注入样式**，刷新不会闪灰
- **提示条自动淡出**：文案支持 `{name}` 等占位符，并可设置 N 秒后淡出，避免长期占据版面
- **面板自适应**：概览页随窗口宽度在 4 / 2 / 1 列之间重排，窄屏不再出现横向滚动

![Console 概览](https://raw.githubusercontent.com/YBRC114514/plugin-grayscale/main/screenshots/console-dashboard.png)

---

## 功能

| 能力 | 说明 |
|---|---|
| 手动开关 | Console 一键开启 / 关闭，可设置「自动关闭时间」，避免忘记关闭 |
| 定时时间段 | 任意多条，精确到分钟；支持按年重复与跨年区间（如 `12-31 22:00 → 01-01 02:00`） |
| 公祭日 / 纪念日 | 内置 6 个固定纪念日可勾选；支持自定义「月-日 + 可选时刻区间」 |
| 排除页面 | 按路径规则排除整页（`*` 单层、`**` 多层），如关于页、友人帐、留言板；命中后**服务端直接不注入** |
| 保留彩色元素 | 按 CSS 选择器让 Logo、头像、配图保持原色，提供「标准 / 精确」两种实现 |
| 临时关闭 | 任意页面加 `?grayscale=off`，仅当前浏览器生效；`?grayscale=on` 立即恢复 |
| 页面提示条 | 文案支持 `{name}` `{type}` `{date}` `{time}` `{strength}` 占位符，可设自动淡出秒数 |
| 访客自助关闭 | 前台角落入口，Cookie 记忆时长可配，刷新不闪灰 |
| Console 概览页 | 状态、触发原因、生效规则、**Halo 服务器时间**，下拉框直接改设置 |
| 灰度强度 | 10% – 100% 可调 |

**生效优先级**：总开关关闭 → 全部停止；否则按 手动 → 定时 → 公祭日 依次判断。

生效时页面源码出现 `<style id="halo-grayscale-style" data-halo-grayscale="memorial:南京大屠杀死难者国家公祭日">`，属性值即触发来源（`manual` / `schedule` / `memorial`）。

---

## 渲染方式

- **自动（默认）**：`html::after` 叠加 `position: fixed` + `backdrop-filter: grayscale()` 的覆盖层，主题的悬浮导航、回到顶部等固定定位元素不会失效；浏览器不支持 `backdrop-filter` 时自动降级为 `html { filter: grayscale() }`
- **保留彩色元素**：标准模式用 `filter` 反算，精确模式仅对命中元素恢复原色（更贴近设计稿，代价是对 `position: fixed` 元素有影响，故默认关闭）

![黑白效果](https://raw.githubusercontent.com/YBRC114514/plugin-grayscale/main/screenshots/badge-and-toggle.png)

---

## 修复

- 概览页写入返回 **403**：补上 `X-XSRF-TOKEN` 请求头
- 写入后读回旧配置：改为按刚写入的内存副本返回，规避扩展存储的最终一致性
- `kind: RoleTemplate` 在 Halo 2.27 不存在导致插件**启动失败**：改用 `kind: Role` + 角色模板聚合标签
- 侧边栏面板固定 `max-width` 导致窄屏溢出：改为百分比宽度 + 显式断点 + `clamp()` 字号

---

## 兼容性

| 项目 | 要求 |
|---|---|
| Halo | `>= 2.26.0`（已在 2.26.0 与 2.27.2 完成安装、启用、配置、注入、面板、停用/启用验证） |
| Java | 21+ |
| 主题 | 需调用 Halo 标准 head 扩展点（官方主题与绝大多数第三方主题均支持） |
| 数据库 | 无额外要求，不建表 |

---

## 制品

| 文件 | 大小 | SHA-256 |
|---|---|---|
| `plugin-grayscale-1.2.0.jar` | 91,006 字节 | `941454c85484cc5bac5c519e47ac1c19c10790a35bd04d7b2c24642fe1d4a59e` |

校验：

```bash
sha256sum plugin-grayscale-1.2.0.jar
# 941454c85484cc5bac5c519e47ac1c19c10790a35bd04d7b2c24642fe1d4a59e
```

---

## 已知限制

- 注入依赖主题调用 Halo 标准 head 扩展点（`TemplateHeadProcessor`）；完全自绘 `<head>` 的主题不会生效
- 「整站滤镜」模式对 `position: fixed` 元素有固有影响，介意请用「自动」
- 「标准」保留彩色受父级层叠上下文限制，「精确」模式需要 JS 且为静态快照
- 灰度只影响视觉呈现，不影响图片原始文件、下载与 SEO 内容
- 访客关闭状态依赖 Cookie，清理浏览器数据后会重新变灰

---

## 反馈

- 问题反馈：[Issues](https://github.com/YBRC114514/plugin-grayscale/issues)
- 更新日志：[README · 更新日志](https://github.com/YBRC114514/plugin-grayscale#更新日志)
- 作者：[拥抱日出](https://blog.ybrc.top)
