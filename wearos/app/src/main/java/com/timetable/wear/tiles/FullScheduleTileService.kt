package com.timetable.wear.tiles

import androidx.wear.protolayout.ColorBuilders
import androidx.wear.protolayout.DimensionBuilders
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.material3.MaterialScope
import androidx.wear.protolayout.material3.Typography
import androidx.wear.protolayout.material3.materialScope
import androidx.wear.protolayout.material3.primaryLayout
import androidx.wear.protolayout.material3.text as m3Text
import androidx.wear.protolayout.types.layoutString
import androidx.wear.tiles.RequestBuilders.TileRequest
import androidx.wear.tiles.TileBuilders.Tile
import androidx.wear.tiles.TileService
import com.google.common.util.concurrent.ListenableFuture
import com.timetable.shared.util.parseSubject
import com.timetable.shared.data.local.UiPreferences
import com.timetable.shared.data.model.ScheduleItem
import com.timetable.shared.data.model.TimetableType
import com.timetable.shared.engine.TimetableEngine
import com.timetable.shared.engine.TodaySnapshot
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.future

/**
 * Full-schedule tile (Figma page 21): a grid of uniform deep-purple
 * stadium pills, subject over period range (e.g. CHIN over 1-2).
 *
 * Figma covers 4 groups (2x2); larger days pack kit-style: 5 -> 2+3,
 * 6 -> 2+2+2, 7 -> 2+2+3, 8 -> 2+2+2+2, 9+ -> three-slot rows.
 * Three-slot pills show the subject only (no room for the range).
 * Pills are uniform per the kit (no current highlight; "now" lives on
 * the countdown tile).
 *
 * The Glance widget ([com.timetable.wear.widgets.ScheduleWidget]) serves
 * watch-face widget slots (small TILE_COMPAT containers); this service
 * serves the tiles carousel (full canvas).
 */
@AndroidEntryPoint
class FullScheduleTileService : TileService() {

    @Inject lateinit var engine: TimetableEngine
    @Inject lateinit var prefs: UiPreferences
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onTileRequest(requestParams: TileRequest): ListenableFuture<Tile> =
        serviceScope.future {
            val merge = prefs.mergeConsecutive.first()
            val snapshot = engine.getTileSnapshot() ?: engine.getTodaySnapshot()
            val layout = when {
                snapshot == null -> loadingLayout(requestParams)
                !snapshot.isNextDay &&
                    (snapshot.timetableType == TimetableType.NONE || snapshot.dayCycle == null) ->
                    emptyLayout(requestParams)
                else -> scheduleGrid(snapshot, requestParams, merge)
            }
            buildTile(layout, freshnessMillis = 300_000L)
        }

