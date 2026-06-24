#import "STMobileFlutterPlugin.h"
#import "STMobileFlutterTexture.h"
#import "STMobileWrapper.h"
#import "EFGlobalSingleton.h"
#import "EffectsCamera.h"
#import "Wrapper/EffectsProcess/EffectMacro.h"

@import VideoToolbox;
@import Photos;
@import CoreMotion;

@interface STMobileFlutterPlugin () <EffectsCameraDelegate>

@property (nonatomic, strong) EffectsCamera *effectsCamera;

@property (nonatomic, strong) NSObject<FlutterTextureRegistry> *textureRegistry;
@property (nonatomic, strong) STMobileWrapper *wrapper;
@property (nonatomic) CVPixelBufferRef originPixelBuffer;

@property (nonatomic, strong) STMobileFlutterTexture *originalFlutterTexture;
@property (nonatomic, strong) STMobileFlutterTexture *processedFlutterTexture;

@property (nonatomic) CVPixelBufferRef copiedPixelBuffer;

@property (nonatomic, strong) CMMotionManager *motionManager;

@property (nonatomic, assign) BOOL isComparing;

@end

@implementation STMobileFlutterPlugin
{
    CVPixelBufferRef _inputPixelBuffer;
#if EFFECTS_LOG
    CFAbsoluteTime _cameraFPSStartTime;
    NSUInteger _cameraFPSFrameCount;
#endif
}

+ (void)registerWithRegistrar:(NSObject<FlutterPluginRegistrar>*)registrar {
    FlutterMethodChannel* channel = [FlutterMethodChannel
                                     methodChannelWithName:@"s_t_mobile_flutter_plugin"
                                     binaryMessenger:[registrar messenger]];
    STMobileFlutterPlugin* instance = [[STMobileFlutterPlugin alloc] initWithTextureRegistry:registrar.textures];
    [registrar addMethodCallDelegate:instance channel:channel];
}

- (instancetype)initWithTextureRegistry:(NSObject<FlutterTextureRegistry> *)textureRegistry {
    self = [super init];
    if (self) {
        _textureRegistry = textureRegistry;
    }
    return self;
}

