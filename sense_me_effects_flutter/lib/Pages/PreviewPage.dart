import 'dart:async';
import 'dart:io';
import 'package:device_info_plus/device_info_plus.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:camera/camera.dart';
import 'package:flutter/services.dart';
import 'package:permission_handler/permission_handler.dart';
import 'package:st_mobile_flutter_plugin/st_mobile_flutter_plugin.dart';
import 'package:sense_me_effects_flutter/custom_widget/ToastHelper.dart';
import 'package:sense_me_effects_flutter/custom_widget/LocalDataManager.dart';
import 'package:sense_me_effects_flutter/custom_widget/STTriggerAction.dart';
import 'package:sense_me_effects_flutter/custom_widget/StickerWidget.dart';
import 'package:sense_me_effects_flutter/custom_widget/StickerWidgetType.dart';
import 'package:sense_me_effects_flutter/custom_widget/ToastUtils.dart';
import '../config.dart';
import '../custom_widget/Entity.dart';
import '../custom_widget/STEffectBeautyGroup.dart';
import '../custom_widget/STEffectBeautyType.dart';

class PreviewPage extends StatefulWidget {
  final StickerWidgetType stickerWidgetType;

  const PreviewPage(
      {super.key, required this.title, required this.stickerWidgetType});

  final String title;

  @override
  State<PreviewPage> createState() => _PreviewPageState();
}

class _PreviewPageState extends State<PreviewPage> with WidgetsBindingObserver {
  late CameraController _cameraController;
  late List<CameraDescription> _availableCameras;

  int _frameWidth = 720;
  int _frameHeight = 1280;

  late int _cameraSensorOrientation;
  bool _isFrontCamera = true;
  bool _isComparing = false;
  bool _isTexturePreviewConfigured = false;
  late BuildContext _context;
  bool _isProcessFrameComplete = true;

  Map<StickerData, int> stickersMap = Map();
  final Map<int, Future<void>> _makeupBeautyOperationQueues = {};

  late List _partsOf3DBeauty;

  VoidCallback? _listener;

  Widget _previewWidget = Container(
    color: Colors.white,
  );
  String? _jsonData;

  double _normalizeMakeupStrength(int type, double strengthPercent) {
    final strength = strengthPercent / 100.0;
    // Keep hair dye aligned with the legacy iOS Effects demo.
    return type == STEffectBeautyType.EFFECT_BEAUTY_MAKEUP_HAIR_DYE
        ? strength * 0.22
        : strength;
  }

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    initializeSDK();

    availableCameras().then((cameras) {
      _availableCameras = cameras;
      CameraDescription defaultCamera = cameras.first;
      for (final camera in cameras) {
        if (camera.lensDirection == CameraLensDirection.front) {
          defaultCamera = camera;
          break;
        }
      }
      if (!AppConfig.enableNativeCamera) {
        _initializeCameraController(defaultCamera);
      }
    });

