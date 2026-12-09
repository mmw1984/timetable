package com.timetable.wear.ui.screens

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.CircularProgressIndicator
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.timetable.shared.data.local.resolveDenseLayout
import com.timetable.shared.data.model.PeriodInfo
import com.timetable.shared.data.model.ScheduleItem
import com.timetable.shared.data.model.ScheduleItemType
import com.timetable.shared.data.model.TimetableType
import com.timetable.shared.engine.CountdownState
import com.timetable.shared.engine.HomeScheduleState
import com.timetable.shared.engine.isCurrentMerged
import com.timetable.shared.engine.mergeConsecutiveItems
import com.timetable.shared.engine.timeToMinutes
import com.timetable.shared.ui.HomeViewModel
import com.timetable.shared.ui.theme.SubjectColors
import com.timetable.shared.util.parseSubject
import com.timetable.wear.ui.theme.denseBodySmall
import com.timetable.wear.ui.theme.denseLabelSmall
import com.timetable.wear.ui.theme.denseLabelSmall11
import com.timetable.wear.ui.theme.denseTitleLarge
import com.timetable.wear.ui.theme.denseTitleSmall
import kotlinx.coroutines.flow.StateFlow

@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit = {},
    onOpenWeek: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val scheduleState by viewModel.scheduleState.collectAsStateWithLifecycle()
    val denseMode by viewModel.denseMode.collectAsStateWithLifecycle()
    val mergeConsecutive by viewModel.mergeConsecutive.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val useDense = remember(denseMode, configuration.smallestScreenWidthDp, configuration.screenHeightDp) {
        resolveDenseLayout(denseMode, configuration.smallestScreenWidthDp, configuration.screenHeightDp)
    }
    val columnState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()

    LaunchedEffect(Unit) { viewModel.start() }

    // Scroll back to the top header whenever the user switches dates (e.g. from WeekScreen).
    LaunchedEffect(scheduleState.selectedDateDisplay) {
        if (scheduleState.selectedDateDisplay.isNotBlank() && columnState.anchorItemIndex > 0) {
            columnState.scrollToItem(0)
        }
    }

    // Signal time-to-full-display once the bundled/cached data has rendered, so
    // baseline-profile generation covers the full startup journey.
    ReportDrawnWhen { !scheduleState.isLoading }

    val mergedItems = remember(scheduleState.scheduleItems, mergeConsecutive) {
        if (mergeConsecutive) mergeConsecutiveItems(scheduleState.scheduleItems)
        else scheduleState.scheduleItems
    }
    val currentMergedItem = remember(mergedItems, scheduleState) {
        mergedItems.firstOrNull { isCurrentMerged(it, scheduleState) }
    }
    val mergedCurrentName = currentMergedItem?.displayName ?: scheduleState.currentPeriod.name
    val mergedCurrentEnd = currentMergedItem?.end?.takeIf { it.isNotBlank() } ?: scheduleState.currentPeriod.end

    ScreenScaffold(
        scrollState = columnState,
        edgeButton = {
            EdgeButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "設定")
            }
        }
    ) { contentPadding ->
        TransformingLazyColumn(
            state = columnState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize()
        ) {
            item(key = "date_nav") {
                if (useDense) {
                    DenseDateNavRow(
                        state = scheduleState,
                        onPrevious = viewModel::prevDay,
                        onNext = viewModel::nextDay,
                        onJumpToday = viewModel::jumpToToday,
                        modifier = Modifier.denseRowModifier(this, transformationSpec)
                    )
                } else {
                    DateNavigationCard(
                        state = scheduleState,
                        onPrevious = viewModel::prevDay,
                        onNext = viewModel::nextDay,
                        onJumpToday = viewModel::jumpToToday,
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                        transformation = SurfaceTransformation(transformationSpec)
                    )
                }
            }

            if (scheduleState.isLoading) {
                item(key = "loading") {
                    LoadingCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec)
                            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                        transformation = SurfaceTransformation(transformationSpec)
                    )
                }
            } else {
                if (scheduleState.isViewingToday) {
                    if (useDense) {
                        item(key = "dense_hero") {
                            DenseCurrentNextCard(
                                state = scheduleState,
                                currentName = mergedCurrentName,
                                currentEnd = mergedCurrentEnd,
                                countdownFlow = viewModel.countdownState,
                                modifier = Modifier.denseRowModifier(this, transformationSpec)
                            )
                        }
                    } else {
                        item(key = "current_card") {
                            CurrentClassCard(
                                state = scheduleState,
                                currentName = mergedCurrentName,
                                countdownFlow = viewModel.countdownState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .transformedHeight(this, transformationSpec)
                                    .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                                transformation = SurfaceTransformation(transformationSpec)
                            )
                        }

                        scheduleState.nextPeriod?.let { nextPeriod ->
                            item(key = "next_card") {
                                NextClassCard(
                                    period = nextPeriod,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .transformedHeight(this, transformationSpec)
                                        .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                                    transformation = SurfaceTransformation(transformationSpec)
                                )
                            }
                        }
                    }
                }

                if (mergedItems.isEmpty()) {
                    item(key = "empty_schedule") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                                .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                            transformation = SurfaceTransformation(transformationSpec)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().weight(1f, fill = true),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "今日沒有課程",
                                    style = denseBodySmall(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(mergedItems, key = { it.stableKey }) { item ->
                        val isCurrent = isCurrentMerged(item, scheduleState)
                        val isPast = !isCurrent && isPastScheduleItem(item, scheduleState)
                        val isBreak = item.type == ScheduleItemType.BREAK_TIME || item.type == ScheduleItemType.ASSEMBLY
                        if (useDense) {
                            val denseModifier = Modifier.denseRowModifier(this, transformationSpec).padding(vertical = 2.dp)
                            if (isBreak) {
                                DenseBreakRow(
                                    item = item,
                                    isCurrent = isCurrent,
                                    isPast = isPast,
                                    modifier = denseModifier
                                )
                            } else {
                                DenseScheduleRow(
                                    item = item,
                                    isCurrent = isCurrent,
                                    isPast = isPast,
                                    modifier = denseModifier
                                )
                            }
                        } else {
                            val rowModifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                                .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)
                                .padding(vertical = 3.dp)
                            if (isBreak) {
                                BreakItemCard(
                                    item = item,
                                    isCurrent = isCurrent,
                                    isPast = isPast,
                                    modifier = rowModifier.curvedScrollTransform(this, transformationSpec)
                                )
                            } else {
                                ScheduleItemCard(
                                    item = item,
                                    isCurrent = isCurrent,
                                    isPast = isPast,
                                    modifier = rowModifier,
                                    transformation = SurfaceTransformation(transformationSpec)
                                )
                            }
                        }
                    }
                }

                // Placed below schedule so the first viewport maximizes live schedule density.
                item(key = "week_entry") {
                    if (useDense) {
                        DenseWeekRow(
                            onClick = onOpenWeek,
                            modifier = Modifier.denseRowModifier(this, transformationSpec).padding(top = 2.dp)
                        )
                    } else {
                        WeekOverviewEntryCard(
                            onClick = onOpenWeek,
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec)
                                .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                            transformation = SurfaceTransformation(transformationSpec)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Modifier.denseRowModifier(
    scope: TransformingLazyColumnItemScope,
    spec: TransformationSpec
): Modifier = with(scope) {
    this@denseRowModifier
        .fillMaxWidth()
        .transformedHeight(scope, spec)
        .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding)
        .curvedScrollTransform(scope, spec)
}

/**
 * Applies Wear M3 curved-edge scale/alpha transformation to compact rows
 * without forcing Card's 64dp minimum height.
 */
private fun Modifier.curvedScrollTransform(
    scope: TransformingLazyColumnItemScope,
    spec: TransformationSpec
): Modifier = graphicsLayer {
    val progress = with(scope) { scrollProgress }
    with(spec) {
        applyContainerTransformation(progress)
    }
}

private fun isPastScheduleItem(item: ScheduleItem, state: HomeScheduleState): Boolean {
    if (!state.isViewingToday || item.end.isBlank()) return false
    val itemEnd = timeToMinutes(item.end)
    if (itemEnd < 0) return false
    val curStart = timeToMinutes(state.currentPeriod.start)
    if (curStart >= 0 && state.currentPeriod.type in ACTIVE_TIMED_PERIOD_TYPES) {
        return itemEnd <= curStart
    }
    val now = java.time.LocalTime.now()
    return itemEnd <= now.hour * 60 + now.minute
}

private val ACTIVE_TIMED_PERIOD_TYPES = setOf(
    PeriodInfo.PeriodType.PERIOD,
    PeriodInfo.PeriodType.BREAK_TIME,
    PeriodInfo.PeriodType.ASSEMBLY
)

private fun specialTypeBadge(type: TimetableType): String? = when (type) {
    TimetableType.SPECIAL_A -> "特A"
    TimetableType.SPECIAL_B -> "特B"
    TimetableType.SPECIAL_C -> "特C"
    TimetableType.SPECIAL_D -> "特D"
    TimetableType.SPECIAL_E -> "特E"
    else -> null
}

private fun shortWeekday(weekday: String): String = when {
    weekday.endsWith("一") -> "一"
    weekday.endsWith("二") -> "二"
    weekday.endsWith("三") -> "三"
    weekday.endsWith("四") -> "四"
    weekday.endsWith("五") -> "五"
    weekday.endsWith("六") -> "六"
    weekday.endsWith("日") -> "日"
    else -> weekday
}

@Composable
private fun DateNavigationCard(
    state: HomeScheduleState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onJumpToday: () -> Unit,
    modifier: Modifier,
    transformation: SurfaceTransformation
) {
    Card(
        modifier = modifier,
        transformation = transformation,
        contentPadding = PaddingValues(horizontal = 4.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f, fill = true), contentAlignment = Alignment.Center) {
            DateNavigationControls(state, onPrevious, onNext, onJumpToday)
        }
    }
}

@Composable
internal fun DateNavigationControls(
    state: HomeScheduleState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onJumpToday: (() -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val display = state.selectedDateDisplay.ifBlank { "載入中" }
    val weekday = if (" " in display) display.substringAfterLast(" ") else ""
    val datePart = if (" " in display) display.substringBeforeLast(" ") else display
    val specialBadge = specialTypeBadge(state.timetableType)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Wide edge touch target (40x36dp) while keeping the visual icon compact (14dp)
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPrevious()
            },
            enabled = state.canNavigatePrevious,
            modifier = Modifier.size(width = 40.dp, height = 36.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "上一個上課日",
                modifier = Modifier.size(14.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val wd = shortWeekday(weekday)
                Text(
                    text = if (wd.isNotBlank() && wd != datePart) "$datePart($wd)" else datePart,
                    style = denseLabelSmall11(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (specialBadge != null) {
                    Text(
                        text = specialBadge,
                        style = denseLabelSmall11(),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        maxLines = 1
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = when {
                        state.isLoading -> "載入中"
                        state.timetableType == TimetableType.NONE -> "非上課日"
                        state.isViewingToday -> "今天 · D${state.dayCycle ?: "—"}"
                        else -> "Day ${state.dayCycle ?: "—"}"
                    },
                    style = denseLabelSmall(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!state.isLoading && !state.isViewingToday && !state.followsToday && onJumpToday != null) {
                    Text(
                        text = "今",
                        style = denseLabelSmall11(),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .semantics { contentDescription = "返回今日" }
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable(onClickLabel = "返回今日") {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onJumpToday()
                            }
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                        maxLines = 1
                    )
                }
            }
        }
        IconButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onNext()
            },
            enabled = state.canNavigateNext,
            modifier = Modifier.size(width = 40.dp, height = 36.dp)
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "下一個上課日",
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun LoadingCard(modifier: Modifier, transformation: SurfaceTransformation) {
    Card(modifier = modifier, transformation = transformation) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f, fill = true), contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                Text(
                    text = "正在載入課表",
                    modifier = Modifier.padding(start = 10.dp),
                    style = denseBodySmall()
                )
            }
        }
    }
}

@Composable
private fun CurrentClassCard(
    state: HomeScheduleState,
    currentName: String,
    countdownFlow: StateFlow<CountdownState>,
    modifier: Modifier,
    transformation: SurfaceTransformation
) {
    val accent = when (state.currentPeriod.type) {
        PeriodInfo.PeriodType.PERIOD -> SubjectColors.colorFor(state.currentPeriod.subject)
        PeriodInfo.PeriodType.BREAK_TIME, PeriodInfo.PeriodType.ASSEMBLY -> SubjectColors.colorFor(state.currentPeriod.name)
        else -> MaterialTheme.colorScheme.primary
    }
    Card(modifier = modifier, transformation = transformation) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 36.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(8.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (state.isViewingToday) "目前" else "課表預覽",
                        style = denseLabelSmall(),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = currentName,
                        style = denseTitleSmall(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = state.currentPeriod.subject,
                        style = denseBodySmall(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (state.isViewingToday) {
                    CountdownSlot(countdownFlow, state.nextPeriod)
                }
            }
            if (state.isViewingToday) {
                Spacer(Modifier.height(6.dp))
                CountdownProgressBar(countdownFlow = countdownFlow, accent = accent)
            }
        }
    }
}

@Composable
private fun CountdownSlot(
    countdownFlow: StateFlow<CountdownState>,
    nextPeriod: PeriodInfo?
) {
    val countdown by countdownFlow.collectAsStateWithLifecycle()
    if (countdown.countdownLabel.isNotEmpty()) {
        CountdownInfo(countdown, nextPeriod)
    }
}

@Composable
private fun CountdownInfo(countdown: CountdownState, nextPeriod: PeriodInfo?) {
    val nextLabel = nextPeriod?.let { next ->
        when (next.type) {
            PeriodInfo.PeriodType.PERIOD -> "下堂 ${parseSubject(next.subject)}"
            else -> next.name.ifBlank { "休息" }
        }
    } ?: "已放學"
    Column(
        modifier = Modifier.width(84.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = countdown.countdownShort,
            style = denseTitleLarge(),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
        Text(
            text = nextLabel,
            style = denseLabelSmall(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CountdownProgressBar(
    countdownFlow: StateFlow<CountdownState>,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val countdown by countdownFlow.collectAsStateWithLifecycle()
    if (countdown.countdownLabel.isEmpty()) return
    val progress = countdown.countdownProgress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .fillMaxHeight()
                .background(accent)
        )
    }
}

@Composable
private fun NextClassCard(period: PeriodInfo, modifier: Modifier, transformation: SurfaceTransformation) {
    val dotColor = when (period.type) {
        PeriodInfo.PeriodType.PERIOD -> SubjectColors.colorFor(period.subject)
        else -> SubjectColors.colorFor(period.name)
    }
    Card(modifier = modifier, transformation = transformation) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f, fill = true), contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (period.type == PeriodInfo.PeriodType.PERIOD) "下一堂" else "接下來",
                        style = denseLabelSmall(),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                Text(
                    text = "${period.name} · ${period.start}",
                    style = denseBodySmall(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = period.subject,
                    style = denseLabelSmall(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WeekOverviewEntryCard(
    onClick: () -> Unit,
    modifier: Modifier,
    transformation: SurfaceTransformation
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        transformation = transformation
    ) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f, fill = true), contentAlignment = Alignment.Center) {
            Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "查看一週",
                        style = denseTitleSmall(),
                        maxLines = 1
                    )
                    Text(
                        text = "→",
                        style = denseTitleSmall(),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = "未來 7 個上課日概覽",
                    style = denseBodySmall(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BreakItemCard(
    item: ScheduleItem,
    isCurrent: Boolean,
    isPast: Boolean,
    modifier: Modifier
) {
    val dotColor = SubjectColors.colorFor(item.displayName)
    Box(
        modifier = modifier
            .heightIn(min = 30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer
            )
            .alpha(if (isPast) 0.45f else 1f)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "${item.start}  ${item.displayName}",
                style = denseLabelSmall(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ScheduleItemCard(
    item: ScheduleItem,
    isCurrent: Boolean,
    isPast: Boolean,
    modifier: Modifier,
    transformation: SurfaceTransformation
) {
    val dotColor = when (item.type) {
        ScheduleItemType.PERIOD -> SubjectColors.colorFor(item.subject)
        else -> SubjectColors.colorFor(item.displayName)
    }
    val isSingleLine = item.subject.isBlank() || item.subject == item.displayName
    Card(
        modifier = modifier.alpha(if (isPast) 0.45f else 1f),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrent) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        ),
        transformation = transformation
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = true),
            contentAlignment = Alignment.CenterStart
        ) {
            if (isSingleLine) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${item.start}  ${item.displayName}",
                        style = denseLabelSmall(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = item.start,
                        style = denseLabelSmall(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = item.displayName,
                            style = denseLabelSmall(),
                            color = if (item.type == ScheduleItemType.PERIOD) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.subject,
                            style = denseBodySmall(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * High-density Wear OS variants (Settings → 版面：密集 / 自動).
 * Keeps compact heights so date + hero + initial schedule items fit on one screen,
 * while applying M3 curved scroll transformations and isolated 1s countdown ticks.
 */

@Composable
private fun DenseCurrentNextCard(
    state: HomeScheduleState,
    currentName: String,
    currentEnd: String,
    countdownFlow: StateFlow<CountdownState>,
    modifier: Modifier
) {
    val isTimedPeriod = state.currentPeriod.type in ACTIVE_TIMED_PERIOD_TYPES
    val accent = when (state.currentPeriod.type) {
        PeriodInfo.PeriodType.PERIOD -> SubjectColors.colorFor(state.currentPeriod.subject)
        PeriodInfo.PeriodType.BREAK_TIME, PeriodInfo.PeriodType.ASSEMBLY -> SubjectColors.colorFor(state.currentPeriod.name)
        else -> MaterialTheme.colorScheme.primary
    }
    val heroTitle = when {
        state.currentPeriod.type == PeriodInfo.PeriodType.PERIOD && state.currentPeriod.subject.isNotBlank() ->
            state.currentPeriod.subject
        else -> currentName.ifBlank { state.currentPeriod.subject }
    }
    val periodSubtitle = when {
        state.currentPeriod.type == PeriodInfo.PeriodType.PERIOD && currentEnd.isNotBlank() ->
            "$currentName · ${currentEnd}完"
        currentEnd.isNotBlank() -> "${currentEnd}完"
        else -> state.currentPeriod.subject.takeIf { it != heroTitle }.orEmpty()
    }
    val nextLabel = state.nextPeriod?.let { next ->
        when (next.type) {
            PeriodInfo.PeriodType.PERIOD -> "下: ${parseSubject(next.subject)}"
            else -> "下: ${next.name.ifBlank { "休息" }}"
        }
    } ?: "已放學"

    val bgColor = if (isTimedPeriod) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val titleColor = if (isTimedPeriod) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subColor = if (isTimedPeriod) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier
            .heightIn(min = 54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                width = 1.dp,
                color = if (isTimedPeriod) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f) else Color.Transparent,
                shape = RoundedCornerShape(16.dp)
            ),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 28.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(Modifier.width(7.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = heroTitle,
                        style = denseTitleSmall().copy(fontWeight = FontWeight.SemiBold),
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(4.dp))
                    DenseCountdownText(
                        countdownFlow = countdownFlow,
                        color = if (isTimedPeriod) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = periodSubtitle.ifBlank { "目前狀態" },
                        style = denseLabelSmall11(),
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = nextLabel,
                        style = denseLabelSmall11(),
                        color = subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        CountdownProgressBar(countdownFlow = countdownFlow, accent = accent)
    }
}

@Composable
private fun DenseCountdownText(
    countdownFlow: StateFlow<CountdownState>,
    color: Color
) {
    // Isolated so the 1s ticker only recomposes this text, not DenseCurrentNextCard.
    val countdown by countdownFlow.collectAsStateWithLifecycle()
    if (countdown.countdownLabel.isNotEmpty()) {
        Text(
            text = countdown.countdownShort,
            style = denseTitleSmall().copy(fontWeight = FontWeight.Bold),
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun DenseDateNavRow(
    state: HomeScheduleState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onJumpToday: () -> Unit,
    modifier: Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer),
        contentAlignment = Alignment.Center
    ) {
        DateNavigationControls(state, onPrevious, onNext, onJumpToday)
    }
}

@Composable
private fun DenseWeekRow(
    onClick: () -> Unit,
    modifier: Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "一週概覽 (7日)",
                style = denseLabelSmall(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "→",
                style = denseLabelSmall(),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun DenseScheduleRow(
    item: ScheduleItem,
    isCurrent: Boolean,
    isPast: Boolean,
    modifier: Modifier
) {
    val dotColor = when (item.type) {
        ScheduleItemType.PERIOD -> SubjectColors.colorFor(item.subject)
        else -> SubjectColors.colorFor(item.displayName)
    }
    val shortOrder = item.displayName.replace("第", "").replace("節", "")
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer
            )
            .border(
                width = if (isCurrent) 1.dp else 0.dp,
                color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .alpha(if (isPast) 0.45f else 1f)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = item.start,
                style = denseLabelSmall11(),
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = item.subject.ifBlank { item.displayName },
                style = denseBodySmall(),
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (shortOrder.isNotBlank() && item.subject.isNotBlank()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = shortOrder,
                    style = denseLabelSmall11(),
                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DenseBreakRow(
    item: ScheduleItem,
    isCurrent: Boolean,
    isPast: Boolean,
    modifier: Modifier
) {
    val dotColor = SubjectColors.colorFor(item.displayName)
    Box(
        modifier = modifier
            .heightIn(min = 24.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f)
            )
            .alpha(if (isPast) 0.45f else 1f)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "${item.start}  ${item.displayName}",
                style = denseLabelSmall11(),
                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