    private fun scheduleGrid(
        snapshot: TodaySnapshot,
        requestParams: TileRequest,
        merge: Boolean
    ): LayoutElement = materialScope(this, requestParams.deviceConfiguration) {
        val groups = tileGroups(snapshot.scheduleItems, merge)
        if (groups.isEmpty()) {
            return@materialScope centeredText("今日沒有課程")
        }
        val currentRangeStart = if (snapshot.isNextDay) -1 else com.timetable.shared.engine.timeToMinutes(snapshot.currentPeriod.start)
        val currentRangeEnd = if (snapshot.isNextDay) -1 else com.timetable.shared.engine.timeToMinutes(snapshot.currentPeriod.end)
        val screenWidthDp = requestParams.deviceConfiguration.screenWidthDp.toInt()
        val safeRowWidthDp = (screenWidthDp - TILE_SAFE_HORIZONTAL_INSET_DP).coerceAtLeast(144)
        val slot2Dp = ((safeRowWidthDp - TILE_GRID_GAP_DP) / 2f).coerceIn(SCHEDULE_SLOT_2_DP, 90f)
        val slot3Dp = ((safeRowWidthDp - TILE_GRID_GAP_DP * 2) / 3f).coerceIn(SCHEDULE_SLOT_3_DP, 60f)

        val split = tileRowSplit(groups.size)
        val subjectSp = when {
            split.size <= 2 -> 16f
            split.size == 3 -> 15f
            else -> 13f
        }
        val rangeSp = when {
            split.size <= 2 -> 12f
            split.size == 3 -> 11f
            else -> 10f
        }
        primaryLayout(
            mainSlot = {
                LayoutElementBuilders.Column.Builder()
                    .setWidth(expand())
                    .setHeight(expand())
                    .apply {
                        addContent(verticalSpring())
                        var index = 0
                        split.forEachIndexed { rowIndex, slots ->
                            if (rowIndex > 0) addContent(spacerDp(1, TILE_GRID_GAP_DP))
                            val row = groups.subList(index, minOf(index + slots, groups.size))
                            index += slots
                            addContent(
                                gridRow(
                                    row = row,
                                    subjectSp = subjectSp,
                                    rangeSp = rangeSp,
                                    rowCount = split.size,
                                    slot2Dp = slot2Dp,
                                    slot3Dp = slot3Dp,
                                    currentStartMin = currentRangeStart,
                                    currentEndMin = currentRangeEnd
                                )
                            )
                        }
                        addContent(verticalSpring())
                    }
                    .build()
            }
        )
    }

    /**
     * One grid row: adaptive safe widths fill round viewports cleanly,
     * highlighting the active period with primaryContainer.
     */
    private fun MaterialScope.gridRow(
        row: List<ScheduleItem>,
        subjectSp: Float,
        rangeSp: Float,
        rowCount: Int,
        slot2Dp: Float,
        slot3Dp: Float,
        currentStartMin: Int,
        currentEndMin: Int
    ): LayoutElement {
        val slotWidthDp = if (row.size >= 3) slot3Dp else slot2Dp
        val rowHDp = if (row.size >= 3) {
            ROW_H_3_WIDE_DP
        } else {
            when (rowCount) {
                1 -> 72f
                2 -> 56f
                3 -> 40f
                else -> 29f
            }
        }
        val builder = LayoutElementBuilders.Row.Builder()
            .setWidth(expand())
            .setHeight(dp(rowHDp))
        row.forEachIndexed { index, item ->
            if (index > 0) builder.addContent(spacerDp(TILE_GRID_GAP_DP, 1))
            val subject = parseSubject(item.subject).take(TILE_GRID_SUBJECT_CHARS)
            val itemStart = com.timetable.shared.engine.timeToMinutes(item.start)
            val itemEnd = com.timetable.shared.engine.timeToMinutes(item.end)
            val isCurrent = currentStartMin >= 0 && currentEndMin >= 0 &&
                itemStart >= 0 && itemEnd >= 0 &&
                currentStartMin >= itemStart && currentEndMin <= itemEnd
            if (row.size >= 3) {
                builder.addContent(
                    gridPill(
                        line1 = subject.ifBlank { gridOrderLabel(item) },
                        line2 = gridOrderLabel(item).takeIf { subject.isNotBlank() }.orEmpty(),
                        subjectSp = 12f,
                        rangeSp = 9f,
                        widthDp = slotWidthDp,
                        isCurrent = isCurrent
                    )
                )
            } else {
                builder.addContent(
                    gridPill(
                        line1 = subject.ifBlank { gridOrderLabel(item) },
                        line2 = gridOrderLabel(item).takeIf { subject.isNotBlank() }.orEmpty(),
                        subjectSp = subjectSp,
                        rangeSp = rangeSp,
                        widthDp = slotWidthDp,
                        isCurrent = isCurrent
                    )
                )
            }
        }
        return builder.build()
    }

