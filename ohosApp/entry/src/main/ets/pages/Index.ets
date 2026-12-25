import { common, ConfigurationConstant } from '@kit.AbilityKit';
import { fileIo } from '@kit.CoreFileKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { Kuikly, KRRenderNativeMode } from '@kuikly-open/render';
import { runtime, StudyDelegate } from '../kuikly/StudyRuntime';

@Entry
@Component
struct Index {
  private delegate: StudyDelegate = new StudyDelegate();
  private initialNightMode: boolean = false;
  private bankFiles: string = '';
  private largeType: boolean = false;
  @State failed: boolean = false;

  aboutToAppear(): void {
    const context = this.getUIContext().getHostContext() as common.UIAbilityContext | undefined;
    const mode = context?.config.colorMode;
    this.largeType = (context?.config.fontSizeScale ?? 1) > 1.1;
    this.delegate.filesDir = context?.filesDir ?? '';
    this.initialNightMode = mode === ConfigurationConstant.ColorMode.COLOR_MODE_DARK;
    if (context) {
      try {
        this.bankFiles = fileIo.listFileSync(context.resourceDir + '/bank').join('|');
      } catch {
        this.bankFiles = '';
      }
    }
  }

  onBackPress(): boolean {
    return this.delegate.onBackPress();
  }

  onPageShow(): void {
    this.delegate.pageDidAppear();
  }

  onPageHide(): void {
    this.delegate.pageDidDisappear();
  }

  build() {
    Stack() {
      Kuikly({
        pageName: 'StudyHome',
        pageData: { 'isNightMode': this.initialNightMode, 'bankFiles': this.bankFiles, 'largeType': this.largeType },
        nativeManager: runtime,
        delegate: this.delegate,
        executeMode: KRRenderNativeMode.Native,
        contextCode: '',
        onControllerReadyCallback: (controller) => {
          controller.registerExceptionCallback((mode, stack) => {
            hilog.error(0, 'Study', '渲染失败 %{private}s', stack);
            this.failed = true;
          });
        }
      })
      if (this.failed) {
        Text('科目一首页加载失败，请重新打开应用。')
          .padding(24)
          .backgroundColor($r('sys.color.ohos_id_color_background'))
      }
    }
    .width('100%')
    .height('100%')
  }
}
