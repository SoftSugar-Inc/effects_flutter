package com.example.st_mobile_flutter_plugin;

import androidx.annotation.NonNull;
import io.flutter.embedding.engine.plugins.FlutterPlugin;
import io.flutter.embedding.engine.plugins.activity.ActivityAware;
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding;
import io.flutter.plugin.common.MethodCall;
import io.flutter.plugin.common.MethodChannel;
import io.flutter.plugin.common.MethodChannel.MethodCallHandler;
import io.flutter.plugin.common.MethodChannel.Result;
import android.app.Activity;
import android.graphics.SurfaceTexture;
import android.util.Log;
import android.util.LongSparseArray;

import com.blankj.utilcode.util.LogUtils;
import com.softsugar.sensear.STCommonNative;
import com.softsugar.sensear.model.STEffect3DBeautyPartInfo;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import io.flutter.view.TextureRegistry;

public class STMobileFlutterPlugin implements FlutterPlugin, ActivityAware, MethodCallHandler {
  /// The MethodChannel that will the communication between Flutter and native Android
  ///
  /// This local reference serves to register the plugin with the Flutter Engine and unregister it
  /// when the Flutter Engine is detached from the Activity
  private static final String TAG = "STMobileFlutterPlugin";
  private MethodChannel channel;
  STEffect3DBeautyPartInfo[] beautyPartInfos;

  private TextureRegistry textures ;
  private LongSparseArray<STEffectsRender> renders = new LongSparseArray<>();
  private STEffectsRender mSTEffectsRender;
  private long mRenderTextureId = -1;
  private Activity activity;
  private SurfaceTexture mSurfaceTexture;
  private int mDefaultSurfaceWidth = AppConfig.DEFAULT_WIDTH;
  private int mDefaultSurfaceHeight = AppConfig.DEFAULT_HEIGHT;
  private boolean mLogSwitch = true;

  @Override
  public void onAttachedToEngine(@NonNull FlutterPluginBinding flutterPluginBinding) {
    channel = new MethodChannel(flutterPluginBinding.getBinaryMessenger(), "s_t_mobile_flutter_plugin");
    channel.setMethodCallHandler(this);

    // 参考flutter官方提供的video_playe插件源码
    this.textures = flutterPluginBinding.getTextureRegistry();
  }

