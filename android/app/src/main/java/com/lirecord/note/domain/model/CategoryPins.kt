package com.lirecord.note.domain.model

/**
 * 词云库两个 Tab（关键词 / 提示词）共用的子类展示约定：
 * 「全部」虚拟子类 + 子类置顶排序。
 *
 * 虚拟「全部」不是真实子类：不落库、不可置顶，也不能在它下面直接新增 / 清空 / 导入；
 * 它只是浏览时的过滤值，用来查看当前大类的全部数据。
 */
object CategoryPins {

    /** 虚拟子类「全部」的哨兵编码；真实子类（内置 / CUSTOM_）不会使用这种形式。 */
    const val ALL_CODE = "__ALL__"
    const val ALL_LABEL = "全部"

    fun isAll(code: String): Boolean = code == ALL_CODE

    /**
     * 置顶排序：置顶列表按顺序前置（最新置顶在前），其余保持原有自然顺序；
     * 已失效 / 未知 code 忽略，不会凭空造出子类。
     */
    fun <T> order(items: List<T>, code: (T) -> String, pinned: List<String>): List<T> {
        if (pinned.isEmpty()) return items
        val byCode = items.associateBy(code)
        val pinnedItems = pinned.distinct().mapNotNull { byCode[it] }
        if (pinnedItems.isEmpty()) return items
        val pinnedCodes = pinnedItems.map(code).toSet()
        return pinnedItems + items.filterNot { code(it) in pinnedCodes }
    }

    /**
     * 切换置顶：新置顶插到最前（后置顶的排更前），取消则移除；重复项不累积。
     */
    fun toggle(pinned: List<String>, code: String): List<String> =
        if (code in pinned) {
            pinned.filterNot { it == code }
        } else {
            listOf(code) + pinned.filterNot { it == code }
        }

    /** 去掉被删除子类的置顶记录，避免置顶列表里留下死 code。 */
    fun without(pinned: List<String>, code: String): List<String> =
        pinned.filterNot { it == code }

    /**
     * 默认选中的子类：有置顶时取第一个仍有效的置顶子类（最新置顶在前），否则回到「全部」。
     *
     * 置顶列表可能残留已删除 / 不属于当前大类的 code，所以只认 [codes] 里真实存在的项；
     * 全部置顶都失效时同样退回 [ALL_CODE]，不会选中一个不存在的子类。
     */
    fun defaultCode(codes: List<String>, pinned: List<String>): String =
        pinned.firstOrNull { it in codes } ?: ALL_CODE
}
