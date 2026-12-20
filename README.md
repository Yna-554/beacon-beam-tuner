# Beacon Beam Tuner

面向 Minecraft **Fabric**（纯客户端）的信标光束渲染优化模组。提供 4 个档位管理信标光束的渲染开销，把每根信标从原版「2 层 × 4 面 = 32 顶点 + 半透明辉光通道」降到「1 张面向相机的单面贴图 = 4 顶点、1 次提交」，或直接关闭光束。

支持版本（首个多版本版本 `v2.0.0`）：

| Minecraft | 配置界面 | 构建产物 |
| --- | --- | --- |
| 26.2 | **Sodium 视频设置 → 信标光束** 选项页（`sodium:config_api_user`） | `beacon-beam-tuner-2.0.0+mc26.2.jar` |
| 1.21.11 | **Sodium 视频设置 → 信标光束** 选项页 | `beacon-beam-tuner-2.0.0+mc1.21.11.jar` |
| 1.20.1 | **Mod Menu** 配置界面（无 Mod Menu 时直接改配置文件） | `beacon-beam-tuner-2.0.0+mc1.20.1.jar` |
| 1.18.2 | **Mod Menu** 配置界面 | `beacon-beam-tuner-2.0.0+mc1.18.2.jar` |
| 1.16.5 | **Mod Menu** 配置界面 | `beacon-beam-tuner-2.0.0+mc1.16.5.jar` |

所有版本共用同一个配置文件 `config/beacon_beam_tuner.json`：

```json
{ "mode": "vanilla" }
```

可选值：`vanilla` / `light` / `reduced` / `off`，缺失或损坏时回退 `vanilla`。

## 档位说明

| 档位 | id | 名称 | 行为 |
| --- | --- | --- | --- |
| 1 | `vanilla` | 原版（不优化） | 完全不改动原版渲染：实心层 + 辉光层、2048 格高、全渲染距离 |
| 2 | `light` | 轻微优化削减（动态单面贴图） | 水平距离 ≤ 64 格：整根光柱替换为**一张面向相机的单面贴图**（4 个顶点、1 次提交、仅实心层），保留原版 UV 流动动画，高度上限 256 格；> 64 格：不渲染 |
| 3 | `reduced` | 大幅优化削减（静态单面贴图） | 与档位 2 相同的单面贴图方案，但动画冻结（贴图不流动，纯静态贴图），高度上限 128 格；> 64 格：不渲染 |
| 4 | `off` | 完全关闭光束 | 跳过信标渲染器，光束完全不提交渲染 |

- 距离按信标方块中心与相机的**水平（XZ）距离**计算，飞到高空时信标不会被误剔除。
- 末地折跃门 / 返回传送门光束不走 `BeaconRenderer` 的信标渲染入口，本模组不会影响它们。

## 开销对比（相对原版，单根信标 1 个 section）

| 项目 | 原版 | 档位 2 / 3 |
| --- | --- | --- |
| 顶点数 | 32（实心 4 面 + 辉光 4 面） | 4（一面）→ **-87.5%**（多 section 信标原版 32×N） |
| 提交次数 | 2 次（solid + translucent 辉光） | 1 次（仅 solid） |
| 半透明辉光通道 / 排序 | 有 | 无 |
| 光柱高度 | 2048 格 | 档位 2：256 格；档位 3：128 格 |
| > 64 格信标 | 全画 | 全部剔除（0 开销） |

## 安装