- (void)handleMethodCall:(FlutterMethodCall*)call result:(FlutterResult)result {
    id resultArgument = FlutterMethodNotImplemented;
    if ([call.method isEqualToString:@"initialiseWrapper"]) {
        if (call.arguments) {
            FlutterStandardTypedData *licenseFlutterData = call.arguments[@"buffer"];
            NSData *data = licenseFlutterData.data;
            [STMobileWrapper authorizeWithLicenseData:data];
            self.wrapper = [[STMobileWrapper alloc] initWithConfig:@{
                
            } context:nil error:nil];
            if (self.wrapper) {
                NSLog(@"@mahaomeng handle创建成功");
            }
            [self.wrapper setHumanActionParam:ST_HUMAN_ACTION_PARAM_HEAD_SEGMENT_INSTANCE andVal:1.0 error:nil];
            if (!self.processedFlutterTexture) {
                self.processedFlutterTexture = [[STMobileFlutterTexture alloc] init];
                int64_t textureID = [self.textureRegistry registerTexture:self.processedFlutterTexture];
                [self.textureRegistry textureFrameAvailable:textureID];
                self.processedFlutterTexture.textureID = textureID;
            }
            
            resultArgument = @(self.processedFlutterTexture.textureID);
        }
    }
    else if ([call.method isEqualToString:@"processBuffer"]) {
        if (call.arguments) {
            NSDictionary *arguments = call.arguments;
            NSInteger width = [arguments[@"width"] integerValue];
            NSInteger height = [arguments[@"height"] integerValue];
            NSArray *planes = arguments[@"planes"];
            BOOL isShowOrigingal = [arguments[@"showOrigingal"] boolValue];
            int rotate = [arguments[@"rotate"] intValue];
            BOOL isFrontCamera = [arguments[@"isFrontCamera"] boolValue];
            
            int64_t textureID = [self processCameraImageWithWidth:width height:height orientation:rotate isFront:isFrontCamera planes:planes showOriginal:isShowOrigingal];
            NSDictionary *textureInfo = @{
                @"textureID": @(textureID),
                @"width": @(width),
                @"height": @(height)
            };
            resultArgument = textureInfo;
        }
    }
    
#pragma mark - HumanAction
    else if ([call.method isEqualToString:@"addSubModel"]) {
        if (call.arguments) {
            FlutterStandardTypedData *licenseFlutterData = call.arguments[@"buffer"];
            dispatch_async(dispatch_get_global_queue(0, 0), ^{
                NSError *error;
                [self.wrapper addSubModelFromBuffer:licenseFlutterData.data error:&error];
            });
            resultArgument = @(0);
        }
    }
#pragma mark -
    
#pragma mark - HumanAction animal tracker
    else if ([call.method isEqualToString:@"addAnimalSubModel"]) {
        if (call.arguments) {
            FlutterStandardTypedData *licenseFlutterData = call.arguments[@"buffer"];
            dispatch_async(dispatch_get_global_queue(0, 0), ^{
                NSError *error;
                [self.wrapper addAnimalSubModelFromBuffer:licenseFlutterData.data error:&error];
            });
            resultArgument = @(0);
        }
    }
#pragma mark -
    
#pragma mark - Effect
    
#pragma mark -
    
#pragma mark - Camera
    else if ([call.method isEqualToString:@"startPreview"]) {
        [self startCamera];
        resultArgument = @(0);
    }
    else if ([call.method isEqualToString:@"stopPreview"]) {
        [self stopCamera];
        resultArgument = @(0);
    }
    else if ([call.method isEqualToString:@"switchCamera"]) {
        [self switchCamera];
        resultArgument = @(0);
    }
    
#pragma mark -
    
#pragma mark - 贴纸
    else if ([call.method isEqualToString:@"changePackage"]) {
        if (call.arguments) {
            FlutterStandardTypedData *flutterData = call.arguments[@"buffer"];
            NSError *error;
            int packageID = [self.wrapper changePackageWithBuffer:flutterData.data error:&error];
            resultArgument = @(packageID);
        }
    }
    else if ([call.method isEqualToString:@"removePackage"]) {
        if (call.arguments) {
            int packageID = [call.arguments[@"packageID"] intValue];
            NSError *error;
            [self.wrapper removePackage:packageID error:&error];
            resultArgument = @(error.code);
        }
    }
    else if ([call.method isEqualToString:@"removeAllPackages"]) {
        NSError *error;
        [self.wrapper clearPackagesError:&error];
        resultArgument = @(error.code);
    }
    else if ([call.method isEqualToString:@"setBeautyGroupStrength"]) {
        if (call.arguments) {
            int packageID = [call.arguments[@"packageID"] intValue];
            int type = [call.arguments[@"type"] intValue];
            float strength = [call.arguments[@"strength"] floatValue];
            NSError *error;
            [self.wrapper setPackageBeautyGroup:packageID type:type strength:strength error:&error];
            resultArgument = @(error.code);
        }
    }
    else if ([call.method isEqualToString:@"getTriggerAction"]) {
        uint64_t action = [self.wrapper getDetectConfig];
        uint64_t handAction = [self.wrapper getHumanTriggerActions];
        uint64_t customAction = [self.wrapper getCustomEventConfig];
        resultArgument = @{
            @"action": @(action),
            @"handAction": @(handAction),
            @"customAction": @(customAction)
        };
    }
#pragma mark -
    
#pragma mark - 美妆、美颜、滤镜
    else if ([call.method isEqualToString:@"setBeautyParam"]) {
        if (call.arguments) {
            int param = [call.arguments[@"param"] intValue];
            float value = [call.arguments[@"value"] floatValue];
            NSError *error;
            [self.wrapper setBeautyParam:param andVal:value error:&error];
            resultArgument = @(error.code);
        }
    }
    else if ([call.method isEqualToString:@"setBeautyBuffer"]) {
        if (call.arguments) {
            FlutterStandardTypedData *licenseFlutterData = call.arguments[@"buffer"];
            int type = [call.arguments[@"type"] intValue];
            NSError *error;
            if (licenseFlutterData == [NSNull null]) {
                [self.wrapper setBeautyPath:type path:nil error:&error];
            } else {
                [self.wrapper setBeautyBuffer:type buffer:licenseFlutterData.data error:&error];
            }
            resultArgument = @(error.code);
        }
    }
    else if ([call.method isEqualToString:@"setBeautyMode"]) {
        if (call.arguments) {
            int type = [call.arguments[@"type"] intValue];
            int mode = [call.arguments[@"mode"] intValue];
            NSError *error;
            [self.wrapper setBeautyMode:type mode:mode error:&error];
            resultArgument = @(error.code);
        }
    }
    else if ([call.method isEqualToString:@"setBeautyStrength"]) {
        if (call.arguments) {
            int type = [call.arguments[@"type"] intValue];
            float strength = [call.arguments[@"strength"] floatValue];
            NSError *error;
            [self.wrapper setBeautyStrength:type strength:strength error:&error];
            resultArgument = @(error.code);
        }
    }
#pragma mark -
    
#pragma mark - 3D微整形
    else if ([call.method isEqualToString:@"get3DBeautyParts"]) {
        NSError *error;
        NSArray *arrary = [self.wrapper get3dBeautyPartsMapError:&error];
        if (arrary) {
            resultArgument = @{
                @"info": arrary
            };
        } else {
            resultArgument = @(error.code);
        }
    }
    else if ([call.method isEqualToString:@"set3DBeautyStrength"]) {
        if (call.arguments) {
            NSDictionary *beautyInfo = call.arguments;
            NSError *error;
            [self.wrapper set3dBeautyPartMapStrength:beautyInfo error:&error];
            resultArgument = @(error.code);
        }
    }
#pragma mark -
    
#pragma mark - 截图
    else if ([call.method isEqualToString:@"takePicture"]) {
        CVPixelBufferRef snapshotPixelBuffer = [self snapshotCopiedPixelBuffer];
        if (!snapshotPixelBuffer) {
            resultArgument = @NO;
            result(resultArgument);
            return;
        }
        CGImageRef image = NULL;
        VTCreateCGImageFromCVPixelBuffer(snapshotPixelBuffer, nil, &image);
        CVPixelBufferRelease(snapshotPixelBuffer);
        if (image) {
            UIImage *snapshotImage = [UIImage imageWithCGImage:image];
            CGImageRelease(image);
            NSData *imageData = UIImagePNGRepresentation(snapshotImage);
            dispatch_async(dispatch_get_main_queue(), ^{
                if (!imageData) {
                    NSLog(@"Error creating png data from current pixel buffer");
                    return;
                }
                [PHPhotoLibrary requestAuthorization:^(PHAuthorizationStatus status) {
                    BOOL authorized = status == PHAuthorizationStatusAuthorized;
                    if (@available(iOS 14, *)) {
                        authorized = authorized || status == PHAuthorizationStatusLimited;
                    }
                    if (authorized) {
                        [[PHPhotoLibrary sharedPhotoLibrary] performChanges:^{
                            PHAssetCreationRequest *creationRequest = [PHAssetCreationRequest creationRequestForAsset];
                            [creationRequest addResourceWithType:PHAssetResourceTypePhoto data:imageData options:nil];
                        } completionHandler:^(BOOL success, NSError *error) {
                            if (success) {
                                // 图像保存成功
                            } else {
                                // 图像保存失败
                                NSLog(@"Error saving image to photo library: %@", error.localizedDescription);
                            }
                        }];
                    }
                }];
            });
            resultArgument = @YES;
        } else {
            resultArgument = @NO;
        }
    }
#pragma mark -
    
#pragma mark - sources
    else if ([call.method isEqualToString:@"releaseSources"]) {
        [self releaseSources];
        resultArgument = nil;
    }
#pragma mark -
    
#pragma mark - get orientation
    else if ([call.method isEqualToString:@"getDeviceOrientation"]) {
        if (call.arguments) {
            BOOL isFont = [call.arguments[@"isFont"] boolValue];
            BOOL isMirrored = [call.arguments[@"isMirrored"] boolValue];
            CMAccelerometerData *accelerometerData = self.motionManager.accelerometerData;
            UIDeviceOrientation deviceOrientation;
            if (accelerometerData.acceleration.x >= 0.75) {
                deviceOrientation = UIDeviceOrientationLandscapeRight;
            } else if (accelerometerData.acceleration.x <= -0.75) {
                deviceOrientation = UIDeviceOrientationLandscapeLeft;
            } else if (accelerometerData.acceleration.y <= -0.75) {
                deviceOrientation = UIDeviceOrientationPortrait;
            } else if (accelerometerData.acceleration.y >= 0.75) {
                deviceOrientation = UIDeviceOrientationPortraitUpsideDown;
            } else {
                deviceOrientation = UIDeviceOrientationPortrait;
            }
            st_rotate_type orientation = ST_CLOCKWISE_ROTATE_0;
            switch (deviceOrientation) {
                case UIDeviceOrientationPortrait:
                    orientation = ST_CLOCKWISE_ROTATE_0;
                    break;
                    
                case UIDeviceOrientationPortraitUpsideDown:
                    orientation = ST_CLOCKWISE_ROTATE_180;
                    break;
                    
                case UIDeviceOrientationLandscapeLeft:
                    orientation = ((isFont && isMirrored) || (!isFont && !isMirrored)) ? ST_CLOCKWISE_ROTATE_270 : ST_CLOCKWISE_ROTATE_90;
                    break;
                    
                case UIDeviceOrientationLandscapeRight:
                    orientation = ((isFont && isMirrored) || (!isFont && !isMirrored)) ? ST_CLOCKWISE_ROTATE_90 : ST_CLOCKWISE_ROTATE_270;
                    break;
                    
                default:
                    orientation = ST_CLOCKWISE_ROTATE_0;
                    break;
            }
            resultArgument = @(orientation);
        }
    }
#pragma mark -
    
#pragma mark - custom actions
    else if ([call.method isEqualToString:@"changeCustomEvent"]) {
        if (call.arguments) {
            BOOL isDoubleClick = [call.arguments[@"doubleClick"] boolValue];
            EFGlobalSingleton *globalSingleton = [EFGlobalSingleton sharedInstance];
            if (isDoubleClick) {
                globalSingleton.efTouchTriggerAction = EFFECT_CUSTOM_INPUT_EVENT_SCREEN_DOUBLE_TAP;
            } else{
                globalSingleton.efTouchTriggerAction = EFFECT_CUSTOM_INPUT_EVENT_SCREEN_TAP;
            }
        }
    }
#pragma mark -
    
#pragma mark - 对比
    else if ([call.method isEqualToString:@"showOriginal"]) {
        if (call.arguments) {
            BOOL isComparing = [call.arguments[@"original"] boolValue];
            self.isComparing = isComparing;
        }
        resultArgument = @(0);
    }
    else if ([call.method isEqualToString:@"enableLog"]) {
        resultArgument = @(0);
    }
    else if ([call.method isEqualToString:@"pause"]) {
        resultArgument = @(0);
    }
    else if ([call.method isEqualToString:@"resume"]) {
        resultArgument = @(0);
    }
#pragma mark -
    
    result(resultArgument);
}

