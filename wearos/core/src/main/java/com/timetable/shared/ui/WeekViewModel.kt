package com.timetable.shared.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.timetable.shared.util.parseSubject
import com.timetable.shared.data.model.TimetableType
import com.timetable.shared.data.repository.TimetableRepository
import com.timetable.shared.engine.TimetableEngine
import com.timetable.shared.engine.TimetableLogic
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class WeekDayItem(
    val date: LocalDate,
    val dateDisplay: String,
    val dayLabel: String,
    val typeLabel: String,
    val preview: String,
    val isToday: Boolean,
    val timetableType: TimetableType = TimetableType.NORMAL,
    val subjectCodes: List<String> = emptyList()
)

@HiltViewModel
class WeekViewModel @Inject constructor(
    private val repository: TimetableRepository,
    private val engine: TimetableEngine
) : ViewModel() {

    private val _items = MutableStateFlow<List<WeekDayItem>>(emptyList())
    val items: StateFlow<List<WeekDayItem>> = _items.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val displayFormatter = DateTimeFormatter.ofPattern("M月d日 EEE", Locale.TAIWAN)
    private val shortFormatter = DateTimeFormatter.ofPattern("M/d", Locale.TAIWAN)

    fun load() {
        viewModelScope.launch {
            _isLoading.value = true
            // Ensure data is ready without starting the 1s home ticker.
            try { engine.ensureReady() } catch (_: Exception) {}
            val data = repository.data.value
            val allDates = TimetableLogic.availableSchoolDates(data.dayRotation, data.specialDates)
            val today = LocalDate.now()
            val upcoming = allDates.filter { it >= today }.take(7)
                .ifEmpty { allDates.takeLast(7) }
            val result = upcoming.map { date ->
                val dateStr = date.toString()
                val dayCycle = data.dayRotation[dateStr]
                val type = timetableTypeForDate(date, data)
                val codes = buildSubjectCodes(dayCycle, data.subjectSchedule)
                val preview = codes.joinToString(" · ").ifBlank { "—" }
                WeekDayItem(
                    date = date,
                    dateDisplay = displayFormatter.format(date),
                    dayLabel = if (dayCycle != null) "Day $dayCycle" else "—",
                    typeLabel = typeLabel(type),
                    preview = preview,
                    isToday = date == today,
                    timetableType = type,
                    subjectCodes = codes
                )
            }
            _items.value = result
            _isLoading.value = false
        }
    }

    fun selectDate(date: LocalDate) {
        viewModelScope.launch { engine.selectDate(date) }
    }

    private fun timetableTypeForDate(date: LocalDate, data: com.timetable.shared.data.repository.TimetableRepoData): TimetableType {
        data.specialDates[date.toString()]?.let { return TimetableType.fromString(it) }
        if (date.toString() !in data.dayRotation) return TimetableType.NONE
        return if (date.dayOfWeek == java.time.DayOfWeek.FRIDAY) TimetableType.SPECIAL_B else TimetableType.NORMAL
    }

    private fun typeLabel(type: TimetableType): String = when (type) {
        TimetableType.NORMAL -> "正常"
        TimetableType.SPECIAL_A -> "特A"
        TimetableType.SPECIAL_B -> "特B"
        TimetableType.SPECIAL_C -> "特C"
        TimetableType.SPECIAL_D -> "特D"
        TimetableType.SPECIAL_E -> "特E"
        TimetableType.NONE -> "非上課日"
    }

    private fun buildSubjectCodes(
        dayCycle: Int?,
        schedule: Map<Int, Map<Int, String>>
    ): List<String> {
        if (dayCycle == null) return emptyList()
        val map = schedule[dayCycle] ?: return emptyList()
        // Distinct consecutive subjects across periods 1..8 (max 4 preview chips) so
        // double periods don't repeat the same subject twice in the week preview.
        val seen = mutableListOf<String>()
        for (p in 1..8) {
            val code = map[p]?.let { parseSubject(it) }?.takeIf { it.isNotBlank() } ?: continue
            if (seen.lastOrNull() != code) {
                seen.add(code)
                if (seen.size == 4) break
            }
        }
        return seen
    }
}
