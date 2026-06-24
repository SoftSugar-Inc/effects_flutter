package com.example.st_mobile_flutter_plugin;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;

import com.blankj.utilcode.util.LogUtils;
import com.example.st_mobile_flutter_plugin.glutils.Accelerometer;
import com.example.st_mobile_flutter_plugin.glutils.EGLContextHelper;
import com.example.st_mobile_flutter_plugin.glutils.GlUtil;
import com.example.st_mobile_flutter_plugin.glutils.OpenGLUtils;
import com.example.st_mobile_flutter_plugin.glutils.STGLRender;
import com.example.st_mobile_flutter_plugin.glutils.STImageBuffer;
import com.example.st_mobile_flutter_plugin.glutils.STTextureToBufferManager;
import com.example.st_mobile_flutter_plugin.glutils.STUtils;
import com.softsugar.sensear.STCommonNative;
import com.softsugar.sensear.STEffectInImage;
import com.softsugar.sensear.STMobileAnimalNative;
import com.softsugar.sensear.STMobileColorConvertNative;
import com.softsugar.sensear.STMobileEffectNative;
import com.softsugar.sensear.STMobileHumanActionNative;
import com.softsugar.sensear.STSoundPlay;
import com.softsugar.sensear.model.STEffect3DBeautyPartInfo;
import com.softsugar.sensear.model.STEffectBeautyInfo;
import com.softsugar.sensear.model.STEffectCustomParam;
import com.softsugar.sensear.model.STEffectRenderInParam;
import com.softsugar.sensear.model.STEffectRenderOutParam;
import com.softsugar.sensear.model.STEffectTexture;
import com.softsugar.sensear.model.STEffectTryonInfo;
import com.softsugar.sensear.model.STFaceExtraInfo;
import com.softsugar.sensear.model.STFaceMeshList;
import com.softsugar.sensear.model.STHumanAction;
import com.softsugar.sensear.model.STImage;
import com.softsugar.sensear.model.STMobileAnimalResult;
import com.softsugar.sensear.model.STQuaternion;
import com.softsugar.sensear.params.STHumanActionParamsType;
import com.softsugar.sensear.params.STResultCode;
import com.softsugar.sensear.params.STRotateType;
import com.softsugar.sensear.sticker_module_types.STCustomEvent;

