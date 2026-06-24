import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:permission_handler/permission_handler.dart';
import 'package:sense_me_effects_flutter/config.dart';
import '../custom_widget/StickerWidgetType.dart';
import '../custom_widget/ToastUtils.dart';
import 'PreviewPage.dart';

class EffectsHomePage extends StatefulWidget {
  const EffectsHomePage({super.key, required this.title});
  final String title;
  @override
  State<EffectsHomePage> createState() => _EffectsHomePageNewState();
}

class _EffectsHomePageNewState extends State<EffectsHomePage> {
  @override
  Widget build(BuildContext context) {
    List<Widget> datasource = generateEntrances();
    requestCameraPermission();

    return
      Stack(
        children: [
          Container(
              decoration: const BoxDecoration(color: Colors.white),
              child: Column (
                children: [
                  const Image(image: AssetImage('assets/抠五官.png')),
                  Container(
                      padding: const EdgeInsets.only(top: 10.0),
                      child:
                      GridView.builder(
                        physics: const NeverScrollableScrollPhysics(),
                        padding: EdgeInsets.zero,
                        scrollDirection: Axis.vertical,
                        shrinkWrap: true,
                        gridDelegate: const SliverGridDelegateWithFixedCrossAxisCount(
                            crossAxisCount: 4,
                            childAspectRatio: 1.0
                        ),
                        itemCount: datasource.length,
                        itemBuilder: (BuildContext context, int index) {
                          // 构建每个子项
                          return GestureDetector(
                            child: datasource[index],
                            onTap: () {
                              Navigator.push(context, MaterialPageRoute(builder: (BuildContext context) {
                                StickerWidgetType type = StickerWidgetType.beauty;
                                if (index ==0) {
                                  type = StickerWidgetType.beauty;
                                } else if (index == 1) {
                                  type = StickerWidgetType.filter;
                                } else if (index == 2) {
                                  type = StickerWidgetType.makeup;
                                } else if (index == 3) {
                                  type = StickerWidgetType.sticker;
                                } else {
                                  type = StickerWidgetType.style;
                                }
                                return PreviewPage(title: 'preview page', stickerWidgetType: type);
                              }));
                            },
                          );
                        },
                      )
                  )
                ],
              )
          ),

          Align(
              alignment: Alignment.bottomCenter,
              child: Container(
                margin: const EdgeInsets.only(bottom: 10.0),
                child: Text(
                  AppConfig.version,
                  style: const TextStyle(
                  fontSize: 12,
                  color: Colors.black,
                  fontWeight: FontWeight.normal,
                  decoration: TextDecoration.none
                ),
              )
            ),
          )
      ],
    );
  }

  List<Widget> generateEntrances() {
    List entranceNames = ['美颜', '滤镜', '美妆', '特效', '风格妆'];
    List<Widget> result = entranceNames.map((itemName) {
      return Wrap(
        direction: Axis.vertical,
        alignment: WrapAlignment.center,
        runAlignment: WrapAlignment.center,
        crossAxisAlignment: WrapCrossAlignment.center,
        spacing: 10.0,
        runSpacing: 10.0,
        children: [
          Image.asset('assets/homepage/$itemName.png', width: 60,),
          Text(
            itemName,
            style: const TextStyle(
              color: Colors.black,
              fontSize: 12.0,
              fontWeight: FontWeight.w500,
              height: 1.0,
              decoration:TextDecoration.none,
            ),
          ),
        ],
      );
    }).toList();
    return result;
  }

  void requestCameraPermission() {
    Permission.camera.request().then((status) {
      if (status.isGranted) {
        Permission.storage.request();
      } else {
        normalToast("请打开相机权限！");
      }
    });
  }
}