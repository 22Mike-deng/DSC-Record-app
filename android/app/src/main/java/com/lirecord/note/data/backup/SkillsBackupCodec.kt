package com.lirecord.note.data.backup

import com.lirecord.note.domain.model.Skill
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant

/**
 * Skills 专属备份的编解码（独立文件格式，与设置页全量备份 [BackupBundle] 互不干扰）。
 *
 * 单独一套格式的原因：全量备份是「换机迁移」，必须带上分类、作品与其外键；
 * 而 Skills 备份只是「把收录的提示词抄到另一台设备 / 备份到网盘」，
 * 用户可能只想带走 Skills。两者字段与版本节奏都不同，共用一个 formatVersion
 * 会让任何一侧加字段都变成另一侧的不兼容。
 *
 * 本文件是纯 JVM 实现（不碰 Uri / Room），可直接在 `src/test` 做单元测试。
 */
internal object SkillsBackupCodec {

    /** 文件身份标记，用来拒绝「别的 JSON 也能导入」。 */
    const val KIND = "lirecord-skills"

    /** 当前格式版本；只拒绝「比本端更高」或「非正数」的文件。 */
    const val FORMAT_VERSION = 1

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        prettyPrint = true
    }

    /** 把领域模型编码成备份 JSON；[now] 仅用于固定导出时间，测试可注入。 */
    fun encode(skills: List<Skill>, now: Instant = Instant.now()): String {
        val bundle = SkillsBackupBundle(
            // 身份标记必须显式写出：`kind` 没有默认值（见 SkillsBackupBundle 的说明），
            // 一旦漏写，导出文件会带 `"kind": null`，自己导出的文件自己都读不回来
            kind = KIND,
            formatVersion = FORMAT_VERSION,
            exportedAt = now.toString(),
            skills = skills.map { skill ->
                SkillsBackupItem(
                    name = skill.name,
                    category = skill.category,
                    // 提示词只去掉首尾空白，内部换行属于内容本身
                    prompt = skill.prompt.trim(),
                    sourceUrl = skill.sourceUrl?.trim()?.takeIf { it.isNotEmpty() },
                    favorite = skill.favorite,
                    pinnedAt = skill.pinnedAt?.toEpochMilli(),
                    createdAt = skill.createdAt.toEpochMilli(),
                )
            },
        )
        return json.encodeToString(SkillsBackupBundle.serializer(), bundle)
    }

    /**
     * 解析备份 JSON。
     *
     * 三类拒绝原因分开报错，用户才知道是「选错文件」还是「应用太旧」：
     * 解析失败 → 不是备份文件；[KIND] 不符 → 是别的备份；版本过高 → 需要升级应用。
     *
     * @throws SkillsBackupException 文件不可用时抛出，`message` 直接可展示。
     */
    fun decode(raw: String): List<SkillsBackupItem> {
        val bundle = try {
            json.decodeFromString(SkillsBackupBundle.serializer(), raw)
        } catch (error: Exception) {
            throw SkillsBackupException("文件不是 Skills 备份 JSON")
        }
        if (bundle.kind != KIND) {
            throw SkillsBackupException("不是本应用的 Skills 备份")
        }
        // 0 与负数同样没有意义：版本号从 1 起，未来若改成 0 起会在此显式暴露
        if (bundle.formatVersion <= 0) {
            throw SkillsBackupException("备份版本不受支持（v${bundle.formatVersion}），请重新导出")
        }
        if (bundle.formatVersion > FORMAT_VERSION) {
            throw SkillsBackupException("备份版本过高（v${bundle.formatVersion}），请升级应用")
        }
        return bundle.skills
    }
}

/** Skills 备份不可用（格式、身份、版本三类原因），`message` 已经是可以直接展示的中文。 */
internal class SkillsBackupException(message: String) : Exception(message)

/**
 * Skills 备份文件结构。
 *
 * [kind] **刻意不给默认值**：应用里另有两套字段高度重叠的 JSON（设置页全量备份带 `skills` 段、
 * 词云库备份同为 `formatVersion = 1`），若这里默认成 `KIND`，缺 `kind` 的它们就会被静默放行——
 * 轻则误报「版本过高」，重则把第三方数据灌进 skills 表。可空 + 无默认值让 `null != KIND` 直接拒绝。
 *
 * [skills] 反过来**必须**保留空列表默认值：手改过、被云盘精简过字段的旧文件仍要能导入。
 */
@Serializable
internal data class SkillsBackupBundle(
    val kind: String? = null,
    val formatVersion: Int = SkillsBackupCodec.FORMAT_VERSION,
    val exportedAt: String = "",
    val skills: List<SkillsBackupItem> = emptyList(),
)

/**
 * 一条 Skill 的备份形态。
 *
 * 不带本地自增 ID：导入按 `(name, prompt, sourceUrl)` 去重，只增不改，ID 没有跨设备意义。
 * [createdAt] 缺省时由导入方补当前时间；[pinnedAt] 原样恢复（置顶时间决定排序，不做上限）。
 */
@Serializable
internal data class SkillsBackupItem(
    val name: String,
    val category: String,
    val prompt: String,
    val sourceUrl: String? = null,
    val favorite: Boolean = false,
    val pinnedAt: Long? = null,
    val createdAt: Long? = null,
)
