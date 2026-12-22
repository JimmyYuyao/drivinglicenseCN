import { common } from '@kit.AbilityKit';
import { router } from '@kit.ArkUI';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { IKRLogAdapter, IKRRouterAdapter, KRRecord } from '@kuikly-open/render';

export class StudyLog implements IKRLogAdapter {
  d(tag: string, msg: string): void {
    hilog.debug(0, tag, '%{private}s', msg);
  }

  i(tag: string, msg: string): void {
    hilog.info(0, tag, '%{private}s', msg);
  }

  e(tag: string, msg: string): void {
    hilog.error(0, tag, '%{private}s', msg);
  }
}

// Only the study home is registered in this milestone.
export class StudyRouter implements IKRRouterAdapter {
  openPage(context: common.UIAbilityContext, pageName: string, pageData: KRRecord): void {
    if (pageName === 'StudyHome') {
      router.back({ url: 'pages/Index' });
    } else {
      hilog.warn(0, 'Study', '未注册的页面 %{private}s', pageName);
    }
  }

  closePage(context: common.UIAbilityContext): void {
    router.back();
  }
}