#pragma mark - process
- (int64_t)processCameraImageWithWidth:(NSInteger)width height:(NSInteger)height orientation:(st_rotate_type)rotate isFront:(BOOL)isFront planes:(NSArray *)planes showOriginal:(BOOL)isShowOrigingal {
    //    NSLog(@"@mahaomeng %f",  CFAbsoluteTimeGetCurrent());
    // 创建CVPixelBuffer的属性
    CFDictionaryRef attributes = (__bridge CFDictionaryRef)@{
        (__bridge NSString *)kCVPixelBufferIOSurfacePropertiesKey: @{}
    };
    
    // 创建CVPixelBuffer
    if (_originPixelBuffer &&
        (CVPixelBufferGetWidth(_originPixelBuffer) != width ||
         CVPixelBufferGetHeight(_originPixelBuffer) != height ||
         CVPixelBufferGetPixelFormatType(_originPixelBuffer) != kCVPixelFormatType_32BGRA)) {
        CVPixelBufferRelease(_originPixelBuffer);
        _originPixelBuffer = NULL;
    }
    if (!_originPixelBuffer) {
        CVPixelBufferCreate(kCFAllocatorDefault,
                            width,
                            height,
                            kCVPixelFormatType_32BGRA,
                            attributes,
                            &_originPixelBuffer);
    }
    // 将相机图像数据填充到CVPixelBuffer
    size_t planeCount = planes.count;
    for (int i = 0; i < planeCount; i++) {
        FlutterStandardTypedData *planeData = planes[i];
        const uint8_t *planeBytes = (const uint8_t *)planeData.data.bytes;
        CVPixelBufferLockBaseAddress(_originPixelBuffer, 0);
        uint8_t *planeBaseAddress = (uint8_t *)CVPixelBufferGetBaseAddress(_originPixelBuffer);
        size_t bytesPerRow = CVPixelBufferGetBytesPerRow(_originPixelBuffer);
        size_t sourceBytesPerRow = width * 4;
        for (NSInteger row = 0; row < height; row++) {
            memcpy(planeBaseAddress + row * bytesPerRow,
                   planeBytes + row * sourceBytesPerRow,
                   sourceBytesPerRow);
        }
        CVPixelBufferUnlockBaseAddress(_originPixelBuffer, 0);
    }
    if (isShowOrigingal) {
        [self copyPixelBuffer:_originPixelBuffer];
        self.processedFlutterTexture.buffer = _copiedPixelBuffer;
        return self.originalFlutterTexture.textureID;
    } else {
        NSError *error;
        CVPixelBufferRef processedPixelBuffer = [self.wrapper processGetBufferByPixelBuffer:_originPixelBuffer rotate:rotate captureDevicePosition:isFront ? AVCaptureDevicePositionFront : AVCaptureDevicePositionBack originPixelBuffer:NULL error:&error];
        [self copyPixelBuffer:processedPixelBuffer];
        if (error) {
            return self.originalFlutterTexture.textureID;
        } else {
            //            if (!self.processedFlutterTexture) {
            //                self.processedFlutterTexture = [[STMobileFlutterTexture alloc] init];
            //                int64_t textureID = [self.textureRegistry registerTexture:self.processedFlutterTexture];
            self.processedFlutterTexture.buffer = _copiedPixelBuffer;
            //                [self.textureRegistry textureFrameAvailable:textureID];
            //                self.processedFlutterTexture.textureID = textureID;
            //            }
            return self.processedFlutterTexture.textureID;
        }
    }
}
#pragma mark -

