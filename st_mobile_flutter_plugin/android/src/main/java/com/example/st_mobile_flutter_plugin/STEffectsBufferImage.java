package com.example.st_mobile_flutter_plugin;

public class STEffectsBufferImage {
    private byte[] imageBuffer;
    private int pixelFormat;
    private int width;
    private int height;

    public STEffectsBufferImage(byte[] imageBuffer, int pixelFormat, int width, int height){
        this.imageBuffer = imageBuffer;
        this.pixelFormat = pixelFormat;
        this.width = width;
        this.height = height;
    }

    public byte[] getImageBuffer() {
        return imageBuffer;
    }

    public int getPixelFormat() {
        return pixelFormat;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public void setImageBuffer(byte[] imageBuffer) {
        this.imageBuffer = imageBuffer;
    }

    public void setPixelFormat(int pixelFormat) {
        this.pixelFormat = pixelFormat;
    }

    public void setWidth(int width) {
        this.width = width;
    }

    public void setHeight(int height) {
        this.height = height;
    }
}
