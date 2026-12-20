# Beacon Beam Tuner

面向 Minecraft 26.2（Fabric，客户端）的信标光束渲染优化模组。接入 Sodium 的选项界面，提供 4 个档位来管理信标光束的渲染开销。

## 档位说明

| 档位 | id | Sodium 界面名称 | 行为 |
| --- | --- | --- | --- |
| 1 | `vanilla` | 档位 1：原版（不优化） | 完全不改动原版渲染，实心层 + 辉光层、2048 格高、全渲染距离 |
| 2 | `light` | 档位 2：轻微优化削减（动态单面贴图） | 水平距离 ≤ 64 格：整根光柱替换为**一张面向相机的单面贴图**（4 个顶点、1 次提交、仅实心阶段），保留原版 UV 流动动画，高度上限 256 格；> 64 格：不渲染 |
| 3 | `reduced` | 档位 3：大幅优化削减（静态单面贴图） | 与档位 2 相同的单面贴图方案，但动画冻结（贴图不流动，纯静态贴图），高度上限 128 格；> 64 格：不渲染 |
| 4 | `off` | 档位 4：完全关闭光束 | 跳过 `BeaconRenderer.submit`，信标光束完全不提交渲染 |

说明：

- 距离按信标方块中心与相机的**水平（XZ）距离**计算，飞到高空时信标不会被误判为"很远"而剔除。
- 末地折跃门 / 返回传送门光束由 `TheEndGatewayRenderer` 直接调用 `BeaconRenderer.submitBeaconBeam`，本模组只注入 `BeaconRenderer.submit`，不会影响它们。

## 开销对比（相对原版，单根信标 1 个 section）

| 项目 | 原版 | 档位 2 / 3 |
| --- | --- | --- |
| 顶点数（addVertex + setColor/setUv/setOverlay/setLight/setNormal） | 32（实心 4 面 + 辉光 4 面，各 16） | 4（一面）→ **-87.5%**（多 section 信标原版 32×N，减免 93.75% 起） |
| `submitCustomGeometry` 提交次数 | 2 次（solid 阶段 + translucent 阶段） | 1 次（仅 solid 阶段） |
| 半透明辉光通道 / 排序 | 有 | 无 |
| PoseStack push/pop/translate/rotate | 2 层 × 每 section | 1 层，无额外嵌套 |
| 光柱高度（像素填充） | 2048 格 | 档位 2：256 格（-87.5%）；档位 3：128 格（-93.75%） |
| > 64 格信标 | 全画 | 全部剔除（0 开销） |

> 顶点 32→4 是几何下限（一个可见贴图四边形最少 4 个顶点），再叠加"去掉辉光半透明通道 + 去掉第二次提交 + 去掉每 section 的嵌套姿势运算 + 高度缩短 8~16 倍 + 64 格外全剔除"，BeaconRenderer 的实际 CPU/GPU 开销降幅远超 90%。

## 安装

