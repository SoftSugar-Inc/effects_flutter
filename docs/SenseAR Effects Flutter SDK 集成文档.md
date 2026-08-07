# SenseAR Effects Flutter SDK 集成文档

> 适用范围：将 SenseAR Effects Flutter SDK 集成到 Flutter 应用的 Android/iOS 项目。

## 1. 集成目标

在 Flutter 应用中接入 SenseAR Effects 原生能力：

接入结构为：

```text
Flutter 页面
  -> STMobileFlutterPlugin
  -> Effects SDK
  -> Flutter Texture
```

## 2. 环境要求

- Flutter 3.x，Dart `>=3.0.0 <4.0.0`。
- Android Studio、Android SDK、NDK；宿主工程建议使用 JDK 17，插件模块按 Java 11 编译。
- Android 构建基线：compileSdk 36、NDK `27.1.12297006`；ABI 至少包含 `armeabi-v7a` 或 `arm64-v8a`，并使用 Android 真机验证。
- Xcode、CocoaPods 和 iOS 真机。
- 与应用包名或 Bundle Identifier 匹配的 Effects license。
- 相机权限；如果业务使用录音或保存图片，还需要麦克风和相册权限。

## 3. 添加 Flutter 依赖

### 3.1 本地 SDK 包依赖

如果 SDK 以本地 Flutter 插件目录交付，可以使用路径依赖：

```yaml
dependencies:
  flutter:
    sdk: flutter

  st_mobile_flutter_plugin:
    path: ../st_mobile_flutter_plugin/
```

### 3.2 发布包依赖

如果 SDK 交付方提供了 pub、Git 或私有制品地址，再使用版本依赖：

```yaml
st_mobile_flutter_plugin: ^x.y.z
```

安装依赖：

```bash
flutter pub get
```

## 4. License 和资源准备

### 4.1 License

示例使用以下 asset 路径：

```dart
await sdk.initialiseWrapper(
  'sources/license/SENSEME.lic',
  enableNativeCamera,
);
```

因此，应用必须在 `pubspec.yaml` 中声明 license 所在目录：

```yaml
flutter:
  assets:
    - sources/license/
```

license 必须与应用的 Android `applicationId` 或 iOS Bundle Identifier 匹配。常见错误包括：

- license 绑定的包名与实际安装包不同。
- license 过期或没有申请对应能力。
- 只把文件放在磁盘上，但没有在 `pubspec.yaml` 中声明为 asset。
- 修改包名后没有重新申请 license。

### 4.2 模型

模型也必须声明为 Flutter asset，例如：

```yaml
flutter:
  assets:
    - sources/models/
    - sources/animalModels/
```

初始化完成后，再加载需要的模型：

```dart
final sdk = STMobileFlutterPlugin();

await sdk.addSubModel('sources/models/M_SenseME_Head_p_1.3.0.1.model');
await sdk.addAnimalSubModel(
  'sources/animalModels/M_SenseME_CatFace_p_3.2.0.1.model',
);
```

调用顺序要求：`initialiseWrapper` 必须先于 `addSubModel` 和 `addAnimalSubModel`。

### 4.3 贴纸和效果素材

素材文件必须声明为 Flutter asset，目录以 SDK 交付包为准。例如：

```yaml
flutter:
  assets:
    - sources/packages/
    - assets/
```

素材类型与常用调用如下：

| 类型 | API | 示例类型值 |
| --- | --- | --- |
| 贴纸/道具 | `changePackage(path)` | 由素材包返回 package ID |
| 基础美颜/美妆/滤镜素材 | `setBeautyBuffer(type, path)` | 基础美白 `101`、滤镜 `501` |
| 3D 微整形素材 | `setBeautyBuffer(801, path)` | `801` |

贴纸包加载后返回 package ID；后续可以使用 `removePackage(packageID)` 移除单个包，或使用 `removeAllPackages()` 清空全部贴纸。

## 5. Android 配置

### 5.1 Manifest 权限

按业务能力在宿主应用的 `android/app/src/main/AndroidManifest.xml` 中声明权限。实时相机至少需要：

```xml
<uses-permission android:name="android.permission.CAMERA" />
```

