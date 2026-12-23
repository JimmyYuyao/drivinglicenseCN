#import <OpenKuiklyIOSRender/KRBaseModule.h>
#import <sys/stat.h>
#import <errno.h>

@interface KRPracticeModule : KRBaseModule
@end

static const NSUInteger PracticeByteLimit = 128 * 1024;

static dispatch_queue_t PracticeQueue(void) {
    static dispatch_queue_t queue;
    static dispatch_once_t once;
    dispatch_once(&once, ^{
        queue = dispatch_queue_create("com.jimmyyuyao.drivinglicensecn.practice", DISPATCH_QUEUE_SERIAL);
    });
    return queue;
}

static NSURL *PracticeDirectory(void) {
    NSFileManager *files = NSFileManager.defaultManager;
    NSError *error = nil;
    NSURL *base = [files URLForDirectory:NSApplicationSupportDirectory
                               inDomain:NSUserDomainMask
                      appropriateForURL:nil create:YES error:&error];
    if (!base) return nil;
    NSURL *directory = [base URLByAppendingPathComponent:@"Practice" isDirectory:YES];
    if (![files createDirectoryAtURL:directory withIntermediateDirectories:YES attributes:nil error:&error]) {
        return nil;
    }
    if (![directory setResourceValue:@YES forKey:NSURLIsExcludedFromBackupKey error:&error]) return nil;
    return directory;
}

// Only ENOENT counts as an absent slot. Keep empty or truncated files distinguishable.
static NSString *PracticeRead(NSURL *url) {
    struct stat info;
    if (lstat(url.fileSystemRepresentation, &info) != 0) {
        return errno == ENOENT ? @"-" : nil;
    }
    if (!S_ISREG(info.st_mode) || info.st_size < 0 || info.st_size > PracticeByteLimit) return nil;
    NSError *error = nil;
    NSData *data = [NSData dataWithContentsOfURL:url options:0 error:&error];
    if (!data || data.length != (NSUInteger)info.st_size) return nil;
    return [@"+" stringByAppendingString:[data base64EncodedStringWithOptions:0]];
}

static NSDictionary *PracticeTransact(NSString *raw) {
    if (![raw isKindOfClass:NSString.class]) return nil;
    NSError *error = nil;
    NSData *json = [raw dataUsingEncoding:NSUTF8StringEncoding];
    if (!json) return nil;
    NSDictionary *args = [NSJSONSerialization JSONObjectWithData:json options:0 error:&error];
    if (![args isKindOfClass:NSDictionary.class]) return nil;
    NSString *request = args[@"request"];
    if (![request isKindOfClass:NSString.class]) return nil;
    NSURL *directory = PracticeDirectory();
    if (!directory) return nil;
    NSURL *a = [directory URLByAppendingPathComponent:@"practice-a"];
    NSURL *b = [directory URLByAppendingPathComponent:@"practice-b"];
    NSString *first = PracticeRead(a);
    NSString *second = PracticeRead(b);
    if (!first || !second) return nil;
    if ([args[@"op"] isEqual:@"write"]) {
        BOOL targetA = [args[@"slot"] isEqual:@"0"];
        if (!targetA && ![args[@"slot"] isEqual:@"1"]) return nil;
        if ([first isEqual:args[@"a"]] && [second isEqual:args[@"b"]]) {
            NSString *value = args[@"value"];
            if (![value isKindOfClass:NSString.class] || ![value hasPrefix:@"+"] ||
                value.length > 1 + (PracticeByteLimit + 2) / 3 * 4) return nil;
            NSString *encoded = [value substringFromIndex:1];
            NSData *data = [[NSData alloc] initWithBase64EncodedString:encoded options:0];
            if (!data.length || data.length > PracticeByteLimit ||
                ![[data base64EncodedStringWithOptions:0] isEqualToString:encoded]) return nil;
            if (![data writeToURL:(targetA ? a : b) options:NSDataWritingAtomic error:&error]) return nil;
            NSString *x = PracticeRead(a);
            NSString *y = PracticeRead(b);
            if (![x isEqual:(targetA ? value : first)] || ![y isEqual:(targetA ? second : value)]) return nil;
            first = x;
            second = y;
        }
    } else if (![args[@"op"] isEqual:@"read"]) {
        return nil;
    }
    return @{@"request": request, @"a": first, @"b": second};
}

@implementation KRPracticeModule
- (void)transact:(NSDictionary *)args {
    NSString *params = args[KR_PARAM_KEY];
    KuiklyRenderCallback callback = args[KR_CALLBACK_KEY];
    if (!callback) return;
    __weak KRPracticeModule *owner = self;
    dispatch_async(PracticeQueue(), ^{
        @autoreleasepool {
            NSDictionary *reply = PracticeTransact(params) ?: @{};
            dispatch_async(dispatch_get_main_queue(), ^{
                if (owner) callback(reply);
            });
        }
    });
}
@end
