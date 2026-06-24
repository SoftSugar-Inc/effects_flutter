package com.example.st_mobile_flutter_plugin;

public class STEffectsInput {
    int textureId;
    int textureFormat;
    int width;
    int height;
    int orientation;
    int rotate;
    boolean needMirror;

    boolean needOutputBuffer;
    int outputBufferFormat;

    /**
     * 渲染输入参数
     *
     * @param textureId 输入纹理
     * @param orientation 图像image中人脸朝向
     * @param rotate 图像image生成纹理后旋转需要的方向
     * @param needMirror 是否需要mirror图像
     * @param needOutputBuffer 是否需要输出buffer
     * @param outputBufferFormat 输出buffer格式
     * @return 错误码，参见EffectsParams.ResultCode
     */
    public STEffectsInput(int textureId, int width, int height, int orientation, int rotate, boolean needMirror, boolean needOutputBuffer, int outputBufferFormat){
        //this.image = image;
        this.textureId = textureId;
        this.width = width;
        this.height = height;
        this.orientation = orientation;
        this.rotate = rotate;
        this.needMirror = needMirror;
        this.needOutputBuffer = needOutputBuffer;
        this.outputBufferFormat = outputBufferFormat;
    }

//    public EffectsImage getImage() {
//        return image;
//    }

    public int getTextureId() {
        return textureId;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public void setWidth(int width) {
        this.width = width;
    }

    public void setHeight(int height) {
        this.height = height;
    }

    public int getOrientation() {
        return orientation;
    }

    public boolean isNeedMirror() {
        return needMirror;
    }

    public boolean isNeedOutputBuffer() {
        return needOutputBuffer;
    }

    public int getRotate() {
        return rotate;
    }

    public int getOutputBufferFormat() {
        return outputBufferFormat;
    }

    public void setOrientation(int orientation) {
        this.orientation = orientation;
    }

    public void setTextureId(int textureId) {
        this.textureId = textureId;
    }

    public void setNeedMirror(boolean needMirror) {
        this.needMirror = needMirror;
    }

    public void setRotate(int rotateO) {
        this.rotate = rotate;
    }

    public void setNeedOutputBuffer(boolean needOutputBuffer) {
        this.needOutputBuffer = needOutputBuffer;
    }

    public void setOutputBufferFormat(int outputBufferFormat) {
        this.outputBufferFormat = outputBufferFormat;
    }
}