#pragma mark - Camera
#if EFFECTS_LOG
- (void)resetCameraFPSLog {
    _cameraFPSStartTime = 0;
    _cameraFPSFrameCount = 0;
}

- (void)printCameraFPSIfNeeded {
    CFAbsoluteTime currentTime = CFAbsoluteTimeGetCurrent();
    if (_cameraFPSStartTime <= 0) {
        _cameraFPSStartTime = currentTime;
        _cameraFPSFrameCount = 0;
    }

    _cameraFPSFrameCount++;
    CFTimeInterval elapsed = currentTime - _cameraFPSStartTime;
    if (elapsed >= 1.0) {
        printf("camera_fps\t%.1f \n", _cameraFPSFrameCount / elapsed);
        _cameraFPSStartTime = currentTime;
        _cameraFPSFrameCount = 0;
    }
}
#endif

-(void)startCamera {
//    self.effectsCamera.devicePosition = AVCaptureDevicePositionFront;
#if EFFECTS_LOG
    [self resetCameraFPSLog];
#endif
    [self.effectsCamera startRunning];
}

-(void)stopCamera {
    [self.effectsCamera stopRunning];
#if EFFECTS_LOG
    [self resetCameraFPSLog];
#endif
}

-(void)switchCamera {
#if EFFECTS_LOG
    [self resetCameraFPSLog];
#endif
    if (self.effectsCamera.devicePosition == AVCaptureDevicePositionBack) {
        self.effectsCamera.devicePosition = AVCaptureDevicePositionFront;
    } else {
        self.effectsCamera.devicePosition = AVCaptureDevicePositionBack;
    }
    [self.wrapper resetHumanAction];
}

