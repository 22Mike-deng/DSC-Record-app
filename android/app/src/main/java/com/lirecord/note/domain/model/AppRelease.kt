package com.lirecord.note.domain.model

/**
 * 一条版本更新记录，用于设置页的「更新记录」。
 *
 * 按 [AppChangelog.entries] 的顺序展示，最新版本排在最前并高亮。
 */
data class AppRelease(
    val version: String,
    val date: String,
    val highlights: List<String>,
)

/**
 * 内置更新记录。发版时在列表最前面追加一条，并同步 `versionName`。
 *
 * 只写用户能感知的变化，不写重构、依赖升级这类内部改动。
 */
object AppChangelog {

    val entries: List<AppRelease> = listOf(
        AppRelease(
            version = "1.0.18",
            date = "2026-12-02",
            highlights = listOf(
                "分析任务落库：重启应用后任务栏里仍有历史任务与结果",
                "历史任务可随时导入关键词，导入后自动移除",
                "上次异常退出遗留的「分析中」任务会自动标为中断，不再一直转圈",
            ),
        ),
        AppRelease(
            version = "1.0.17",
            date = "2026-12-02",
            highlights = listOf(
                "AI 分析改为后台任务：提交后立刻返回，可以连续投递多条",
                "词云库新增任务栏，显示进度、耗时与结果，完成可一键导入",
                "支持中途取消任务，离开页面任务照常运行",
            ),
        ),
        AppRelease(
            version = "1.0.16",
            date = "2026-12-02",
            highlights = listOf(
                "修复推理模型分析长提示词失败：不再把模型的思考过程当成答案",
                "分段从 1200 字缩到 800 字，失败时自动对半拆再试",
                "输出预算提高到 6000，并限制每子类最多 10 个关键词",
            ),
        ),
        AppRelease(
            version = "1.0.15",
            date = "2026-12-02",
            highlights = listOf(
                "修复 AI 分析结果解析：模型用 ```json 包裹时不再报「不是 JSON 结果」",
                "兼容前后带解释文字、末尾多余逗号等常见格式，失败时提示里带上原文片段",
            ),
        ),
        AppRelease(
            version = "1.0.14",
            date = "2026-12-02",
            highlights = listOf(
                "AI 分析长提示词时自动分段处理，并显示「第 x/y 段」进度",
                "兼容推理模型：内容在 reasoning_content 时也能正确读取",
                "输出被截断时给出明确提示，不再报「没有返回结果」",
                "工具页恢复：图片分割与图片压缩（改系统相册选择器）",
            ),
        ),
        AppRelease(
            version = "1.0.13",
            date = "2026-12-01",
            highlights = listOf(
                "词云库支持自定义子类：子类行末尾「+ 子类」新增，长按可删除",
                "AI 分析可先勾选允许归类的大类，勾多个时由模型判断每个词属于哪类",
                "AI 请求超时放宽到 180 秒，长提示词不会再被误判为无响应",
            ),
        ),
        AppRelease(
            version = "1.0.12",
            date = "2026-12-01",
            highlights = listOf(
                "新增工具页：小工具以 1:1 卡片导航，卡片图标可自定义",
                "图片分割：九宫格、三列、方形、心形与自由 N×N，生成后确认再保存",
                "图片压缩：JPEG / PNG / WebP 多格式，显示前后大小并可拖动扫描线对比",
            ),
        ),
        AppRelease(
            version = "1.0.11",
            date = "2026-12-01",
            highlights = listOf(
                "新增词云库：图片 / 视频 / 组合三类，按子类归档关键词，点击即复制",
                "支持批量导入（自动识别分隔符、编号并去重）与导入导出备份",
                "支持 AI 分析提示词，把关键词按子类拆出来并批量写入",
                "首页卡片记住图片比例，滚动回来不再高度跳动",
            ),
        ),
        AppRelease(
            version = "1.0.10",
            date = "2026-11-30",
            highlights = listOf(
                "详情页图片按原图比例显示，不再被裁切",
                "详情页「作品链接」列出全部图片链接，可逐条复制",
                "编辑页的其他图片缩略图可点开预览，并支持用直链替换",
            ),
        ),
        AppRelease(
            version = "1.0.9",
            date = "2026-12-01",
            highlights = listOf(
                "编辑页的附加图片有了缩略图，填入链接就能确认是哪一张",
                "首页卡片按作品真实比例显示，视频统一为 3:4 竖版封面",
                "创作库卡片整卡可点，点卡片任意位置即可展开或收起",
                "搜索记录新增最近搜索与历史词建议，搜过的词不用再打一遍",
                "分类与专辑合并为一页，用分段切换，各自的新建与整理保持不变",
                "新增词云库与工具页，为后续的图片处理和词云生成预留入口",
            ),
        ),
        AppRelease(
            version = "1.0.8",
            date = "2026-11-30",
            highlights = listOf(
                "一条图片记录可保存最多 5 张图片，详情页左右翻看",
                "首页最近记录改为瀑布流，卡片只显示封面",
                "创作库卡片默认收起，点「展开」查看统计与快捷记录入口",
            ),
        ),
        AppRelease(
            version = "1.0.7",
            date = "2026-11-29",
            highlights = listOf(
                "模型设置支持填写完整接口地址，智谱等非 /v1 路径的服务商可直接使用",
            ),
        ),
        AppRelease(
            version = "1.0.6",
            date = "2026-11-29",
            highlights = listOf(
                "模型设置新增「测试连接」，保存前先验证配置是否可用",
                "详情页视频改为页内直接播放，进入页面即预加载封面",
                "分类与专辑选择改用居中弹窗，矮屏机型不再被底部遮挡",
                "记录、分类、专辑的操作菜单新增「导出备份」，按范围导出",
            ),
        ),
        AppRelease(
            version = "1.0.5",
            date = "2026-11-29",
            highlights = listOf(
                "标题输入框新增「优化」，按提示词自动生成标题",
                "设置里可配置模型接口与 API Key，支持 OpenAI 兼容服务",
                "生成的标题可一键采用，也可补充要求后继续生成",
            ),
        ),
        AppRelease(
            version = "1.0.4",
            date = "2026-11-29",
            highlights = listOf(
                "设置页新增「更新记录」，可按版本倒序查看历史变更",
                "当前版本在记录列表中高亮标注",
            ),
        ),
        AppRelease(
            version = "1.0.3",
            date = "2026-11-29",
            highlights = listOf(
                "详情页点击封面即可预览：视频直接播放，图片查看大图",
                "预览弹窗支持复制解析后的直链",
            ),
        ),
        AppRelease(
            version = "1.0.2",
            date = "2026-11-29",
            highlights = listOf(
                "新增链接预览，编辑时可展开确认作品内容",
                "支持解析豆包视频分享链接，直接播放",
            ),
        ),
        AppRelease(
            version = "1.0.1",
            date = "2026-11-29",
            highlights = listOf(
                "应用更名为 DSC-Record，启用全新图标",
                "设置页版本号改为读取应用信息，与安装包保持一致",
            ),
        ),
        AppRelease(
            version = "1.0.0",
            date = "2026-11-29",
            highlights = listOf(
                "首个正式版本：图片与视频创作记录",
                "分类、专辑整理，关键词搜索与组合筛选",
                "JSON 备份导出与导入",
            ),
        ),
    )
}
