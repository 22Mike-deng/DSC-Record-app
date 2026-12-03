package com.lirecord.note.domain.model

/**
 * 图片引用的两种形态：
 * - 网络链接（http/https），备份时原样带走
 * - 本地图片（`local://文件名`），文件在应用私有目录，备份时替换成占位符
 *
 * 这里只做前缀判断，不碰文件系统，domain/validation 层可以放心用。
 */
object ImageRef {

    const val SCHEME = "local://"

    /** 备份里代表「这张图是本地图片、不随备份走」的占位符前缀。 */
    const val BACKUP_PLACEHOLDER_PREFIX = "local://backup-image-"

    fun isLocal(url: String?): Boolean = url?.startsWith(SCHEME) == true

    /** 占位符同样是 local://，但文件不存在，展示时要直接走占位插画。 */
    fun isPlaceholder(url: String?): Boolean =
        url?.startsWith(BACKUP_PLACEHOLDER_PREFIX) == true

    fun backupPlaceholder(index: Int): String = "$BACKUP_PLACEHOLDER_PREFIX$index"

    /**
     * 备份导出用：本地图片换成占位符（文件不随备份走），网络链接原样保留。
     * 占位符按位置编号，避免多张图被去重合并成一条。
     */
    fun toBackupUrl(url: String, index: Int): String =
        if (isLocal(url)) backupPlaceholder(index) else url
}

/** 图片记录的图片来源。整条记录统一一种来源，避免半链接半本地难以解释。 */
enum class ImageSource(val label: String) {
    LINK("链接"),
    LOCAL("相册"),
    ;

    companion object {
        fun fromStored(value: String?): ImageSource? =
            entries.firstOrNull { it.name == value }

        /** 按首图判断来源；空值按链接处理。 */
        fun of(url: String?): ImageSource =
            if (ImageRef.isLocal(url)) LOCAL else LINK
    }
}