-(EffectsCamera *)effectsCamera {
    if (!_effectsCamera) {
        _effectsCamera = [[EffectsCamera alloc] initWithDevicePosition:AVCaptureDevicePositionFront sessionPresset:AVAssetExportPreset1280x720 fps:30 needYuvOutput:YES];
        _effectsCamera.delegate = self;
    }
    return _effectsCamera;
}

- (void)captureOutput:(AVCaptureOutput *)captureOutput didOutputSampleBuffer:(CMSampleBufferRef)sampleBuffer fromConnection:(AVCaptureConnection *)connection {
#if EFFECTS_LOG
    [self printCameraFPSIfNeeded];
#endif
    CVPixelBufferRef pixelBuffer = CMSampleBufferGetImageBuffer(sampleBuffer);
    if (!self.wrapper) {
        [self copyPixelBuffer:pixelBuffer];
        self.processedFlutterTexture.buffer = _copiedPixelBuffer;
        [self.textureRegistry textureFrameAvailable:self.processedFlutterTexture.textureID];
        return;
    }
    //    if (self.isComparing) {
    //        [self copyPixelBuffer:pixelBuffer];
    //    } else {
    NSError *error;
    CVPixelBufferRef processedPixelBuffer = [self.wrapper processGetBufferByPixelBuffer:pixelBuffer rotate:[self getDeviceOrientation] captureDevicePosition:YES ? AVCaptureDevicePositionFront : AVCaptureDevicePositionBack originPixelBuffer:&_inputPixelBuffer error:&error];
    if (self.isComparing) {
        [self copyPixelBuffer:_inputPixelBuffer];
    } else {
        if (error) {
            [self copyPixelBuffer:pixelBuffer];
        } else {
            [self copyPixelBuffer:processedPixelBuffer];
        }
    }
    self.processedFlutterTexture.buffer = _copiedPixelBuffer;
    //    }
    [self.textureRegistry textureFrameAvailable:self.processedFlutterTexture.textureID];
}