相机权限仍然需要在运行时申请。如果使用 `permission_handler`，可以参考：

```dart
final status = await Permission.camera.request();
if (!status.isGranted) {
  // 引导用户打开相机权限
  return;
}
```

### 5.2 Android SDK 和 AAR

Android 原生库由 Flutter 插件交付包提供。宿主应用不要再次引入同一版本的 STMobile AAR、旧版 HardwareBuffer AAR 或其它版本的 `libst_mobile.so`，否则可能产生重复类、重复 JNI 或资源冲突。

插件的 Android 基线包括：

```text
minSdkVersion 21
ABI: armeabi-v7a, arm64-v8a
插件 Java source/target: 11
```

## 6. iOS 配置

### 6.1 权限描述

根据业务在 `ios/Runner/Info.plist` 中配置使用说明。实时相机至少需要：

```xml
<key>NSCameraUsageDescription</key>
<string>用于实时特效预览</string>
```

如果使用录音或保存图片，还需要：

```xml
<key>NSMicrophoneUsageDescription</key>
<string>用于视频或音频采集</string>
<key>NSPhotoLibraryUsageDescription</key>
<string>用于保存特效图片</string>
```

当前插件保存图片时使用全库相册授权，配置 `NSPhotoLibraryUsageDescription`。

### 6.2 CocoaPods

执行：

```bash
cd ios
pod install
cd ..
```

插件 Podspec 通过 `vendored_libraries` 引入 SDK 包内的 iOS 设备静态库。

## 7. 初始化和渲染

### 7.1 推荐初始化顺序

```dart
final sdk = STMobileFlutterPlugin();

final textureId = await sdk.initialiseWrapper(
  'sources/license/SENSEME.lic',
  true,
);

// textureId 仅用于显示 Texture，不能用来判断 License 是否有效。

await sdk.addSubModel(
  'sources/models/M_SenseME_Head_p_1.3.0.1.model',
);
await sdk.setBeautyBuffer(
  801,
  'sources/packages/3DMicroPlasticDefault.zip',
);
await sdk.startPreview(true);

// 页面显示 Texture(textureId: textureId)
```

### 7.2 结果码

除 `initialiseWrapper` 和部分生命周期方法外，插件 API 通常返回 SDK 结果码或动态数据。成功结果通常为 `0`，对应 `ST_OK`。`initialiseWrapper` 当前返回 Texture ID，不要用它判断 License 是否有效。

其他接口的错误码以 SDK 交付说明为准。

## 8. 相机接入模式

### 8.1 模式 A：插件内置相机（推荐起步）

初始化时传入 `true`：

```dart
final textureId = await sdk.initialiseWrapper(
  'sources/license/SENSEME.lic',
  true,
);

await sdk.startPreview(true); // true 表示前置相机
```

页面直接显示：

```dart
Texture(textureId: textureId as int)
```

Android 的 `startPreview(true)` 使用前置相机；iOS 当前实现不使用该参数，前后摄像头由平台相机实现决定。

相机操作：

```dart
await sdk.switchCamera();
await sdk.showOriginal(true);  // 显示原图
await sdk.showOriginal(false); // 恢复特效
await sdk.stopPreview();
```

应用退后台时调用 `stopPreview()`；回到前台并确认权限后调用 `startPreview()`。不要在相机已经释放后继续提交帧或重复释放原生资源。

### 8.2 模式 B：Flutter camera + processBuffer

初始化时传入 `false`，由宿主应用使用 Flutter `camera` 插件采集帧，再调用 `processBuffer`。当前两端参数和返回值不同，不能共用同一个 Map。

```dart
final textureId = await sdk.initialiseWrapper(
  'sources/license/SENSEME.lic',
  false,
);
// 页面使用 Texture(textureId: textureId as int)
```

Android：`CameraController` 使用 `ImageFormatGroup.nv21`，传入完整 NV21 数据和 `buffer/showOriginal`；当前 Android 原生实现按 NV21 解释输入，不能把单个 Y 平面当作完整 NV21。

```dart
await sdk.processBuffer({
  'buffer': nv21Bytes,
  'width': width,
  'height': height,
  'rotate': sensorOrientation,
  'isFrontCamera': isFrontCamera,
  'showOriginal': false,
});
```

