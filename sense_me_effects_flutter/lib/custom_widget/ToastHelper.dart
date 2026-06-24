import 'package:flutter/material.dart';
import 'dart:async';
import 'package:sense_me_effects_flutter/custom_widget/STTriggerAction.dart';

class ToastHelper {
  static const int _customEventScreenTap = 0x10000;
  static const int _customEventScreenDoubleTap = 0x20000;
  static const style = TextStyle(
    color: Colors.white,
    fontSize: 14.0,
    decoration: TextDecoration.none,
  );
  // 生成widget
  Widget makeWidget(icon, text) {
    return Center(
      child: Container(
        decoration: BoxDecoration(
          color: Colors.lightBlue,
          borderRadius: const BorderRadius.all(Radius.circular(4.0)),
          //设置四周边框
          border: Border.all(width: 1, color: Colors.grey),
        ),
        padding: const EdgeInsets.symmetric(vertical: 5.0, horizontal: 10.0),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            // 图标或图片
            Container(
              margin: const EdgeInsets.only(left: 2.0, right: 4.0),
              child: Image.asset(
                icon,
                width: 28.0,
                height: 28.0,
              ),
            ),
            Text(
              text,
              style: style,
            ),
          ],
        ),
      ),
    );
  }

  // info
  void showInfoToast(BuildContext context, String text, String icon) {
    Widget widget = makeWidget(icon, text);
    var entry = OverlayEntry(
      builder: (_) => widget,
    );

    Overlay.of(context).insert(entry);
    Timer(const Duration(seconds: 2), () {
      entry.remove();
    });
  }

  // info
  void showTriggerToast(BuildContext context, var triggerAction) {
    print('native triggerAction: $triggerAction');
    final int action = _triggerValue(triggerAction, 'action');
    final int handAction = _triggerValue(triggerAction, 'handAction');
    final int customAction = _triggerValue(triggerAction, 'customAction');
    final List<_TriggerToastItem> items = [];

    if (_hasAction(action, STTriggerAction.ST_MOBILE_EYE_BLINK)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_blink.png', '请眨眨眼'));
    }
    if (_hasAction(action, STTriggerAction.ST_MOBILE_MOUTH_AH)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_mouth.png', '请张张嘴'));
    }
    if (_hasAction(action, STTriggerAction.ST_MOBILE_HEAD_YAW)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_shake.png', '请摇摇头'));
    }
    if (_hasAction(action, STTriggerAction.ST_MOBILE_HEAD_PITCH)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_nod.png', '请点点头'));
    }
    if (_hasAction(action, STTriggerAction.ST_MOBILE_BROW_JUMP)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_frown.png', '请挑挑眉'));
    }
    if (_hasAction(action, STTriggerAction.ST_MOBILE_FACE_LIPS_UPWARD)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_lips_upward.png', '嘴角上扬'));
    }
    if (_hasAction(action, STTriggerAction.ST_MOBILE_FACE_LIPS_POUTED)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_lips_pouted.png', '请嘟嘴'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_PALM)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_palm_selected.png', '请伸手掌'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_LOVE)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_heart_hand_selected.png', '请双手比心'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_HOLDUP)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_palm_up_selected.png', '请托个手'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_CONGRATULATE)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_congratulate_selected.png', '请抱个拳'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_FINGER_HEART)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_finger_heart_selected.png', '请单手比心'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_GOOD)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_thumb_selected.png', '请比个赞'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_OK)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_ok_selected.png', '请亮出OK手势'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_SCISSOR)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_scissor_selected.png', '请比个剪刀手'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_PISTOL)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_pistol_selected.png', '请比个手枪'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_FINGER_INDEX)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_one_finger_selected.png', '请伸出食指'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_FIST)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_blink.png', '请举起拳头'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_666)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_sixsixsix_selected.png', '请亮出666手势'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_BLESS)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_handbless_selected.png', '请双手合十'));
    }
    if (_hasAction(handAction, STTriggerAction.ST_MOBILE_HAND_ILOVEYOU)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_love_selected.png', '请亮出我爱你手势'));
    }
    if (_hasAction(customAction, _customEventScreenTap)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_first_selected.png', '请点击屏幕'));
    }
    if (_hasAction(customAction, _customEventScreenDoubleTap)) {
      items.add(const _TriggerToastItem(
          'assets/trigger_icon/ic_trigger_first_selected.png', '请双击屏幕'));
    }

    if (items.isNotEmpty) {
      Widget widget = _makeTriggerWidget(items);
      var entry = OverlayEntry(
        builder: (_) => widget,
      );

      Overlay.of(context).insert(entry);
      Timer(const Duration(seconds: 2), () {
        entry.remove();
      });
    }
  }

  Widget _makeTriggerWidget(List<_TriggerToastItem> items) {
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: items
            .map((item) => Padding(
                  padding: const EdgeInsets.symmetric(vertical: 3.0),
                  child: makeWidget(item.icon, item.text),
                ))
            .toList(),
      ),
    );
  }

  bool _hasAction(int value, int flag) {
    return (value & flag) > 0;
  }

  int _triggerValue(dynamic triggerAction, String key) {
    if (triggerAction is Map) {
      return _asInt(triggerAction[key]);
    }
    return key == 'action' ? _asInt(triggerAction) : 0;
  }

  int _asInt(dynamic value) {
    if (value is int) {
      return value;
    }
    if (value is num) {
      return value.toInt();
    }
    return 0;
  }
}

class _TriggerToastItem {
  final String icon;
  final String text;

  const _TriggerToastItem(this.icon, this.text);
}