-(st_rotate_type)getDeviceOrientation {
    BOOL isFont = YES;
    BOOL isMirrored = isFont;
    CMAccelerometerData *accelerometerData = self.motionManager.accelerometerData;
    UIDeviceOrientation deviceOrientation;
    if (accelerometerData.acceleration.x >= 0.75) {
        deviceOrientation = UIDeviceOrientationLandscapeRight;
    } else if (accelerometerData.acceleration.x <= -0.75) {
        deviceOrientation = UIDeviceOrientationLandscapeLeft;
    } else if (accelerometerData.acceleration.y <= -0.75) {
        deviceOrientation = UIDeviceOrientationPortrait;
    } else if (accelerometerData.acceleration.y >= 0.75) {
        deviceOrientation = UIDeviceOrientationPortraitUpsideDown;
    } else {
        deviceOrientation = UIDeviceOrientationPortrait;
    }
    st_rotate_type orientation = ST_CLOCKWISE_ROTATE_0;
    switch (deviceOrientation) {
        case UIDeviceOrientationPortrait:
            orientation = ST_CLOCKWISE_ROTATE_0;
            break;
            
        case UIDeviceOrientationPortraitUpsideDown:
            orientation = ST_CLOCKWISE_ROTATE_180;
            break;
            
        case UIDeviceOrientationLandscapeLeft:
            orientation = ((isFont && isMirrored) || (!isFont && !isMirrored)) ? ST_CLOCKWISE_ROTATE_270 : ST_CLOCKWISE_ROTATE_90;
            break;
            
        case UIDeviceOrientationLandscapeRight:
            orientation = ((isFont && isMirrored) || (!isFont && !isMirrored)) ? ST_CLOCKWISE_ROTATE_90 : ST_CLOCKWISE_ROTATE_270;
            break;
            
        default:
            orientation = ST_CLOCKWISE_ROTATE_0;
            break;
    }
    return orientation;
}

