package com.example.fp_cabs.util;

import androidx.annotation.NonNull;

import com.example.fp_cabs.domain.PlaceCategory;
import com.example.fp_cabs.model.Itinerary;
import com.example.fp_cabs.model.ItineraryStop;
import com.example.fp_cabs.model.StopStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Menyusun itinerary atau rangkuman perjalanan menjadi teks rapi untuk disalin/dibagikan
 * (WhatsApp, catatan, dll.). Tanpa markdown supaya tampil sama di aplikasi mana pun.
 */
public final class ItineraryTextFormatter {
    static final String FOOTER = "Direncanakan dengan Cabs";

    private ItineraryTextFormatter() {
    }

    /** Rencana perjalanan: judul, tanggal, lalu tempat per hari dengan jam dan biaya. */
    @NonNull
    public static String plan(@NonNull Itinerary itinerary) {
        return plan(itinerary, true);
    }

    /** Sama seperti {@link #plan(Itinerary)}; footer bisa dihilangkan (misalnya untuk ditampilkan di chat). */
    @NonNull
    public static String plan(@NonNull Itinerary itinerary, boolean withFooter) {
        StringBuilder sb = new StringBuilder();
        appendHeader(sb, itinerary);

        long totalCost = 0;
        int currentDay = -1;
        for (ItineraryStop s : sortedStops(itinerary)) {
            if (s.getDayNumber() != currentDay) {
                currentDay = s.getDayNumber();
                sb.append("\n\nHari ").append(currentDay);
            }
            sb.append("\n").append(time(s.getStartTime())).append("  ").append(s.getName());
            String category = PlaceCategory.classify(s.getCategory(), s.getName()).label;
            sb.append(" (").append(category).append(")");
            if (s.getEstimatedCost() > 0) {
                sb.append(" · ").append(Formatters.rupiah(s.getEstimatedCost()));
                totalCost += s.getEstimatedCost();
            }
        }

        long budget = itinerary.getTotalEstimatedBudget() > 0 ? itinerary.getTotalEstimatedBudget() : totalCost;
        List<String> totals = new ArrayList<>();
        if (budget > 0) totals.add("Perkiraan biaya: " + Formatters.rupiah(budget));
        if (itinerary.getTotalDistanceMeters() > 0) {
            totals.add("Jarak total: " + Formatters.distance(itinerary.getTotalDistanceMeters()));
        }
        if (!totals.isEmpty()) sb.append("\n\n").append(String.join("\n", totals));
        if (withFooter) sb.append("\n\n").append(FOOTER);
        return sb.toString();
    }

    /**
     * Rangkuman perjalanan yang sudah dijalani: berapa tempat dikunjungi, foto, jarak tempuh, lalu
     * daftar tempat dengan tanda ✓ (dikunjungi) atau "dilewati".
     *
     * @param traveledMeters jarak tempuh dari GPS; 0 = tidak ditampilkan
     */
    @NonNull
    public static String recap(@NonNull Itinerary itinerary, int photoCount, double traveledMeters) {
        StringBuilder sb = new StringBuilder();
        appendHeader(sb, itinerary);

        List<ItineraryStop> stops = sortedStops(itinerary);
        int visited = 0;
        for (ItineraryStop s : stops) {
            if (StopStatus.DONE.equals(s.getStatus())) visited++;
        }
        List<String> stats = new ArrayList<>();
        stats.add(visited + "/" + stops.size() + " tempat dikunjungi");
        if (photoCount > 0) stats.add(photoCount + " foto");
        if (traveledMeters > 0) stats.add(Formatters.distance(traveledMeters) + " ditempuh");
        sb.append("\n").append(String.join(" · ", stats));

        int currentDay = -1;
        for (ItineraryStop s : stops) {
            if (s.getDayNumber() != currentDay) {
                currentDay = s.getDayNumber();
                sb.append("\n\nHari ").append(currentDay);
            }
            boolean done = StopStatus.DONE.equals(s.getStatus());
            boolean skipped = StopStatus.SKIPPED.equals(s.getStatus());
            sb.append("\n").append(done ? "✓ " : "• ").append(s.getName());
            if (skipped) sb.append(" (dilewati)");
        }
        sb.append("\n\n").append(FOOTER);
        return sb.toString();
    }

    private static void appendHeader(@NonNull StringBuilder sb, @NonNull Itinerary itinerary) {
        sb.append(itinerary.getTitle() == null || itinerary.getTitle().trim().isEmpty()
                ? "Rencana perjalanan" : itinerary.getTitle().trim());
        List<String> meta = new ArrayList<>();
        String dates = Formatters.dateRange(itinerary.getStartDate(), itinerary.getEndDate());
        if (!dates.isEmpty()) meta.add(dates);
        if (itinerary.getCity() != null && !itinerary.getCity().trim().isEmpty()) meta.add(itinerary.getCity().trim());
        int days = Math.max(1, itinerary.getTotalDays());
        meta.add(days + " hari");
        String mode = Formatters.transportMode(itinerary.getTransportMode());
        if (!mode.isEmpty()) meta.add(mode);
        sb.append("\n").append(String.join(" · ", meta));
    }

    @NonNull
    private static List<ItineraryStop> sortedStops(@NonNull Itinerary itinerary) {
        List<ItineraryStop> stops = new ArrayList<>(itinerary.getStops() != null ? itinerary.getStops() : Collections.emptyList());
        stops.sort(Comparator.comparingInt(ItineraryStop::getDayNumber).thenComparingInt(ItineraryStop::getOrder));
        return stops;
    }

    /** "08:00" → "08.00" (format jam Indonesia). */
    @NonNull
    private static String time(String hhmm) {
        return hhmm == null ? "" : hhmm.replace(':', '.');
    }
}
