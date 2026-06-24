package com.example.st_mobile_flutter_plugin;

import android.content.Context;
import android.graphics.SurfaceTexture;

import com.softsugar.sensear.model.STEffect3DBeautyPartInfo;
import com.softsugar.sensear.model.STEffectBeautyInfo;
import com.softsugar.sensear.model.STEffectTryonInfo;
import com.softsugar.sensear.model.STFaceExtraInfo;

public interface STEffectsEngineI {

    boolean checkLicense(Context context, String licPath);
    boolean checkLicenseFromBuffer(Context context, byte[] licBufer);

    int init(Context context, int renderMode, String modelPath);

    int initFromBuffer(Context context, int renderMode, byte[] buffer, SurfaceTexture surfaceTexture);


    /**
     * 加载单个检测模型
     *
     * @param modelPath 模型文件绝对路径
     * @return 错误码，参见EffectsParams.ResultCode
     */
    int loadSubModel(String modelPath);

    int loadSubModelFromBuffer(byte[] modelBuffer);

    int loadAnimalSubModel(String modelPath);
    int loadAnimalSubModelFromBuffer(byte[] modelBuffer);

    /**
     * 添加素材包
     *
     * @param path 待添加的素材包文件路径
     * @return 成功返回素材包ID，错误返回其它，参考STResultCode
     */
    int addPackage(String path);

    int addPackageFromBuffer(byte[] buffer);

    /**
     * 删除指定素材包
     *
     * @param id 待删除的素材包ID
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    int removeEffectById(int id);

    /**
     * 清空所有素材包
     */
    void clearAll();


    /**
     * 设置贴纸素材包内部美颜组合的强度，强度范围[0.0, 1.0]
     *
     * @param packageId  素材包id
     * @param beautyGroup 美颜组合类型，目前只支持设置美妆、滤镜组合的强度
     * @param strength 强度值
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    int setPackageBeautyGroupStrength(int packageId, int beautyGroup, float strength);

    /**
     * 设置美颜的模式, 目前仅对磨皮和美白有效
     *
     * @param param 美颜类型
     * @param value 模式
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    int setBeautyMode(int param, int value);

    /**
     * 加载美颜素材
     *
     * @param param 美颜类型
     * @param path  待添加的素材文件路径
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    int setBeauty(int param, String path);

    int setBeautyFromBuffer(int param, byte[] buffer);


    int setParams(int param, float value);

    /**
     * 设置美颜的强度
     *
     * @param type  美颜类型
     * @param value 强度
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    int setBeautyStrength(int type, float value);

    int setBeautyParam(int type, float value);

    /**
     * 在调用st_mobile_effect_set_beauty函数加载了3D微整形素材包之后调用。获取到素材包中所有的blendshape名称、index和当前强度[0, 1]
     *
     * @return 成功返回info，错误返回null，参考STResultCode
     */
    STEffect3DBeautyPartInfo[] get3DBeautyParts();

    /**
     * 在调用st_mobile_effect_set_beauty函数加载了3D微整形素材包之后调用。在获取blendshape数组之后，可以依据起信息修改权重[0, 1]，设置给渲染引擎产生效果。
     *
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    int set3dBeautyPartsStrength(STEffect3DBeautyPartInfo[] effect3DBeautyPartInfo, int length);

    /**
     * 设置试妆相关参数
     * @param info TryOn接口输入参数
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    int setTryOnParam(STEffectTryonInfo info, int type);

    /**
     * 获取试妆相关参数
     */
    STEffectTryonInfo getTryOnParam(int tryOnType);

    int processTexture(STEffectsInput input, STEffectsOutput output);

    int processBuffer(STEffectsInputBuffer input, STEffectsOutput output, boolean showOrigin);

    /**
     * 释放资源
     */
    void release();


    //以下为新增

    /**
     * replay素材包
     */
    void replayPackageById(int id);

    /**
     * replay素材包
     */
    void resetDetect();

    /**
     * 获取覆盖生效的美颜的信息, 仅在添加，更改，移除素材之后调用
     */
    STEffectBeautyInfo[] getOverlappedBeauty();

    /**
     * 获取human检测config
     */
    long getHumanDetectConfig();

    /**
     * 获取手势触发动作
     */
    long getHumanTriggerActions();

    /**
     * 获取自定义事件
     */
    int getCustomEvent();

    /**
     * 获取当前检测的人脸信息
     */
    STFaceExtraInfo getCurrentFaceInfo();
}