    fetchData();
  }

  Future<void> fetchData() async {
    LocalDataManager.getJson(widget.stickerWidgetType).then((value) {
      setState(() {
        _jsonData = value;
      });
    });
  }

  @override
  Widget build(BuildContext context) {
    _context = context;
    print('@context');
    return Stack(
      fit: StackFit.expand,
      children: [
        ColoredBox(
          color: Colors.white,
          child: _previewWidget,
        ),
        Positioned(
            left: 0.0,
            top: 60.0,
            child: ElevatedButton(
                onPressed: () {
                  Navigator.of(context).pop();
                },
                style: ButtonStyle(
                  backgroundColor: WidgetStateProperty.all(Colors.transparent),
                  overlayColor: WidgetStateProperty.all(Colors.transparent),
                  shadowColor: WidgetStateProperty.all(Colors.transparent),
                ),
                child: Image.asset(
                  'assets/preview/ic_back.png',
                  height: 24,
                ))),
        Positioned(
            right: 5.0,
            top: 60.0,
            child: ElevatedButton(
                onPressed: () {
                  if (AppConfig.enableNativeCamera) {
                    _isFrontCamera = !_isFrontCamera;
                    _stMobileFlutterPlugin.switchCamera();
                  } else {
                    for (CameraDescription description in _availableCameras) {
                      if (_cameraController.description != description) {
                        _cameraController
                            .setDescription(description)
                            .then((value) {
                          registerCameraCallback();
                        });
                        break;
                      }
                    }
                  }
                },
                style: ButtonStyle(
                  backgroundColor: WidgetStateProperty.all(Colors.transparent),
                  overlayColor: WidgetStateProperty.all(Colors.transparent),
                  shadowColor: WidgetStateProperty.all(Colors.transparent),
                ),
                child: Image.asset(
                  'assets/preview/flip@2x.png',
                  height: 30,
                ))),
        Positioned(
            right: -5.0,
            bottom: 230.0,
            child: ElevatedButton(
              style: ButtonStyle(
                backgroundColor: WidgetStateProperty.all(Colors.transparent),
                overlayColor: WidgetStateProperty.all(Colors.transparent),
                shadowColor: WidgetStateProperty.all(Colors.transparent),
              ),
              onPressed: null,
              child: GestureDetector(
                child: Image.asset(
                  'assets/preview/comparison_icon@2x.png',
                  height: 30,
                ),
                onTapDown: (details) {
                  _isComparing = true;
                  _stMobileFlutterPlugin.showOriginal(_isComparing);
                },
                onTapUp: (details) {
                  _isComparing = false;
                  _stMobileFlutterPlugin.showOriginal(_isComparing);
                },
                onTapCancel: () {
                  _isComparing = false;
                  _stMobileFlutterPlugin.showOriginal(_isComparing);
                },
              ),
            )),
        Container(
            // color: Colors.yellow,
            child: _jsonData == null
                ? Container()
                : generateStickerListView2(_jsonData!)),
        Align(
            alignment: Alignment.bottomCenter,
            child: Container(
              margin: const EdgeInsets.only(bottom: 10.0),
              child: ElevatedButton(
                  onPressed: () {
                    Permission.storage.request().then((status) async {
                      if (status.isGranted) {
                        _stMobileFlutterPlugin.takePicture();
                        normalToast("已保存至相册！");
                      } else {
                        //On Android TIRAMISU and higher this permission is deprecrated and
                        //always returns `PermissionStatus.denied`
                        if (Platform.isAndroid) {
                          DeviceInfoPlugin deviceInfo = DeviceInfoPlugin();
                          AndroidDeviceInfo androidInfo =
                              await deviceInfo.androidInfo;
                          if (androidInfo.version.sdkInt >= 33) {
                            _stMobileFlutterPlugin.takePicture();
                            normalToast("已保存至相册！");
                          } else {
                            normalToast("请打开存储权限！");
                          }
                        } else {
                          normalToast("请打开存储权限！");
                        }
                      }
                    });
                  },
                  style: ButtonStyle(
                    backgroundColor:
                        WidgetStateProperty.all(Colors.transparent),
                    overlayColor: WidgetStateProperty.all(Colors.transparent),
                    shadowColor: WidgetStateProperty.all(Colors.transparent),
                  ),
                  child: Image.asset(
                    'assets/preview/xiangji_icon.png',
                    height: 50,
                  )),
            )),
      ],
    );
  }

  late final STMobileFlutterPlugin _stMobileFlutterPlugin =
      STMobileFlutterPlugin();

  bool init = false;
  final Map<int, String> _loadedBeautyMaterialSignatures = {};

  Widget generateStickerListView2(String json) {
    return Column(
      children: [
        const Spacer(),

        ///
        StickerWidget(
          jsonData: json,
          viewType: widget.stickerWidgetType,

          /// 贴纸click(一级菜单data 二级菜单)
          onClickMaterialItem: (titleData, stickerData, selected, strength) {
            print(
                'titleData: $titleData stickerData:$stickerData selected:$selected strength: $strength');
            if (widget.stickerWidgetType == StickerWidgetType.filter) {
              // 滤镜
              if (selected) {
                _stMobileFlutterPlugin.setBeautyBuffer(501, stickerData.path);
                if (strength != null) {
                  _stMobileFlutterPlugin.setBeautyStrength(501, strength / 100);
                }
              } else {
                _stMobileFlutterPlugin.removeBeauty(501);
              }
            } else if (widget.stickerWidgetType == StickerWidgetType.sticker ||
                widget.stickerWidgetType == StickerWidgetType.style) {
              // 贴纸+风格妆
              if (selected) {
                _stMobileFlutterPlugin
                    .changePackage(stickerData.path)
                    .then((value) {
                  stickersMap.clear();
                  stickersMap[stickerData] = value;

                  _stMobileFlutterPlugin.getTriggerAction().then((value) {
                    final toastHelper = ToastHelper();
                    toastHelper.showTriggerToast(context, value!);
                  });

                  if (widget.stickerWidgetType == StickerWidgetType.style) {
                    _stMobileFlutterPlugin.setBeautyGroupStrength(
                        value,
                        STEffectBeautyGroup.EFFECT_BEAUTY_GROUP_FILTER,
                        50.0 / 100.0);
                    _stMobileFlutterPlugin.setBeautyGroupStrength(
                        value,
                        STEffectBeautyGroup.EFFECT_BEAUTY_GROUP_MAKEUP,
                        50.0 / 100.0);
                  }
                });
              } else {
                int? packageID = stickersMap[stickerData];
                if (packageID != null) {
                  _stMobileFlutterPlugin.removePackage(packageID);
                }
              }
            } else if (widget.stickerWidgetType == StickerWidgetType.makeup) {
              // 美妆
              int type = titleData.code!;
              if (selected) {
                _queueMakeupBeautyOperation(type, () async {
                  await _stMobileFlutterPlugin.setBeautyBuffer(
                      type, stickerData.path);
                  await _stMobileFlutterPlugin.setBeautyStrength(
                      type, _normalizeMakeupStrength(type, strength!));
                });
              } else {
                _queueMakeupBeautyOperation(type, () async {
                  await _stMobileFlutterPlugin.setBeautyStrength(type, 0.0);
                  await _stMobileFlutterPlugin.setBeautyBuffer(type, null);
                });
              }
            }
          },

          /// 滤镜、美妆滑块
          onProgressChanged: (TitleData titleEntity, double strength) {
            print('onProgressChanged: $titleEntity strength:$strength');
            if (widget.stickerWidgetType == StickerWidgetType.filter) {
              // 滤镜
              _stMobileFlutterPlugin.setBeautyStrength(501, strength / 100.0);
            } else if (widget.stickerWidgetType == StickerWidgetType.makeup) {
              final strengthNew =
                  _normalizeMakeupStrength(titleEntity.code!, strength);
              _queueMakeupBeautyOperation(titleEntity.code!, () async {
                await _stMobileFlutterPlugin.setBeautyStrength(
                    titleEntity.code!, strengthNew);
              });
              print(
                  "setBeautyStrength: ${titleEntity.code!} strength: ${strength / 100.0}");
            }
          },

          /// 基础美颜滑块
          onProgressChanged2: (BeautyData beautyData, double strength) {
            if (beautyData.id == 6051 || beautyData.id == 6052) {
              if (beautyData.id == 6051) {
                // 背景虚化1
                _stMobileFlutterPlugin.setBeautyParam(605, 0);
              } else if (beautyData.id == 6052) {
                // 背景虚化2
                _stMobileFlutterPlugin.setBeautyParam(605, 1.0);
              }
            }
            if (beautyData.code == 101 && strength > 0) {
              _ensureWhitenBeautyMaterialLoaded(beautyData);
            }
            if (beautyData.code == 103 && beautyData.mode != null) {
              _stMobileFlutterPlugin.setBeautyMode(
                  beautyData.code, beautyData.mode!);
            }
            if (beautyData.id < 80000) {
              _stMobileFlutterPlugin.setBeautyStrength(
                  beautyData.code, strength / 100.0);
            } else {
              // 3D微整形
              List filteredItems = _partsOf3DBeauty
                  .where((item) => item['name'] == beautyData.mapping_defn)
                  .toList();
              if (filteredItems.isNotEmpty) {
                Map beautyInfo = filteredItems.first;
                beautyInfo['strength'] = strength / 100.0;
                _stMobileFlutterPlugin.set3DBeautyStrength(beautyInfo);
              }
            }
            //print('onProgressChanged: $beautyData strength:$strength');
          },

          /// 风格妆滑块
          onProgressChanged3: (TitleData titleEntity,
              StickerData currStickerData, double strength, bool isFilter) {
            print(
                'onProgressChanged3: $titleEntity strength:$strength isFilter: $isFilter} currStickerData: $currStickerData');
            int? packageID = stickersMap[currStickerData];
            if (packageID != null) {
              int groupType = isFilter
                  ? STEffectBeautyGroup.EFFECT_BEAUTY_GROUP_FILTER
                  : STEffectBeautyGroup.EFFECT_BEAUTY_GROUP_MAKEUP;
              _stMobileFlutterPlugin.setBeautyGroupStrength(
                  packageID, groupType, strength / 100.0);
            }
          },

          /// 清零按钮或清空贴纸按钮
          onClickClear: (titleData) {
            if (widget.stickerWidgetType == StickerWidgetType.filter) {
              // 滤镜
              _stMobileFlutterPlugin.removeBeauty(501);
            } else if (widget.stickerWidgetType == StickerWidgetType.sticker) {
              // 贴纸
              _stMobileFlutterPlugin.removeAllPackages();
              stickersMap.clear();
            } else if (widget.stickerWidgetType == StickerWidgetType.beauty) {
              // 基础美颜
              if (titleData.id == 3) {
                // 3d微整形
                List subIds = titleData.subIds!;
                for (String name in subIds) {
                  List filteredItems = _partsOf3DBeauty
                      .where((item) => item['name'] == name)
                      .toList();
                  if (filteredItems.isNotEmpty) {
                    Map beautyInfo = filteredItems.first;
                    beautyInfo['strength'] = 0.0;
                    _stMobileFlutterPlugin.set3DBeautyStrength(beautyInfo);
                  }
                }
              } else if (titleData.id == 2 || titleData.title == "微整形") {
                // 清零需要清掉当前 tab 的默认强度和手动强度。
                for (BeautyData item in titleData.beauty_data ?? []) {
                  for (BeautyData beautyItem in item.flatten()) {
                    _stMobileFlutterPlugin.setBeautyStrength(
                        beautyItem.code, 0.0);
                  }
                }
              } else {
                List subIds = titleData.subIds!;
                for (int id in subIds) {
                  _stMobileFlutterPlugin.setBeautyStrength(id, 0.0);
                }
              }
            } else if (widget.stickerWidgetType == StickerWidgetType.style) {
              // 风格妆
              _stMobileFlutterPlugin.removeAllPackages();
              stickersMap.clear();
            } else if (widget.stickerWidgetType == StickerWidgetType.makeup) {
              int type = titleData.code!;
              _queueMakeupBeautyOperation(type, () async {
                await _stMobileFlutterPlugin.setBeautyStrength(type, 0.0);
                await _stMobileFlutterPlugin.setBeautyBuffer(type, null);
              });
            }
          },

          /// None按钮
          onClickNone: (TitleData titleEntity) {},

          /// 重置按钮
          onClickReset: (titleData) {
            _resetDefaultBeauty(titleData);
          },
        )
      ],
    );
  }

  // ================ Camera ================
  Future<void> _initializeCameraController(
      CameraDescription cameraDescription) async {
    ResolutionPreset resolutionPreset = ResolutionPreset.high;
    switch (resolutionPreset) {
      case ResolutionPreset.medium:
        _frameWidth = 480;
        _frameHeight = 640;
        break;

      case ResolutionPreset.veryHigh:
        _frameWidth = 1080;
        _frameHeight = 1920;
        break;

      default:
        _frameWidth = 720;
        _frameHeight = 1280;
        break;
    }
    _cameraController = CameraController(
      cameraDescription,
      resolutionPreset,
      enableAudio: true,
      imageFormatGroup:
          Platform.isIOS ? ImageFormatGroup.bgra8888 : ImageFormatGroup.nv21,
    );
    // controller = cameraController;

    // If the controller is updated then update the UI.
    _listener = () {
      if (mounted) {
        _cameraController.lockCaptureOrientation(DeviceOrientation.portraitUp);
      }
      if (_cameraController.value.hasError) {
        showInSnackBar(
            'Camera error ${_cameraController.value.errorDescription}');
      }
      _cameraController.removeListener(_listener!);
    };
    _cameraController.addListener(_listener!);

    try {
      await _cameraController.initialize();
    } on CameraException catch (e) {
      switch (e.code) {
        case 'CameraAccessDenied':
          showInSnackBar('You have denied camera access.');
          break;
        case 'CameraAccessDeniedWithoutPrompt':
          // iOS only
          showInSnackBar('Please go to Settings app to enable camera access.');
          break;
        case 'CameraAccessRestricted':
          // iOS only
          showInSnackBar('Camera access is restricted.');
          break;
        case 'AudioAccessDenied':
          showInSnackBar('You have denied audio access.');
          break;
        case 'AudioAccessDeniedWithoutPrompt':
          // iOS only
          showInSnackBar('Please go to Settings app to enable audio access.');
          break;
        case 'AudioAccessRestricted':
          // iOS only
          showInSnackBar('Audio access is restricted.');
          break;
        default:
          print(e);
          break;
      }
    }

    registerCameraCallback();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    super.didChangeAppLifecycleState(state);
    if (AppConfig.enableNativeCamera) {
      if (state == AppLifecycleState.inactive) {
        _stMobileFlutterPlugin.stopPreview();
        _stMobileFlutterPlugin.pause();
      } else if (state == AppLifecycleState.resumed) {
        //部分手机退后台，相机权限会丢失
        Permission.camera.request().then((status) {
          if (status.isGranted) {
            _stMobileFlutterPlugin.startPreview(_isFrontCamera);
          } else {
            normalToast("请打开相机权限！");
          }
        });
        _stMobileFlutterPlugin.resume();
      }
    } else {
      if (!_cameraController.value.isInitialized) {
        return;
      }
      if (state == AppLifecycleState.inactive) {
        _cameraController.dispose();
        _stMobileFlutterPlugin.pause();
      } else if (state == AppLifecycleState.resumed) {
        _initializeCameraController(_cameraController.description);
        _stMobileFlutterPlugin.resume();
      }
    }
  }

  void _startCameraPreview() async {
    if (mounted) {
      if (_cameraController!.value.isStreamingImages) {
        await _cameraController.stopImageStream();
      }
    }
    _cameraController.startImageStream((image) {
      CameraDescription description = _cameraController.description;
      _cameraSensorOrientation = description.sensorOrientation;
      _isFrontCamera = (description.lensDirection == CameraLensDirection.front);

      if (image.format.group == ImageFormatGroup.yuv420 ||
          image.format.group == ImageFormatGroup.nv21) {
        // YUV格式
        // 处理YUV数据

        if (_isProcessFrameComplete) {
          _isProcessFrameComplete = false;
          _stMobileFlutterPlugin.processBuffer({
            'buffer': image.planes.first.bytes,
            'width': image.width,
            'height': image.height,
            'rotate': _cameraSensorOrientation,
            'isFrontCamera': _isFrontCamera,
            'showOriginal': _isComparing,
          }).whenComplete(() => _isProcessFrameComplete = true);
        }

        if (!_isTexturePreviewConfigured) {
          _previewWidget = _buildTexturePreview(textureId);
          _isTexturePreviewConfigured = true;
        }
      } else if (image.format.group == ImageFormatGroup.bgra8888 ||
          image.format.group == ImageFormatGroup.jpeg) {
        _stMobileFlutterPlugin
            .getDeviceOrientation(_isFrontCamera, _isFrontCamera)
            .then((value) {
          _cameraSensorOrientation = value;
          // RGBA格式
          // 处理RGBA数据
          Future<dynamic> processedBuffer =
              _stMobileFlutterPlugin.processBuffer({
            'width': image.width,
            'height': image.height,
            'showOrigingal': _isComparing,
            'isFrontCamera': _isFrontCamera,
            'rotate': _cameraSensorOrientation,
            'planes': image.planes.map((plane) => plane.bytes).toList(),
          });
          processedBuffer.then((value) {});
        });
      }
    });
  }

  void _stopCameraPreview() {
    if (_cameraController.value.isStreamingImages) {
      _cameraController.stopImageStream();
    }
  }

  void _queueMakeupBeautyOperation(
      int type, Future<void> Function() operation) {
    Future<void> previous =
        _makeupBeautyOperationQueues[type] ?? Future<void>.value();
    Future<void> next = previous.catchError((_) {}).then((_) => operation());
    _makeupBeautyOperationQueues[type] =
        next.catchError((Object error, StackTrace stackTrace) {
      debugPrint('makeup beauty operation failed: $type $error');
    });
  }

  Future<void> registerCameraCallback() async {
    _startCameraPreview();
  }

  void showInSnackBar(String message) {
    print(message);
  }

  int textureId = -1;

  void _handleTap() {
    _stMobileFlutterPlugin.changeCustomEvent(false);
  }

  void _handleDoubleTap() {
    _stMobileFlutterPlugin.changeCustomEvent(true);
  }

  Future<bool> _hasValidNetworkConnection() async {
    try {
      final result = await InternetAddress.lookup('www.baidu.com')
          .timeout(const Duration(seconds: 3));
      return result.isNotEmpty && result.first.rawAddress.isNotEmpty;
    } on SocketException {
      return false;
    } on TimeoutException {
      return false;
    }
  }

  Future<void> _notifyIfNetworkInvalid() async {
    final hasNetwork = await _hasValidNetworkConnection();
    if (!hasNetwork) {
      normalToast("请检查网络连接！");
    }
  }

  Future<void> initializeSDK() async {
    try {
      await _stMobileFlutterPlugin.enableLog(AppConfig.enablePrintLog);
    } on MissingPluginException catch (error) {
      debugPrint('enableLog is unavailable on this platform: $error');
    }

    unawaited(_notifyIfNetworkInvalid());

    final manifest = await AssetManifest.loadFromAssetBundle(rootBundle);
    final result = await _stMobileFlutterPlugin.initialiseWrapper(
        'sources/license/SENSEME.lic', AppConfig.enableNativeCamera);
    if (AppConfig.enableNativeCamera) {
      Permission.camera.request().then((status) {
        if (status.isGranted) {
          _stMobileFlutterPlugin.startPreview(_isFrontCamera);
        } else {
          normalToast("请打开相机权限！");
        }
      });
    }

    textureId = result;
    _previewWidget = GestureDetector(
      onTap: _handleTap,
      onDoubleTap: _handleDoubleTap,
      child: _buildTexturePreview(textureId),
    );
    _isTexturePreviewConfigured = true;

    for (final key in manifest.listAssets()) {
      if (key.startsWith('sources/models/') && key.endsWith('.model')) {
        ///背景分割模型android使用4.14.1.1版本， IOS使用4.12.11.1模型
        if (key.startsWith('sources/models/M_SenseME_Segment_Figure')) {
          if (Platform.isAndroid && key.endsWith('4.14.1.1.model')) {
            _stMobileFlutterPlugin.addSubModel(key);
          } else if (Platform.isIOS && key.endsWith('4.12.11.1.model')) {
            _stMobileFlutterPlugin.addSubModel(key);
          }
        } else {
          _stMobileFlutterPlugin.addSubModel(key);
        }
      }
    }

    _stMobileFlutterPlugin.addAnimalSubModel(
        'sources/animalModels/M_SenseME_CatFace_p_3.2.0.1.model');
    _stMobileFlutterPlugin.addAnimalSubModel(
        'sources/animalModels/M_SenseME_DogFace_p_2.0.0.1.model');
    // 加载3D微整形素材包
    _stMobileFlutterPlugin
        .setBeautyBuffer(801, 'sources/packages/3DMicroPlasticDefault.zip')
        .then((value) {
      _stMobileFlutterPlugin.get3DBeautyParts().then((value) {
        if (value is Map) {
          List parts = value['info'];
          _partsOf3DBeauty = parts;
        }
      });
    });
    // 加载默认参数
    if (AppConfig.defBeautyEnabled) {
      _initDefaultBeauty();
    }
    setState(() {});
  }

  Widget _buildTexturePreview(int textureId) {
    return SizedBox.expand(
      child: FittedBox(
        fit: BoxFit.cover,
        child: SizedBox(
          width: _frameWidth.toDouble(),
          height: _frameHeight.toDouble(),
          child: Texture(textureId: textureId),
        ),
      ),
    );
  }

  void _initDefaultBeauty() {
    LocalDataManager.getDefaultBasicParams().then((value) {
      for (BeautyData data in value) {
        if (data.code >= 80000) {
          continue;
        }
        if (data.code == 101) {
          _applyWhitenBeautyData(data, forceReload: true);
        }
        if (data.code == 103 && data.mode != null) {
          _stMobileFlutterPlugin.setBeautyMode(data.code, data.mode!);
        }
        // print('setBeautyStrength: ${data.code} strength: ${data.strength}');
        _stMobileFlutterPlugin.setBeautyStrength(
            data.code, (data.strength / 100).toDouble());
      }
    });
  }

  Future<void> _resetDefaultBeauty(TitleData titleData) async {
    String? jsonStr = await LocalDataManager.getJson(StickerWidgetType.beauty);
    if (jsonStr == null) return;
    List<TitleData> titleDataList =
        await LocalDataManager.loadJsonData(StickerWidgetType.beauty, jsonStr);
    TitleData defaultTitleData = titleDataList.firstWhere(
      (item) => item.id == titleData.id,
      orElse: () => titleData,
    );
    for (BeautyData item in defaultTitleData.beauty_data ?? []) {
      for (BeautyData data in item.flatten()) {
        if (data.code >= 80000) {
          continue;
        }
        if (data.code == 101) {
          _applyWhitenBeautyData(data, forceReload: true);
        }
        if (data.code == 103 && data.mode != null) {
          _stMobileFlutterPlugin.setBeautyMode(data.code, data.mode!);
        }
        _stMobileFlutterPlugin.setBeautyStrength(
            data.code, (data.strength / 100).toDouble());
      }
    }
  }

  String _beautyMaterialSignature(BeautyData beautyData) {
    return [
      beautyData.code,
      beautyData.path ?? '',
      beautyData.mode ?? '',
      beautyData.beauty_param ?? '',
    ].join('|');
  }

  void _ensureWhitenBeautyMaterialLoaded(BeautyData beautyData) {
    if (beautyData.path == null) {
      _applyWhitenBeautyData(beautyData, forceReload: true);
      return;
    }
    String signature = _beautyMaterialSignature(beautyData);
    if (_loadedBeautyMaterialSignatures[beautyData.code] == signature) {
      return;
    }
    _applyWhitenBeautyData(beautyData, forceReload: true);
  }

  void _applyWhitenBeautyData(BeautyData beautyData,
      {bool forceReload = false}) {
    if (beautyData.mode != null) {
      _stMobileFlutterPlugin.setBeautyMode(beautyData.code, beautyData.mode!);
    }
    _stMobileFlutterPlugin.setBeautyParam(0, beautyData.beauty_param ?? 0);
    if (beautyData.path == null) {
      _loadedBeautyMaterialSignatures.remove(beautyData.code);
      _stMobileFlutterPlugin.setBeautyBuffer(beautyData.code, null);
      return;
    }
    String signature = _beautyMaterialSignature(beautyData);
    if (forceReload ||
        _loadedBeautyMaterialSignatures[beautyData.code] != signature) {
      _stMobileFlutterPlugin.setBeautyBuffer(beautyData.code, beautyData.path);
      _loadedBeautyMaterialSignatures[beautyData.code] = signature;
    }
  }

  @override
  void deactivate() {
    if (!AppConfig.enableNativeCamera) {
      _cameraController.stopImageStream();
    }
    super.deactivate();
  }

  @override
  void activate() {
    if (!AppConfig.enableNativeCamera) {
      registerCameraCallback();
    }
    super.activate();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    if (!AppConfig.enableNativeCamera) {
      _cameraController.dispose();
    }
    _stMobileFlutterPlugin.releaseSources();
    super.dispose();
  }
}
