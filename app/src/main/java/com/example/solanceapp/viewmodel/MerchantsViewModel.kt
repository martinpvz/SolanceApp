package com.example.solanceapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.model.MerchantRule
import com.example.solanceapp.data.repository.PlanningRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Los nombres y categorías que la persona corrigió y pidió recordar. */
@HiltViewModel
class MerchantsViewModel @Inject constructor(private val planning: PlanningRepository) : ViewModel() {
    /** Nulo mientras carga. */
    val rules: StateFlow<List<MerchantRule>?> = planning.merchantRules.catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun forget(rule: MerchantRule) { viewModelScope.launch { runCatching { planning.deleteRule(rule) } } }
}
