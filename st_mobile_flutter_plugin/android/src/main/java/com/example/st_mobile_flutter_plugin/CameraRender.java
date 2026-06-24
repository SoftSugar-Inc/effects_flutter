package com.example.st_mobile_flutter_plugin;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.opengl.GLES20;
import android.util.Log;
import com.example.st_mobile_flutter_plugin.glutils.GlUtil;
import com.example.st_mobile_flutter_plugin.glutils.OpenGLUtils;
import com.example.st_mobile_flutter_plugin.glutils.STGLRender;
import com.softsugar.sensear.STCommonNative;
import com.softsugar.sensear.STMobileEffectNative;
import com.softsugar.sensear.STMobileHumanActionNative;

import java.nio.ByteBuffer;

class CameraRender implements OpenGLRenderer.Worker {

    private Context mContext;
    private STMobileHumanActionNative mSTMobileHumanActionNative = new STMobileHumanActionNative();
    private STMobileEffectNative mSTMobileEffectNative = new STMobileEffectNative();
    private long mDetectConfig = STMobileHumanActionNative.ST_MOBILE_FACE_DETECT;

    private int mImageWidth = 480, mImageHeight = 640;
    private int mViewPortWidth, mViewPortHeight;
    protected int[] mEffectTextureId;
    public CameraProxy mCameraProxy;
    protected SurfaceTexture mSurfaceTexture;
    private STGLRender mGLRender;
    private ByteBuffer mRGBABuffer;

    public CameraRender(Context context, int viewPortWidth, int viewPortHeight){
        mContext = context;
        mViewPortWidth = viewPortWidth;
        mViewPortHeight = viewPortHeight;
    }

    @Override
    public void onCreate() {
        //setUpCamera();
        Log.e("csw", "w x h: "+mImageWidth+"x" +mImageHeight );

        initHumanAction();
        initEffects();
        mGLRender = new STGLRender();
        GLES20.glViewport(0, 0, mViewPortWidth, mViewPortHeight);
        mGLRender.calculateVertexBuffer(mViewPortWidth, mViewPortHeight, mImageWidth, mImageHeight);
        mGLRender.init(mImageWidth, mImageHeight);
        boolean flipHorizontal = false;//mCameraProxy.isFlipHorizontal();
        boolean flipVertical = false;//mCameraProxy.isFlipVertical();
        //mGLRender.adjustTextureBuffer(mCameraProxy.getOrientation(), flipVertical, flipHorizontal);
    }

    @Override
    public boolean onDraw() {
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);

        if(mSurfaceTexture != null){
            mSurfaceTexture.updateTexImage();
        }else{
            return true;
        }

        if (mRGBABuffer == null) {
            mRGBABuffer = ByteBuffer.allocate(mImageWidth * mImageHeight * 4);
        }

        mRGBABuffer.rewind();
        int textureId = mGLRender.preProcess(mTextureId, mRGBABuffer);

        if (mEffectTextureId == null) {
            mEffectTextureId = new int[1];
            GlUtil.initEffectTexture(mImageWidth, mImageHeight, mEffectTextureId, GLES20.GL_TEXTURE_2D);
        }

//        mDetectConfig = mSTMobileEffectNative.getHumanActionDetectConfig();
////        Log.e("csw", "mDetectConfig: "+Long.toHexString(mDetectConfig) );
//        mSTMobileHumanActionNative.nativeHumanActionDetectPtr(mRGBABuffer.array(), STCommonNative.ST_PIX_FMT_RGBA8888, mDetectConfig, 0, mImageWidth, mImageHeight);
//        mSTMobileHumanActionNative.nativeHumanActionPtrCopy();
//
//        STEffectTexture stEffectTexture = new STEffectTexture(textureId, mImageWidth, mImageHeight, 0);
//        STEffectTexture stEffectTextureOut = new STEffectTexture(mEffectTextureId[0], mImageWidth, mImageHeight, 0);
//
//        int event = 0;
//        STQuaternion stQuaternion = mSTMobileEffectNative.getDefaultCameraQuaternion(true);
//        STEffectCustomParam customParam = new STEffectCustomParam(new STQuaternion(stQuaternion.getX(), stQuaternion.getY(), stQuaternion.getZ(), stQuaternion.getW()), false, event);
//
//        STEffectRenderInParam sTEffectRenderInParam = new STEffectRenderInParam(mSTMobileHumanActionNative.getNativeHumanActionPtrCopy(), null, STRotateType.ST_CLOCKWISE_ROTATE_0, STRotateType.ST_CLOCKWISE_ROTATE_0, false, customParam, stEffectTexture, null);
//        STEffectRenderOutParam stEffectRenderOutParam = new STEffectRenderOutParam(stEffectTextureOut, null, null);
//        int result = mSTMobileEffectNative.render(sTEffectRenderInParam, stEffectRenderOutParam, false);
//
//        int outputTexture = OpenGLUtils.NO_TEXTURE;
//        if (stEffectRenderOutParam != null && stEffectRenderOutParam.getTexture() != null) {
//            outputTexture = stEffectRenderOutParam.getTexture().getId();
//        }

        GLES20.glViewport(0, 0, mViewPortWidth, mViewPortHeight);
        mGLRender.onDrawFrame(textureId);

        return true;
    }

    @Override
    public void onDispose() {
        Log.e("csw", "onCreate: ");
        if(mSTMobileHumanActionNative != null){
            mSTMobileHumanActionNative.destroyInstance();
        }

        if(mSTMobileEffectNative != null){
            mSTMobileEffectNative.destroyInstance();
        }

        mGLRender.destroyFrameBuffers();
        ///mCameraProxy.releaseCamera();
    }

    @Override
    public int changeSticker(String path) {
        //"sticker/kehuceshi.zip"
        int ret = mSTMobileEffectNative.changePackageFromAssetsFile(path, mContext.getAssets());
        Log.e("csw", "changeSticker: "+ret );
        return ret;
    }

    @Override
    public int removeSticker() {
        mSTMobileEffectNative.clear();
        return 0;
    }

    private void initHumanAction(){
        int ret = mSTMobileHumanActionNative.createInstanceFromAssetFile("models/M_SenseME_Face_Video_Template_p_3.9.0.3.model", STCommonNative.ST_MOBILE_DETECT_MODE_PREVIEW, mContext.getAssets());
        Log.e("csw", "human create ret: "+ret);
    }

    private void initEffects(){
        int ret = mSTMobileEffectNative.createInstance(mContext, STMobileEffectNative.EFFECT_CONFIG_NONE);
        Log.e("csw", "effects create ret: "+ret);
    }

    private int mTextureId = OpenGLUtils.NO_TEXTURE;
    private int mCameraID = Camera.CameraInfo.CAMERA_FACING_FRONT;
    protected void setUpCamera() {
        // 初始化Camera设备预览需要的显示区域(mSurfaceTexture)
        mCameraProxy = new CameraProxy(mContext);
        if (mCameraProxy.getCamera() == null) {
            if (mCameraProxy.getNumberOfCameras() == 1) {
                mCameraID = Camera.CameraInfo.CAMERA_FACING_BACK;
            }
            mCameraProxy.openCamera(mCameraID);
        }

        if (mTextureId == OpenGLUtils.NO_TEXTURE) {
            mTextureId = OpenGLUtils.getExternalOESTextureID();
            mSurfaceTexture = new SurfaceTexture(mTextureId);
            //mSurfaceTexture.setOnFrameAvailableListener(mOnFrameAvailableListener);
        }

        mCameraProxy.setPreviewSize(mImageHeight, mImageWidth);
        mCameraProxy.startPreview(mSurfaceTexture, null);
    }
}