    /** Kit stadium pill: subject over range, highlights active period with primaryContainer. */
    private fun MaterialScope.gridPill(
        line1: String,
        line2: String,
        subjectSp: Float,
        rangeSp: Float,
        widthDp: Float,
        isCurrent: Boolean
    ): LayoutElement {
        val bg = if (isCurrent) colorScheme.primaryContainer.prop else colorScheme.surfaceContainer.prop
        val fg = if (isCurrent) colorScheme.onPrimaryContainer.prop else colorScheme.onSurface.prop
        return LayoutElementBuilders.Box.Builder()
            .setWidth(dp(widthDp))
            .setHeight(expand())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setModifiers(
                ModifiersBuilders.Modifiers.Builder()
                    .setBackground(
                        ModifiersBuilders.Background.Builder()
                            .setColor(bg)
                            .setCorner(
                                ModifiersBuilders.Corner.Builder()
                                    .setRadius(dp(200f))
                                    .build()
                            )
                            .build()
                    )
                    .setClickable(openAppClickable())
                    .setPadding(
                        ModifiersBuilders.Padding.Builder()
                            .setStart(dp(4f))
                            .setEnd(dp(4f))
                            .build()
                    )
                    .build()
            )
            .addContent(
                LayoutElementBuilders.Column.Builder()
                    .setWidth(expand())
                    .setHeight(DimensionBuilders.wrap())
                    .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
                    .apply {
                        addContent(
                            pillLine(line1, subjectSp, LayoutElementBuilders.FONT_WEIGHT_MEDIUM, fg)
                        )
                        if (line2.isNotBlank()) {
                            addContent(
                                pillLine(line2, rangeSp, LayoutElementBuilders.FONT_WEIGHT_NORMAL, fg)
                            )
                        }
                    }
                    .build()
            )
            .build()
    }

    /** Expanding spacer that centers fixed-height rows vertically. */
    private fun verticalSpring(): LayoutElement =
        LayoutElementBuilders.Spacer.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .build()

    private fun MaterialScope.pillLine(
        text: String,
        sizeSp: Float,
        weight: Int,
        color: ColorBuilders.ColorProp
    ): LayoutElement =
        LayoutElementBuilders.Text.Builder()
            .setText(text)
            .setFontStyle(
                LayoutElementBuilders.FontStyle.Builder()
                    .setSize(sp(sizeSp))
                    .setWeight(weight)
                    .setColor(color)
                    .build()
            )
            .setMaxLines(1)
            .setOverflow(LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE_END)
            .build()

    private fun MaterialScope.centeredText(text: String): LayoutElement =
        LayoutElementBuilders.Box.Builder()
            .setWidth(expand())
            .setHeight(expand())
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(
                m3Text(text.layoutString, typography = Typography.TITLE_MEDIUM)
            )
            .build()

    private fun loadingLayout(requestParams: TileRequest): LayoutElement =
        materialScope(this, requestParams.deviceConfiguration) {
            primaryLayout(
                mainSlot = { centeredText("載入中…") }
            )
        }

    private fun emptyLayout(requestParams: TileRequest): LayoutElement =
        materialScope(this, requestParams.deviceConfiguration) {
            primaryLayout(
                mainSlot = { centeredText("今日沒有課程") }
            )
        }

    override fun onTileResourcesRequest(
        requestParams: androidx.wear.tiles.RequestBuilders.ResourcesRequest
    ): ListenableFuture<androidx.wear.protolayout.ResourceBuilders.Resources> =
        com.google.common.util.concurrent.Futures.immediateFuture(
            resources(requestParams.version)
        )
}

/** Minimum slot widths on 192dp round screens (2x70 + 4 gap = 144dp safe width). */
private const val SCHEDULE_SLOT_2_DP = 70f
private const val SCHEDULE_SLOT_3_DP = 45f
private const val TILE_SAFE_HORIZONTAL_INSET_DP = 48

/** Three-wide rows stay short so their 45dp pills keep stadium shape. */
private const val ROW_H_3_WIDE_DP = 40f
