import { Configuration, ConfigurationConstant, UIAbility } from '@kit.AbilityKit';
import { window } from '@kit.ArkUI';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { KuiklyRenderAdapterManager } from '@kuikly-open/render';
import { StudyLog, StudyRouter } from '../kuikly/Adapters';

export default class EntryAbility extends UIAbility {
  private mainWindow?: window.Window;

  onCreate(): void {
    // Follow the device preference instead of forcing light or dark mode.
    try {
      this.context.getApplicationContext().setColorMode(ConfigurationConstant.ColorMode.COLOR_MODE_NOT_SET);
    } catch {
      hilog.warn(0, 'Study', '无法设置系统外观偏好，将沿用当前配置。');
    }
  }

  private updateBars(config: Configuration): void {
    const mode = config.colorMode;
    if (!this.mainWindow || (mode !== ConfigurationConstant.ColorMode.COLOR_MODE_LIGHT &&
        mode !== ConfigurationConstant.ColorMode.COLOR_MODE_DARK)) {
      return;
    }
    const night = mode === ConfigurationConstant.ColorMode.COLOR_MODE_DARK;
    const content = night ? '#FFFFFF' : '#000000';
    this.mainWindow.setWindowSystemBarProperties({
      statusBarColor: night ? '#10292E' : '#FFFFFF',
      statusBarContentColor: content,
      navigationBarColor: night ? '#10292E' : '#FFFFFF',
      navigationBarContentColor: content
    }).catch(() => {
      hilog.warn(0, 'Study', '当前窗口无法更新系统栏颜色。');
    });
  }

  onConfigurationUpdate(config: Configuration): void {
    this.updateBars(config);
  }

  onWindowStageCreate(stage: window.WindowStage): void {
    this.mainWindow = stage.getMainWindowSync();
    this.mainWindow.setWindowLayoutFullScreen(false).catch(() => {
      hilog.warn(0, 'Study', '当前窗口将沿用系统安全区设置。');
    });
    this.updateBars(this.context.config);
    KuiklyRenderAdapterManager.krLogAdapter = new StudyLog();
    KuiklyRenderAdapterManager.krRouterAdapter = new StudyRouter();
    stage.loadContent('pages/Index', (error) => {
      if (error.code) {
        hilog.error(0, 'Study', '加载首页失败，错误码 %{public}d', error.code);
      }
    });
  }

  onWindowStageDestroy(): void {
    this.mainWindow = undefined;
  }
}