iOS：`CameraController` 使用 `ImageFormatGroup.bgra8888`，传入 `planes/showOrigingal`，并通过 `getDeviceOrientation` 计算 `rotate`。

```dart
final rotate = await sdk.getDeviceOrientation(isFrontCamera, isFrontCamera);
final result = await sdk.processBuffer({
  'planes': image.planes.map((plane) => plane.bytes).toList(),
  'width': image.width,
  'height': image.height,
  'rotate': rotate,
  'isFrontCamera': isFrontCamera,
  'showOrigingal': false,
});
```

Android 当前返回 SDK 结果码，iOS 当前返回包含 `textureID`、`width` 和 `height` 的 Map。两端都必须持续使用初始化返回的 Texture，并在停止相机后停止提交帧。

## 9. 效果调用 API

### 能力总览：`STEffectBeautyType`

`STEffectBeautyType` 是 Flutter 接入层用于标识美颜、美形、微整形、美妆、滤镜、色调和 3D 微整形能力的核心类型表。调用 `setBeautyStrength`、`setBeautyParam`、`setBeautyMode` 或 `setBeautyBuffer` 时，`type` 参数通常来自这个类。

该类属于接入层常量定义，不会因为引入插件包而自动导出；如果 SDK 交付包未单独提供，应将下面的定义纳入业务侧。

为便于接入方直接查阅，下面保留完整常量定义，注释按文档场景精简：

