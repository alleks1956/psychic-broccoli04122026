package com.example.pigmentmixer.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pigmentmixer.data.RalColorCatalog
import com.example.pigmentmixer.engine.ColorMixerEngine
import com.example.pigmentmixer.engine.MixResult
import com.example.pigmentmixer.engine.Pigment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class ScanMode {
    NONE,
    ADD_PIGMENT,
    SET_TARGET
}

data class PigmentUiState(
    val pigments: List<Pigment> = emptyList(),
    val targetRgb: Triple<Int, Int, Int>? = null,
    val targetLabel: String = "Не выбран",
    val totalWeightText: String = "100",
    val mixResult: MixResult? = null,
    val scanMode: ScanMode = ScanMode.NONE,
    val pendingPigmentRgb: Triple<Int, Int, Int>? = null,
    val showRalDialog: Boolean = false,
    val showSuggestDialog: Boolean = false,
    val suggestMaxPigments: Int = 4,
    val suggestions: List<MixResult> = emptyList(),
    val isSuggesting: Boolean = false
)

class PigmentViewModel : ViewModel() {

    private val engine = ColorMixerEngine()
    private val _uiState = MutableStateFlow(PigmentUiState())
    val uiState: StateFlow<PigmentUiState> = _uiState.asStateFlow()

    fun startScanning(mode: ScanMode) {
        _uiState.update { it.copy(scanMode = mode) }
    }

    fun cancelScanning() {
        _uiState.update { it.copy(scanMode = ScanMode.NONE, pendingPigmentRgb = null) }
    }

    fun onColorCapturedFromCamera(rgb: Triple<Int, Int, Int>) {
        when (_uiState.value.scanMode) {
            ScanMode.ADD_PIGMENT -> {
                _uiState.update {
                    it.copy(
                        scanMode = ScanMode.NONE,
                        pendingPigmentRgb = rgb
                    )
                }
            }
            ScanMode.SET_TARGET -> {
                _uiState.update {
                    it.copy(
                        scanMode = ScanMode.NONE,
                        targetRgb = rgb,
                        targetLabel = "Образец (${rgb.first}, ${rgb.second}, ${rgb.third})",
                        mixResult = null
                    )
                }
            }
            ScanMode.NONE -> Unit
        }
    }

    fun confirmAddPigment(name: String) {
        val rgb = _uiState.value.pendingPigmentRgb ?: return
        val currentList = _uiState.value.pigments
        if (currentList.size >= 10) return

        val finalName = name.ifBlank { "Пигмент №${currentList.size + 1}" }
        val newPigment = Pigment(
            id = UUID.randomUUID().toString(),
            name = finalName,
            r = rgb.first,
            g = rgb.second,
            b = rgb.third,
            strength = 1.0
        )

        _uiState.update {
            it.copy(
                pigments = currentList + newPigment,
                pendingPigmentRgb = null,
                mixResult = null
            )
        }
    }

    fun updatePigmentStrength(id: String, newStrength: Double) {
        _uiState.update { state ->
            state.copy(
                pigments = state.pigments.map {
                    if (it.id == id) it.copy(strength = newStrength) else it
                },
                mixResult = null
            )
        }
    }

    fun removePigment(id: String) {
        _uiState.update { state ->
            state.copy(
                pigments = state.pigments.filterNot { it.id == id },
                mixResult = null
            )
        }
    }

    fun toggleRalDialog(show: Boolean) {
        _uiState.update { it.copy(showRalDialog = show) }
    }

    fun setTargetFromRal(code: String, name: String, rgb: Triple<Int, Int, Int>) {
        _uiState.update {
            it.copy(
                targetRgb = rgb,
                targetLabel = "$code ($name)",
                showRalDialog = false,
                mixResult = null
            )
        }
    }

    fun updateTotalWeight(weightText: String) {
        _uiState.update { it.copy(totalWeightText = weightText) }
    }

    fun calculateRecipe() {
        val state = _uiState.value
        val target = state.targetRgb ?: return
        if (state.pigments.isEmpty()) return

        val weight = state.totalWeightText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0
        val result = engine.calculateRecipe(
            pigments = state.pigments,
            targetRgb = target,
            totalWeightGrams = weight
        )
        _uiState.update { it.copy(mixResult = result) }
    }

    private var suggestJob: Job? = null

    fun openSuggestions() {
        if (_uiState.value.targetRgb == null) return
        _uiState.update { it.copy(showSuggestDialog = true) }
        runSuggestions()
    }

    fun closeSuggestions() {
        suggestJob?.cancel()
        _uiState.update { it.copy(showSuggestDialog = false, isSuggesting = false) }
    }

    fun setSuggestMax(count: Int) {
        _uiState.update { it.copy(suggestMaxPigments = count) }
        runSuggestions()
    }

    private fun runSuggestions() {
        val state = _uiState.value
        val target = state.targetRgb ?: return
        val weight = state.totalWeightText.toDoubleOrNull()?.coerceAtLeast(1.0) ?: 100.0
        val maxCount = state.suggestMaxPigments

        suggestJob?.cancel()
        _uiState.update { it.copy(isSuggesting = true, suggestions = emptyList()) }

        suggestJob = viewModelScope.launch {
            val candidates = RalColorCatalog.colors.map { ral ->
                Pigment(
                    id = ral.code,
                    name = "${ral.code} ${ral.nameRu}",
                    r = ral.r,
                    g = ral.g,
                    b = ral.b,
                    strength = 1.0
                )
            }
            val result = withContext(Dispatchers.Default) {
                engine.suggestFromCatalog(candidates, target, maxCount, weight)
            }
            _uiState.update { it.copy(suggestions = result, isSuggesting = false) }
        }
    }

    /** Добавляет пигменты предложенного варианта в список (дубликаты пропускаются, максимум 10). */
    fun applySuggestion(index: Int) {
        val suggestion = _uiState.value.suggestions.getOrNull(index) ?: return
        _uiState.update { state ->
            val existingIds = state.pigments.map { it.id }.toSet()
            val room = (10 - state.pigments.size).coerceAtLeast(0)
            val toAdd = suggestion.recipe
                .map { it.pigment }
                .filter { it.id !in existingIds }
                .take(room)
            state.copy(
                pigments = state.pigments + toAdd,
                showSuggestDialog = false,
                isSuggesting = false,
                mixResult = null
            )
        }
    }
}
