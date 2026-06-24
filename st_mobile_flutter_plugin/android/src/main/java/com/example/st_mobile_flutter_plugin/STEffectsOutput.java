package com.example.st_mobile_flutter_plugin;

public class STEffectsOutput {
    private int textureId;
    private STEffectsBufferImage image;

    /**
     * 渲染输输出参数
     *
     * @param textureId 输出纹理
     * @param image     输出图像
     */
    public STEffectsOutput(int textureId, STEffectsBufferImage image){
        this.textureId = textureId;
        this.image = image;
    }

    public void setTextureId(int textureId) {
        this.textureId = textureId;
    }

    public void setImage(STEffectsBufferImage image) {
        this.image = image;
    }

    public int getTextureId() {
        return textureId;
    }

    public STEffectsBufferImage getImage() {
        return image;
    }
}
