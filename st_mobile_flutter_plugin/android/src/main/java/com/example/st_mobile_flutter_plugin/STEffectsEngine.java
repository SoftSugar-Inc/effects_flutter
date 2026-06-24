package com.example.st_mobile_flutter_plugin;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.hardware.SensorEvent;
import android.opengl.GLES20;
import android.util.Log;

import com.softsugar.sensear.STCommonNative;
import com.softsugar.sensear.STMobileAnimalNative;
import com.softsugar.sensear.STMobileEffectNative;
import com.softsugar.sensear.STMobileHumanActionNative;
import com.softsugar.sensear.model.STEffect3DBeautyPartInfo;
import com.softsugar.sensear.model.STEffectBeautyInfo;
import com.softsugar.sensear.model.STEffectCustomParam;
import com.softsugar.sensear.model.STEffectRenderInParam;
import com.softsugar.sensear.model.STEffectRenderOutParam;
import com.softsugar.sensear.model.STEffectTexture;
import com.softsugar.sensear.model.STEffectTryonInfo;
import com.softsugar.sensear.model.STFaceExtraInfo;
import com.softsugar.sensear.model.STMobileAnimalResult;
import com.softsugar.sensear.model.STQuaternion;
import com.softsugar.sensear.params.STResultCode;

import java.nio.ByteBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class STEffectsEngine implements STEffectsEngineI{

    private final static String TAG = "STEffectsEngine";
    private STMobileHumanActionNative mSTMobileHumanActionNative;
    private STMobileAnimalNative mSTMobileAnimalNative;
    private STMobileEffectNative mSTMobileEffectNative;
    private ByteBuffer[] mImageRGBABuffers;
    private int mImageWidth, mImageHeight;
    private long mHumanDetectConfig;
    private long mAnimalDetectConfig;
    private Object mHumanActionLock = new Object();
    private int mCustomEvent;
    private int mOverlappedBeautyCount;

    @Override
    public boolean checkLicense(Context context, String licPath){
        mIsLicenseChecked = STLicenseUtils.checkLicense(context);

        return mIsLicenseChecked;
    }

    @Override
    public boolean checkLicenseFromBuffer(Context context, byte[] licBufer) {
        return false;
    }

    protected int mHumanActionCreateConfig = STCommonNative.ST_MOBILE_DETECT_MODE_PREVIEW;
    private boolean mIsInit;

    @Override
    public int init(Context context, int renderMode, String modelPath){
        mContext = context;
        int result = STResultCode.ST_OK.getResultCode();
        mRenderMode = renderMode;
        if(mRenderMode == 1){
            mHumanActionCreateConfig = STCommonNative.ST_MOBILE_DETECT_MODE_IMAGE;
        }else if(mRenderMode == 2){
            mHumanActionCreateConfig = STCommonNative.ST_MOBILE_DETECT_MODE_VIDEO;
        }
        if(mSTMobileHumanActionNative == null){
            mSTMobileHumanActionNative = new STMobileHumanActionNative();
            result = mSTMobileHumanActionNative.createInstanceFromAssetFile(modelPath, mHumanActionCreateConfig, mContext.getAssets());
            Log.e(TAG, "init human result: "+ result );
        }

        if(mSTMobileAnimalNative == null){
            mSTMobileAnimalNative = new STMobileAnimalNative();
            result = mSTMobileAnimalNative.createInstanceFromAssetFile(modelPath, mHumanActionCreateConfig, mContext.getAssets());
            Log.e(TAG, "init human result: "+ result );
        }

        if(mSTMobileEffectNative == null){
            mSTMobileEffectNative = new STMobileEffectNative();

            result = mSTMobileEffectNative.createInstance(mContext, mRenderMode);
            Log.e(TAG, "init effects result: "+ result );
        }

        mIsInit = true;
        return result;
    }

    @Override
    public int initFromBuffer(Context context, int renderMode, byte[] buffer, SurfaceTexture surfaceTexture) {
        return 0;
    }


    /**
     * replay素材包
     */
    @Override
    public void replayPackageById(int id){
        if(mSTMobileEffectNative == null) return;
        mSTMobileEffectNative.replayPackage(id);
    }

    @Override
    public void resetDetect(){
        if(mSTMobileAnimalNative != null){
            mSTMobileAnimalNative.reset();
        }
        if(mSTMobileHumanActionNative != null){
            mSTMobileHumanActionNative.reset();
        }
    }

    /**
     * 获取覆盖生效的美颜的信息, 仅在添加，更改，移除素材之后调用
     */
    @Override
    public STEffectBeautyInfo[] getOverlappedBeauty(){
        if(mSTMobileEffectNative == null) return null;
        mOverlappedBeautyCount = mSTMobileEffectNative.getOverlappedBeautyCount();
        return mSTMobileEffectNative.getOverlappedBeauty(mOverlappedBeautyCount);
    }

    @Override
    public long getHumanDetectConfig(){
        return mHumanDetectConfig;
    }

    @Override
    public long getHumanTriggerActions() {
        if (mSTMobileEffectNative == null) return 0L;
        return mSTMobileEffectNative.getHumanTriggerActions(mHumanDetectConfig);
    }

    @Override
    public int getCustomEvent(){
        if(mSTMobileEffectNative == null) return 0;
        return mSTMobileEffectNative.getCustomEventNeeded();
    }

    @Override
    public STFaceExtraInfo getCurrentFaceInfo() {
        return null;
    }


    /**
     * 加载单个检测模型
     *
     * @param modelPath 模型文件绝对路径
     * @return 错误码，参见EffectsParams.ResultCode
     */
    public int loadSubModel(String modelPath){
        int result = STResultCode.ST_OK.getResultCode();
        if(mSTMobileHumanActionNative != null){
            result = mSTMobileHumanActionNative.addSubModelFromAssetFile(modelPath, mContext.getAssets());
            Log.e(TAG, "loadSubModel result: "+ result );
        }
        return result;
    }

    @Override
    public int loadSubModelFromBuffer(byte[] modelBuffer) {
        return 0;
    }

    @Override
    public int loadAnimalSubModel(String modelPath) {
        return 0;
    }

    @Override
    public int loadAnimalSubModelFromBuffer(byte[] modelBuffer) {
        return 0;
    }

    /**
     * 添加素材包
     *
     * @param path 待添加的素材包文件路径
     * @return 成功返回素材包ID，错误返回其它，参考STResultCode
     */
    public int addPackage(String path){
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.addPackage(path);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();
        mAnimalDetectConfig = mSTMobileEffectNative.getAnimalDetectConfig();

        return ret;
    }

    @Override
    public int addPackageFromBuffer(byte[] buffer) {
        return 0;
    }

    /**
     * 删除指定素材包
     *
     * @param id 待删除的素材包ID
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    public int removeEffectById(int id){
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.removeEffect(id);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();
        mAnimalDetectConfig = mSTMobileEffectNative.getAnimalDetectConfig();
        return ret;
    }

    /**
     * 清空所有素材包
     */
    public void clearAll(){
        if(mSTMobileEffectNative == null) return;
        mSTMobileEffectNative.clear();
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();
        mAnimalDetectConfig = mSTMobileEffectNative.getAnimalDetectConfig();
    }


    /**
     * 设置贴纸素材包内部美颜组合的强度，强度范围[0.0, 1.0]
     *
     * @param packageId  素材包id
     * @param beautyGroup 美颜组合类型，目前只支持设置美妆、滤镜组合的强度
     * @param strength 强度值
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    public int setPackageBeautyGroupStrength(int packageId, int beautyGroup, float strength){
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.setPackageBeautyGroupStrength(packageId, beautyGroup, strength);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();

        return ret;
    }

    /**
     * 设置美颜的模式, 目前仅对磨皮和美白有效
     *
     * @param param 美颜类型
     * @param value 模式
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    public int setBeautyMode(int param, int value){
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.setBeautyMode(param, value);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();

        return ret;
    }

    /**
     * 加载美颜素材
     *
     * @param param 美颜类型
     * @param path  待添加的素材文件路径
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    public int setBeauty(int param, String path){
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.setBeauty(param, path);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();

        return ret;
    }

    @Override
    public int setBeautyFromBuffer(int param, byte[] buffer) {
        return 0;
    }

    public int setParams(int param, float value){
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.setParam(param, value);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();

        return ret;
    }

    /**
     * 设置美颜的强度
     *
     * @param type  美颜类型
     * @param value 强度
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    public int setBeautyStrength(int type, float value){
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.setBeautyStrength(type, value);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();

        return ret;
    }

    public int setBeautyParam(int type, float value){
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.setBeautyParam(type, value);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();

        return ret;
    }


    /**
     * 在调用st_mobile_effect_set_beauty函数加载了3D微整形素材包之后调用。获取到素材包中所有的blendshape名称、index和当前强度[0, 1]
     *
     * @return 成功返回info，错误返回null，参考STResultCode
     */
    public STEffect3DBeautyPartInfo[] get3DBeautyParts(){
        if(mSTMobileEffectNative == null)
            return null;

        STEffect3DBeautyPartInfo[] infos = mSTMobileEffectNative.get3DBeautyParts();
        return infos;
    }

    /**
     * 在调用st_mobile_effect_set_beauty函数加载了3D微整形素材包之后调用。在获取blendshape数组之后，可以依据起信息修改权重[0, 1]，设置给渲染引擎产生效果。
     *
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    public int set3dBeautyPartsStrength(STEffect3DBeautyPartInfo[] effect3DBeautyPartInfo, int length){
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.set3dBeautyPartsStrength(effect3DBeautyPartInfo, length);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();

        return ret;
    }

    /**
     * 设置试妆相关参数
     * @param info TryOn接口输入参数
     * @return 成功返回0，错误返回其它，参考STResultCode
     */
    public int setTryOnParam(STEffectTryonInfo info, int type){
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.setTryOnParam(info, type);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();

        return ret;
    }

    /**
     * 获取试妆相关参数
     */
    public STEffectTryonInfo getTryOnParam(int tryOnType){
        if(mSTMobileEffectNative == null)
            return null;

        STEffectTryonInfo info = mSTMobileEffectNative.getTryOnParam(tryOnType);
        return info;
    }


    protected SensorEvent mSensorEvent;
    private final ExecutorService mDetectThreadPool = Executors.newFixedThreadPool(1);
    private CountDownLatch mCountDownLatch = new CountDownLatch(2);
    public int processTexture(STEffectsInput input, STEffectsOutput output){
        int result = STResultCode.ST_OK.getResultCode();
        int width = input.getWidth();
        int height = input.getHeight();
        int textureId = input.getTextureId();
        int orientation = input.getOrientation();
        if(input == null){
            result = STResultCode.ST_E_INVALIDARG.getResultCode();
            Log.e(TAG, "input is null or is not texture ");
            return result;
        }

        if(mSTMobileEffectNative == null){
            result = STResultCode.ST_E_HANDLE.getResultCode();
            Log.e(TAG, "effects handle is null");
            return result;
        }

        if(mRenderMode == 0){
            if(mImageRGBABuffers == null){
                mImageRGBABuffers = new ByteBuffer[1];
            }
            mImageRGBABuffers[0] = ByteBuffer.allocate(width * height * 4);
            textureToByteBuffer(textureId, width, height, mImageRGBABuffers[0]);

            mSTMobileHumanActionNative.nativeHumanActionDetectPtr(mImageRGBABuffers[0].array(), STCommonNative.ST_PIX_FMT_RGBA8888,
                    mHumanDetectConfig, orientation, width, height);

            int animalDetectConfig = (int)mSTMobileEffectNative.getAnimalDetectConfig();
            STMobileAnimalResult animalResult = mSTMobileAnimalNative.animalDetect(mImageRGBABuffers[0].array(), STCommonNative.ST_PIX_FMT_RGBA8888,
                    orientation, animalDetectConfig, width, height);

            //输入纹理
            STEffectTexture stEffectTexture = new STEffectTexture(textureId, width, height, 0);
            //输出纹理，需要在上层初始化
            STEffectTexture stEffectTextureOut = new STEffectTexture(output.getTextureId(), width, height, 0);

            //用户自定义参数设置
            int event = mCustomEvent;
            STEffectCustomParam customParam;
            if(mSensorEvent != null && mSensorEvent.values != null && mSensorEvent.values.length > 0){
                customParam = new STEffectCustomParam(new STQuaternion(mSensorEvent.values), input.isNeedMirror(), event);
            } else {
                customParam = new STEffectCustomParam(new STQuaternion(0f,0f,0f,1f), input.isNeedMirror(), event);
            }

            mSTMobileHumanActionNative.nativeHumanActionPtrCopy();
            //渲染接口输入参数
            STEffectRenderInParam sTEffectRenderInParam = new STEffectRenderInParam(mSTMobileHumanActionNative.getNativeHumanActionPtrCopy(),
                    animalResult, orientation, orientation, false, customParam, stEffectTexture, null);
            //渲染接口输出参数
            STEffectRenderOutParam stEffectRenderOutParam = new STEffectRenderOutParam(stEffectTextureOut, null, null);
            long mStartRenderTime = System.currentTimeMillis();
            result = mSTMobileEffectNative.render(sTEffectRenderInParam, stEffectRenderOutParam, false);
            Log.i(TAG, "render cost time total: " + (System.currentTimeMillis() - mStartRenderTime));
            if(stEffectRenderOutParam != null && stEffectRenderOutParam.getTexture() != null){
                textureId = stEffectRenderOutParam.getTexture().getId();
            }

            if(event == mCustomEvent){
                mCustomEvent = 0;
            }

            output.setTextureId(textureId);
            if(input.isNeedOutputBuffer()){
                ByteBuffer imageBuffer = ByteBuffer.allocate(width * height * 4);
                textureToByteBuffer(textureId, width, height, imageBuffer);
                output.setImage(new STEffectsBufferImage(imageBuffer.array(), STCommonNative.ST_PIX_FMT_RGBA8888, width, height));
            }

        }else {


        }


        return result;

    }

    @Override
    public int processBuffer(STEffectsInputBuffer input, STEffectsOutput output, boolean showOrigin) {
        return 0;
    }

    public void textureToByteBuffer(int textureId, int width, int height, ByteBuffer buffer) {
        int[] frameBuffers = new int[1];
        GLES20.glGenFramebuffers(1, frameBuffers, 0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frameBuffers[0]);
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, textureId, 0);
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
    }


    private Context mContext;
    private boolean mIsLicenseChecked;
    private int mRenderMode;
    private int mTexture2BufferMode;//hardwareBuffer\pbo\readPixel

    /**
     * 释放资源
     */
    @Override
    public void release(){
        if(mSTMobileEffectNative != null){
            mSTMobileEffectNative.destroyInstance();
            mSTMobileEffectNative = null;
        }

        if(mSTMobileHumanActionNative != null){
            mSTMobileHumanActionNative.destroyInstance();
            mSTMobileHumanActionNative = null;
        }

        if(mSTMobileAnimalNative != null){
            mSTMobileAnimalNative.destroyInstance();
            mSTMobileAnimalNative = null;
        }

        if(mImageRGBABuffers != null){
            for (int i = 0; i < mImageRGBABuffers.length; i++){
                mImageRGBABuffers[i] = null;
            }
            mImageRGBABuffers = null;
        }
    }
}
