#import "StudyViewController.h"
#import <OpenKuiklyIOSRender/KuiklyRenderViewControllerBaseDelegator.h>

static UIColor *StudyColor(unsigned int rgb) {
    return [UIColor colorWithRed:((rgb >> 16) & 255) / 255.0
                           green:((rgb >> 8) & 255) / 255.0
                            blue:(rgb & 255) / 255.0
                           alpha:1];
}

@interface StudyViewController () <KuiklyRenderViewControllerBaseDelegatorDelegate>
@property (nonatomic, strong) KuiklyRenderViewControllerBaseDelegator *renderer;
@property (nonatomic, strong) UIView *pageContainer;
@property (nonatomic, strong) UIView *statusBarBackground;
@property (nonatomic, assign) BOOL nightMode;
@end

@implementation StudyViewController

- (void)viewDidLoad {
    [super viewDidLoad];
    self.statusBarBackground = [[UIView alloc] init];
    [self.view addSubview:self.statusBarBackground];
    self.pageContainer = [[UIView alloc] initWithFrame:self.view.safeAreaLayoutGuide.layoutFrame];
    self.pageContainer.clipsToBounds = YES;
    [self.view addSubview:self.pageContainer];

    if (@available(iOS 17.0, *)) {
        [self registerForTraitChanges:@[UITraitUserInterfaceStyle.class]
                           withTarget:self
                               action:@selector(syncAppearance)];
    }
}

- (void)syncAppearance {
    BOOL night = self.traitCollection.userInterfaceStyle == UIUserInterfaceStyleDark;
    if (self.renderer && night == self.nightMode) {
        return;
    }
    self.nightMode = night;
    self.statusBarBackground.backgroundColor = StudyColor(night ? 0x10292E : 0xFFFFFF);
    self.view.backgroundColor = StudyColor(night ? 0x10292E : 0xFFFFFF);
    [self setNeedsStatusBarAppearanceUpdate];

    // Keep the same pager and its exam-city selection when only appearance changes.
    if (self.renderer) {
        [self.renderer sendWithEvent:@"themeDidChanged" data:@{@"isNightMode": @(night)}];
    }
}

- (void)traitCollectionDidChange:(UITraitCollection *)previousTraitCollection {
    [super traitCollectionDidChange:previousTraitCollection];
    if (@available(iOS 17.0, *)) {
        return;
    }
    if (self.renderer) {
        [self syncAppearance];
    }
}

- (void)viewIsAppearing:(BOOL)animated {
    [super viewIsAppearing:animated];
    // The window's final traits are available here, before the first frame.
    [self syncAppearance];
    if (!self.renderer) {
        self.pageContainer.frame = self.view.safeAreaLayoutGuide.layoutFrame;
        NSString *bankPath = [NSBundle.mainBundle.resourcePath stringByAppendingPathComponent:@"bank"];
        NSArray<NSString *> *files = [NSFileManager.defaultManager contentsOfDirectoryAtPath:bankPath error:nil];
        self.renderer = [[KuiklyRenderViewControllerBaseDelegator alloc]
            initWithPageName:@"StudyHome" pageData:@{@"isNightMode": @(self.nightMode),
                                                    @"largeType": @(UIContentSizeCategoryCompareToCategory(
                                                        self.traitCollection.preferredContentSizeCategory,
                                                        UIContentSizeCategoryLarge) == NSOrderedDescending),
                                                    @"bankFiles": [files componentsJoinedByString:@"|"] ?: @""}];
        self.renderer.delegate = self;
        [self.renderer viewDidLoadWithView:self.pageContainer];
    }
    [self.renderer viewWillAppear];
}

- (UIStatusBarStyle)preferredStatusBarStyle {
    return self.nightMode ? UIStatusBarStyleLightContent : UIStatusBarStyleDarkContent;
}

- (NSURL *)resourceFolderUrlForKuikly:(NSString *)pageName {
    // CocoaPods preserves both home/ and bank/ under the app's resource root.
    return NSBundle.mainBundle.resourceURL;
}

- (void)fetchContextCodeWithPageName:(NSString *)pageName
                     resultCallback:(KuiklyContextCodeCallback)callback {
    // Kuikly resolves the KSP-generated entry by the framework's base name.
    callback(@"shared", nil);
}

- (void)viewDidLayoutSubviews {
    [super viewDidLayoutSubviews];
    self.statusBarBackground.frame = CGRectMake(0, 0, CGRectGetWidth(self.view.bounds), self.view.safeAreaInsets.top);
    self.pageContainer.frame = self.view.safeAreaLayoutGuide.layoutFrame;
    [self.renderer viewDidLayoutSubviews];
}

- (void)viewDidAppear:(BOOL)animated {
    [super viewDidAppear:animated];
    [self.renderer viewDidAppear];
}

- (void)viewWillDisappear:(BOOL)animated {
    [super viewWillDisappear:animated];
    [self.renderer viewWillDisappear];
}

- (void)viewDidDisappear:(BOOL)animated {
    [super viewDidDisappear:animated];
    [self.renderer viewDidDisappear];
}

@end
