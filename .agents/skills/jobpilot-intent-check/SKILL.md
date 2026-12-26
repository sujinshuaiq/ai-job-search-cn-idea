---
name: jobpilot-intent-check
description: 验证职航本地搜索意图解析的关键词、城市、数量上限和缺词错误。适用于修改 BossSearchIntentService 或排查 /api/browser/boss/intent 的 LOCAL_RULES 结果。
---

# 本地意图回归

在仓库根目录核对 `AGENTS.md` 和 `docs/API.md`。只使用合成输入，避免在报告中保存请求正文和运行日志。

1. 用 `mvn "-Dtest=BossSearchIntentServiceTest" test` 复现边界问题。带量词的数字应完整移除，技术版本号应保留。只有城市与数量时核对错误码。
2. 按根目录要求跑全量测试和打包，逐条检查退出码。打包失败时停止，防止使用旧 JAR 验收。
3. 在 PowerShell 7 中运行 `& ./.agents/skills/jobpilot-intent-check/scripts/smoke.ps1`。脚本只访问本次启动的回环端口，使用内存 H2，关闭在线采集与浏览器。
4. 在 `docs/VERIFICATION.md` 记录基线、失败复现、修复后通过数与跳过数、JAR 实测和未验证项。区分模拟模型、真实本地 HTTP 与外部服务。
