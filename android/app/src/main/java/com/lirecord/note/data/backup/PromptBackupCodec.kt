package com.lirecord.note.data.backup

import com.lirecord.note.domain.model.Prompt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant

/**
 * 提示词库专属备份的编解码（独立文件格式，与设置页全量备份 [BackupBundle]、Skills 备份互不干扰）。
 *
 * 单独一套格式的原因与 Skills 备份相同：用户可能只想把提示词抄到另一台设备，
 * 而全量备份是「换机迁移」，字段与版本节奏必须各自独立。
 *
 * 本文件是纯 JVM 实现（不碰 Uri / Room），可直接在 `src/test` 做单元测试。
 */
internal object PromptBackupCodec {

    /** 文件身份标记，用来拒绝「别的 JSON 也能导入」。 */
    const val KIND = "lirecord-prompts"

    /** 当前格式版本；只拒绝「比本端更高」或「非正数」的文件。 */
    const val FORMAT_VERSION = 1

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        prettyPrint = true
    }

    /** 把领域模型编码成备份 JSON；[now] 仅用于固定导出时间，测试可注入。 */
    fun encode(prompts: List<Prompt>, now: Instant = Instant.now()): String {
        val bundle = PromptBackupBundle(
            // 身份标记必须显式写出：`kind` 没有默认值（见 PromptBackupBundle 的说明），
            // 一旦漏写，导出文件会带 `"kind": null`，自己导出的文件自己都读不回来
            kind = KIND,
            formatVersion = FORMAT_VERSION,
            exportedAt = now.toString(),
            prompts = prompts.map { prompt ->
                PromptBackupItem(
                    title = prompt.title.trim(),
                    kind = prompt.kind.stored,
                    category = prompt.categoryCode.trim(),
                    // 提示词只去掉首尾空白，内部换行与缩进属于内容本身
                    prompt = prompt.prompt.trim(),
                    createdAt = prompt.createdAt.toEpochMilli(),
                )
            },
        )
        return json.encodeToString(PromptBackupBundle.serializer(), bundle)
    }

    /**
     * 解析备份 JSON。
     *
     * 三类拒绝原因分开报错，用户才知道是「选错文件」还是「应用太旧」：
     * 解析失败 → 不是提示词库备份 JSON；身份不符 → 不是提示词库备份；版本过高 → 需要升级应用。
     * **身份校验先于版本校验**：选错文件时不能被误报成「版本过高」。
     *
     * @throws PromptBackupException 文件不可用时抛出，`message` 直接可展示。
     */
    fun decode(raw: String): List<PromptBackupItem> {
        val bundle = try {
            json.decodeFromString(PromptBackupBundle.serializer(), raw)
        } catch (error: Exception) {
            throw PromptBackupException("文件不是提示词库备份 JSON")
        }
        if (bundle.kind != KIND) {
            throw PromptBackupException("不是本应用的提示词库备份")
        }
        // 0 与负数同样没有意义：版本号从 1 起，未来若改成 0 起会在此显式暴露
        if (bundle.formatVersion <= 0) {
            throw PromptBackupException("备份版本不受支持（v${bundle.formatVersion}），请重新导出")
        }
        if (bundle.formatVersion > FORMAT_VERSION) {
            throw PromptBackupException("备份版本过高（v${bundle.formatVersion}），请升级应用")
        }
        return bundle.prompts
    }
}

/** 提示词库备份不可用（格式、身份、版本三类原因），`message` 已经是可以直接展示的中文。 */
internal class PromptBackupException(message: String) : Exception(message)

/**
 * 提示词库备份文件结构。
 *
 * [kind] **刻意不给默认值**：应用里另有多套字段高度重叠的 JSON（设置页全量备份带
 * `formatVersion` 与 `prompts` 段、词云库备份同为 `formatVersion = 1`、Skills 备份带 `kind`），
 * 若这里默认成 [PromptBackupCodec.KIND]，缺 `kind` 的它们就会被静默放行——
 * 轻则误报「版本过高」，重则把第三方数据灌进 prompts 表。可空 + 无默认值让 `null != KIND` 直接拒绝。
 *
 * [prompts] 必须保留空列表默认值：手改过 / 云盘精简过字段的旧文件仍要能导入。
 */
@Serializable
internal data class PromptBackupBundle(
    val kind: String? = null,
    val formatVersion: Int = PromptBackupCodec.FORMAT_VERSION,
    val exportedAt: String = "",
    val prompts: List<PromptBackupItem> = emptyList(),
)

/**
 * 一条提示词的备份形态。
 *
 * 不带本地自增 ID：导入按 `(kind, category, prompt)` 去重，只增不改，ID 没有跨设备意义。
 * [title] 为空串表示无标题；[createdAt] 缺省时由导入方补当前时间。
 */
@Serializable
internal data class PromptBackupItem(
    val title: String = "",
    val kind: String,
    val category: String,
    val prompt: String,
    val createdAt: Long? = null,
)
