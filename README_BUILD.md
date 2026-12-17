# 操作系统期末刷题 App（Android APK）构建说明

本项目基于开源项目 [`qyn1126/LearnHelper`](https://github.com/qyn1126/LearnHelper) 二次开发，已内置《操作系统》期末复习题库与历年真题（`app/src/main/assets/questions.json`）。

## 1. 内置题库统计（共 653 题）

已通过 `scripts/extract_os_questions.py` 从 `E:\note\期末复习\操作系统` 中 **7 份可提取文本** 的文件解析并校验：

| 来源分类 (`year`) | 题型 (`type`) | 题数 | 说明 |
| --- | --- | ---: | --- |
| 章节题库 | 单选 / 判断 / 填空 | 348 | `操作系统题库.pdf`（164 单选 + 131 判断 + 53 填空，含答案与解析） |
| 复习题 | 单选 / 多选 / 填空 | 150 | `操作系统-复习题及参考答案.pdf`（95 单选 + 3 多选 + 52 填空，含答案） |
| 2025 | 单选 / 判断 / 简答计算 | 37 | `2025年_操作系统.pdf`（20 单选 + 10 判断 + 7 简答/综合/分析，干净试卷） |
| 2023 | 单选 / 判断 / 简答计算 | 37 | `23操作系统.docx`（20 单选 + 10 判断 + 7 简答/综合） |
| 2020 | 单选 / 判断 / 简答计算 | 54 | `2020操作系统.docx` + `17级 2020操作系统补考.docx`（35 单选 + 10 判断 + 9 简答/设计/分析） |
| 2018 | 单选 / 填空 / 简答计算 | 27 | `2018操作系统.docx`（15 单选 + 5 填空 + 7 简答/应用） |

> **关于纯图片扫描版 PDF 的说明**：
> 目录下的 `2022操作系统.pdf`、`操作系统2023.pdf`、`23操作系统补考.pdf` 属于纯扫描图片 PDF（无有效文字层或仅含极少量 OCR 乱码），为避免将乱码写入题库影响复习，脚本已跳过这 3 份文件（其中 2023 年期末 A 卷内容已由 `23操作系统.docx` 完整覆盖）。后续如需补入，可先用 OCR/多模态整理成标准文本后追加到 `app/src/main/assets/questions.json` 重新打包即可。

## 2. 生成 APK 安装包

由于本机当前安装的是 JDK 25 且未配置 Android SDK，推荐使用以下任一方式直接生成 APK：

### 方式一：GitHub Actions 云端免费打包（无需安装 Android Studio）
1. 将本仓库目录推送到你的 GitHub 仓库（`.github/workflows/build-apk.yml` 已配置好）。
2. 在 GitHub 仓库页面进入 **Actions** -> **Build Operating Systems Quiz APK**（支持自动触发或手动点击 **Run workflow**）。
3. 构建完成后，在页面底部的 **Artifacts** 中下载 `os-quiz-debug-apk`，解压即可得到 `app-debug.apk` 安装到安卓手机。

### 方式二：使用 Android Studio 本地打包
1. 用 Android Studio 打开项目目录 `C:\Users\quan\.gemini\antigravity\scratch\os-quiz-apk`（确保 Gradle JDK 设为 **JDK 17**，已安装 Android SDK）。
2. 等待 Gradle Sync 完成。
3. 点击菜单 **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** 即可生成 APK。
