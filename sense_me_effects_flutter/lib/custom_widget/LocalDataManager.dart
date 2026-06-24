import 'dart:convert';

import 'package:flutter/services.dart';

import 'Entity.dart';
import 'StickerWidgetType.dart';

class LocalDataManager {
  // 基础美颜
  static const String jsonBeauty = 'assets/json/basic.json';
  static const String jsonSticker = 'assets/json/sticker.json';
  static const String jsonStyle = 'assets/json/style.json';
  static const String jsonFilter = 'assets/json/filter.json';
  static const String jsonMakeup = 'assets/json/makeup.json';

  static Future<List<BeautyData>> getDefaultBasicParams() async {
    String jsonStr = await rootBundle.loadString(jsonBeauty);
    List<dynamic> jsonData = json.decode(jsonStr);
    List<TitleData> list =
        jsonData.map((item) => TitleData.fromJson(item)).toList();
    List<BeautyData> defBeautyList = [];
    for (int i = 0; i < list.length; i++) {
      TitleData itemTitle = list[i];
      for (BeautyData item in itemTitle.beauty_data!) {
        if (item.hasSubDataSources) {
          defBeautyList.add(item);
          continue;
        }
        defBeautyList.add(item);
      }
    }
    return defBeautyList;
  }

  static Future<String?> getJson(StickerWidgetType viewType) async {
    print('LocalDataManager getJson');
    String? jsonStr;
    if (viewType == StickerWidgetType.filter) {
      jsonStr = await rootBundle.loadString(jsonFilter); // 滤镜config
    } else if (viewType == StickerWidgetType.style) {
      jsonStr = await rootBundle.loadString(jsonStyle); // 风格妆config
    } else if (viewType == StickerWidgetType.makeup) {
      jsonStr = await rootBundle.loadString(jsonMakeup);
    } else if (viewType == StickerWidgetType.beauty) {
      jsonStr = await rootBundle.loadString(jsonBeauty);
    } else {
      jsonStr = await rootBundle.loadString(jsonSticker); // 贴纸config
    }
    return jsonStr;
  }

  static Future<List<TitleData>> loadJsonData(
      StickerWidgetType viewType, String jsonStr) async {
    List<dynamic> jsonData = json.decode(jsonStr);
    List<TitleData> titleDataList =
        jsonData.map((item) => TitleData.fromJson(item)).toList();
    // 对 jsonList 进行处理
    //print('jsonList:' + titleDataList.length.toString());
    //print('jsonList name:' + stickerCategories[0].beauty_data![0].toString());

    for (int i = 0; i < titleDataList.length; i++) {
      TitleData title = titleDataList[i];
      title.data = await LocalDataManager.readFileList(title.assetsPath);
    }

    return titleDataList;
  }

  static Future<List<StickerData>> readFileList(String? path) async {
    List<StickerData> fileList = [];
    if (null == path) return fileList;
    //print('path:' + path);
    final manifest = await AssetManifest.loadFromAssetBundle(rootBundle);
    try {
      for (final key in manifest.listAssets()) {
        //print('path:' + path + ',key:' + key);
        if (key.startsWith(path) &&
            (key.endsWith('.zip') || key.endsWith('.model'))) {
          String name = "";
          String img = "";
          // 滤镜的后缀是.model
          if (key.endsWith('.zip')) {
            name = key.split('/').last.replaceAll('.zip', '');
            img = key.replaceAll(".zip", ".png");
          } else {
            name = key.split('/').last.replaceAll('.model', '');
            img = key.replaceAll(".model", ".png");
          }
          StickerData data = StickerData(name: name, img: img, path: key);
          //print("stickerdata:" + data.toString());
          fileList.add(data);
        }
      }
    } catch (e) {
      //print('Error loading asset files: $e');
    }
    return fileList;
  }
}
