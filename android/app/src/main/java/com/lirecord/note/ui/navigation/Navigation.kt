package com.lirecord.note.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.lirecord.note.LiRecordApplication
import com.lirecord.note.domain.model.RecordType
import com.lirecord.note.ui.collection.CollectionKind
import com.lirecord.note.ui.collection.CollectionScreen
import com.lirecord.note.ui.home.HomeScreen
import com.lirecord.note.ui.library.CollectionLibraryScreen
import com.lirecord.note.ui.record.RecordDetailScreen
import com.lirecord.note.ui.record.RecordEditorScreen
import com.lirecord.note.ui.record.RecordListScreen
import com.lirecord.note.ui.search.SearchScreen
import com.lirecord.note.ui.settings.AppearanceScreen
import com.lirecord.note.ui.settings.ModelSettingsScreen
import com.lirecord.note.ui.settings.SettingsScreen
import com.lirecord.note.ui.skills.SkillsScreen
import com.lirecord.note.domain.model.ToolId
import com.lirecord.note.ui.tools.CompressToolScreen
import com.lirecord.note.ui.tools.NavWebScreen
import com.lirecord.note.ui.tools.SplitToolScreen
import com.lirecord.note.ui.tools.WatermarkToolScreen
import com.lirecord.note.ui.tools.ToolsScreen
import com.lirecord.note.ui.wordcloud.WordCloudScreen

object Routes {
    const val HOME = "home"

    /** 图片与视频共用同一个页面，类型在页内切换，不再走导航参数。 */
    const val RECORDS = "records"

    /** 分类与专辑合并为一页，页内用分段控件切换。 */
    const val LIBRARY = "library"
    const val WORD_CLOUD = "wordcloud"
    const val TOOLS = "tools"
    /** Skills 提示词库，第四个一级 Tab。 */
    const val SKILLS = "skills"
    const val EDITOR = "editor?type={type}&recordId={recordId}"
    const val DETAIL = "detail/{recordId}"
    const val COLLECTION = "collection/{kind}/{id}"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val MODEL_SETTINGS = "model-settings"
    const val APPEARANCE = "appearance"

    const val NO_RECORD = -1L

    fun editor(type: RecordType, recordId: Long? = null): String =
        "editor?type=${type.routeSegment}&recordId=${recordId ?: NO_RECORD}"

    fun detail(recordId: Long): String = "detail/$recordId"

    fun collection(kind: CollectionKind, id: Long): String = "collection/${kind.route}/$id"
}

@Composable
fun LiRecordNavHost(navController: NavHostController) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
    ) {
        composable(Routes.HOME) {
            val context = LocalContext.current
            HomeScreen(
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
                onOpenRecords = { type ->
                    // 先把首页当前分段带到作品页，再切换 Tab
                    if (type != null) {
                        (context.applicationContext as LiRecordApplication)
                            .container
                            .recordsSelection
                            .set(type)
                    }
                    navController.navigateToTab(Routes.RECORDS)
                },
                onOpenEditor = { type -> navController.navigate(Routes.editor(type)) },
                onOpenRecord = { id -> navController.navigate(Routes.detail(id)) },
            )
        }

        composable(Routes.RECORDS) {
            RecordListScreen(
                onOpenEditor = { recordType -> navController.navigate(Routes.editor(recordType)) },
                onOpenRecord = { id -> navController.navigate(Routes.detail(id)) },
                onOpenSearch = { navController.navigate(Routes.SEARCH) },
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(
                navArgument("type") {
                    type = NavType.StringType
                    defaultValue = "image"
                },
                navArgument("recordId") {
                    type = NavType.LongType
                    defaultValue = Routes.NO_RECORD
                },
            ),
        ) { entry ->
            val type = RecordType.fromRoute(entry.arguments?.getString("type")) ?: RecordType.IMAGE
            val recordId = (entry.arguments?.getLong("recordId") ?: Routes.NO_RECORD)
                .takeIf { it > 0L }
            RecordEditorScreen(
                recordId = recordId,
                type = type,
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
                onOpenModelSettings = { navController.navigate(Routes.MODEL_SETTINGS) },
            )
        }

        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("recordId") { type = NavType.LongType }),
        ) { entry ->
            val recordId = entry.arguments?.getLong("recordId") ?: 0L
            RecordDetailScreen(
                recordId = recordId,
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate(Routes.editor(RecordType.IMAGE, id)) },
            )
        }

        composable(Routes.LIBRARY) {
            CollectionLibraryScreen(
                onBack = { navController.popBackStack() },
                onOpenCategory = { id ->
                    navController.navigate(Routes.collection(CollectionKind.CATEGORY, id))
                },
                onOpenAlbum = { id ->
                    navController.navigate(Routes.collection(CollectionKind.ALBUM, id))
                },
            )
        }

        composable(Routes.WORD_CLOUD) {
            WordCloudScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.TOOLS) {
            ToolsScreen(onOpenTool = { tool -> navController.navigate(tool.route) })
        }

        composable(Routes.SKILLS) {
            SkillsScreen()
        }

        composable(ToolId.SPLIT.route) {
            SplitToolScreen(onBack = { navController.popBackStack() })
        }

        composable(ToolId.COMPRESS.route) {
            CompressToolScreen(onBack = { navController.popBackStack() })
        }

        composable(ToolId.WATERMARK.route) {
            WatermarkToolScreen(onBack = { navController.popBackStack() })
        }

        composable(ToolId.NAV.route) {
            NavWebScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = Routes.COLLECTION,
            arguments = listOf(
                navArgument("kind") {
                    type = NavType.StringType
                    defaultValue = CollectionKind.CATEGORY.route
                },
                navArgument("id") { type = NavType.LongType },
            ),
        ) { entry ->
            val kind = CollectionKind.fromRoute(entry.arguments?.getString("kind"))
            val id = entry.arguments?.getLong("id") ?: 0L
            CollectionScreen(
                kind = kind,
                collectionId = id,
                onBack = { navController.popBackStack() },
                onOpenRecord = { recordId -> navController.navigate(Routes.detail(recordId)) },
                onAddRecord = { type -> navController.navigate(Routes.editor(type)) },
            )
        }

        composable(Routes.SEARCH) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onOpenRecord = { id -> navController.navigate(Routes.detail(id)) },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenModelSettings = { navController.navigate(Routes.MODEL_SETTINGS) },
                onOpenAppearance = { navController.navigate(Routes.APPEARANCE) },
            )
        }

        composable(Routes.MODEL_SETTINGS) {
            ModelSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.APPEARANCE) {
            AppearanceScreen(onBack = { navController.popBackStack() })
        }
    }
}

/** 底部导航切换：保留各 Tab 滚动状态，避免返回栈无限增长。 */
fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