1. 从 Releases 下载对应 Minecraft 版本的 jar，放进实例 `mods` 目录。
2. 26.2 / 1.21.11 需要安装 [Sodium](https://modrinth.com/mod/sodium)（选项页由 Sodium 配置界面显示）；1.16.5 / 1.18.2 / 1.20.1 不需要 Sodium，配置界面由 [Mod Menu](https://modrinth.com/mod/modmenu) 提供（可选）。
3. 如果同时装了 Sodium Extra 且在配置里关闭了信标光束（`config/sodium-extra-options.json` 中 `render_settings.beacon_beam: false`），Sodium Extra 会先于本模组取消渲染，档位 1–3 将看不到光束；请把它改为 `true` 或直接使用档位 4。启动时若检测到该冲突会在日志输出 `[Beacon Beam Tuner] WARN`。
4. 26.2 / 1.21.11：Sodium 视频设置 → “信标光束” 页切换档位；旧版本：Mod Menu → Beacon Beam Tuner 点击按钮循环切换档位，或直接改配置文件。

卸载：删除 jar 即可完全回退，无残留副作用。

## 仓库结构

```
beacon-beam-tuner/
├─ settings.gradle / build.gradle / gradle.properties   根工程（Gradle 9.8.2，版本号单一来源 mod_version）
├─ common/src/main/                                      跨版本共享源码（Java 8 兼容）
│  ├─ java/com/fhdh1/beaconbeam/{BeaconBeamMode,BeaconBeamPolicy,BeaconBeamConfig,BeaconBeamTunerClient}.java
│  └─ resources/assets/beacon_beam_tuner/{lang,textures}
└─ versions/
   ├─ v26_2/      26.2      Loom `net.fabricmc.fabric-loom`，无混淆，Java 25，Sodium 配置页
   ├─ v1_21_11/   1.21.11   Loom `fabric-loom-remap` + officialMojangMappings，Java 21，Sodium 配置页
   ├─ v1_20_1/    1.20.1    Loom `fabric-loom-remap` + officialMojangMappings，Java 17，Mod Menu 界面
   ├─ v1_18_2/    1.18.2    同上（Java 17），Mod Menu 界面
   └─ v1_16_5/    1.16.5    同上（Java 8 字节码），Mod Menu 界面
```

- 每个版本子工程各自的 `src/main/java/com/fhdh1/beaconbeam/` 只放版本相关的 `BeaconBeamBillboard`（单面贴图提交）、`BeaconRendererMixin`、Sodium 配置页或 Mod Menu 界面。
- 26.2 / 1.21.11：Mixin `@Inject` 到 `BeaconRenderer.submit(BeaconRenderState, PoseStack, SubmitNodeCollector, CameraRenderState)` HEAD（`priority = 500`）。
- 1.16.5 / 1.18.2 / 1.20.1：Mixin `@Inject` 到 `BeaconRenderer.render(BeaconBlockEntity, float, PoseStack, MultiBufferSource, int, int)` HEAD（`priority = 500`）。
- 旧版本的单面贴图复用原版 `RenderType.beaconBeam(BeaconRenderer.BEAM_LOCATION, false)` 与原版 UV 滚动公式；1.16.5/1.18.2 使用 `com.mojang.math`，1.20.1 使用 `com.joml` + `Axis`，与各版本原版源码一致。

## 构建

需要 JDK 25（Gradle 运行 JVM）以及网络访问 Fabric Maven / Modrinth Maven / Mojang。

```powershell
# 构建全部五个版本
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-25.0.3.9-hotspot"
.\gradlew.bat --no-daemon build

# 只构建某一版本
.\gradlew.bat --no-daemon :versions:v1_20_1:build
```

产物位于 `versions/<版本>/build/libs/beacon-beam-tuner-<mod_version>+mc<版本>.jar`。

## 已知限制

- 仅客户端模组；多人服务器下只在本地渲染层面生效。
- 档位 2/3 的光柱是单面公告板：始终面向相机、没有原版四棱柱的立体厚度与辉光层；多 section 的染色玻璃渐变只取首段颜色。
- 旧版本（1.16.5 / 1.18.2 / 1.20.1）的 Sodium 没有配置 API，因此档位控制放在 Mod Menu 界面与配置文件中，不会出现在 Sodium 选项页。
- 阈值（64 格 / 256 格 / 128 格）为 `BeaconBeamPolicy` 内置常量，可按需修改后重新构建。