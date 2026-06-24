# SenseAR Effects 特效引擎 Flutter SDK 集成 Demo

本项目是 **商汤科技** 提供的
[**特效引擎 SDK**](https://sensear.softsugar.com/) Flutter 集成演示工程，旨在帮助开发者快速了解如何在 Flutter 项目中集成与使用 SenseAR Effects SDK。

您可以通过运行本 Demo，直观体验 SDK 提供的人脸特效、贴纸、美颜、美妆、滤镜、风格妆等实时视频处理能力。

---

## 功能亮点

- 人脸检测与跟踪
- 基础美颜、微整形等实时美颜能力
- AR 贴纸/道具实时叠加
- 美妆与风格妆素材加载
- 实时滤镜效果
- Flutter 相机预览与原生帧处理
- iOS / Android 原生 STMobile SDK 插件封装

---

## 工程结构

| 路径 | 说明 |
| --- | --- |
| `sense_me_effects_flutter/` | Flutter Demo 主工程。 |
| `st_mobile_flutter_plugin/` | STMobile 原生能力 Flutter 插件。 |
| `st_mobile_flutter_plugin/example/` | 插件示例工程。 |

---

## 环境要求

- Flutter 3.x
- Dart 3.x
- iOS：Xcode、CocoaPods、真机设备
- Android：Android Studio、Android SDK、Android NDK、真机设备

> 部分能力依赖相机、原生 SDK 授权和真机硬件环境，建议使用真实设备运行 Demo。

---

## 运行 Demo

1. clone 工程到本地：

```bash
git clone git@github.com:SoftSugar-Inc/effects_flutter.git
cd effects_flutter
```

2. 将从商汤商务渠道获取的 license 文件放入工程：

```text
sense_me_effects_flutter/sources/license/SENSEME.lic
st_mobile_flutter_plugin/ios/Assets/license.lic
```

如果需要运行插件 example，也请放置：

```text
st_mobile_flutter_plugin/example/assets/SENSEME.lic
```

3. 将工程的 Bundle Identifier / Android applicationId 修改为与 license 绑定的标识一致。

4. 安装 Flutter 依赖：

```bash
cd sense_me_effects_flutter
flutter pub get
```

5. iOS 工程安装 CocoaPods 依赖：

```bash
cd ios
pod install
cd ..
```

6. 连接真机运行 Demo：

```bash
flutter run
```

> 请[**提交免费试用申请**](https://sensear.softsugar.com/)，或联系商务获取测试 license。

---

## 编译说明

### iOS

```bash
cd sense_me_effects_flutter
flutter pub get
cd ios
pod install
cd ..
flutter build ios --release --no-codesign
```

当前工程内置的 iOS STMobile 静态库主要用于真机编译和运行；如果本地 SDK 包不包含模拟器架构，请使用 iOS 真机验证。

### Android

```bash
cd sense_me_effects_flutter
flutter pub get
flutter build apk
```

Android STMobile SDK 由插件中的
`st_mobile_flutter_plugin/android/libs/STMobileJNI-v9.9.0-release.aar`
提供，主工程通过本地 Flutter 插件依赖自动集成。

---

## SDK 集成说明

本项目已经完成对 SDK 的 Flutter 插件封装与 Demo 集成，您无需单独引入 SDK 依赖即可运行示例。

如果您需要在自己的 Flutter 项目中接入，可参考如下步骤：

1. 添加 `st_mobile_flutter_plugin` 依赖。
2. 按业务应用的包名或 Bundle Identifier 申请并放置 license 文件。
3. 按需引入模型、贴纸、滤镜、美妆等素材资源。
4. 在应用启动相机前申请相机权限。
5. 在 iOS / Android 真机上验证预览、检测、渲染和素材加载效果。

---

## 反馈

- 如果您在使用过程中遇到问题，欢迎提交
  [**issue**](https://github.com/SoftSugar-Inc/effects_flutter/issues)。
- 我们真诚地感谢您的贡献，欢迎通过 GitHub 的 fork 和 pull request 流程提交代码。