  @Override
  public void onMethodCall(@NonNull MethodCall call, @NonNull Result result) {

    Map<String, Number> arguments = (Map<String, Number>) call.arguments;
    if (call.method.equals("initialiseWrapper")) {
      TextureRegistry.SurfaceTextureEntry entry = textures.createSurfaceTexture();
      mSurfaceTexture = entry.surfaceTexture();
      byte[] licBuffer = call.argument("buffer");
      boolean enableNativeCamera = call.argument("enableNativeCamera");
      mSurfaceTexture.setDefaultBufferSize(mDefaultSurfaceWidth, mDefaultSurfaceHeight);
      LogUtils.getConfig()
              .setLogSwitch(mLogSwitch)
              .setBorderSwitch(false)
              .setLogHeadSwitch(true)
              .setGlobalTag("SoftSugarLog");
      mSTEffectsRender = new STEffectsRender();
      mSTEffectsRender.checkLicenseFromBuffer(activity.getApplicationContext(), licBuffer);
      mSTEffectsRender.enableCamera(enableNativeCamera);
      mSTEffectsRender.initFromBuffer(activity.getApplicationContext(), 0, null, mSurfaceTexture);
      renders.put(entry.id(), mSTEffectsRender);

      result.success(entry.id());

    } if (call.method.equals("authenticate")) {
      TextureRegistry.SurfaceTextureEntry entry = textures.createSurfaceTexture();
      mSurfaceTexture = entry.surfaceTexture();
      byte[] licBuffer = call.argument("buffer");
      mSurfaceTexture.setDefaultBufferSize(mDefaultSurfaceWidth, mDefaultSurfaceHeight);
      mSTEffectsRender = new STEffectsRender();
      mSTEffectsRender.checkLicenseFromBuffer(activity.getApplicationContext(), licBuffer);
      mRenderTextureId = entry.id();
      renders.put(entry.id(), mSTEffectsRender);
      result.success(entry.id());

    } else if (call.method.equals("releaseSources")) {
      if (mSTEffectsRender != null) {
        mSTEffectsRender.release();
        mSTEffectsRender = null;
      }
      renders.remove(mRenderTextureId);
      mRenderTextureId = -1;
      result.success(null);

    } else if (call.method.equals("addSubModel")) {
      byte[] buffer = call.argument("buffer");

      if(mSTEffectsRender != null){
        new Thread(() -> {
          int ret = mSTEffectsRender.loadSubModelFromBuffer(buffer);
          result.success(ret);
        }).start();
      } else {
          result.success(-1);
      }

    } else if (call.method.equals("addAnimalSubModel")) {
      byte[] buffer = call.argument("buffer");

      if(mSTEffectsRender != null){
        new Thread(() -> {
          int ret1 = mSTEffectsRender.loadAnimalSubModelFromBuffer(buffer);
          result.success(ret1);
        }).start();
      } else {
        result.success(-1);
      }

    } else if (call.method.equals("changePackage")) {
      byte[] buffer = call.argument("buffer");
      int ret = -1;
      if(mSTEffectsRender != null){
        ret = mSTEffectsRender.addPackageFromBuffer(buffer);
      }
      result.success(ret);

    } else if (call.method.equals("removePackage")) {
      int packageId = (int)call.argument("packageID");
      int ret = -1;
      if(mSTEffectsRender != null){
        ret = mSTEffectsRender.removeEffectById(packageId);
      }
      result.success(ret);

    }else if (call.method.equals("removeAllPackage")) {
      if(mSTEffectsRender != null){
        mSTEffectsRender.clearAll();
      }
      result.success(0);

    } else if (call.method.equals("processBuffer")) {
      byte[] buffer = call.argument("buffer");
      int width = arguments.get("width").intValue();
      int height = arguments.get("height").intValue();
      int rotate = (int)call.argument("rotate");
      boolean isFrontCamera = (boolean)call.argument("isFrontCamera");
      boolean showOriginal = (boolean)call.argument("showOriginal");

      STEffectsBufferImage stImage = new STEffectsBufferImage(buffer, STCommonNative.ST_PIX_FMT_NV21, width, height);
      STEffectsInputBuffer stEffectsInputBuffer = new STEffectsInputBuffer(stImage, rotate, 0, isFrontCamera, false, 0);
      STEffectsOutput stEffectsOutput = new STEffectsOutput(0, null);
      int ret = mSTEffectsRender.processBuffer(stEffectsInputBuffer, stEffectsOutput, showOriginal);
      buffer = null;
      result.success(ret);

    }else if (call.method.equals("setBeautyGroupStrength")) {
      int packageId = arguments.get("packageID").intValue();
      int type = arguments.get("type").intValue();
      double strength = arguments.get("strength").doubleValue();
      int ret = mSTEffectsRender.setPackageBeautyGroupStrength(packageId, type, (float)strength);
      result.success(ret);
    }else if (call.method.equals("setBeautyBuffer")) {
      byte[] buffer = call.argument("buffer");
      int type = arguments.get("type").intValue();
      int ret = mSTEffectsRender.setBeautyFromBuffer(type, buffer);
      result.success(ret);
    }else if (call.method.equals("setBeautyMode")) {
      int type = arguments.get("type").intValue();
      int mode = arguments.get("mode").intValue();
      int ret = mSTEffectsRender.setBeautyMode(type, mode);
      result.success(ret);
    }else if (call.method.equals("setBeautyStrength")) {
      int type = arguments.get("type").intValue();
      double strength = arguments.get("strength").doubleValue();
      int ret = mSTEffectsRender.setBeautyStrength(type, (float)strength);
      result.success(ret);
    } else if (call.method.equals("get3DBeautyParts")) {
      beautyPartInfos = mSTEffectsRender.get3DBeautyParts();

      List<Map<Object, Object>> paramList = new ArrayList<>();
      for (STEffect3DBeautyPartInfo item : beautyPartInfos) {
        Map<Object, Object> itemMap = new HashMap<>();
        itemMap.put("name", new String(item.getName()));
        itemMap.put("part_id", item.getPart_id());
        itemMap.put("strength", item.getStrength());
        itemMap.put("strength_min", item.getStrength_min());
        itemMap.put("strength_max", item.getStrength_max());
        paramList.add(itemMap);
      }

      Map<String, List<Map<Object, Object>>> map = new HashMap<>();
      map.put("info", paramList);
      result.success(map);
    } else if (call.method.equals("set3DBeautyStrength")) {
      String name = call.argument("name");
      double strength = call.argument("strength");
      for(STEffect3DBeautyPartInfo item : beautyPartInfos) {
        if (new String(item.getName()).equals(name)) {
          item.setStrength((float) strength);
        }
      }
      int ret = mSTEffectsRender.set3dBeautyPartsStrength(beautyPartInfos, beautyPartInfos.length);
      result.success(ret);
    } else if (call.method.equals("removeAllPackages")){
      mSTEffectsRender.clearAll();
      result.success(0);

    } else if (call.method.equals("takePicture")){
      mSTEffectsRender.takePicture();
      result.success(0);

    }else if (call.method.equals("getTriggerAction")){
      long config = mSTEffectsRender.getHumanDetectConfig();
      long handAction = mSTEffectsRender.getHumanTriggerActions();
      int customAction = mSTEffectsRender.getCustomEvent();
      Log.e(TAG, "detect config: "+Long.toHexString(config) );

      Map<String, Object> triggerMap = new HashMap<>();
      triggerMap.put("action", config);
      triggerMap.put("handAction", handAction);
      triggerMap.put("customAction", customAction);
      result.success(triggerMap);

    } else if (call.method.equals("setBeautyParam")){
      int param = arguments.get("param").intValue();
      int value = arguments.get("value").intValue();
      int ret = mSTEffectsRender.setBeautyParam(param, value);
      result.success(ret);
    } else if (call.method.equals("changeCustomEvent")){
      boolean doubleClick = (boolean)call.argument("doubleClick");
      Log.i(TAG, "changeCustomEvent:" + doubleClick);
      int ret = mSTEffectsRender.changeCustomEvent(doubleClick);
      result.success(ret);
    } else if (call.method.equals("startPreview")) {
      boolean frontCamera = call.argument("frontCamera");
      mSTEffectsRender.startPreview(frontCamera);
      result.success(0);
    } else if (call.method.equals("stopPreview")) {
      mSTEffectsRender.stopPreview();
      result.success(0);
    } else if (call.method.equals("showOriginal")) {
      boolean original = call.argument("original");
      mSTEffectsRender.showOriginal(original);
      result.success(0);
    } else if (call.method.equals("switchCamera")) {
      mSTEffectsRender.switchCamera();
      result.success(0);
    }else if (call.method.equals("enableLog")) {
      mLogSwitch = call.argument("enable");
      result.success(0);
    }else if (call.method.equals("pause")) {
      mSTEffectsRender.pause();
      result.success(0);
    }else if (call.method.equals("resume")) {
      mSTEffectsRender.resume();
      result.success(0);
    }else {
      result.notImplemented();
    }
  }

  @Override
  public void onDetachedFromEngine(@NonNull FlutterPluginBinding binding) {
    channel.setMethodCallHandler(null);
  }

  @Override
  public void onAttachedToActivity(ActivityPluginBinding binding) {
    activity = binding.getActivity();
  }

  @Override
  public void onDetachedFromActivityForConfigChanges() {
    this.onDetachedFromActivity();
  }

  @Override
  public void onReattachedToActivityForConfigChanges(ActivityPluginBinding binding) {
    this.onAttachedToActivity(binding);
  }

  @Override
  public void onDetachedFromActivity() {
    activity = null;
  }
}
