package com.tapovya.app.feature.products

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tapovya.app.core.ai.CoachService
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.ProductScan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class ProductEntryViewModel(
    private val coach: CoachService,
    private val repo: AppRepository,
) : ViewModel() {

    enum class Mode { BARCODE, OCR, TEXT }

    data class UiState(
        val mode: Mode = Mode.TEXT,
        val barcode: String = "",
        val productName: String = "",
        val ingredientText: String = "",
        val ocrHint: Boolean = false,
        val analyzing: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    fun switchMode(mode: Mode) = setState { it.copy(mode = mode) }
    fun setBarcode(v: String) = setState { it.copy(barcode = v.trim()) }
    fun setProductName(v: String) = setState { it.copy(productName = v) }
    fun setIngredientText(v: String) = setState { it.copy(ingredientText = v, ocrHint = false) }

    fun appendOcrText(text: String) = setState {
        if (it.ingredientText.contains(text.take(40))) it else it.copy(ingredientText = text, ocrHint = true, mode = Mode.TEXT)
    }

    fun analyze(onResult: (String) -> Unit) {
        viewModelScope.launch {
            setState { it.copy(analyzing = true) }
            val s = _state.value
            val result = coach.analyzeProduct(
                ingredientText = s.ingredientText.ifBlank { null },
                barcode = s.barcode.ifBlank { null },
                productName = s.productName.ifBlank { null },
            )
            val scan = ProductScan(
                id = repo.newId(),
                scannedAtEpochMs = System.currentTimeMillis(),
                barcode = s.barcode.ifBlank { null },
                productName = s.productName.ifBlank { null } ?: result.productName,
                brand = null,
                source = result.source,
                status = result.status,
                result = result,
                inputText = s.ingredientText.ifBlank { null },
            )
            repo.upsertScan(scan)
            setState { it.copy(analyzing = false) }
            onResult(scan.id)
        }
    }

    private fun setState(transform: (UiState) -> UiState) {
        _state.value = transform(_state.value)
    }
}
