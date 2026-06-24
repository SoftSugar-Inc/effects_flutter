import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'Entity.dart';
import 'LocalDataManager.dart';
import 'StickerWidgetType.dart';

class StickerWidget extends StatefulWidget {
  final StickerWidgetType viewType;
  final String jsonData;

  /// 素材点击event
  final Function(TitleData titleData, StickerData stickerData, bool selected,
      double? strength) onClickMaterialItem;

  /// 基础美颜
  final Function(TitleData titleEntity, double strength) onProgressChanged;

  /// 滤镜、美妆
  final Function(BeautyData beautyData, double strength) onProgressChanged2;

  /// 风格妆
  final Function(TitleData titleEntity, StickerData stickerData,
      double strength, bool isFilter) onProgressChanged3;

  /// 清零按钮或清空贴纸按钮
  final Function(TitleData titleEntity) onClickClear;

  /// 重置
  final Function(TitleData titleEntity) onClickReset;

  /// None按钮
  final Function(TitleData titleEntity) onClickNone;

  static const double opacity = 0.7;

  /// 美妆默认强度
  static const double defMakeupStrength = 80.0;

  /// 滤镜默认强度
  static const double defFilterStrength = 80.0;

  /// 风格妆滤镜和美妆默认强度
  static const double defStyleStrength = 50.0;

  /// 基础美颜默认强度
  static const double defBeautyStrength = 0.0;

  // 构造函数
  const StickerWidget({
    super.key,
    required this.jsonData,
    required this.viewType,
    required this.onClickMaterialItem,
    required this.onProgressChanged,
    required this.onProgressChanged2,
    required this.onProgressChanged3,
    required this.onClickClear,
    required this.onClickNone,
    required this.onClickReset,
  });

  @override
  State<StatefulWidget> createState() {
    return _StickerWidget();
  }
}

class _StickerWidget extends State<StickerWidget> {
  List<TitleData> titleDataList = <TitleData>[]; // 数据源
  /// 控制反选
  Map<int, int> contentSelectedIndexMap = {};

  /// 存放seekbar key value <101 90>
  TitleData? currTitleData;
  BeautyData? currBeautyData;
  late StickerData currStickerData;

  // 默认选中美妆
  bool showFilter = false;

  Map<int, double> sliderValueMap = {};
  Map<int, double> defaultBeautySliderValueMap = {};
  Map<int, Map<String, double>> sliderValueMap2 = {
    // 自然
    0: {
      'filterStrength': 50,
      'makeupStrength': 50,
    },
    // 轻妆
    1: {
      'filterStrength': 50,
      'makeupStrength': 50,
    },
    // 流行
    2: {
      'filterStrength': 50,
      'makeupStrength': 50,
    }
  };
  Map<int, BeautyData> tabBarSelectedMap = {};
  Map<int, int> beautySubSelectedIndexMap = {};
  Map<int, BeautyData> beautySubSelectedMap = {};
  BeautyData? expandedBeautyParent;

  @override
  void initState() {
    super.initState();
    getData();
  }

