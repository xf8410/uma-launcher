# uma-launcher

赛马娘登录器 · Android 原生 App（无 WebView）。

## 它做什么

- 管理账号（包名 ↔ 昵称），一键拉起游戏
- 轮询游戏内插件 `127.0.0.1:18765/status`，把登录门控状态（Boot / Waiting / Ready / Stale）显示出来
- 面板：状态 / 资源 / 加速 / 回放 / 日志

## 它不做什么

- 不伪造认证、不接管官方登录流程
- 不自动执行日常、不改结算、不动全局时钟
- 不存任何凭据（账号只记包名和昵称）

## 构建

推 `main` 后 GitHub Actions 自动出包，产物发到 Release。

本地构建：需 JDK 17 + Android SDK 34，`gradle assembleDebug`。

## 结构

```
app/src/main/java/com/xf8410/umalauncher/MainActivity.java   全部 UI 与轮询（单文件，无第三方依赖）
app/src/main/AndroidManifest.xml                              INTERNET + cleartext + queries
.github/workflows/build.yml                                   CI 出包
```
