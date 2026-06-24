package com.example.st_mobile_flutter_plugin;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.GLES20;
import android.util.Log;
import com.example.opengl_plg.R;
import com.example.st_mobile_flutter_plugin.glutils.GlUtil;
import com.example.st_mobile_flutter_plugin.glutils.ImageInputRender;
import com.example.st_mobile_flutter_plugin.glutils.OpenGLUtils;
import com.example.st_mobile_flutter_plugin.glutils.TextureRotationUtil;
import com.softsugar.sensear.STCommonNative;
import com.softsugar.sensear.STMobileEffectNative;
import com.softsugar.sensear.STMobileHumanActionNative;
import com.softsugar.sensear.model.STEffectCustomParam;
import com.softsugar.sensear.model.STEffectRenderInParam;
import com.softsugar.sensear.model.STEffectRenderOutParam;
import com.softsugar.sensear.model.STEffectTexture;
import com.softsugar.sensear.model.STQuaternion;
import com.softsugar.sensear.params.STRotateType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

class ImageRender implements OpenGLRenderer.Worker {

    private Context mContext;
    private STMobileHumanActionNative mSTMobileHumanActionNative = new STMobileHumanActionNative();
    private STMobileEffectNative mSTMobileEffectNative = new STMobileEffectNative();
    private long mDetectConfig = STMobileHumanActionNative.ST_MOBILE_FACE_DETECT;

    private Bitmap mInputImageBitmap;
    private int mInputTexture;
    private int mImageWidth, mImageHeight;
    private int mViewPortWidth, mViewPortHeight;
    protected final FloatBuffer mVertexBuffer, mTextureBuffer;
    protected ImageInputRender mImageInputRender;
    protected int[] mEffectTextureId;

    public ImageRender(Context context, int viewPortWidth, int viewPortHeight){
        mContext = context;
        mViewPortWidth = viewPortWidth;
        mViewPortHeight = viewPortHeight;

        mVertexBuffer = ByteBuffer.allocateDirect(TextureRotationUtil.CUBE.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        mVertexBuffer.put(TextureRotationUtil.CUBE).position(0);
        mTextureBuffer = ByteBuffer.allocateDirect(TextureRotationUtil.TEXTURE_NO_ROTATION.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        mTextureBuffer.put(TextureRotationUtil.TEXTURE_NO_ROTATION).position(0);
    }

    @Override
    public void onCreate() {
        boolean isCheck = STLicenseUtils.checkLicense(mContext);
        initHumanAction();
        initEffects();

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inScaled = false; // 没有预先缩放
        mInputImageBitmap = BitmapFactory.decodeResource(mContext.getResources(), R.drawable.feed_14, options);
        mInputTexture = OpenGLUtils.loadTexture(mInputImageBitmap, OpenGLUtils.NO_TEXTURE);
        mImageWidth = mInputImageBitmap.getWidth();
        mImageHeight = mInputImageBitmap.getHeight();
        Log.e("csw", "w x h: "+mImageWidth+"x" +mImageHeight );
        mImageInputRender = new ImageInputRender();
        mImageInputRender.init();
    }

    @Override
    public boolean onDraw() {
        GLES20.glClearColor(0f, 0f, 0f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);

        if (mEffectTextureId == null) {
            mEffectTextureId = new int[1];
            GlUtil.initEffectTexture(mImageWidth, mImageHeight, mEffectTextureId, GLES20.GL_TEXTURE_2D);
        }

        byte[] buffer = textureToBuffer(mInputTexture, mImageWidth, mImageHeight);
        mSTMobileHumanActionNative.nativeHumanActionDetectPtr(buffer, STCommonNative.ST_PIX_FMT_RGBA8888, mDetectConfig, 0, mImageWidth, mImageHeight);
        mSTMobileHumanActionNative.nativeHumanActionPtrCopy();

        STEffectTexture stEffectTexture = new STEffectTexture(mInputTexture, mImageWidth, mImageHeight, 0);
        STEffectTexture stEffectTextureOut = new STEffectTexture(mEffectTextureId[0], mImageWidth, mImageHeight, 0);

        int event = 0;
        STQuaternion stQuaternion = mSTMobileEffectNative.getDefaultCameraQuaternion(true);
        STEffectCustomParam customParam = new STEffectCustomParam(new STQuaternion(stQuaternion.getX(), stQuaternion.getY(), stQuaternion.getZ(), stQuaternion.getW()), false, event);

        STEffectRenderInParam sTEffectRenderInParam = new STEffectRenderInParam(mSTMobileHumanActionNative.getNativeHumanActionPtrCopy(), null, STRotateType.ST_CLOCKWISE_ROTATE_0, STRotateType.ST_CLOCKWISE_ROTATE_0, false, customParam, stEffectTexture, null);
        STEffectRenderOutParam stEffectRenderOutParam = new STEffectRenderOutParam(stEffectTextureOut, null, null);
        int result = mSTMobileEffectNative.render(sTEffectRenderInParam, stEffectRenderOutParam, false);

        int outputTexture = OpenGLUtils.NO_TEXTURE;
        if (stEffectRenderOutParam != null && stEffectRenderOutParam.getTexture() != null) {
            outputTexture = stEffectRenderOutParam.getTexture().getId();
        }

        GLES20.glViewport(0, 0, mViewPortWidth, mViewPortHeight);
        mImageInputRender.onDrawFrame(outputTexture, mVertexBuffer, mTextureBuffer);

        return true;
    }

    @Override
    public void onDispose() {
        Log.e("csw", "onCreate: ");

    }

    @Override
    public int changeSticker(String path) {
        return 0;
    }

    @Override
    public int removeSticker() {
        return 0;
    }

    private void initHumanAction(){
        int ret = mSTMobileHumanActionNative.createInstanceFromAssetFile("models/M_SenseME_Face_Video_Template_p_3.9.0.3.model", STCommonNative.ST_MOBILE_DETECT_MODE_IMAGE, mContext.getAssets());
        Log.e("csw", "human create ret: "+ret);
    }

    private void initEffects(){
        int ret = mSTMobileEffectNative.createInstance(mContext, STMobileEffectNative.EFFECT_CONFIG_NONE);
        mSTMobileEffectNative.changePackageFromAssetsFile("rabbiteating.zip", mContext.getAssets());
        Log.e("csw", "effects create ret: "+ret);
    }

    private byte[] textureToBuffer(int textureId, int width, int height){
        if (textureId == OpenGLUtils.NO_TEXTURE) return null;

        int[] frameBuffers = new int[1];
        ByteBuffer tmpBuffer = ByteBuffer.allocate(width * height * 4);
        GLES20.glGenFramebuffers(1, frameBuffers, 0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frameBuffers[0]);
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, textureId, 0);
        GLES20.glReadPixels(0, 0, width, height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, tmpBuffer);
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);

        return tmpBuffer.array();
    }
}
