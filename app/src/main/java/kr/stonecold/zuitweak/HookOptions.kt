package kr.stonecold.zuitweak

import android.content.Context
import kr.stonecold.zuitweak.common.*
import kr.stonecold.zuitweak.hooks.HookMenuCategory

object HookOptions {
    fun getHookCategoryGroups(context: Context): List<HookCategoryGroup> {
        val categoryOrder = listOf(
            HookMenuCategory.COMMON to LanguageUtil.getString(R.string.hook_menu_category_common),
            HookMenuCategory.ROW to LanguageUtil.getString(R.string.hook_menu_category_row),
            HookMenuCategory.PRC to LanguageUtil.getString(R.string.hook_menu_category_prc),
            HookMenuCategory.DEVICE to LanguageUtil.getString(R.string.hook_menu_category_device),
            HookMenuCategory.UNFUCKZUI to LanguageUtil.getString(R.string.hook_menu_category_unfuckzui),
            HookMenuCategory.DEVELOPMENT to LanguageUtil.getString(R.string.hook_menu_category_development),
        )

        val categoriesWithOptions = mutableMapOf<HookMenuCategory, MutableList<HookOption>>()

        val hooks = HookManager.getAllHooks()

        hooks.filter { hook -> !hook.menuItem.isDebug || BuildConfig.DEBUG }
            .forEach { hook ->
                val category = hook.menuItem.category

                val (isEnabled, message) = hook.isEnabledMenu(context)

                val targetPackages = (hook.hookTargetPackage + hook.hookTargetPackageOptional).joinToString()
                val targetText = if (targetPackages.isNotBlank()) "대상: $targetPackages" else ""
                val unavailableReason = message.takeIf { it.isNotBlank() }?.let { "사용 불가: $it" }

                val option = HookOption(
                    key = hook.javaClass.simpleName,
                    title = hook.menuItem.title,
                    description = hook.menuItem.description,
                    isEnabledOption = isEnabled,
                    defaultEnabled = hook.menuItem.defaultSelected,
                    targetText = targetText,
                    unavailableReason = unavailableReason,
                )

                categoriesWithOptions.computeIfAbsent(category) { mutableListOf() }.add(option)
            }

        return categoryOrder.mapNotNull { (category, name) ->
            categoriesWithOptions[category]?.let { HookCategoryGroup(category, name, it) }
        }
    }

    fun getHookOptions(context: Context): List<Pair<String, List<HookOption>>> =
        getHookCategoryGroups(context).map { it.title to it.options }
}

data class HookCategoryGroup(
    val category: HookMenuCategory,
    val title: String,
    val options: List<HookOption>,
)

data class HookOption(
    val key: String,
    val title: String,
    val description: String,
    val isEnabledOption: Boolean,
    val defaultEnabled: Boolean,
    val targetText: String = "",
    val unavailableReason: String? = null,
)
