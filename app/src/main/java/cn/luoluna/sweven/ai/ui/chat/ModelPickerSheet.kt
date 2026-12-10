package cn.luoluna.sweven.ai.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.luoluna.sweven.ai.data.db.ModelEntity
import cn.luoluna.sweven.ai.data.db.SmartRouteGroupEntity
import cn.luoluna.sweven.ai.data.db.ref
import cn.luoluna.sweven.ai.data.repo.SmartAggregateCapability
import cn.luoluna.sweven.ai.data.repo.SmartAi
import cn.luoluna.sweven.ai.ui.common.HigBottomSheet
import cn.luoluna.sweven.ai.ui.common.ModelBadgesRow
import cn.luoluna.sweven.ai.ui.common.PageTitle
import cn.luoluna.sweven.ai.ui.common.SectionHeading
import cn.luoluna.sweven.ai.ui.common.UiMetrics
import cn.luoluna.sweven.ai.ui.common.paramsSummary

/** 模型类型筛选：输入或输出任一命中即算——能看图的、能产图的都归「图像」档 */
private enum class TypeFilter(val label: String) {
    ALL("全部"), TEXT("文本"), IMAGE("图像"), VIDEO("视频");

    fun matches(m: ModelEntity): Boolean = when (this) {
        ALL -> true
        TEXT -> m.inputText || m.outputText
        IMAGE -> m.inputImage || m.outputImage
        VIDEO -> m.inputVideo || m.outputVideo
    }

    /** 路由分组的归属判定：按分组对外声明的能力（启用成员交集），与分组卡片上那行摘要同口径 */
    fun matches(cap: SmartAggregateCapability): Boolean = when (this) {
        ALL -> true
        TEXT -> cap.inputText || cap.outputText
        IMAGE -> cap.inputImage || cap.outputImage
        VIDEO -> cap.inputVideo || cap.outputVideo
    }
}

private data class PickerRow(val item: PickerModel, val showHeader: Boolean)

/** 选择器里的路由分组：随行附上对外声明能力（启用成员交集），类型筛选据此判断它属于哪一档 */
data class PickerRouteGroup(
    val group: SmartRouteGroupEntity,
    val capability: SmartAggregateCapability,
)

