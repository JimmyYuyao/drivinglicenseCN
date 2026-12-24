# 江南路书插画原稿

2026-12-24 · `redesign-study-and-expand-visual-bank` · 第七阶段 A、B 共用以下两张首页背景。

使用内置 ImageGen 生成不透明 PNG。第一张按文字生成，第二张以第一张为唯一图片参考做夜景编辑。未使用外部图库、第三方车标或 CLI。下列提示词逐字记录，省略行末空格。保留原图和 SHA-256 以便核对，重复输入不会保证相同输出。

| 原稿 | 用途 | SHA-256 |
| --- | --- | --- |
| [晴日](lake-day.png) | 日间学习首页，右侧橙车，左侧文字留白 | `6247ac1f46042d57f69e51518d84bf34b51ec1510859b91c102422f7a8e13401` |
| [月夜](lake-night.png) | 深色系统，保持同一位置和画幅 | `353d323082c1a89ef0674bac4f3954f3a87b8373422d9bfd943fc7a3baf4c100` |

[演示](../index.html)只把插画铺在首页任务区。按钮、动态数字和题文与背景分离。导航线图、快捷图标和错题本小图由项目在 [prototype.js](../prototype.js) 以 SVG 路径绘制。两幅成图未发现文字、商标或个人信息，画面上可操作的文字和进度由应用绘制。交通环境为风格化想象，不能用来解释法规、作为题图或声称取景地。题图取自[项目已审核媒体](../../../content/question-bank/media.json)，不对题图做生成式编辑。

## 日间生成

```text
Use case: illustration-story. Asset type: full-bleed landscape hero illustration for the Chinese driving study app, ~1.9:1 wide. Generate artwork only, no UI, no text.
Make a sophisticated illustrated travel poster, a single cinematic frame of a small vivid tangerine orange vintage-inspired modern compact hatchback (no logos) with dark petrol-blue windows and cream highlights driving along the curve of a lakeside road in Jiangnan, China. Clear recognisable large three-quarter FRONT view of car at lower RIGHT facing a little LEFT. The car occupies x=57–91% and y=48–85% so it stays fully within the right half with margin. Sweeping diagonal ribbon of deep jade asphalt enters from the bottom and turns to right; a few crisp ivory road dashes. Elegant shoreline details on right half: white houses and dark tiled roofs, delicate stone moon bridge, layered blue-green hills, crisp pine silhouettes, high apricot sun and two tiny swifts. Dappled tree shade on the road.
The LEFT 46% must remain very calm: expansive nearly solid pale seafoam sky #d6f5ef and mist lake with faint tonal distant hill, open uninterrupted light mint across full top left and middle left for adding text later. No branches or sun or clouds on the left. Concentrate the seductive detail and all strong contrasts on the right and lower edge. Bold reductive flat screenprinted shapes, restrained fine paper grain, mature graphic illustration in the tradition of midcentury Japanese travel lithographs, rich petrol teal shadows, lagoon turquoise water, pale mint, pops of bright orange on the car. Inviting, bright, exceptionally well composed, a unique polished brand asset. No artists' marks, letters, license plate text, traffic signage, people, advertising, product mockup, split panels, frames, border, gradient fades, other cars or photorealism.
```

## 夜间编辑

```text
Use case: lighting-weather. Edit the supplied illustration of the orange car by the Jiangnan lake. Keep the precise landscape ratio, composition, perspective, main shapes and proportions of the car, tree, houses, hills, road and bridge. Turn this into the matching late-night travel poster. Replace sun with a fine luminous pale yellow crescent moon high on the right. Indigo and dark petrol green sky, moonlit deep blue-green water, warm golden lit windows and fine reflections, glimmers of moonlight on leaves, muted emerald road and two softly glowing yellow headlamps. Keep the tangerine orange car recognisable, beautifully contrasted, warm. Preserve the precision and slightly speckled screen print texture of the original poster. The LEFT 46% of frame is deep, still, nearly flat very dark petrol blue (#102c3b), a few tonal silhouettes, ideal for later adding white text. No distracting detail, stars or glare on left. Do not add any writing, characters, people, text, panels, borders, logos, numbers, license plates or UI. Single continuous illustration, no mockup.
```

## 应用资源对照

| 源稿 | [应用 home 目录](../../../shared/src/commonMain/assets/home/) | 导出方式 |
| --- | --- | --- |
| lake-day.png、lake-night.png | jiangsu.png、jiangsu-night.png | 按字节复制原稿，端上等比裁切。两幅在每个安装包内各一份 |
| 自绘 SVG 路线、计时、错题、背诵、信号灯与桥 | route、timer、book、recall、signal、bridge | 本机 Chromium Canvas 透明 PNG，192 × 192 |
| 自绘错题本插图 | notebook | 同方式导出，384 × 384 |
| 导航与定位、放大 | home、bank、score 各四态，pin 两态，zoom 一态 | 同方式导出，96 × 96。按图标选用日夜、选中及白色前景 |

[应用资源摘要](assets.sha256)按仓库根目录列出全部 24 个文件。用 `python scripts/home_assets.py` 核查名单、解码和原稿一致性，加 `--apk androidApp/build/outputs/apk/debug/androidApp-debug.apk` 可核对包内文件与仓库逐字节一致。修改图标后同时更新摘要、截图和检查清单。原稿、原型、截图与演示数据仅保存在文档侧。设备实测见[第七阶段验证](../verification.md)。
