# RDSprint — rd-132211 疾跑

> 本文件是该仓库的说明文档：正文在这里，README.md 只留指向这里的入口。

## 这是什么

给 **Minecraft rd-132211**（Fabric / Ornithe 加载器 0.17.3）加疾跑。原版这个版本没有疾跑，`Player.tick()`
每 tick 直接读键盘、算好 `moveRelative(xInput, zInput, speed)` 的加速度（地面 `0.02F`，空中 `0.005F`），
所以模组只要把这个加速度按倍数放大就是在「疾跑」。

起跑方式两种，可分别开关：

| 方式 | 默认 | 开关 |
|---|---|---|
| 按住疾跑键 | 左 Ctrl / 右 Ctrl | `config/rdsprint.json` 的 `sprint-keys`，给空数组即关闭 |
| 双击前进键 | 开 | `double-tap-forward` |

## 配置

首次启动会生成 `config/rdsprint.json`（相对游戏目录）：

```json
{
  "sprint-keys": [29, 157],
  "double-tap-forward": true,
  "double-tap-window-ms": 300,
  "speed-multiplier": 1.3
}
```

- `sprint-keys`：LWJGL 2 键码数组。`29` = 左 Ctrl，`157` = 右 Ctrl。设成 `[]` 就只剩双击。
  也兼容单值写法 `"sprint-keys": 29` / `"sprint-key": 29`，`-1` 表示关闭。
- `double-tap-forward`：`false` 关闭双击起跑。
- `double-tap-window-ms`：两次「按下前进键」的最大间隔，50–2000。
- `speed-multiplier`：疾跑加速度倍数，1.0–10.0。默认 `1.3`，和现代版本疾跑一致
  （本版本 60 tick/s，走路约 4.4 格/秒，疾跑约 5.7 格/秒）。

常用键码：`17` W、`200` 上箭头、`29` 左 Ctrl、`157` 右 Ctrl、`42` 左 Shift、`56` 左 Alt、`58` CapsLock。
完整表见 LWJGL 2 `org.lwjgl.input.Keyboard`。

## 实现

- `PlayerMixin`
  - `@Inject(method="tick", at=@At("HEAD"))`：每 tick 更新疾跑状态（读 W/上箭头、疾跑键、判双击、看 `onGround`）。
  - `@ModifyArg(method="tick", at=INVOKE moveRelative(FFF)V, index=2)`：把第三个参数（加速度）乘倍数。
- `SprintController`：纯状态机，不依赖游戏类，可脱离游戏跑测试。
- 双击判定按「两次按下的间隔 ≤ 窗口」，长按之后再点一下不算；松开前进键立即停止；空中不能起跑，滞空可保持。

刻意**不**改 `Player.moveRelative` 内部：本版本常用的 MovementHacks 是在 `moveRelative` 的 HEAD 上
`@ModifyVariable` 改同一个参数，改那里会和它撞车；本模组改的是 `tick` 里那次调用的实参。

## 与 MovementHacks 的关系

`MovementHacks-1.0.1` 自带的疾跑是 **CapsLock 切换式**（`mh-config.json` 里 `sprint-key: 58`、
`sprint-multi: 2.85`），和本模组的「按住 / 双击」不是一回事。两者同时开启时速度会**叠加**
（1.3 × 2.85）。要么别按 CapsLock，要么把 `mh-config.json` 的 `sprint-key` 改成 `-1`。

## 构建

工程沿用参考工程 [yiyuyan/ModernMouseKey](https://github.com/yiyuyan/ModernMouseKey) 的写法：
Gradle 9.5.1 wrapper + `net.fabricmc.fabric-loom-remap 1.17.19` + `ploceus 1.17.7`（feather build 26），
`minecraft_version = a1.0.1_01` 只是这套 Ornithe 模板的占位版本；真正参与编译的 rd-132211 类来自
`libs/rd-132211-launcher.jar`（这个版本的类**没有混淆**，包名就是 `com.mojang.rubydung.*`）。

两条构建路径：

```powershell
# 路径 A：免 Gradle（本机已验证）
.\build.ps1
# 产物 build\libs\RDSprint-1.0.0.jar

# 路径 B：Gradle（与参考工程一致，本机因代理证书问题没能跑通，未验证）
$env:JAVA_HOME = 'C:\Program Files\Java\zulu-21'   # Gradle 9 需要 17+
.\gradlew.bat build
```

`build.ps1` 用 JDK 8 的 `javac -source 8 -target 8` 直接编译，再从
`D:\PCL\.minecraft\libraries` 找依赖 jar（`-Libraries` 可改），不需要联网、不需要 Gradle。
它替换 `fabric.mod.json` 的占位符，逻辑与 `processResources` 一致。

若 `gradlew` 报 `PKIX path building failed`（公司代理/证书），可以改用本机已缓存的 Gradle：
`~\.gradle\wrapper\dists\gradle-9.6.1-bin\*\gradle-9.6.1\bin\gradle.bat build`，
或加 `-Djavax.net.ssl.trustStoreType=WINDOWS-ROOT`。本机实测：wrapper 下载 9.5.1 与本项目依赖解析
都会卡在证书上，最后改用 `build.ps1`。

装到实例：把 `build\libs\RDSprint-<version>.jar` 放进 `<实例>\mods\`，重启游戏。

## 验证记录

详见 [verify-log.txt](verify-log.txt)，要点：

- **注入**：真实实例（16 个 mod，去掉主菜单 mod）里日志出现 `[RDSprint] Player.tick hook active`，
  无 `Mixin apply ... failed`；说明 `@Inject(tick, HEAD)` 与 `@ModifyArg(moveRelative, index=2)` 都解析成功。
- **数值**：用调试构建强制前进输入后对比（仅验证用，不在发布 jar 里）：
  走路每 tick 速度 `0.05352941`、加速度 `0.02`；疾跑 `0.06958824`、加速度 `0.026` —— 正好 1.3 倍。
- **状态机**：`SprintControllerTest` 13 项断言全过（按住键、双击、慢双击、空中起跑/保持、松键停止、关双击、倍率）。

没有验证到的：真实按键下的手感（需要人按键，无法自动化），以及 Gradle 路径的构建产物。

## 版本与产物

- 版本号唯一真源：`gradle.properties` 的 `version`，严格 SemVer。
- 产物名由 `archives_base_name`（`RDSprint`）决定，形如 `RDSprint-1.0.0.jar`。
- `mod_id` 只做注册名（`rdsprint`），不参与产物命名。

## 许可

CC0-1.0，与参考工程一致。