  void getData() async {
    if (widget.jsonData.isEmpty) return;
    List<TitleData> list =
        await LocalDataManager.loadJsonData(widget.viewType, widget.jsonData);
    setState(() {
      titleDataList = list;

      // 初始currData...
      switch (widget.viewType) {
        case StickerWidgetType.beauty:
          for (int i = 0; i < titleDataList.length; i++) {
            TitleData itemTitle = titleDataList[i];
            BeautyData firstBeautyData = itemTitle.beauty_data![0];
            contentSelectedIndexMap[itemTitle.id] =
                firstBeautyData.hasSubDataSources ? -1 : 0;
            for (BeautyData item in itemTitle.beauty_data!) {
              _cacheBeautySliderValues(item);
              _initBeautySubSelection(item);
            }
            if (i == 0 && !firstBeautyData.hasSubDataSources) {
              currBeautyData = firstBeautyData;
            }
          }
          break;
        case StickerWidgetType.makeup:
        case StickerWidgetType.filter:
        case StickerWidgetType.style:
        case StickerWidgetType.sticker:
          // 默认不选中
          for (int i = 0; i < titleDataList.length; i++) {
            TitleData itemTitle = titleDataList[i];
            contentSelectedIndexMap[itemTitle.id] = -1;
            sliderValueMap[itemTitle.id] = StickerWidget.defMakeupStrength;
            if (i == 0) currTitleData = itemTitle;
          }
          break;
      }

      if (widget.viewType == StickerWidgetType.beauty) {
        // 基础美颜初始化seekbar
        for (int i = 0; i < titleDataList.length; i++) {
          TitleData itemTitle = titleDataList[i];
          if (i == 0) currTitleData = itemTitle;
          if (itemTitle.beauty_data != null &&
              itemTitle.beauty_data!.isNotEmpty) {
            BeautyData firstBeautyData = itemTitle.beauty_data![0];
            if (!firstBeautyData.hasSubDataSources) {
              tabBarSelectedMap[i] = firstBeautyData;
            }
          }
          // if (itemTitle.beauty_data != null) {
          //   for (BeautyData data in itemTitle.beauty_data!) {
          //     sliderValueMap[data.id] = 0;
          //   }
          // }
        }
      } else {}
    });
  }

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        // Slider 地方
        SizedBox(
          height: 40,
          child: Visibility(
            visible: controlSliderVisible(),
            child: SizedBox(
              height: 40,
              width: 350,
              child: Row(
                children: [
                  Visibility(
                    visible: widget.viewType == StickerWidgetType.style,
                    child: Row(
                      children: [
                        Material(
                          // 滤镜
                          color: Colors.transparent,
                          child: GestureDetector(
                            onTap: () {
                              setState(() {
                                showFilter = true;
                              });
                            },
                            child: Image.asset(
                              showFilter
                                  ? 'assets/preview/ic_style_filter_press.png'
                                  : 'assets/preview/ic_style_filter.png',
                              width: 25,
                            ),
                          ),
                        ),
                        // 美妆
                        Material(
                          color: Colors.transparent,
                          child: IconButton(
                            onPressed: () {
                              setState(() {
                                showFilter = false;
                              });
                            },
                            icon: Image.asset(
                              //
                              !showFilter
                                  ? 'assets/preview/ic_style_makeup_press.png'
                                  : 'assets/preview/ic_style_makeup.png',
                              width: 25,
                            ),
                          ),
                        )
                      ],
                    ),
                  ),
                  // 美妆
                  Expanded(
                    child: SliderTheme(
                      data: SliderThemeData(
                        thumbColor: Colors.white,
                        activeTrackColor: Colors.white,
                        inactiveTrackColor: Colors.white.withOpacity(0.5),
                      ),
                      child: Material(
                        color: Colors.transparent,
                        child: Row(children: [
                          Expanded(
                            child: Slider(
                              value: roundDouble(getSliderValue()),
                              label: roundDouble(getSliderValue()).toString(),
                              min: setSliderMinValue(),
                              max: 100.0,
                              divisions: 100,
                              onChanged: (double value) {
                                SliderOnChange(value);
                              },
                            ),
                          ),
                          SizedBox(
                            width: 44,
                            child: Text(
                              roundDouble(getSliderValue()).toString(),
                              textAlign: TextAlign.right,
                            ),
                          ),
                        ]),
                      ),
                    ),
                  )
                ],
              ),
            ),
          ),
        ),
        Container(
          color: Colors.black.withOpacity(StickerWidget.opacity),
          alignment: Alignment.bottomCenter,
          height: 190,
          child: DefaultTabController(
              length: titleDataList.length,
              child: Material(
                  child: Column(
                children: [
                  Container(
                      color: Colors.black.withOpacity(StickerWidget.opacity),
                      child: Row(children: [
                        Visibility(
                          visible: widget.viewType == StickerWidgetType.sticker,
                          child: IconButton(
                            onPressed: () {
                              onClickZero(true);
                            },
                            icon: Image.asset(
                              'assets/preview/close_sticker.png',
                              width: 20,
                            ),
                          ),
                        ),
                        Expanded(
                          child: TabBar(
                              // 指示器的宽度
                              indicatorSize: TabBarIndicatorSize.label,
                              onTap: (tabIndex) {
                                onClickTabBarItem(tabIndex);
                              },
                              // 选中的颜色
                              labelColor: Colors.white,
                              unselectedLabelColor: Colors.white,
                              indicatorColor: Colors.white,
                              isScrollable: true,
                              tabs: [
                                for (int i = 0; i < titleDataList.length; i++)
                                  Tab(
                                    child: Text(titleDataList[i].title),
                                  )
                              ]),
                        ),
                      ])),
                  Container(
                    alignment: Alignment.center,
                    color: Colors.black.withOpacity(StickerWidget.opacity),
                    // listview背景颜色
                    child: IndexedStack(
                      index: null == currTitleData ? 0 : currTitleData?.id,
                      children: [
                        // 注意：这个写法，for循环生成一个子项列表
                        for (int i = 0; i < titleDataList.length; i++)
                          buildListView(i)
                      ],
                    ),
                  ),
                  Expanded(
                      child: Container(
                    alignment: Alignment.topLeft,
                    color: Colors.black.withOpacity(StickerWidget.opacity),
                    child: Row(
                        mainAxisAlignment: MainAxisAlignment.spaceBetween,
                        children: [
                          Visibility(
                            visible: widget.viewType ==
                                    StickerWidgetType.beauty ||
                                widget.viewType == StickerWidgetType.makeup ||
                                widget.viewType == StickerWidgetType.style ||
                                widget.viewType == StickerWidgetType.filter,
                            child: ElevatedButton.icon(
                                onPressed: () {
                                  onClickZero(true);
                                },
                                style: ElevatedButton.styleFrom(
                                    backgroundColor: Colors.transparent,
                                    shadowColor: Colors.transparent,
                                    foregroundColor: Colors.white,
                                    // 设置按钮文字颜色
                                    textStyle: const TextStyle(
                                        color: Colors.white, fontSize: 13)),
                                icon: Image.asset(
                                  'assets/preview/ic_zero.png',
                                  width: 15,
                                ),
                                label: const Text('清零')),
                          ),
                          Visibility(
                            visible:
                                widget.viewType == StickerWidgetType.beauty,
                            child: ElevatedButton.icon(
                                onPressed: () {
                                  onClickReset();
                                },
                                style: ElevatedButton.styleFrom(
                                    backgroundColor: Colors.transparent,
                                    shadowColor: Colors.transparent,
                                    foregroundColor: Colors.white,
                                    // 设置按钮文字颜色
                                    textStyle: const TextStyle(
                                        color: Colors.white, fontSize: 13)),
                                icon: Image.asset(
                                  'assets/preview/ic_reset.png',
                                  width: 15,
                                ),
                                label: const Text('重置')),
                          ),
                        ]),
                  ))
                ],
              ))),
        ),
      ],
    );
  }

  double setSliderMinValue() {
    double min = 0;
    if (currBeautyData?.slider_start_center == true) {
      min = -100;
    }
    return min;
  }

  Widget buildListView(
    int tabIndex,
  ) {
    if (widget.viewType == StickerWidgetType.beauty) {
      return buildBeautyListView(tabIndex);
    } else {
      return buildStickerListView(tabIndex);
    }
  }

  Widget buildStickerListView(
    int tabIndex,
  ) {
    if (widget.viewType == StickerWidgetType.beauty) {
      //print('buildBeautyListView');
      return buildBeautyListView(tabIndex);
    }
    TitleData titleData = titleDataList[tabIndex];
    return Offstage(
        offstage: currTitleData?.id != tabIndex,
        child: SizedBox(
          height: 80,
          child: ListView.builder(
              itemCount: titleData.data?.length, // listView size
              scrollDirection: Axis.horizontal,
              itemBuilder: (context, subIndex) {
                StickerData stickerData = titleData.data![subIndex];
                if ((widget.viewType == StickerWidgetType.makeup) &&
                    subIndex == 0) {
                  return Row(
                    children: [
                      GestureDetector(
                        onTap: () {
                          onClickNone();
                        },
                        child: SizedBox(
                          width: 50,
                          child: Column(
                            mainAxisAlignment: MainAxisAlignment.center,
                            children: [
                              Image.asset(
                                'assets/preview/ic_makeup_null.png',
                                width: 40,
                              ),
                              const Text(
                                'None',
                                style: TextStyle(
                                    fontSize: 11, color: Colors.white),
                              )
                            ],
                          ),
                        ),
                      ),
                      buildCell(tabIndex, subIndex, titleData, stickerData),
                    ],
                  );
                } else {
                  // item 数据设置
                  return buildCell(tabIndex, subIndex, titleData, stickerData);
                }
              }),
        ));
  }

  InkWell buildCell(int tabIndex, int subIndex, TitleData titleData,
      StickerData stickerData) {
    return InkWell(
        onTap: () {
          onMaterialClickListItem(tabIndex, subIndex, titleData, stickerData);
        },
        child: Container(
          alignment: Alignment.center,
          width: 85, // listview item的宽度
          child: ListTile(
              title: Column(
                  mainAxisAlignment: MainAxisAlignment.center,
                  children: [
                Container(
                  decoration: BoxDecoration(
                      border: Border.all(
                    color: contentSelectedIndexMap[tabIndex] == subIndex
                        ? const Color.fromRGBO(210, 149, 244, 1.0)
                        : Colors.transparent,
                    width: 2.0,
                  )),
                  child: Image.asset(
                    stickerData.img,
                    width: 40,
                    height: 40,
                    errorBuilder: (BuildContext context, Object exception,
                        StackTrace? stackTrace) {
                      // 加载失败
                      return Container(
                        width: 40,
                        height: 40,
                        color: Colors.grey, // 图片加载失败时显示的默认颜色
                      );
                    },
                  ),
                ),
                Text(
                  buildName(stickerData),
                  overflow: TextOverflow.ellipsis,
                  maxLines: 1,
                  style: const TextStyle(fontSize: 13, color: Colors.white),
                )
              ])),
        ));
  }

  String buildName(StickerData stickerData) {
    String name = "";
    String prefix = "filter_style_";
    if (stickerData.name.startsWith(prefix)) {
      name = stickerData.name.substring(prefix.length);
    }
    return name;
  }

  void _cacheBeautySliderValues(BeautyData beautyData) {
    for (BeautyData item in beautyData.flatten()) {
      double strength = item.strength.toDouble();
      sliderValueMap[item.id] = strength;
      defaultBeautySliderValueMap[item.id] = strength;
    }
  }

  void _initBeautySubSelection(BeautyData beautyData) {
    if (!beautyData.hasSubDataSources) return;
    int index = beautyData.subDataSources!
        .indexWhere((item) => item.default_selected == true);
    if (index >= 0) {
      beautySubSelectedIndexMap[beautyData.id] = index;
      beautySubSelectedMap[beautyData.id] = beautyData.subDataSources![index];
    } else {
      beautySubSelectedIndexMap.remove(beautyData.id);
      beautySubSelectedMap.remove(beautyData.id);
    }
  }

  void _applyBeautyData(BeautyData beautyData) {
    double strength =
        sliderValueMap[beautyData.id] ?? beautyData.strength.toDouble();
    widget.onProgressChanged2(beautyData, strength);
  }

  void _setBeautySliderValue(BeautyData beautyData, double value) {
    sliderValueMap[beautyData.id] = value;
    beautyData.strength = roundDouble(value).toInt();
  }

  void _clearBeautySliderValues(Iterable<BeautyData> items) {
    for (BeautyData beautyItem in _flattenBeautyItems(items)) {
      _setBeautySliderValue(beautyItem, 0);
    }
  }

  Iterable<BeautyData> _flattenBeautyItems(Iterable<BeautyData> items) sync* {
    for (BeautyData item in items) {
      for (BeautyData beautyItem in item.flatten()) {
        yield beautyItem;
      }
    }
  }

  List<BeautyData> _exclusiveBeautyPeers(
    BeautyData beautyData, {
    Iterable<BeautyData>? scopeItems,
  }) {
    String? group = beautyData.exclusiveGroup;
    if (group == null || group.isEmpty || currTitleData?.beauty_data == null) {
      return [];
    }
    Iterable<BeautyData> sourceItems =
        scopeItems ?? currTitleData!.beauty_data!;
    return _flattenBeautyItems(sourceItems)
        .where(
            (item) => item.id != beautyData.id && item.exclusiveGroup == group)
        .toList();
  }

  void _resetExclusiveBeautyPeerSliders(
    BeautyData beautyData, {
    Iterable<BeautyData>? scopeItems,
  }) {
    for (BeautyData item
        in _exclusiveBeautyPeers(beautyData, scopeItems: scopeItems)) {
      _setBeautySliderValue(item, 0);
    }
  }

  void _clearExclusiveBeautyPeerEffects(
    BeautyData beautyData, {
    Iterable<BeautyData>? scopeItems,
  }) {
    for (BeautyData item
        in _exclusiveBeautyPeers(beautyData, scopeItems: scopeItems)) {
      widget.onProgressChanged2(item, 0);
    }
  }

  bool _isBaseBeautyTitle(TitleData titleData) {
    return titleData.id == 0 || titleData.title == "基础美颜";
  }

  bool _hasPositiveBeautyStrength(BeautyData beautyData) {
    return (sliderValueMap[beautyData.id] ?? beautyData.strength.toDouble()) >
        0;
  }

  bool _isBaseBeautyItemActive(BeautyData beautyData) {
    if (beautyData.hasSubDataSources) {
      if (beautyData.code == 101) {
        return false;
      }
      BeautyData? selectedSubData = beautySubSelectedMap[beautyData.id];
      return selectedSubData != null &&
          _hasPositiveBeautyStrength(selectedSubData);
    }
    return _hasPositiveBeautyStrength(beautyData);
  }

  /// 基础美颜listView
  Widget buildBeautyListView(
    int tabIndex,
  ) {
    TitleData titleData = titleDataList[tabIndex];
    return Offstage(
        offstage: currTitleData?.id != tabIndex,
        child: SizedBox(
          height: 80,
          child: expandedBeautyParent == null
              ? _buildBeautyItemRow(
                  titleData.beauty_data ?? [],
                  contentSelectedIndexMap[tabIndex] ?? 0,
                  (beautyData, subIndex) {
                    onClickBeautyListItem(beautyData, tabIndex, subIndex);
                  },
                  isSelected: _isBaseBeautyTitle(titleData)
                      ? (beautyData, _) => _isBaseBeautyItemActive(beautyData)
                      : null,
                )
              : Row(
                  children: [
                    _buildBeautyBackItem(expandedBeautyParent!),
                    Expanded(
                      child: _buildBeautyItemRow(
                        expandedBeautyParent!.subDataSources ?? [],
                        beautySubSelectedIndexMap[expandedBeautyParent!.id] ??
                            -1,
                        (beautyData, subIndex) {
                          onClickBeautySubListItem(
                              expandedBeautyParent!, beautyData, subIndex);
                        },
                      ),
                    ),
                  ],
                ),
        ));
  }

  Widget _buildBeautyBackItem(BeautyData parentData) {
    return InkWell(
      onTap: () {
        setState(() {
          expandedBeautyParent = null;
        });
      },
      child: Container(
        alignment: Alignment.center,
        width: 75,
        child: ListTile(
          title: Column(
            mainAxisAlignment: MainAxisAlignment.center,
            children: [
              const Icon(
                Icons.arrow_back_ios_new,
                size: 24,
                color: Colors.white,
              ),
              const SizedBox(height: 10),
              Text(
                parentData.name,
                overflow: TextOverflow.ellipsis,
                maxLines: 1,
                style: const TextStyle(fontSize: 11, color: Colors.white),
              )
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildBeautyItemRow(List<BeautyData> items, int selectedIndex,
      void Function(BeautyData beautyData, int index) onTap,
      {bool Function(BeautyData beautyData, int index)? isSelected}) {
    return SizedBox(
      height: 75,
      child: ListView.builder(
          itemCount: items.length,
          scrollDirection: Axis.horizontal,
          itemBuilder: (context, index) {
            BeautyData beautyData = items[index];
            bool selected =
                isSelected?.call(beautyData, index) ?? selectedIndex == index;
            String imgPath =
                selected ? beautyData.icon_press : beautyData.icon_nor;
            return InkWell(
                onTap: () {
                  onTap(beautyData, index);
                },
                child: Container(
                  alignment: Alignment.center,
                  width: 85,
                  child: ListTile(
                      title: Column(
                          mainAxisAlignment: MainAxisAlignment.center,
                          children: [
                        Image.asset(
                          imgPath,
                          width: 40,
                          height: 40,
                          errorBuilder: (BuildContext context, Object exception,
                              StackTrace? stackTrace) {
                            return Container(
                              width: 40,
                              height: 40,
                              color: Colors.grey,
                            );
                          },
                        ),
                        Text(
                          beautyData.name,
                          overflow: TextOverflow.ellipsis,
                          maxLines: 1,
                          style: const TextStyle(
                              fontSize: 11, color: Colors.white),
                        )
                      ])),
                ));
          }),
    );
  }

  void onClickBeautyListItem(
      BeautyData beautyData, int tabIndex, int subIndex) {
    setState(() {
      if (beautyData.hasSubDataSources) {
        expandedBeautyParent = beautyData;
        currBeautyData = beautySubSelectedMap[beautyData.id];
      } else {
        expandedBeautyParent = null;
        currBeautyData = beautyData;
        tabBarSelectedMap[currTitleData!.id] = currBeautyData!;
        if (contentSelectedIndexMap[tabIndex] != subIndex) {
          contentSelectedIndexMap[tabIndex] = subIndex;
        }
      }
    });
  }

  void onClickBeautySubListItem(
      BeautyData parentData, BeautyData beautyData, int subIndex) {
    currBeautyData = beautyData;
    setState(() {
      beautySubSelectedIndexMap[parentData.id] = subIndex;
      beautySubSelectedMap[parentData.id] = beautyData;
      tabBarSelectedMap[currTitleData!.id] = currBeautyData!;
      int parentIndex = currTitleData!.beauty_data
              ?.indexWhere((item) => item.id == parentData.id) ??
          -1;
      if (parentIndex >= 0) {
        contentSelectedIndexMap[currTitleData!.id] = parentIndex;
      }
    });
  }

  // tabBar item click
  void onClickTabBarItem(int tabIndex) {
    setState(() {
      currTitleData = titleDataList[tabIndex];
      expandedBeautyParent = null;

      // 基础美颜时候记录
      if (widget.viewType == StickerWidgetType.beauty) {
        if (tabBarSelectedMap[tabIndex] != null) {
          currBeautyData = tabBarSelectedMap[tabIndex]!;
        } else {
          currBeautyData = null;
        }
      }
    });
  }

  // sticker listView item click
  void onMaterialClickListItem(int tabIndex, int subIndex, TitleData titleData,
      StickerData stickerData) {
    setState(() {
      // 已选中,添加反选
      if (contentSelectedIndexMap[tabIndex] == subIndex) {
        contentSelectedIndexMap[tabIndex] = -1;
        sliderValueMap[tabIndex] = StickerWidget.defMakeupStrength;
      } else {
        // 选中
        if (widget.viewType == StickerWidgetType.filter) {
          //sliderValueMap.forEach((key, value) {
          //  sliderValueMap[key] = StickerWidget.defFilterStrength;
          //});
          contentSelectedIndexMap.forEach((key, value) {
            contentSelectedIndexMap[key] = -1;
          });
        }
        if (widget.viewType == StickerWidgetType.style ||
            widget.viewType == StickerWidgetType.sticker) {
          contentSelectedIndexMap.forEach((key, value) {
            contentSelectedIndexMap[key] = -1;
          });
          sliderValueMap2.forEach((key, value) {
            sliderValueMap2[key]!['filterStrength'] =
                StickerWidget.defStyleStrength;
            sliderValueMap2[key]!['makeupStrength'] =
                StickerWidget.defStyleStrength;
          });

          showFilter = false;
        }
        contentSelectedIndexMap[tabIndex] = subIndex;
        currStickerData = stickerData;
      }
    });
    widget.onClickMaterialItem(
        titleData,
        stickerData,
        contentSelectedIndexMap[tabIndex] == subIndex,
        sliderValueMap[currTitleData?.id]);
  }

  // 获取到滑块的值
  double getSliderValue() {
    if (currTitleData == null) return 0.0;
    if (widget.viewType == StickerWidgetType.beauty) {
      return currBeautyData == null ? 0 : sliderValueMap[currBeautyData?.id]!;
    } else if (widget.viewType == StickerWidgetType.style) {
      double styleValue = 0;
      if (showFilter) {
        styleValue = (currTitleData == null
            ? 0
            : sliderValueMap2[currTitleData?.id]!['filterStrength']!);
      } else {
        styleValue = (currTitleData == null
            ? 0
            : sliderValueMap2[currTitleData?.id]!['makeupStrength']!);
      }
      return styleValue;
    } else {
      double value =
          double.parse(sliderValueMap[currTitleData?.id]!.toStringAsFixed(0));
      return value;
    }
  }

  double roundDouble(double value) {
    return double.parse(value.toStringAsFixed(0));
  }

  // 滑块滑动监听
  void SliderOnChange(double value) {
    if (widget.viewType == StickerWidgetType.beauty) {
      BeautyData beautyData = currBeautyData!;
      setState(() {
        if (currBeautyData!.id == 6051) {
          // 虚化1
          sliderValueMap[6052] = 0;
        }
        if (currBeautyData!.id == 6052) {
          // 虚化2
          sliderValueMap[6051] = 0;
        }
        _resetExclusiveBeautyPeerSliders(
          beautyData,
          scopeItems: expandedBeautyParent?.subDataSources,
        );
        _setBeautySliderValue(currBeautyData!, value);
      });
      _clearExclusiveBeautyPeerEffects(
        beautyData,
        scopeItems: expandedBeautyParent?.subDataSources,
      );
      widget.onProgressChanged2(beautyData, value);
    } else {
      setState(() {
        if (widget.viewType == StickerWidgetType.style) {
          // 风格妆
          if (showFilter) {
            sliderValueMap2[currTitleData?.id]!['filterStrength'] = value;
          } else {
            sliderValueMap2[currTitleData?.id]!['makeupStrength'] = value;
          }
          widget.onProgressChanged3(
              currTitleData!, currStickerData, value, showFilter);
        } else {
          widget.onProgressChanged(currTitleData!, value); // 美妆
          // 美妆是tabbar item 1个滑块
          sliderValueMap[currTitleData!.id] = value;
        }
      });
    }
  }

  void onClickNone() {
    widget.onClickClear(currTitleData!);
    setState(() {
      contentSelectedIndexMap[currTitleData!.id] = -1;
      sliderValueMap[currTitleData!.id] = StickerWidget.defMakeupStrength;
    });
  }

  // 点清零 or 贴纸view中的清空全部 clearAll清空全部 clearAll:false清空当前tab如美妆
  void onClickZero(bool clearAll) {
    widget.onClickClear(currTitleData!);
    setState(() {
      if (widget.viewType == StickerWidgetType.makeup) {
        contentSelectedIndexMap[currTitleData!.id] = -1;
        sliderValueMap[currTitleData!.id] = StickerWidget.defMakeupStrength;
      } else if (widget.viewType != StickerWidgetType.beauty) {
        contentSelectedIndexMap.forEach((key, value) {
          contentSelectedIndexMap[key] = -1;
        });
      }

      // 美妆view中将滑块默认值reset为80
      if (widget.viewType == StickerWidgetType.filter) {
        sliderValueMap.forEach((key, value) {
          sliderValueMap[key] = StickerWidget.defMakeupStrength;
        });
      }

      /// 基础美颜清零，只清空当前tab下的小类
      if (widget.viewType == StickerWidgetType.beauty) {
        for (TitleData titleData in titleDataList) {
          if (currTitleData!.id == titleData.id) {
            _clearBeautySliderValues(titleData.beauty_data ?? []);
            for (BeautyData item in titleData.beauty_data ?? []) {
              if (item.hasSubDataSources) {
                beautySubSelectedIndexMap.remove(item.id);
                beautySubSelectedMap.remove(item.id);
              }
            }
            tabBarSelectedMap.remove(titleData.id);
            contentSelectedIndexMap[titleData.id] = -1;
            currBeautyData = null;
          }
        }
      }

      ///
      if (widget.viewType == StickerWidgetType.style) {
        sliderValueMap.forEach((key, value) {
          sliderValueMap[key] = StickerWidget.defBeautyStrength;
        });
      }
    });
  }

  // 点清零 or 贴纸view中的清空全部 clearAll清空全部 clearAll:false清空当前tab如美妆
  void onClickReset() {
    widget.onClickReset(currTitleData!);
    bool keepExpandedBeautyMenu = expandedBeautyParent != null;
    TitleData itemTitle = currTitleData!;
    for (BeautyData item in itemTitle.beauty_data ?? []) {
      for (BeautyData beautyItem in item.flatten()) {
        _setBeautySliderValue(
          beautyItem,
          defaultBeautySliderValueMap[beautyItem.id] ??
              beautyItem.strength.toDouble(),
        );
      }
      _initBeautySubSelection(item);
    }
    if (widget.viewType == StickerWidgetType.beauty &&
        itemTitle.beauty_data != null &&
        itemTitle.beauty_data!.isNotEmpty) {
      BeautyData firstBeautyData = itemTitle.beauty_data![0];
      contentSelectedIndexMap[itemTitle.id] =
          firstBeautyData.hasSubDataSources ? -1 : 0;
      if (firstBeautyData.hasSubDataSources) {
        tabBarSelectedMap.remove(itemTitle.id);
      } else {
        tabBarSelectedMap[itemTitle.id] = firstBeautyData;
      }
      expandedBeautyParent =
          keepExpandedBeautyMenu && firstBeautyData.hasSubDataSources
              ? firstBeautyData
              : null;
      currBeautyData = expandedBeautyParent == null
          ? tabBarSelectedMap[itemTitle.id]
          : beautySubSelectedMap[expandedBeautyParent!.id];
    }
    setState(() {});
    if (widget.viewType == StickerWidgetType.beauty && currBeautyData != null) {
      _applyBeautyData(currBeautyData!);
    }
  }

  // 显示
  bool controlSliderVisible() {
    if (widget.viewType == StickerWidgetType.beauty) {
      return currBeautyData != null;
    }
    bool flag1 = (widget.viewType == StickerWidgetType.makeup ||
        widget.viewType == StickerWidgetType.filter ||
        widget.viewType == StickerWidgetType.beauty ||
        widget.viewType == StickerWidgetType.style);
    bool flag2 = true;
    if (contentSelectedIndexMap[currTitleData?.id] == -1) {
      flag2 = false;
    }
    return flag1 && flag2;
  }
}
