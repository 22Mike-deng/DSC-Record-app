# 安装包归档

每次发版都把旧包移进 `history/`，保证任何一版都找得回、可校验。安装包随仓库一起提交，同时仍在 GitHub Releases 发布供下载。

## 目录约定

```text
releases/
  latest/     当前版本安装包
  history/    历史版本安装包（发新版时从 latest 移入）
```

## 每次发版的归档流程

1. 修改 `android/app/build.gradle.kts` 的 `versionName` / `versionCode`。
2. 构建：`cd android && ./gradlew assembleRelease`，产物在 `app/build/outputs/apk/release/`。
3. 把 `latest/` 里的上一版移到 `history/`。
4. 把新包复制到 `latest/`，在下方清单登记版本、大小与 SHA-256。
5. 提交代码并打标签 `DSC-Record-app-v<版本号>`，同步更新根目录 README 的版本信息与 `AppChangelog`。

> `app/build/` 会被 `clean` 清空，所以第 4 步不要跳过——归档目录才是长期保存的位置。

## 版本清单

| 版本 | 日期 | 归档文件 | 大小 | SHA-256 |
| --- | --- | --- | --- | --- |
| 1.3.3 | 2026-12-25 | `latest/DSC-Record-app-v1.3.3.apk` | 3.8 MB | `9902ca9a…fe15e1e3` |
| 1.3.2 | 2026-12-24 | `history/DSC-Record-app-v1.3.2.apk` | 2.5 MB | `58c00b26…e530bed9` |
| 1.3.1 | 2026-12-24 | `history/DSC-Record-app-v1.3.1.apk` | 2.5 MB | `4d31e146…b91b0ba9` |
| 1.3.0 | 2026-12-24 | `history/DSC-Record-app-v1.3.0.apk` | 2.5 MB | `bace8e8f…fb0103` |
| 1.2.4 | 2026-12-20 | `history/DSC-Record-app-v1.2.4.apk` | 2.5 MB | `7c09ace7…5cbc2f75d` |
| 1.2.3 | 2026-12-20 | `history/DSC-Record-app-v1.2.3.apk` | 2.5 MB | `531d6233…8edfb8db` |
| 1.2.2 | 2026-12-19 | `history/DSC-Record-app-v1.2.2.apk` | 2.5 MB | `bd38c6db…e8f3d9` |
| 1.2.1 | 2026-12-14 | `history/DSC-Record-app-v1.2.1.apk` | 2.5 MB | `61b3825b…4f81f4ca58` |
| 1.2.0 | 2026-12-14 | `history/DSC-Record-app-v1.2.0.apk` | 2.5 MB | `718ba358…4131f0ce` |
| 1.1.1 | 2026-12-05 | `history/DSC-Record-app-v1.1.1.apk` | 2.4 MB | `07d12046…8af1d9d62` |
| 1.1.0 | 2026-12-03 | `history/DSC-Record-app-v1.1.0.apk` | 2.4 MB | `50c9a158…91909b33` |
| 1.0.27 | 2026-12-03 | `history/DSC-Record-app-v1.0.27.apk` | 2.4 MB | `66d22856…34095bef` |
| 1.0.26 | 2026-12-03 | `history/DSC-Record-app-v1.0.26.apk` | 2.4 MB | `8ebc3d5f…b12f500` |
| 1.0.25 | 2026-12-03 | `history/DSC-Record-app-v1.0.25.apk` | 2.4 MB | `5517e57a…b02b83f` |
| 1.0.24 | 2026-12-02 | `history/DSC-Record-app-v1.0.24.apk` | 2.4 MB | `96c159d5…ff0c91c` |
| 1.0.18 | 2026-12-02 | `history/DSC-Record-app-v1.0.18.apk` | 2.3 MB | `1f2f2b54…` |
| 1.0.17 | 2026-12-02 | `history/DSC-Record-app-v1.0.17.apk` | 2.3 MB | `0158b947…` |
| 1.0.16 | 2026-12-02 | `history/DSC-Record-app-v1.0.16.apk` | 2.3 MB | `baff3ecf…` |
| 1.0.15 | 2026-12-02 | `history/DSC-Record-app-v1.0.15.apk` | 2.3 MB | `439bc717…` |
| 1.0.14 | 2026-12-02 | `history/DSC-Record-app-v1.0.14.apk` | 2.3 MB | `a0e1ea5a…` |
| 1.0.13 | 2026-12-02 | `history/DSC-Record-app-v1.0.13.apk` | 2.3 MB | `65ca9dcc…` |
| 1.0.11 | 2026-12-01 | `history/DSC-Record-app-v1.0.11.apk` | 2.3 MB | `51247469…` |
| 1.0.10 | 2026-11-30 | `history/DSC-Record-app-v1.0.10.apk` | 2.2 MB | `61d8243c…` |
| 1.0.9 | 2026-11-30 | `history/DSC-Record-app-v1.0.9.apk` | 2.2 MB | `3b4e90de…` |
| 1.0.8 | 2026-11-30 | `history/DSC-Record-app-v1.0.8.apk` | 2.2 MB | `25bda622…` |
| 1.0.7 | 2026-11-29 | `history/DSC-Record-app-v1.0.7.apk` | 2.2 MB | `afb821d4…de328e1a` |
| 1.0.6 | 2026-11-29 | `history/DSC-Record-app-v1.0.6.apk` | 2.2 MB | `a2327d1c…` |
| 1.0.5 | 2026-11-29 | `history/DSC-Record-app-v1.0.5.apk` | 2.2 MB | `6c8d024e…c4e310a0aa` |
| 1.0.4 | 2026-11-29 | `history/DSC-Record-app-v1.0.4.apk` | 2.2 MB | `3c27764a…2780ecc0` |
| 1.0.3 | 2026-11-29 | `history/DSC-Record-app-v1.0.3.apk` | 2.2 MB | `26c7caed…ae7770f0` |
| 1.0.2 | 2026-11-29 | 未留档 | — | — |
| 1.0.1 | 2026-11-29 | 未留档 | — | — |
| 1.0.0 | 2026-11-29 | 仅 GitHub Releases | 1.8 MB | — |

未留档说明：1.0.1 与 1.0.2 的构建产物在调试期间被 `clean` 清除，当时没有归档目录，无法补回。1.0.0 的安装包可在 GitHub Releases 页面下载。从 1.0.3 起按上述流程执行。