/** smartAi 聚合能力摘要：「文图→文图 · 支持工具/推理」 */
private fun smartAiCapabilitySummary(cap: SmartAggregateCapability?): String {
    if (cap == null) return ""
    fun mods(text: Boolean, image: Boolean, video: Boolean) = buildList {
        if (text) add("文")
        if (image) add("图")
        if (video) add("视")
    }.joinToString("").ifEmpty { "—" }
    val base = "${mods(cap.inputText, cap.inputImage, cap.inputVideo)}→" +
        mods(cap.outputText, cap.outputImage, cap.outputVideo)
    val extras = buildList {
        if (cap.tools) add("工具")
        if (cap.reasoning) add("推理")
    }
    return if (extras.isEmpty()) base else "$base · 支持${extras.joinToString("/")}"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerSheet(
    onDismiss: () -> Unit,
    models: List<PickerModel>,
    selectedProviderId: Long?,
    selectedModelName: String?,
    onSelect: (PickerModel) -> Unit,
    onGoProviders: () -> Unit,
    smartAiAvailable: Boolean = false,
    smartAiSelected: Boolean = false,
    onSelectSmartAi: () -> Unit = {},
    smartAiCapability: SmartAggregateCapability? = null,
    /** 路由分组（flux-xxx）：列在 flux-auto 之后，组内成员自动切换；筛选了厂商时隐藏，类型筛选按声明能力过滤 */
    routeGroups: List<PickerRouteGroup> = emptyList(),
    selectedGroupKey: String? = null,
    onSelectGroup: (SmartRouteGroupEntity) -> Unit = {},
) {
    // 打开时按当前模型所属厂商筛选。
    val currentAlias = remember(models, selectedProviderId, selectedModelName) {
        models.firstOrNull {
            it.provider.id == selectedProviderId && it.model.ref == selectedModelName
        }?.provider?.alias
    }
    var typeFilter by remember { mutableStateOf(TypeFilter.ALL) }
    var providerFilter by remember { mutableStateOf(currentAlias) }
    val providerAliases = remember(models, typeFilter) {
        buildList {
            models.forEach { m ->
                if (typeFilter.matches(m.model) && m.provider.alias !in this) add(m.provider.alias)
            }
        }
    }
    LaunchedEffect(providerAliases) {
        if (providerFilter != null && providerFilter !in providerAliases) providerFilter = null
    }
    val filtered = models.filter { m ->
        typeFilter.matches(m.model) && (providerFilter == null || m.provider.alias == providerFilter)
    }
    val visibleGroups = routeGroups.filter { typeFilter.matches(it.capability) }
    val showRouteGroups = visibleGroups.isNotEmpty() && providerFilter == null
    val rows = remember(filtered) {
        buildList {
            var lastAlias: String? = null
            filtered.forEach { m ->
                add(PickerRow(m, m.provider.alias != lastAlias))
                lastAlias = m.provider.alias
            }
        }
    }
    val selectedRowIndex = remember(rows, selectedProviderId, selectedModelName) {
        rows.indexOfFirst {
            it.item.provider.id == selectedProviderId && it.item.model.ref == selectedModelName
        }
    }
    val headerCount = (if (smartAiAvailable) 1 else 0) + (if (showRouteGroups) visibleGroups.size else 0)
    val listState = rememberLazyListState()
    // 只定位一次，之后切换筛选时保留用户的滚动控制。
    var located by remember { mutableStateOf(false) }
    LaunchedEffect(selectedRowIndex, headerCount) {
        if (!located && selectedRowIndex >= 0) {
            listState.scrollToItem(headerCount + selectedRowIndex)
            located = true
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    HigBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.padding(horizontal = UiMetrics.pagePadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PageTitle("选择模型")
                ModelTypeSelector(typeFilter, onSelect = { typeFilter = it })
            }
            if (providerAliases.size > 1) {
                val selectedChipIndex = providerAliases.indexOf(currentAlias)
                val chipState = rememberLazyListState(
                    initialFirstVisibleItemIndex = (selectedChipIndex + 1).coerceAtLeast(0),
                )
                LazyRow(
                    state = chipState,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).selectableGroup(),
                    contentPadding = PaddingValues(horizontal = UiMetrics.pagePadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "all_providers") {
                        ProviderOption("全部厂商", providerFilter == null) { providerFilter = null }
                    }
                    items(providerAliases, key = { "provider_$it" }) { alias ->
                        ProviderOption(alias, providerFilter == alias) {
                            providerFilter = if (providerFilter == alias) null else alias
                        }
                    }
                }
            }
            if (rows.isEmpty() && !showRouteGroups) {
                Column(
                    Modifier.fillMaxWidth().padding(UiMetrics.pagePadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("暂无可用模型", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "先到「厂商」页添加厂商并选择模型",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(
                        onClick = {
                            onDismiss()
                            onGoProviders()
                        },
                        modifier = Modifier.heightIn(min = UiMetrics.touchTarget),
                    ) { Text("去添加", style = MaterialTheme.typography.bodyLarge) }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(1f).selectableGroup(),
                    contentPadding = PaddingValues(
                        start = UiMetrics.pagePadding,
                        top = 16.dp,
                        end = UiMetrics.pagePadding,
                        bottom = UiMetrics.sectionSpacing,
                    ),
                ) {
                    // 聚合路由固定置顶，不参与类型筛选。
                    if (smartAiAvailable) {
                        item(key = "smart_ai") {
                            SectionHeading("智能路由", Modifier.padding(start = 16.dp, bottom = 8.dp))
                            ModelSelectionRow(
                                title = SmartAi.MODEL_NAME,
                                selected = smartAiSelected,
                                first = true,
                                last = !showRouteGroups,
                                icon = Icons.Filled.AutoAwesome,
                                onClick = onSelectSmartAi,
                            ) {
                                ModelSelectionDetail(
                                    buildList {
                                        add("全部模型聚合 · 按请求择优选发")
                                        smartAiCapabilitySummary(smartAiCapability)
                                            .takeIf { it.isNotEmpty() }
                                            ?.let { add(it) }
                                        add("失败自动切换候选")
                                    }.joinToString(" · "),
                                )
                            }
                        }
                    }
                    if (showRouteGroups) {
                        itemsIndexed(visibleGroups, key = { _, entry -> "route_group_${entry.group.id}" }) { index, entry ->
                            val first = index == 0 && !smartAiAvailable
                            if (first) {
                                SectionHeading("智能路由", Modifier.padding(start = 16.dp, bottom = 8.dp))
                            }
                            ModelSelectionRow(
                                title = entry.group.routeName,
                                selected = entry.group.groupKey == selectedGroupKey,
                                first = first,
                                last = index == visibleGroups.lastIndex,
                                icon = Icons.Filled.Hub,
                                onClick = { onSelectGroup(entry.group) },
                            ) {
                                ModelSelectionDetail("路由分组 · 同族模型跨厂商自动切换")
                            }
                        }
                    }
                    itemsIndexed(rows, key = { _, row -> row.item.model.id }) { index, row ->
                        val item = row.item
                        if (row.showHeader) {
                            val hasPreviousGroup = index != 0 || smartAiAvailable || showRouteGroups
                            SectionHeading(
                                item.provider.alias,
                                Modifier.padding(
                                    start = 16.dp,
                                    top = if (hasPreviousGroup) UiMetrics.sectionSpacing else 0.dp,
                                    bottom = 8.dp,
                                ),
                            )
                        }
                        ModelSelectionRow(
                            title = item.displayId + if (item.enabled) "" else "（已禁用）",
                            selected = item.provider.id == selectedProviderId && item.model.ref == selectedModelName,
                            first = row.showHeader,
                            last = rows.getOrNull(index + 1)?.showHeader != false,
                            onClick = { onSelect(item) },
                        ) {
                            if (item.model.alias?.isNotBlank() == true) {
                                ModelSelectionDetail(item.aggregateId, modifier = Modifier.basicMarquee(), maxLines = 1)
                            }
                            ModelBadgesRow(item.model)
                            paramsSummary(item.model)?.let {
                                ModelSelectionDetail(it, modifier = Modifier.basicMarquee(), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModelTypeSelector(selected: TypeFilter, onSelect: (TypeFilter) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
            .padding(4.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TypeFilter.entries.forEach { filter ->
            val active = filter == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = UiMetrics.touchTarget)
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer,
                    )
                    .selectable(selected = active, role = Role.Tab, onClick = { onSelect(filter) })
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    filter.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ProviderOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .sizeIn(minWidth = UiMetrics.touchTarget, minHeight = UiMetrics.touchTarget)
            .clip(MaterialTheme.shapes.small)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun ModelSelectionRow(
    title: String,
    selected: Boolean,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    details: @Composable ColumnScope.() -> Unit,
) {
    val topRadius = if (first) 16.dp else 0.dp
    val bottomRadius = if (last) 16.dp else 0.dp
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topRadius, topRadius, bottomRadius, bottomRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = UiMetrics.touchTarget)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, modifier = Modifier.basicMarquee())
                details()
            }
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        if (!last) {
            HorizontalDivider(Modifier.padding(start = if (icon == null) 16.dp else 52.dp))
        }
    }
}

@Composable
private fun ModelSelectionDetail(text: String, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    Text(
        text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = maxLines,
    )
}