```dart
class STEffectBeautyType {
    // 基础美颜
    static int EFFECT_BEAUTY_BASE_WHITTEN = 101; // 美白
    static int EFFECT_BEAUTY_BASE_REDDEN = 102; // 红润
    static int EFFECT_BEAUTY_BASE_FACE_SMOOTH = 103; // 磨皮

    // 美形
    static int EFFECT_BEAUTY_RESHAPE_SHRINK_FACE = 201; // 瘦脸
    static int EFFECT_BEAUTY_RESHAPE_ENLARGE_EYE = 202; // 大眼
    static int EFFECT_BEAUTY_RESHAPE_SHRINK_JAW = 203; // 小脸
    static int EFFECT_BEAUTY_RESHAPE_NARROW_FACE = 204; // 窄脸
    static int EFFECT_BEAUTY_RESHAPE_ROUND_EYE = 205; // 圆眼

    // 微整形
    static int EFFECT_BEAUTY_PLASTIC_THINNER_HEAD = 301; // 小头
    static int EFFECT_BEAUTY_PLASTIC_THIN_FACE = 302; // 瘦脸型
    static int EFFECT_BEAUTY_PLASTIC_CHIN_LENGTH = 303; // 下巴
    static int EFFECT_BEAUTY_PLASTIC_HAIRLINE_HEIGHT = 304; // 额头
    static int EFFECT_BEAUTY_PLASTIC_APPLE_MUSLE = 305; // 苹果肌
    static int EFFECT_BEAUTY_PLASTIC_NARROW_NOSE = 306; // 瘦鼻翼
    static int EFFECT_BEAUTY_PLASTIC_NOSE_LENGTH = 307; // 长鼻
    static int EFFECT_BEAUTY_PLASTIC_PROFILE_RHINOPLASTY = 308; // 侧脸隆鼻
    static int EFFECT_BEAUTY_PLASTIC_MOUTH_SIZE = 309; // 嘴型
    static int EFFECT_BEAUTY_PLASTIC_PHILTRUM_LENGTH = 310; // 缩人中
    static int EFFECT_BEAUTY_PLASTIC_EYE_DISTANCE = 311; // 眼距
    static int EFFECT_BEAUTY_PLASTIC_EYE_ANGLE = 312; // 眼睛角度
    static int EFFECT_BEAUTY_PLASTIC_OPEN_CANTHUS = 313; // 开眼角
    static int EFFECT_BEAUTY_PLASTIC_BRIGHT_EYE = 314; // 亮眼
    static int EFFECT_BEAUTY_PLASTIC_REMOVE_DARK_CIRCLES = 315; // 祛黑眼圈
    static int EFFECT_BEAUTY_PLASTIC_REMOVE_NASOLABIAL_FOLDS = 316; // 祛法令纹
    static int EFFECT_BEAUTY_PLASTIC_WHITE_TEETH = 317; // 白牙
    static int EFFECT_BEAUTY_PLASTIC_SHRINK_CHEEKBONE = 318; // 瘦颧骨
    static int EFFECT_BEAUTY_PLASTIC_OPEN_EXTERNAL_CANTHUS = 319; // 开外眼角
    static int EFFECT_BEAUTY_PLASTIC_SHRINK_JAWBONE = 320; // 瘦下颔
    static int EFFECT_BEAUTY_PLASTIC_SHRINK_ROUND_FACE = 321; // 圆脸瘦脸
    static int EFFECT_BEAUTY_PLASTIC_SHRINK_LONG_FACE = 322; // 长脸瘦脸
    static int EFFECT_BEAUTY_PLASTIC_SHRINK_GODDESS_FACE = 323; // 女神瘦脸
    static int EFFECT_BEAUTY_PLASTIC_SHRINK_NATURAL_FACE = 324; // 自然瘦脸
    static int EFFECT_BEAUTY_PLASTIC_SHRINK_WHOLE_HEAD = 325; // 整体小头
    static int EFFECT_BEAUTY_PLASTIC_EYE_HEIGHT = 326; // 眼睛位置
    static int EFFECT_BEAUTY_PLASTIC_MOUTH_CORNER = 327; // 嘴角上移
    static int EFFECT_BEAUTY_PLASTIC_HAIRLINE = 328; // 新发际线
    static int EFFECT_BEAUTY_PLASTIC_FULLER_LIPS = 329; // 丰唇
    static int EFFECT_BEAUTY_PLASTIC_MOUTH_WIDTH = 330; // 嘴巴宽度
    static int EFFECT_BEAUTY_PLASTIC_BROW_HEIGHT = 331; // 眉毛高度
    static int EFFECT_BEAUTY_PLASTIC_BROW_THICKNESS = 332; // 眉毛粗细
    static int EFFECT_BEAUTY_PLASTIC_BROW_DISTANCE = 333; // 眉毛间距
    static int EFFECT_BEAUTY_PLASTIC_FACE_V_SHAPE = 334; // V脸
    static int EFFECT_BEAUTY_PLASTIC_FACE_FULL_V_SHAPE = 335; // 整脸V脸
    static int EFFECT_BEAUTY_PLASTIC_NOSE_TIP = 336; // 瘦鼻头
    static int EFFECT_BEAUTY_PLASTIC_NOSE_BRIDGE = 337; // 鼻梁调整
    static int EFFECT_BEAUTY_PLASTIC_ENLARGE_PUPIL = 338; // 放大瞳孔
    static int EFFECT_BEAUTY_PLASTIC_SHRINK_RECTANGLE_FACE = 339; // 长方脸瘦脸
    static int EFFECT_BEAUTY_PLASTIC_SHRINK_SQUARE_FACE = 340; // 方脸瘦脸

    // 色调调整
    static int EFFECT_BEAUTY_TONE_CONTRAST = 601; // 对比度
    static int EFFECT_BEAUTY_TONE_SATURATION = 602; // 饱和度
    static int EFFECT_BEAUTY_TONE_SHARPEN = 603; // 锐化
    static int EFFECT_BEAUTY_TONE_CLEAR = 604; // 清晰度
    static int EFFECT_BEAUTY_TONE_BOKEH = 605; // 背景虚化
    static int EFFECT_BEAUTY_TONE_DENOISING = 606; // 去噪

    // 美妆
    static int EFFECT_BEAUTY_MAKEUP_HAIR_DYE = 401; // 染发
    static int EFFECT_BEAUTY_MAKEUP_LIP = 402; // 口红
    static int EFFECT_BEAUTY_MAKEUP_CHEEK = 403; // 腮红
    static int EFFECT_BEAUTY_MAKEUP_NOSE = 404; // 修容
    static int EFFECT_BEAUTY_MAKEUP_EYE_BROW = 405; // 眉毛
    static int EFFECT_BEAUTY_MAKEUP_EYE_SHADOW = 406; // 眼影
    static int EFFECT_BEAUTY_MAKEUP_EYE_LINE = 407; // 眼线
    static int EFFECT_BEAUTY_MAKEUP_EYE_LASH = 408; // 眼睫毛
    static int EFFECT_BEAUTY_MAKEUP_EYE_BALL = 409; // 美瞳
    static int EFFECT_BEAUTY_MAKEUP_PACKED = 410; // 打包美妆
    static int EFFECT_BEAUTY_MAKEUP_EYE_PAINTING = 411; // 眼妆

    // 滤镜
    static int EFFECT_BEAUTY_FILTER = 501; // 滤镜

    // 试妆
    static int EFFECT_BEAUTY_TRYON_HAIR_COLOR = 701; // 染发
    static int EFFECT_BEAUTY_TRYON_LIPSTICK = 702; // 口红
    static int EFFECT_BEAUTY_TRYON_LIPLINE = 703; // 唇线
    static int EFFECT_BEAUTY_TRYON_BLUSH = 704; // 腮红
    static int EFFECT_BEAUTY_TRYON_BROW = 705; // 眉毛
    static int EFFECT_BEAUTY_TRYON_FOUNDATION = 706; // 粉底
    static int EFFECT_BEAUTY_TRYON_CONTOUR = 707; // 修容
    static int EFFECT_BEAUTY_TRYON_EYESHADOW = 708; // 眼影
    static int EFFECT_BEAUTY_TRYON_EYELINER = 709; // 眼线
    static int EFFECT_BEAUTY_TRYON_EYELASH = 710; // 眼睫毛
    static int EFFECT_BEAUTY_TRYON_STAMPLINER = 711; // 眼印

    // 3D微整形
    static int EFFECT_BEAUTY_3D_MICRO_PLASTIC = 801; // 3D微整形
}
```