#pragma mark -

-(void)dealloc {
    if (self.originPixelBuffer) {
        CVPixelBufferRelease(self.originPixelBuffer);
        self.originPixelBuffer = NULL;
    }
    
    @synchronized (self) {
        if (_copiedPixelBuffer) {
            CVPixelBufferRelease(_copiedPixelBuffer);
            _copiedPixelBuffer = NULL;
        }
    }
    
    if (_inputPixelBuffer) {
        CVPixelBufferRelease(_inputPixelBuffer);
    }
}

-(void)releaseSources {
    [self stopCamera];
    dispatch_async(self.effectsCamera.bufferQueue, ^{

        if (self.originPixelBuffer) {
            CVPixelBufferRelease(self.originPixelBuffer);
            self.originPixelBuffer = NULL;
        }
        
        @synchronized (self) {
            if (_copiedPixelBuffer) {
                CVPixelBufferRelease(_copiedPixelBuffer);
                _copiedPixelBuffer = NULL;
            }
        }
        
        self.processedFlutterTexture = nil;
        
        self.wrapper = nil;
        
    });
}

- (BOOL)createPixelBufferLike:(CVPixelBufferRef)pixelBuffer output:(CVPixelBufferRef *)outputPixelBuffer {
    if (!pixelBuffer || !outputPixelBuffer) return NO;
    size_t width = CVPixelBufferGetWidth(pixelBuffer);
    size_t height = CVPixelBufferGetHeight(pixelBuffer);
    OSType pixelFormatType = CVPixelBufferGetPixelFormatType(pixelBuffer);
    NSDictionary *attrs = @{
        (__bridge NSString *)kCVPixelBufferIOSurfacePropertiesKey: @{},
        (__bridge NSString *)kCVPixelBufferOpenGLCompatibilityKey: @YES,
        (__bridge NSString *)kCVPixelBufferMetalCompatibilityKey: @YES,
    };
    return CVPixelBufferCreate(kCFAllocatorDefault,
                               width,
                               height,
                               pixelFormatType,
                               (__bridge CFDictionaryRef)attrs,
                               outputPixelBuffer) == kCVReturnSuccess;
}

- (BOOL)pixelBuffer:(CVPixelBufferRef)lhs isCompatibleWith:(CVPixelBufferRef)rhs {
    if (!lhs || !rhs) return NO;
    return CVPixelBufferGetWidth(lhs) == CVPixelBufferGetWidth(rhs) &&
           CVPixelBufferGetHeight(lhs) == CVPixelBufferGetHeight(rhs) &&
           CVPixelBufferGetPixelFormatType(lhs) == CVPixelBufferGetPixelFormatType(rhs) &&
           CVPixelBufferGetPlaneCount(lhs) == CVPixelBufferGetPlaneCount(rhs);
}