1. 把 `beacon-beam-tuner-1.2.0.jar` 放进游戏实例的 `mods` 目录（如 `...\.minecraft\versions\<实例名>\mods\`）。
2. **重要**：如果同时装了 Sodium Extra 且其在配置里关闭了信标光束（`config/sodium-extra-options.json` 中 `render_settings.beacon_beam: false`），Sodium Extra 会在 `BeaconRenderer.submit` 的 HEAD 直接取消渲染，档位 1–3 将看不到光束（此时想关光束直接选档位 4 即可）。请把该值改为 `true`，或在游戏内 Sodium 视频设置里打开"信标光束"。
3. 重启游戏。启动时若检测到上述冲突，`logs/latest.log` 会输出一条 `[Beacon Beam Tuner] WARN` 提示。
4. 在 Sodium 的视频设置界面中找到 "Beacon Beam Tuner" 选项页，切换 "Beacon Beam Quality" 档位；也可直接改 `config/beacon_beam_tuner.json`（`{"mode": "vanilla" | "light" | "reduced" | "off"}`），缺失或损坏时回退 `vanilla`。

卸载：删除 jar 即可完全回退到原版行为，不会残留副作用。

## 技术实现

- `BeaconRendererMixin`（`@Mixin(BeaconRenderer.class, priority=500)`，单个 `@Inject(method="submit(...)", at=@At("HEAD"), cancellable=true)`）：
  - 调用 `BeaconBeamPolicy.decide(mode, state, camera)`；
  - `skipAll`（档位 4 或 64 格外）→ `ci.cancel()`；
  - `billboard`（档位 2/3 且 64 格内）→ 调用 `BeaconBeamBillboard.submit(...)` 后 `ci.cancel()`，完全绕过原版 `sections` 循环、两次 `submitCustomGeometry`、辉光层与 `addVertex` 矩阵运算；
  - 档位 1（以及状态不完整时的兜底）直接放行原版逻辑。
- `BeaconBeamBillboard`：单面贴图光柱
  - 复用原版 `RenderTypes.beaconBeam(BeaconRenderer.BEAM_LOCATION, false)`、贴图 `textures/entity/beacon/beacon_beam.png`、首段 section 颜色、`0.2f * beamRadiusScale` 半径，以及原版 UV 公式：`vOffset = frac(t*0.2 - floor(t*0.1))`、`v0 = -1 + vOffset`、`v1 = v0 + height * 0.5 / radius`；
  - `PoseStack` 平移 `(0.5, 0, 0.5)` 后绕 Y 轴旋转 `atan2(dx, dz)`，使四边形局部 +Z 指向相机（水平朝向的公告板），宽度 `±radius`，高度 `0..height`，4 个顶点按逆时针写入；
  - 顶点写入与颜色/UV/Overlay/亮度/法线调用完全照搬原版 `BeaconRenderer.addVertex`（`setOverlay(NO_OVERLAY)`、`setLight(0xF000F0)`、`setNormal(pose, 0, 1, 0)`）。
- 配置：`BeaconBeamConfig` 用 Gson 读写 `config/beacon_beam_tuner.json`，供 Mixin 与 Sodium 绑定共享。
- Sodium 集成：`SodiumConfigIntegration` 实现 `sodium:config_api_user`（`ConfigEntryPoint`），注册枚举选项 `beacon_beam_tuner:beacon_beam_mode`、独立选项页与图标（`assets/beacon_beam_tuner/textures/icon.png`）。`setBinding(BeaconBeamConfig::setMode, BeaconBeamConfig::getMode)` 与 Sodium 设置实时双向同步。
- 依赖：`minecraft ~26.2`、`fabricloader >=0.19.5`、`java >=25`、`fabric-api *`（仅用于资源加载 lang/图标）、`sodium >=0.9.0`。26.2 客户端未混淆，mixin 直接使用官方类名，无 refmap；1.2.0 起不再使用 MixinExtras。

## 目录结构

```
beacon-beam-tuner/
├─ version.txt                     版本号单一来源（1.2.0）
├─ CHANGELOG.md                    变更日志
├─ LICENSE                         MIT 许可证
├─ .gitignore / .gitattributes     仓库忽略规则与行尾约定
├─ build.ps1                       离线构建脚本（pwsh 7 + JDK 25，不依赖 Gradle/网络）
├─ src/main/java/com/fhdh1/beaconbeam/
│  ├─ BeaconBeamMode.java          档位枚举
│  ├─ BeaconBeamPolicy.java        纯决策逻辑（距离 -> 跳过 / 单面贴图 / 原版）
│  ├─ BeaconBeamBillboard.java     单面贴图光柱提交（4 顶点、1 次提交）
│  ├─ BeaconBeamConfig.java        配置读写与日志
│  ├─ BeaconBeamTunerClient.java   客户端入口（启动加载 + 冲突告警）
│  ├─ client/SodiumConfigIntegration.java  Sodium 选项页注册
│  └─ mixin/BeaconRendererMixin.java      信标渲染 Mixin
├─ src/main/resources/
│  ├─ fabric.mod.json
│  ├─ beacon_beam_tuner.client.mixins.json
│  └─ assets/beacon_beam_tuner/{lang/{en_us,zh_cn}.json,textures/icon.png}
└─ test/GeometryTest.java          离线几何/决策测试（33 条断言，不依赖本地路径）
```

## 构建

```powershell
pwsh -NoProfile -File .\build.ps1
```

默认读取 `D:\GEMS\PCL2\.minecraft\versions\樱花小镇\` 下的版本 JSON 与 mods 目录，可用 `-McVersionDir`、`-LibrariesDir` 覆盖。产物为 `build/libs/beacon-beam-tuner-<version>.jar`。

## 已知限制

- 仅客户端模组；多人服务器下只在本地渲染层面生效。
- 档位 2/3 的光柱是单面公告板：始终面向相机、不再有原版四棱柱的立体厚度与辉光层；多 section 的染色玻璃渐变只取首段 section 的颜色。
- 本模组只优化渲染提交（`BeaconRenderer`），不涉及 LambDynamicLights 等把信标光束登记为动态光源的模组（当前实例 `lambdynlights.toml` 里 `mode = "off"`，无此开销）。
- 阈值（64 格 / 256 格 / 128 格）为内置常量，可按需修改 `BeaconBeamPolicy` 后重新构建。