import java.nio.ByteBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class STEffectsRender implements STEffectsEngineI{

    private final static String TAG = "STEffectsRender";

    private EGLContextHelper mEGLContextHelper = new EGLContextHelper();
    private STMobileHumanActionNative mSTMobileHumanActionNative;
    private STMobileAnimalNative mSTMobileAnimalNative;
    private STMobileEffectNative mSTMobileEffectNative;
    private STMobileColorConvertNative mSTMobileColorConvertNative;
    private ByteBuffer[] mImageRGBABuffers;
    private int mImageWidth = AppConfig.DEFAULT_WIDTH, mImageHeight = AppConfig.DEFAULT_HEIGHT;
    private int mCameraPreviewWidth = AppConfig.DEFAULT_HEIGHT, mCameraPreviewHeight = AppConfig.DEFAULT_WIDTH;
    private int mDetectWidth = (int)(AppConfig.DEFAULT_WIDTH/AppConfig.GPU_RESIZE_RATIO);
    private int mDetectHeight = (int)(AppConfig.DEFAULT_HEIGHT/AppConfig.GPU_RESIZE_RATIO);
    private long mHumanDetectConfig;
    private long mAnimalDetectConfig;
    private Object mHumanActionLock = new Object();
    private int mCustomEvent;
    private int mOverlappedBeautyCount;
    private int mViewPortWidth = AppConfig.DEFAULT_WIDTH;
    private int mViewPortHeight = AppConfig.DEFAULT_HEIGHT;
    private final Object mReleaseLock = new Object();
    private boolean mReleased;
    protected Accelerometer mAccelerometer = null;

    @Override
    public boolean checkLicense(Context context, String licPath){
        mIsLicenseChecked = STLicenseUtils.checkLicense(context);
        return mIsLicenseChecked;
    }

    @Override
    public boolean checkLicenseFromBuffer(Context context, byte[] licBuffer) {
        mIsLicenseChecked = STLicenseUtils.checkLicenseFromBuffer(context, licBuffer, false);
        Log.e(TAG, "checkLicenseFromBuffer: "+ mIsLicenseChecked );
        return mIsLicenseChecked;
    }

    private Sensor mRotation;
    private SensorManager mSensorManager;

    @Override
    public int init(Context context, int renderMode, String modelPath) {
        mContext = context;
        int result = STResultCode.ST_OK.getResultCode();
        mRenderMode = renderMode;
        mAccelerometer = new Accelerometer(context);
        mAccelerometer.start();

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

        if(mEGLContextHelper == null){
            mEGLContextHelper = new EGLContextHelper();
        }
        try {
            mEGLContextHelper.initEGL();
        }catch (Exception e){

        }

        mEGLContextHelper.eglMakeCurrent();
        if(mSTMobileColorConvertNative == null){
            mSTMobileColorConvertNative = new STMobileColorConvertNative();
        }
        mSTMobileColorConvertNative.createInstance();

        if(mNeedNativeCamera){
            mEglThread.start();
            mEGLHandler = new Handler(mEglThread.getLooper());
            setUpCamera();

            if(mSTTextureToBufferManager == null){
                mSTTextureToBufferManager = new STTextureToBufferManager();
            }
            mSTTextureToBufferManager.init(mDetectWidth, mDetectHeight);
        }
        mEGLContextHelper.eglMakeNoCurrent();

        mIsInit = true;
        return result;
    }

    private void initSensorManater() {
        mSensorManager = (SensorManager) mContext.getSystemService(Context.SENSOR_SERVICE);
        mRotation = mSensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        mSensorManager.registerListener(new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent sensorEvent) {
                mSensorEvent = sensorEvent;
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int i) {

            }
        }, mRotation, SensorManager.SENSOR_DELAY_GAME);
    }

    protected int mHumanActionCreateConfig = STCommonNative.ST_MOBILE_DETECT_MODE_PREVIEW;
    private boolean mIsInit;

    @Override
    public int initFromBuffer(Context context, int renderMode, byte[] modelBuffer, SurfaceTexture surfaceTexture){
        mContext = context;

        mAccelerometer = new Accelerometer(context);
        mAccelerometer.start();
        initSensorManater();

        int result = STResultCode.ST_OK.getResultCode();
        mRenderMode = renderMode;
        if(mRenderMode == 1){
            mHumanActionCreateConfig = STCommonNative.ST_MOBILE_DETECT_MODE_IMAGE;
        }else if(mRenderMode == 2){
            mHumanActionCreateConfig = STCommonNative.ST_MOBILE_DETECT_MODE_VIDEO;
        }
        if(mSTMobileHumanActionNative == null){
            mSTMobileHumanActionNative = new STMobileHumanActionNative();
            result = mSTMobileHumanActionNative.createInstance(null, mHumanActionCreateConfig);
            Log.e(TAG, "init human result: "+ result );
        }

        if(mSTMobileAnimalNative == null){
            mSTMobileAnimalNative = new STMobileAnimalNative();
            result = mSTMobileAnimalNative.createInstance(null, mHumanActionCreateConfig);
            Log.e(TAG, "init animal result: "+ result );
        }

        if(mSTMobileEffectNative == null){
            mSTMobileEffectNative = new STMobileEffectNative();

            result = mSTMobileEffectNative.createInstance(mContext, mRenderMode);
            Log.e(TAG, "init effects result: "+ result );
        }

        if(mEGLContextHelper == null){
            mEGLContextHelper = new EGLContextHelper();
        }
        try {
            mEGLContextHelper.initEGLWithSurfaceTexture(surfaceTexture);
        }catch (Exception e){

        }

        mEGLContextHelper.eglMakeCurrent();
        mSTGLRender = new STGLRender();
        mSTGLRender.init(mImageWidth, mImageHeight, mDetectWidth, mDetectWidth);
        mSTGLRender.calculateVertexBuffer(mViewPortWidth, mViewPortHeight, mImageWidth, mImageHeight);
        if(mSTMobileColorConvertNative == null){
            mSTMobileColorConvertNative = new STMobileColorConvertNative();
        }
        mSTMobileColorConvertNative.createInstance();

        if(mNeedNativeCamera){
            mEglThread.start();
            mEGLHandler = new Handler(mEglThread.getLooper());
            mDetectWidth = (int) (mImageWidth / AppConfig.GPU_RESIZE_RATIO);
            mDetectHeight = (int) (mImageHeight / AppConfig.GPU_RESIZE_RATIO);
            //setUpCamera();

            if(mSTTextureToBufferManager == null){
                mSTTextureToBufferManager = new STTextureToBufferManager();
            }
            mSTTextureToBufferManager.init(mDetectWidth, mDetectHeight);
        }
        mEGLContextHelper.eglMakeNoCurrent();

        mIsInit = true;
        return result;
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
        return mSTMobileEffectNative.getHumanTriggerActions(
                STMobileHumanActionNative.ST_MOBILE_DETECT_HAND_GESTURE);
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
        int result = STResultCode.ST_OK.getResultCode();
        if(mSTMobileHumanActionNative != null && modelBuffer != null){
            result = mSTMobileHumanActionNative.addSubModelFromBuffer(modelBuffer, modelBuffer.length);
            Log.e(TAG, "loadSubModel result: "+ result );
        }
        return result;
    }

    /**
     * 加载单个检测模型
     *
     * @param modelPath 模型文件绝对路径
     * @return 错误码，参见EffectsParams.ResultCode
     */
    public int loadAnimalSubModel(String modelPath){
        int result = STResultCode.ST_OK.getResultCode();
        if(mSTMobileAnimalNative != null){
            result = mSTMobileAnimalNative.addSubModelFromAssetFile(modelPath, mContext.getAssets());
            Log.e(TAG, "loadSubModel result: "+ result );
        }
        return result;
    }

    @Override
    public int loadAnimalSubModelFromBuffer(byte[] modelBuffer) {
        int result = STResultCode.ST_OK.getResultCode();
        if(mSTMobileAnimalNative != null && modelBuffer != null){
            result = mSTMobileAnimalNative.addSubModelFromBuffer(modelBuffer, modelBuffer.length);
            Log.e(TAG, "animal addSubModelFromBuffer result: "+ result );
        }
        return result;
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

        ret = mSTMobileEffectNative.addPackageFromAssetsFile(path, mContext.getAssets());
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();
        mAnimalDetectConfig = mSTMobileEffectNative.getAnimalDetectConfig();

        return ret;
    }

    @Override
    public int addPackageFromBuffer(byte[] buffer) {
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null || buffer == null)
            return STResultCode.ST_E_HANDLE.getResultCode();

        ret = mSTMobileEffectNative.changePackageFromBuffer(buffer, buffer.length);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();
        mAnimalDetectConfig = mSTMobileEffectNative.getAnimalDetectConfig();

        return ret;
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

    public int setBeautyParam(int param, int value) {
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();
        ret = mSTMobileEffectNative.setBeautyParam(param, value);
        return ret;
    }

    public int changeCustomEvent(boolean doubleClick) {
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();
        mCustomEvent = mSTMobileEffectNative.getCustomEventNeeded();
        if (doubleClick) {
            mCustomEvent &= ~STCustomEvent.ST_CUSTOM_EVENT_SCREEN_TAP;
        } else {
            mCustomEvent &= ~STCustomEvent.ST_CUSTOM_EVENT_SCREEN_DOUBLE_TAP;
        }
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
        int ret = STResultCode.ST_OK.getResultCode();
        if(mSTMobileEffectNative == null)
            return STResultCode.ST_E_HANDLE.getResultCode();
        set3dBeauty(param, buffer);
        mHumanDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();
        return ret;
    }

    private void set3dBeauty(final int param, final byte[] buffer) {
        if (buffer == null) {
            // 同步执行，不使用 postOnGLThread
            mEGLContextHelper.eglMakeCurrent();
            mSTMobileEffectNative.setBeauty(param, null);
            mEGLContextHelper.eglMakeNoCurrent();
        } else {
            mSTMobileHumanActionNative.setParam(STHumanActionParamsType.ST_HUMAN_ACTION_PARAM_BACKGROUND_BLUR_STRENGTH, 0.35f);
            mSTMobileHumanActionNative.setParam(STHumanActionParamsType.ST_HUMAN_ACTION_PARAM_FACE_MESH_OUTPUT_FORMAT, 1.0f);
            mSTMobileHumanActionNative.setParam(STHumanActionParamsType.ST_HUMAN_ACTION_PARAM_MESH_MODE, STCommonNative.MESH_CONFIG);
            STFaceMeshList meshList = mSTMobileHumanActionNative.getMeshList(STHumanActionParamsType.STMeshType.ST_MOBILE_FACE_MESH);

            // 同步执行，不使用 postOnGLThread
            mEGLContextHelper.eglMakeCurrent();
            mSTMobileEffectNative.setBeautyFromBuffer(param, buffer, buffer.length);
            mSTMobileEffectNative.setFaceMeshList(meshList);
            mEGLContextHelper.eglMakeNoCurrent();
        }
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

        Log.e(TAG, "setBeautyStrength: "+ type+ " "+ value );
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
    private long frameInterval = 0;

    protected SensorEvent mSensorEvent;
    private final ExecutorService mDetectThreadPool = Executors.newFixedThreadPool(1);
    private CountDownLatch mCountDownLatch = new CountDownLatch(0);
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
            OpenGLUtils.textureToByteBuffer(textureId, width, height, mImageRGBABuffers[0]);

            long startHumanAction = System.currentTimeMillis();
            mSTMobileHumanActionNative.nativeHumanActionDetectPtr(mImageRGBABuffers[0].array(), STCommonNative.ST_PIX_FMT_RGBA8888,
                    mHumanDetectConfig, orientation, width, height);
            LogUtils.i("human action cost time:" + (System.currentTimeMillis() - startHumanAction));

            STMobileAnimalResult animalResult = mSTMobileAnimalNative.animalDetect(mImageRGBABuffers[0].array(), STCommonNative.ST_PIX_FMT_RGBA8888,
                    orientation, (int)mAnimalDetectConfig, width, height);

            //输入纹理
            STEffectTexture stEffectTexture = new STEffectTexture(textureId, width, height, STCommonNative.ST_PIX_FMT_RGBA8888);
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
                    animalResult, orientation, orientation, false, customParam, stEffectTexture, new STEffectInImage(new STImage(mImageRGBABuffers[0].array(), STCommonNative.ST_PIX_FMT_RGBA8888, width, height), orientation, input.isNeedMirror()));
            //渲染接口输出参数
            STEffectRenderOutParam stEffectRenderOutParam = new STEffectRenderOutParam(stEffectTextureOut, null, null);
            long mStartRenderTime = System.currentTimeMillis();
            result = mSTMobileEffectNative.render(sTEffectRenderInParam, stEffectRenderOutParam, false);
            LogUtils.i("render cost time total:" + (System.currentTimeMillis() - mStartRenderTime));

            if(stEffectRenderOutParam != null && stEffectRenderOutParam.getTexture() != null){
                textureId = stEffectRenderOutParam.getTexture().getId();
            }

            if(event == mCustomEvent){
                mCustomEvent = 0;
            }

            output.setTextureId(textureId);
            if(input.isNeedOutputBuffer()){
                ByteBuffer imageBuffer = ByteBuffer.allocate(width * height * 4);
                OpenGLUtils.textureToByteBuffer(textureId, width, height, imageBuffer);
                output.setImage(new STEffectsBufferImage(imageBuffer.array(), STCommonNative.ST_PIX_FMT_RGBA8888, width, height));
            }

        }else {
        }

        frameInterval = System.currentTimeMillis() - frameInterval;
        LogUtils.i("frame interval time:" + frameInterval);

        return result;
    }

    private boolean mNeedNativeCamera;
    private CameraProxy mNativeCameraProxy;