- (BOOL)copyPixelBufferDataFrom:(CVPixelBufferRef)sourcePixelBuffer to:(CVPixelBufferRef)destinationPixelBuffer {
    if (!sourcePixelBuffer || !destinationPixelBuffer) return NO;
    CVReturn sourceLock = CVPixelBufferLockBaseAddress(sourcePixelBuffer, kCVPixelBufferLock_ReadOnly);
    if (sourceLock != kCVReturnSuccess) return NO;
    CVReturn destinationLock = CVPixelBufferLockBaseAddress(destinationPixelBuffer, 0);
    if (destinationLock != kCVReturnSuccess) {
        CVPixelBufferUnlockBaseAddress(sourcePixelBuffer, kCVPixelBufferLock_ReadOnly);
        return NO;
    }

    size_t planeCount = CVPixelBufferGetPlaneCount(sourcePixelBuffer);
    if (planeCount > 0) {
        for (size_t plane = 0; plane < planeCount; plane++) {
            uint8_t *sourceBase = (uint8_t *)CVPixelBufferGetBaseAddressOfPlane(sourcePixelBuffer, plane);
            uint8_t *destinationBase = (uint8_t *)CVPixelBufferGetBaseAddressOfPlane(destinationPixelBuffer, plane);
            size_t sourceBytesPerRow = CVPixelBufferGetBytesPerRowOfPlane(sourcePixelBuffer, plane);
            size_t destinationBytesPerRow = CVPixelBufferGetBytesPerRowOfPlane(destinationPixelBuffer, plane);
            size_t height = MIN(CVPixelBufferGetHeightOfPlane(sourcePixelBuffer, plane),
                                CVPixelBufferGetHeightOfPlane(destinationPixelBuffer, plane));
            size_t bytesToCopy = MIN(sourceBytesPerRow, destinationBytesPerRow);
            for (size_t row = 0; row < height; row++) {
                memcpy(destinationBase + row * destinationBytesPerRow,
                       sourceBase + row * sourceBytesPerRow,
                       bytesToCopy);
            }
        }
    } else {
        uint8_t *sourceBase = (uint8_t *)CVPixelBufferGetBaseAddress(sourcePixelBuffer);
        uint8_t *destinationBase = (uint8_t *)CVPixelBufferGetBaseAddress(destinationPixelBuffer);
        size_t sourceBytesPerRow = CVPixelBufferGetBytesPerRow(sourcePixelBuffer);
        size_t destinationBytesPerRow = CVPixelBufferGetBytesPerRow(destinationPixelBuffer);
        size_t height = MIN(CVPixelBufferGetHeight(sourcePixelBuffer),
                            CVPixelBufferGetHeight(destinationPixelBuffer));
        size_t bytesToCopy = MIN(sourceBytesPerRow, destinationBytesPerRow);
        for (size_t row = 0; row < height; row++) {
            memcpy(destinationBase + row * destinationBytesPerRow,
                   sourceBase + row * sourceBytesPerRow,
                   bytesToCopy);
        }
    }

    CVPixelBufferUnlockBaseAddress(destinationPixelBuffer, 0);
    CVPixelBufferUnlockBaseAddress(sourcePixelBuffer, kCVPixelBufferLock_ReadOnly);
    return YES;
}

- (void)copyPixelBuffer:(CVPixelBufferRef)pixelBuffer {
    if (!pixelBuffer) return;
    @synchronized (self) {
        if (![self pixelBuffer:_copiedPixelBuffer isCompatibleWith:pixelBuffer]) {
            if (_copiedPixelBuffer) {
                CVPixelBufferRelease(_copiedPixelBuffer);
                _copiedPixelBuffer = NULL;
            }
            if (![self createPixelBufferLike:pixelBuffer output:&_copiedPixelBuffer]) {
                NSLog(@"Error creating copied pixel buffer");
                return;
            }
        }
        [self copyPixelBufferDataFrom:pixelBuffer to:_copiedPixelBuffer];
    }
}

- (CVPixelBufferRef)snapshotCopiedPixelBuffer {
    @synchronized (self) {
        if (!_copiedPixelBuffer) return NULL;
        CVPixelBufferRef snapshotPixelBuffer = NULL;
        if (![self createPixelBufferLike:_copiedPixelBuffer output:&snapshotPixelBuffer]) {
            NSLog(@"Error creating snapshot pixel buffer");
            return NULL;
        }
        if (![self copyPixelBufferDataFrom:_copiedPixelBuffer to:snapshotPixelBuffer]) {
            CVPixelBufferRelease(snapshotPixelBuffer);
            return NULL;
        }
        return snapshotPixelBuffer;
    }
}

#pragma mark - properties
-(CMMotionManager *)motionManager {
    if (!_motionManager) {
        _motionManager = [[CMMotionManager alloc] init];
        _motionManager.accelerometerUpdateInterval = 0.5;
        _motionManager.deviceMotionUpdateInterval = 1 / 25.0;
        if ([_motionManager isAccelerometerAvailable]) {
            [_motionManager startAccelerometerUpdates];
        }
        if ([_motionManager isDeviceMotionAvailable]) {
            [_motionManager startDeviceMotionUpdates];
        }
    }
    return _motionManager;
}

@end
