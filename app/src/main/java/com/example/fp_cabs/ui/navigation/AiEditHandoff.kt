package com.example.fp_cabs.ui.navigation

import com.example.fp_cabs.model.Itinerary

/**
 * Titipan itinerary dari layar Rencana ke Planner untuk "Ubah dengan AI". ViewModel chat terikat
 * ke layar Planner, jadi itinerary dititipkan di sini lalu diambil sekali saat Planner tampil.
 */
internal object AiEditHandoff {
    private var pending: Itinerary? = null

    fun put(itinerary: Itinerary) {
        pending = itinerary.copy()
    }

    fun take(): Itinerary? = pending.also { pending = null }
}
