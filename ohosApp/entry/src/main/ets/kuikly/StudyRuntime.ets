import { Configuration, ConfigurationConstant } from '@kit.AbilityKit';
import {
  IKuiklyViewDelegate,
  KRRenderModuleExportCreator,
  KRRenderViewExportCreator,
  KuiklyNativeManager
} from '@kuikly-open/render';
import nativeEntry from 'libentry.so';
import { KRPracticeModule } from './KRPracticeModule';

class StudyRuntime extends KuiklyNativeManager {
  protected loadNative(): number {
    return nativeEntry.initKuikly();
  }
}

export const runtime = new StudyRuntime();

export class StudyDelegate extends IKuiklyViewDelegate {
  filesDir: string = '';

  // Kuikly registers and releases the environment callback for this delegate.
  onConfigurationUpdate(config: Configuration): void {
    super.onConfigurationUpdate(config);
    const mode = config.colorMode;
    if (mode === ConfigurationConstant.ColorMode.COLOR_MODE_DARK ||
        mode === ConfigurationConstant.ColorMode.COLOR_MODE_LIGHT) {
      this.sendEvent('themeDidChanged', {
        'isNightMode': mode === ConfigurationConstant.ColorMode.COLOR_MODE_DARK
      });
    }
  }

  getCustomRenderViewCreatorRegisterMap(): Map<string, KRRenderViewExportCreator> {
    return new Map<string, KRRenderViewExportCreator>();
  }

  getCustomRenderModuleCreatorRegisterMap(): Map<string, KRRenderModuleExportCreator> {
    const modules = new Map<string, KRRenderModuleExportCreator>();
    modules.set('KRPracticeModule', () => new KRPracticeModule(this.filesDir));
    return modules;
  }
}