//    private int[] mTextureId;
    private boolean mNeedSave;

    private STGLRender mSTGLRender;
    protected long mStartTime;

    private int[] mCameraInputTexture;
    private int[] mRenderOrientations = new int[2];
    private int[] mEffectTextureId;
    STMobileAnimalResult[] mAnimalResults = new STMobileAnimalResult[2];


    private int mCameraInputTextureIndex = 0;
    @Override
    public int processBuffer(STEffectsInputBuffer input, STEffectsOutput output, boolean showOrigin){
        int result = STResultCode.ST_OK.getResultCode();
        int width = input.getImage().getWidth();
        int height = input.getImage().getHeight();
        int orientation = input.getOrientation();
        boolean needMirror = input.isNeedMirror();

        mEGLContextHelper.eglMakeCurrent();
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if(mCameraInputTexture == null){
            mCameraInputTexture = new int[2];
            GlUtil.initEffectTexture(height, width, mCameraInputTexture, GLES20.GL_TEXTURE_2D);
        }

        if(mEffectTextureId == null){
            mEffectTextureId = new int[1];
            GlUtil.initEffectTexture(height, width, mEffectTextureId, GLES20.GL_TEXTURE_2D);
        }

        mCountDownLatch = new CountDownLatch(1);

        mStartTime = System.currentTimeMillis();
        long startPreprocess = System.currentTimeMillis();
        int ret = mSTMobileColorConvertNative.nv21BufferToRgbaTexture(width, height, (360 - orientation)/90, needMirror, input.getImage().getImageBuffer(), mCameraInputTexture[mCameraInputTextureIndex]);
        LogUtils.i("preprocess cost time:" + (System.currentTimeMillis() - startPreprocess));

        mCameraInputTextureIndex = 1 - mCameraInputTextureIndex;
        int textureId = mCameraInputTexture[mCameraInputTextureIndex];
        if(input == null){
            result = STResultCode.ST_E_INVALIDARG.getResultCode();
            Log.e(TAG, "input is null or is not texture ");
            return result;
        }

        if(!showOrigin){
            if(mSTMobileEffectNative == null){
                result = STResultCode.ST_E_HANDLE.getResultCode();
                Log.e(TAG, "effects handle is null");
                return result;
            }

            if(mRenderMode == 0){
                int deviceOrientation = mAccelerometer == null ? 1 : mAccelerometer.getDirection();
                int renderOrientation = STUtils.getRenderOrientation(deviceOrientation);
                mRenderOrientations[mCameraInputTextureIndex] = renderOrientation;
                int detectOrientation = STUtils.getHumanActionOrientation(needMirror, deviceOrientation, orientation);

                synchronized (mHumanActionLock){
                    mSTMobileHumanActionNative.nativeHumanActionPtrCopy();
                }

                mDetectThreadPool.submit(() -> {
                    synchronized (mHumanActionLock) {
                        long startHumanAction = System.currentTimeMillis();
                        mSTMobileHumanActionNative.nativeHumanActionDetectPtr(input.getImage().getImageBuffer(), STCommonNative.ST_PIX_FMT_NV21,
                                mHumanDetectConfig, detectOrientation, width, height);
                        LogUtils.i("human action cost time: " + (System.currentTimeMillis() - startHumanAction));

                        STHumanAction.nativeHumanActionRotateAndMirror(mSTMobileHumanActionNative, mSTMobileHumanActionNative.getNativeHumanActionResultPtr(),
                                height, width, needMirror ? 1 : 0, orientation, deviceOrientation);

                        if(mAnimalDetectConfig > 0){
                            mAnimalResults[mCameraInputTextureIndex] = mSTMobileAnimalNative.animalDetect(input.getImage().getImageBuffer(), STCommonNative.ST_PIX_FMT_NV21,
                                    detectOrientation, (int)mAnimalDetectConfig, width, height);
                            mAnimalResults[mCameraInputTextureIndex] = STUtils.processAnimalFaceResult(mAnimalResults[mCameraInputTextureIndex], width, height, needMirror, orientation);
                        }
                    }
                    mCountDownLatch.countDown(); // 计数减1
                });

                //输入纹理
                STEffectTexture stEffectTexture = new STEffectTexture(textureId, height, width, STCommonNative.ST_PIX_FMT_RGBA8888);
                //输出纹理，需要在上层初始化
                STEffectTexture stEffectTextureOut = new STEffectTexture(mEffectTextureId[0], height, width, 0);

                //用户自定义参数设置
                int event = mCustomEvent;
                STEffectCustomParam customParam;
                if(mSensorEvent != null && mSensorEvent.values != null && mSensorEvent.values.length > 0){
                    customParam = new STEffectCustomParam(new STQuaternion(mSensorEvent.values), input.isNeedMirror(), event);
                } else {
                    customParam = new STEffectCustomParam(new STQuaternion(0f,0f,0f,1f), input.isNeedMirror(), event);
                }

                STEffectInImage bufferImage = new STEffectInImage(new STImage(input.getImage().getImageBuffer(), STCommonNative.ST_PIX_FMT_NV21, width, height), orientation, input.isNeedMirror());
                //渲染接口输入参数
                STEffectRenderInParam sTEffectRenderInParam = new STEffectRenderInParam(mSTMobileHumanActionNative.getNativeHumanActionPtrCopy(),
                        mAnimalResults[mCameraInputTextureIndex], renderOrientation, renderOrientation, false, customParam, stEffectTexture, bufferImage);
                //渲染接口输出参数
                STEffectRenderOutParam stEffectRenderOutParam = new STEffectRenderOutParam(stEffectTextureOut, null, null);
                long mStartRenderTime = System.currentTimeMillis();
                result = mSTMobileEffectNative.render(sTEffectRenderInParam, stEffectRenderOutParam, false);
                LogUtils.i("render cost time: " + (System.currentTimeMillis() - mStartRenderTime));

                if(stEffectRenderOutParam != null && stEffectRenderOutParam.getTexture() != null){
                    textureId = stEffectRenderOutParam.getTexture().getId();
                }

                if(event == mCustomEvent)mCustomEvent = 0;

                if(showOrigin)textureId = mCameraInputTexture[mCameraInputTextureIndex];
                output.setTextureId(textureId);
                if(input.isNeedOutputBuffer()){
                    ByteBuffer imageBuffer = ByteBuffer.allocate(width * height * 4);
                    OpenGLUtils.textureToByteBuffer(textureId, height, width, imageBuffer);
                    output.setImage(new STEffectsBufferImage(imageBuffer.array(), STCommonNative.ST_PIX_FMT_RGBA8888, height, width));
                }
                LogUtils.i("frame cost time total: " + (System.currentTimeMillis() - mStartTime));

                GLES20.glViewport(0, 0, mViewPortWidth, mViewPortHeight);
                mSTGLRender.onDrawFrame(textureId);
                if (mNeedSave) {
                    STUtils.savePicture(mContext, textureId, height, width);
                    mNeedSave = false;
                }

                mEGLContextHelper.eglSwapBuffers();
                mEGLContextHelper.eglMakeNoCurrent();

                try{
                    mCountDownLatch.await();
                }catch (Exception e){
                    Log.e(TAG, "onDrawFrame: "+ e.getMessage());
                }

            }else {


            }
        }else {
            GLES20.glViewport(0, 0, mViewPortWidth, mViewPortHeight);
            mSTGLRender.onDrawFrame(textureId);
            if (mNeedSave) {
                STUtils.savePicture(mContext, textureId, height, width);
                mNeedSave = false;
            }

            mEGLContextHelper.eglSwapBuffers();
            mEGLContextHelper.eglMakeNoCurrent();
        }

        long timer = System.currentTimeMillis();
        mCount++;
        if (mIsFirstCount) {
            mCurrentTime = timer;
            mIsFirstCount = false;
        } else {
            int cost = (int) (timer - mCurrentTime);
            if (cost >= 1000) {
                mCurrentTime = timer;
                mFps = (((float) mCount * 1000) / cost);
                mCount = 0;
            }
        }

        LogUtils.i("fps: " + mFps);
        LogUtils.i("frame interval time: " + (System.currentTimeMillis() - frameInterval));
        frameInterval = System.currentTimeMillis();

        return result;
    }

    private float mFps;
    private int mCount;
    private long mCurrentTime = 0;
    private boolean mIsFirstCount = true;

    private Context mContext;
    private boolean mIsLicenseChecked;
    private int mRenderMode;
    private int mTexture2BufferMode;//hardwareBuffer\pbo\readPixel

    public void takePicture(){
        mNeedSave = true;
    }
    /**
     * 释放资源
     */
    @Override
    public void release(){
        synchronized (mReleaseLock) {
            if (mReleased) {
                return;
            }
            mReleased = true;
        }

        mIsCameraPaused = true;
        if (mSurfaceTexture != null) {
            mSurfaceTexture.setOnFrameAvailableListener(null);
        }
        if(mNativeCameraProxy != null){
            mNativeCameraProxy.releaseCamera();
            mNativeCameraProxy = null;
        }

        Handler eglHandler = mEGLHandler;
        HandlerThread eglThread = mEglThread;
        if (mNeedNativeCamera && eglHandler != null && eglThread != null && eglThread.isAlive()) {
            eglHandler.removeCallbacksAndMessages(null);
            CountDownLatch releaseLatch = new CountDownLatch(1);
            eglHandler.post(() -> {
                try {
                    releaseOnGLThread();
                } finally {
                    releaseLatch.countDown();
                }
            });
            try {
                if (!releaseLatch.await(3, TimeUnit.SECONDS)) {
                    Log.w(TAG, "release timed out waiting for EglThread cleanup");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            eglThread.quitSafely();
            try {
                eglThread.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            mEglThread = null;
            mEGLHandler = null;
        } else {
            releaseOnGLThread();
        }
    }

    private void releaseOnGLThread(){
        shutdownDetectThreadPool();

        if(mImageRGBABuffers != null){
            for (int i = 0; i < mImageRGBABuffers.length; i++){
                mImageRGBABuffers[i] = null;
            }
            mImageRGBABuffers = null;
        }

        if (mEGLContextHelper != null) {
            mEGLContextHelper.eglMakeCurrent();
        }

        if(mSTMobileEffectNative != null){
            mSTMobileEffectNative.destroyInstance();
            mSTMobileEffectNative = null;
        }

        if(mSTTextureToBufferManager != null){
            mSTTextureToBufferManager.release();
            mSTTextureToBufferManager = null;
        }

        if(mSTGLRender != null){
            mSTGLRender.destroyFrameBuffers();
            mSTGLRender = null;
        }

        if(mSTMobileColorConvertNative != null){
            mSTMobileColorConvertNative.destroyInstance();
            mSTMobileColorConvertNative = null;
        }

        if(mCameraInputTexture != null){
            GLES20.glDeleteTextures(mNeedNativeCamera ? 3 : 2, mCameraInputTexture, 0);
            mCameraInputTexture = null;
        }

        if(mEffectTextureId != null){
            GLES20.glDeleteTextures(1, mEffectTextureId, 0);
            mEffectTextureId = null;
        }

        if(mSTMobileHumanActionNative != null){
            mSTMobileHumanActionNative.destroyInstance();
            mSTMobileHumanActionNative = null;
        }

        if(mSTMobileAnimalNative != null){
            mSTMobileAnimalNative.destroyInstance();
            mSTMobileAnimalNative = null;
        }

        if (mEGLContextHelper != null) {
            mEGLContextHelper.eglMakeNoCurrent();
            mEGLContextHelper.release();
            mEGLContextHelper = null;
        }

        if(mSurfaceTexture != null){
            mSurfaceTexture.release();
            mSurfaceTexture = null;
        }
    }

    private void shutdownDetectThreadPool() {
        mDetectThreadPool.shutdown();
        try {
            if (!mDetectThreadPool.awaitTermination(2, TimeUnit.SECONDS)) {
                mDetectThreadPool.shutdownNow();
            }
        } catch (InterruptedException e) {
            mDetectThreadPool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private int mTextureId = OpenGLUtils.NO_TEXTURE;
    private int mCameraID = Camera.CameraInfo.CAMERA_FACING_FRONT;
    private SurfaceTexture mSurfaceTexture;
    protected void setUpCamera() {
        // 初始化Camera设备预览需要的显示区域(mSurfaceTexture)
        if(mNativeCameraProxy == null){
            mNativeCameraProxy = new CameraProxy(mContext);
        }

        if (mNativeCameraProxy.getNumberOfCameras() == 1) {
            mCameraID = Camera.CameraInfo.CAMERA_FACING_BACK;
        }
        mNativeCameraProxy.openCamera(mCameraID);

        if (mTextureId == OpenGLUtils.NO_TEXTURE) {
            mTextureId = OpenGLUtils.getExternalOESTextureID();
        }

        if(mSurfaceTexture == null){
            mSurfaceTexture = new SurfaceTexture(mTextureId);
            mSurfaceTexture.setOnFrameAvailableListener(mOnFrameAvailableListener);
        }

        boolean flipHorizontal = mNativeCameraProxy.isFlipHorizontal();
        boolean flipVertical = mNativeCameraProxy.isFlipVertical();
        mSTGLRender.adjustTextureBuffer(mNativeCameraProxy.getOrientation(), flipVertical, flipHorizontal);
        mNativeCameraProxy.setPreviewSize(mCameraPreviewWidth, mCameraPreviewHeight);
        mNativeCameraProxy.startPreview(mSurfaceTexture, null);
    }

    private boolean mIsCameraPaused, mIsCameraChanging;
    protected SurfaceTexture.OnFrameAvailableListener mOnFrameAvailableListener = new SurfaceTexture.OnFrameAvailableListener() {
        @Override
        public void onFrameAvailable(SurfaceTexture surfaceTexture) {
            processCameraFrame();
        }
    };

    private boolean postOnGLThread(Runnable runnable) {
        return mEGLHandler != null && mEGLHandler.post(runnable);
    }

    private void processCameraFrame() {
        if (mIsCameraPaused || mIsCameraChanging) return;
        postOnGLThread(new Runnable() {
            @Override
            public void run() {
                if (mIsCameraPaused || mIsCameraChanging) return;
                processNativeFrame();
            }
        });
    }

    private Handler mEGLHandler;
    private HandlerThread mEglThread = new HandlerThread("EglThread");
    private STTextureToBufferManager mSTTextureToBufferManager;
    private final int[] mNativeRenderOrientations = new int[3];
    private int mCameraOrientation = STRotateType.ST_CLOCKWISE_ROTATE_90;
    private boolean mCameraNeedMirror = true;
    private int mCameraInputBufferIndex = 0;
    private STImageBuffer[] mDetectImageBuffers = new STImageBuffer[2];

    boolean mShowOriginal;
    public void processNativeFrame(){
        if(mIsCameraPaused || mIsCameraChanging)return;
        mEGLContextHelper.eglMakeCurrent();

        mStartTime = System.currentTimeMillis();
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if (mCameraInputTexture == null) {
            mCameraInputTexture = new int[3];
            GlUtil.initEffectTexture(mImageWidth, mImageHeight, mCameraInputTexture, GLES20.GL_TEXTURE_2D);
        }

        if(mEffectTextureId == null){
            mEffectTextureId = new int[1];
            GlUtil.initEffectTexture(mImageWidth, mImageHeight, mEffectTextureId, GLES20.GL_TEXTURE_2D);
        }

        if(mIsCameraPaused || mIsCameraChanging)return;
        if (mSurfaceTexture != null) {
            try {
                mSurfaceTexture.updateTexImage();
            } catch (IllegalStateException e) {
                Log.w(TAG, "drop frame because SurfaceTexture is unavailable", e);
                return;
            }
        } else {
            return;
        }

        if(mIsCameraPaused || mIsCameraChanging)return;
        int textureId = GlUtil.NO_TEXTURE;
        if(mShowOriginal){
            mCameraInputTexture[mCameraInputTextureIndex] = mSTGLRender.preProcess(mTextureId, null);
            mCameraInputTextureIndex = (mCameraInputTextureIndex + 1) % 3;
            textureId = mCameraInputTexture[mCameraInputTextureIndex];
        }else {
            try {
                if(mCountDownLatch != null && !mIsCameraPaused && !mIsCameraChanging){
                    mCountDownLatch.await();
                }
            } catch (Exception e) {
                Log.e(TAG, "onDrawFrame: " + e.getMessage());
            }

            mCountDownLatch = new CountDownLatch(1);//reset CountDownLatch

            long startPreprocess = System.currentTimeMillis();
            int[] resizedTexture = new int[1];//resize纹理，读取数据量小，速度快
            mCameraInputTexture[mCameraInputTextureIndex] = mSTGLRender.preProcessAndResizeTexture(mTextureId, true, resizedTexture,null, mCameraInputTextureIndex);
            mCameraInputBufferIndex = 1 - mCameraInputBufferIndex;
            mDetectImageBuffers[mCameraInputBufferIndex] = mSTTextureToBufferManager.textureToNv21Buffer(resizedTexture[0], mDetectWidth, mDetectHeight, mCameraInputBufferIndex);
            LogUtils.i("preprocess cost time: " + (System.currentTimeMillis() - startPreprocess));

            mCameraInputTextureIndex = (mCameraInputTextureIndex + 1) % 3;
            mCameraInputTextureIndex = (mCameraInputTextureIndex + 1) % 3;
            textureId = mCameraInputTexture[mCameraInputTextureIndex];

            synchronized (mHumanActionLock) {
                mSTMobileHumanActionNative.updateNativeHumanActionCache(1 - mCameraInputBufferIndex);
            }
            mDetectThreadPool.submit(() -> {
                int deviceOrientation = mAccelerometer == null ? 1 : mAccelerometer.getDirection();
                int orientation = STUtils.getRenderOrientation(deviceOrientation);
                mNativeRenderOrientations[mCameraInputBufferIndex] = orientation;//记录渲染时方向
                synchronized (mHumanActionLock) {
                    long startHumanAction = System.currentTimeMillis();
                    // 检测人
                    mSTMobileHumanActionNative.nativeHumanActionDetectPtr(mDetectImageBuffers[mCameraInputBufferIndex].getImageBuffer(),
                            mDetectImageBuffers[mCameraInputBufferIndex].getImageFormat(), mHumanDetectConfig, orientation, mDetectWidth, mDetectHeight);
                    if(AppConfig.GPU_RESIZE_RATIO != 1.0f) mSTMobileHumanActionNative.nativeResizeHumanActionPtr(AppConfig.GPU_RESIZE_RATIO);
                    LogUtils.i("human action cost time: " + (System.currentTimeMillis() - startHumanAction));
                }

                if(mAnimalDetectConfig > 0){
                    animalDetect(false, mDetectImageBuffers[mCameraInputBufferIndex].getImageBuffer(),
                            mDetectImageBuffers[mCameraInputBufferIndex].getImageFormat(), orientation, mDetectWidth, mDetectHeight, mCameraInputBufferIndex);
                }

                mCountDownLatch.countDown(); // 计数减1
            });

            if(mIsCameraPaused || mIsCameraChanging)return;

            //核心渲染部分
            if (mSTMobileEffectNative != null) {
                //输入纹理
                STEffectTexture stEffectTexture = new STEffectTexture(textureId, mImageWidth, mImageHeight, STCommonNative.ST_PIX_FMT_RGBA8888);
                //输出纹理，需要在上层初始化
                STEffectTexture stEffectTextureOut = new STEffectTexture(mEffectTextureId[0], mImageWidth, mImageHeight, 0);

                int event = mCustomEvent;//用户自定义参数设置
                STEffectCustomParam customParam;
                if (mSensorEvent != null && mSensorEvent.values != null && mSensorEvent.values.length > 0) {
                    customParam = new STEffectCustomParam(new STQuaternion(mSensorEvent.values), mCameraID == Camera.CameraInfo.CAMERA_FACING_FRONT, event);
                } else {
                    customParam = new STEffectCustomParam(new STQuaternion(0f, 0f, 0f, 1f), mCameraID == Camera.CameraInfo.CAMERA_FACING_FRONT, event);
                }

                long startRenderTime = System.currentTimeMillis();
                //渲染接口输入参数
                STEffectRenderInParam sTEffectRenderInParam = new STEffectRenderInParam(mSTMobileHumanActionNative.getNativeHumanActionResultCache(1 - mCameraInputBufferIndex), mAnimalFaceInfo[1 - mCameraInputBufferIndex],
                        mNativeRenderOrientations[1 - mCameraInputBufferIndex], mNativeRenderOrientations[1 - mCameraInputBufferIndex], false, customParam, stEffectTexture,null);
                //渲染接口输出参数
                STEffectRenderOutParam stEffectRenderOutParam = new STEffectRenderOutParam(stEffectTextureOut, null, null);

                mSTMobileEffectNative.render(sTEffectRenderInParam, stEffectRenderOutParam, false);
                LogUtils.i("render cost time: " + (System.currentTimeMillis() - startRenderTime));

                textureId = stEffectRenderOutParam.getTexture().getId();
                if (event == mCustomEvent) mCustomEvent = 0;
            }
        }

        if(mIsCameraPaused || mIsCameraChanging)return;
        LogUtils.i("frame cost time total: " + (System.currentTimeMillis() - mStartTime));

        GLES20.glViewport(0, 0, mViewPortWidth, mViewPortHeight);
        mSTGLRender.onDrawFrame(textureId);
        if (mNeedSave) {
            STUtils.savePicture(mContext, textureId, mImageWidth, mImageHeight);
            mNeedSave = false;
        }

        mEGLContextHelper.eglSwapBuffers();
        mEGLContextHelper.eglMakeNoCurrent();

        long timer = System.currentTimeMillis();
        mCount++;
        if (mIsFirstCount) {
            mCurrentTime = timer;
            mIsFirstCount = false;
        } else {
            int cost = (int) (timer - mCurrentTime);
            if (cost >= 1000) {
                mCurrentTime = timer;
                mFps = (((float) mCount * 1000) / cost);
                mCount = 0;
            }
        }

        LogUtils.i("fps: " + mFps);
        LogUtils.i("frame interval time: " + (System.currentTimeMillis() - frameInterval));
        frameInterval = System.currentTimeMillis();
    }

    protected STMobileAnimalResult[] mAnimalFaceInfo = new STMobileAnimalResult[2];

    /**
     * @param rotateDetectResult 是否对结果进行旋转（camera1 检测数据朝向不为0，固对检测结果进行旋转、镜像，图片模式 camera2 视频模式 不对检测结果进行旋转或镜像）
     */
    protected void animalDetect(boolean rotateDetectResult, byte[] imageData, int format, int orientation, int width, int height, int index) {
        long catDetectStartTime = System.currentTimeMillis();
        int animalDetectConfig = (int) mSTMobileEffectNative.getAnimalDetectConfig();
        STMobileAnimalResult stMobileAnimalResult = mSTMobileAnimalNative.animalDetect(imageData, format, orientation, animalDetectConfig, width, height);
        //STAnimalFace[] animalFaces = stMobileAnimalResult.getAnimalFaceArray();
        LogUtils.i("animal detect cost time: " + (System.currentTimeMillis() - catDetectStartTime));

        if (rotateDetectResult) {
            stMobileAnimalResult = processAnimalFaceResult(stMobileAnimalResult, mCameraID == Camera.CameraInfo.CAMERA_FACING_FRONT, mNativeCameraProxy.getOrientation());
        }
        mAnimalFaceInfo[index] = stMobileAnimalResult;
    }

    protected STMobileAnimalResult processAnimalFaceResult(STMobileAnimalResult result, boolean isFrontCamera, int cameraOrientation) {
        if (result == null) {
            return null;
        }
        if (isFrontCamera && cameraOrientation == 90) {
            result = STMobileAnimalNative.animalRotate(mImageHeight, mImageWidth, STRotateType.ST_CLOCKWISE_ROTATE_90, result);
            result = STMobileAnimalNative.animalMirror(mImageWidth, result);
        } else if (isFrontCamera && cameraOrientation == 270) {
            result = STMobileAnimalNative.animalRotate(mImageHeight, mImageWidth, STRotateType.ST_CLOCKWISE_ROTATE_270, result);
            result = STMobileAnimalNative.animalMirror(mImageWidth, result);
        } else if (!isFrontCamera && cameraOrientation == 270) {
            result = STMobileAnimalNative.animalRotate(mImageHeight, mImageWidth, STRotateType.ST_CLOCKWISE_ROTATE_270, result);
        } else if (!isFrontCamera && cameraOrientation == 90) {
            result = STMobileAnimalNative.animalRotate(mImageHeight, mImageWidth, STRotateType.ST_CLOCKWISE_ROTATE_90, result);
        }
        return result;
    }

    public void startPreview(boolean frontCamera){
        mIsCameraPaused = false;
        mCameraID = frontCamera ? Camera.CameraInfo.CAMERA_FACING_FRONT : Camera.CameraInfo.CAMERA_FACING_BACK;
        setUpCamera();
    }

    public void stopPreview(){
        mIsCameraPaused = true;
        if (mEGLHandler != null) {
            mEGLHandler.removeCallbacksAndMessages(null);
        }
        if (mNativeCameraProxy != null) {
            mNativeCameraProxy.stopPreview();
        }
        if(mSurfaceTexture != null){
            mSurfaceTexture.setOnFrameAvailableListener(null);
            mSurfaceTexture.release();
            mSurfaceTexture = null;
        }
        if (mNativeCameraProxy != null) {
            mNativeCameraProxy.releaseCamera();
        }
    }

    public void switchCamera(){
        if (Camera.getNumberOfCameras() == 1 || mIsCameraChanging) return;

        Log.e(TAG, "switchCamera: " );
        mCameraID = 1 - mCameraID;
        mIsCameraChanging = true;

        if (mEGLHandler != null) {
            mEGLHandler.removeCallbacksAndMessages(null);
        }
        mTextureId = OpenGLUtils.NO_TEXTURE;
        if (mNativeCameraProxy != null) {
            mNativeCameraProxy.stopPreview();
        }
        if(mSurfaceTexture != null){
            mSurfaceTexture.setOnFrameAvailableListener(null);
            mSurfaceTexture.release();
            mSurfaceTexture = null;
        }
        setUpCamera();
        mIsCameraChanging = false;
    }

    public void showOriginal(boolean original){
        mShowOriginal = original;
    }

    public void enableCamera(boolean value){
        mNeedNativeCamera = value;
    }

    public void pause(){
        STSoundPlay.getInstance(mContext).pauseSound();
    }

    public void resume(){
        STSoundPlay.getInstance(mContext).resumeSound();
    }
}