代码中的常量名和数值与 SDK 交付版本保持一致；实际参数范围、默认值和完整注释以 SDK 交付说明为准。能力是否可用仍由 License 和 SDK 版本决定。

调用示例：

```dart
// 类型值来自 STEffectBeautyType
await sdk.setBeautyStrength(
  STEffectBeautyType.EFFECT_BEAUTY_BASE_WHITTEN,
  0.5,
);

await sdk.setBeautyStrength(
  STEffectBeautyType.EFFECT_BEAUTY_RESHAPE_ENLARGE_EYE,
  0.3,
);

await sdk.setBeautyBuffer(
  STEffectBeautyType.EFFECT_BEAUTY_FILTER,
  'assets/filters/CPM35.zip',
);
```

### 9.1 基础美颜和美形

```dart
// 基础美白、红润、磨皮
await sdk.setBeautyStrength(101, 0.5);
await sdk.setBeautyStrength(102, 0.3);
await sdk.setBeautyStrength(103, 0.4);

// 美形示例：瘦脸、大眼
await sdk.setBeautyStrength(201, 0.2);
await sdk.setBeautyStrength(202, 0.3);

// 清除某项效果
await sdk.setBeautyStrength(201, 0.0);
```

强度通常使用 `0.0 ~ 1.0`。部分参数支持 `-1.0 ~ 1.0`，例如下巴长度、额头高度、嘴型等，具体范围以 SDK 交付说明和版本定义为准。

### 9.2 美颜模式和素材包

```dart
// 磨皮/美白模式，具体 mode 由 SDK 定义
await sdk.setBeautyMode(103, mode);

// 加载一个美颜素材包
await sdk.setBeautyBuffer(101, 'assets/beauty/whiten_black.zip');

// 清除该类型的素材包
await sdk.removeBeauty(101);
// 滤镜
await sdk.setBeautyBuffer(501, 'assets/filters/CPM35.zip');
await sdk.setBeautyStrength(501, 0.8);
```

### 9.3 贴纸

```dart
final packageId = await sdk.changePackage('sources/packages/arale.zip');

if (packageId is int && packageId >= 0) {
  await sdk.removePackage(packageId);
}

await sdk.removeAllPackages();
```

### 9.4 3D 微整形

