class TitleData {
  /// 唯一标识
  int id;

  /// 对应头文件中的值
  int? code = 0;

  /// 一级菜单标题
  String title;

  /// tab 对应文件夹
  String? assetsPath;

  /// 贴纸
  List<StickerData>? data;
  List<dynamic>? subIds;

  /// 基础美颜
  List<BeautyData>? beauty_data;

  TitleData(
      {required this.id,
      required this.code,
      required this.title,
      required this.assetsPath,
      required this.subIds});

  @override
  String toString() {
    return 'TitleData{id: $id, code: $code, title: $title, assetsPath: $assetsPath}';
  }

  factory TitleData.fromJson(Map<String, dynamic> json) {
    TitleData titleData = TitleData(
      title: json['title'],
      id: json['id'],
      subIds:
          json['subIds'] == null ? null : List<dynamic>.from(json['subIds']),
      code: json['code'],
      assetsPath: json['assetsPath'],
    );

    try {
      titleData.beauty_data =
          List<BeautyData>.from(json['beauty_data']?.map((data) {
        return BeautyData.fromJson(data);
      }));
    } catch (e) {}

    return titleData;
  }
}

class StickerData {
  String name; // 素材名字
  String img; // 素材图片
  String path; // 素材包路径

  @override
  String toString() {
    return 'name: $name\nimg: $img\npath: $path';
  }

  StickerData({required this.name, required this.img, required this.path});

  factory StickerData.fromJson(Map<String, dynamic> json) {
    return StickerData(
      name: json['name'],
      img: json['img'],
      path: json['path'],
    );
  }
}

class BeautyData {
  String name; // 基础美颜
  int id; // 唯一标识
  int code; // 对应sdk值
  String? mapping_defn; // 3d微整形映射
  String? path; // 素材包路径
  int? mode; // 美颜模式
  double? beauty_param; // 美颜参数值
  String? exclusiveGroup; // 同组互斥项
  String icon_nor; // icon路径
  String icon_press;
  bool? slider_start_center = false; // 从中间滑
  bool? default_selected = false;
  List<BeautyData>? subDataSources;

  /// 滑块强度值
  int strength = 0;

  @override
  String toString() {
    return 'BeautyData{id：$id, name: $name, code: $code, icon_nor: $icon_nor, icon_press: $icon_press, mapping_defn：$mapping_defn}';
  } // icon路径

  BeautyData(
      {required this.name,
      required this.id,
      required this.code,
      required this.slider_start_center,
      required this.mapping_defn,
      required this.path,
      required this.mode,
      required this.beauty_param,
      required this.exclusiveGroup,
      required this.icon_nor,
      required this.strength,
      required this.icon_press,
      required this.default_selected,
      required this.subDataSources});

  factory BeautyData.fromJson(Map<String, dynamic> json) {
    return BeautyData(
      name: json['name'],
      id: json['id'],
      code: json['code'],
      strength: json['strength'] ?? 0,
      mapping_defn: json['mapping_defn'],
      path: json['path'],
      mode: json['mode'],
      beauty_param: (json['beauty_param'] as num?)?.toDouble(),
      exclusiveGroup: json['exclusive_group'],
      slider_start_center: json['slider_start_center'],
      default_selected: json['default_selected'],
      icon_nor: json['icon_nor'],
      icon_press: json['icon_press'],
      subDataSources: json['subDataSources'] == null
          ? null
          : List<BeautyData>.from(json['subDataSources'].map((data) {
              return BeautyData.fromJson(data);
            })),
    );
  }

  bool get hasSubDataSources =>
      subDataSources != null && subDataSources!.isNotEmpty;

  List<BeautyData> flatten() {
    return [
      this,
      if (hasSubDataSources)
        for (BeautyData item in subDataSources!) ...item.flatten(),
    ];
  }
}
