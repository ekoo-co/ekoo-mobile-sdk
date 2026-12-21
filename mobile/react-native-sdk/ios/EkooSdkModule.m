#import <React/RCTBridgeModule.h>
#import <React/RCTViewManager.h>

@interface RCT_EXTERN_MODULE(EkooSdkModule, NSObject)

RCT_EXTERN_METHOD(configure:(NSString *)environment
                  baseUrl:(NSString *)baseUrl
                  websiteId:(NSString *)websiteId
                  apiKey:(NSString *)apiKey
                  widgetVersion:(NSString *)widgetVersion)

@end

@interface RCT_EXTERN_MODULE(EkooWidgetViewManager, RCTViewManager)

RCT_EXPORT_VIEW_PROPERTY(productId, NSString)
RCT_EXPORT_VIEW_PROPERTY(locale, NSString)
RCT_EXPORT_VIEW_PROPERTY(variant, NSString)
RCT_EXPORT_VIEW_PROPERTY(options, NSString)
RCT_EXPORT_VIEW_PROPERTY(onWidgetEvent, RCTDirectEventBlock)
RCT_EXPORT_VIEW_PROPERTY(onContentSize, RCTDirectEventBlock)

@end

@interface RCT_EXTERN_MODULE(EkooStickyWidgetViewManager, RCTViewManager)

RCT_EXPORT_VIEW_PROPERTY(productId, NSString)
RCT_EXPORT_VIEW_PROPERTY(locale, NSString)
RCT_EXPORT_VIEW_PROPERTY(variant, NSString)
RCT_EXPORT_VIEW_PROPERTY(options, NSString)
RCT_EXPORT_VIEW_PROPERTY(onWidgetEvent, RCTDirectEventBlock)

@end