```dart
await sdk.setBeautyBuffer(
  801,
  'sources/packages/3DMicroPlasticDefault.zip',
);

final parts = await sdk.get3DBeautyParts();
// set3DBeautyStrength 传入 info 列表中的单个部位 Map
final info = parts is Map && parts['info'] is List ? parts['info'] as List : <dynamic>[];
if (info.isNotEmpty) {
  await sdk.set3DBeautyStrength(info.first);
}
```

设置 801 素材包后再调用 `get3DBeautyParts()`。如果没有先加载 3D 素材包，返回信息可能为空或失败。

### 9.5 拍照和自定义事件

```dart
await sdk.takePicture();
await sdk.changeCustomEvent(false); // 单击
await sdk.changeCustomEvent(true);  // 双击
```

`takePicture` 只触发原生保存流程，不代表图片已经保存成功。接入时要在真机检查 Android/iOS 的相册权限、实际保存结果和图片方向。当前 iOS 的 `changeCustomEvent` 没有可靠的结果返回，不能把它当作统一双平台成功接口。

## 10. 生命周期和释放

页面销毁或退出预览时：

```dart
await sdk.stopPreview();
await sdk.releaseSources();
```

先停止内置相机或 Flutter `camera` 的 image stream，再释放 SDK。`releaseSources` 的平台清理时机不同，调用完成后不要继续提交帧，也不要复用旧 Texture ID。

应用生命周期切换时：

```dart
await sdk.pause();
// 回到前台且相机权限有效后
await sdk.resume();
```

如果使用 Flutter `camera` 模式，还必须同时停止/释放 `CameraController` 和 image stream，然后再释放插件资源。重新进入页面时应重新初始化 SDK，不能复用已经释放的 texture ID。

当前 Android 的 `pause/resume` 主要控制效果音频，iOS 对应接口返回成功但不负责暂停/恢复相机。相机生命周期应通过 `stopPreview/startPreview` 或 Flutter `CameraController` 单独管理。

## 11. 构建和验证

### 11.1 依赖和静态检查

```bash
flutter pub get
```

### 11.2 Android

```bash
flutter build apk
```

Android 构建需要使用 SDK 交付清单要求的 JDK、Android SDK 和 NDK 版本；宿主应用必须配置自己的签名。

完成 Android 真机验证，确认权限、License、Texture 预览、效果加载和页面重进流程正常。

### 11.3 iOS

```bash
flutter pub get
cd ios
pod install
cd ..
flutter build ios --release --no-codesign
```

iOS 真机构建还需要按 SDK 交付说明配置静态库、Swift compatibility libraries 和签名；模拟器不能替代设备库验证。

完成 iOS 真机验证，确认权限、License、Texture 预览、素材加载、拍照保存和页面重进流程正常。

## 12. 常见问题

### 12.1 `Unable to load asset`

检查三项：

1. 文件确实存在。
2. 路径与 `rootBundle.load()` 完全一致，大小写也一致。
3. `pubspec.yaml` 的 `flutter.assets` 已声明对应目录或文件，并重新执行了 `flutter pub get`。

### 12.2 license 错误

优先检查返回码：

> 下面的错误码适用于返回 SDK 结果码的接口；`initialiseWrapper` 当前返回 Texture ID，不能通过该返回值判断 License 是否成功。

- `-13`：license 不合法。
- `-14`：包名或 Bundle Identifier 不匹配。
- `-15`：license 过期。
- `-23`：license 没有包含当前调用的能力。

不要通过修改应用包名规避授权问题，应向 SDK 交付方申请与目标应用标识一致的 license。

### 12.3 Android 依赖冲突或 JNI 加载失败

确认宿主工程没有重复引入其它版本的 STMobile AAR、HardwareBuffer AAR 或 `libst_mobile.so`。Android 原生依赖应以 SDK 交付包为准。

### 12.4 iOS 编译找不到符号或静态库

检查：

- 是否执行了 `flutter pub get` 后再 `pod install`。
- SDK 交付包中的 iOS 设备静态库是否存在且版本正确。
- 当前是否在模拟器构建；设备库可能不包含模拟器架构。
- 自定义 Podfile 是否覆盖了插件的链接配置。
