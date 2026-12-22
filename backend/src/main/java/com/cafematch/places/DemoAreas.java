package com.cafematch.places;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.cafematch.places.PlacesProvider.LocationSuggestion;
import com.cafematch.places.PlacesProvider.ResolvedLocation;

/** Location search for demo mode: well-known Dhaka areas at their approximate centres. */
final class DemoAreas {

    private DemoAreas() {}

    record Area(String id, String name, double lat, double lng) {}

    static final List<Area> AREAS = List.of(
            area("Agargaon", 23.7781, 90.3790), area("Badda", 23.7806, 90.4265),
            area("Banani", 23.7937, 90.4043), area("Baridhara", 23.8000, 90.4210),
            area("Bashundhara City", 23.7509, 90.3907), area("Bashundhara R/A", 23.8193, 90.4526),
            area("Dhaka University", 23.7340, 90.3928), area("Dhanmondi", 23.7461, 90.3742),
            area("Farmgate", 23.7561, 90.3872), area("Gulshan", 23.7925, 90.4078),
            area("Hatirjheel", 23.7614, 90.4083), area("Khilgaon", 23.7516, 90.4250),
            area("Lalmatia", 23.7559, 90.3687), area("Mirpur", 23.8069, 90.3687),
            area("Mohakhali", 23.7781, 90.3995), area("Mohammadpur", 23.7662, 90.3589),
            area("Motijheel", 23.7330, 90.4172), area("Niketan", 23.7745, 90.4110),
            area("Old Dhaka", 23.7104, 90.4074), area("Purbachal", 23.8350, 90.5100),
            area("Rampura", 23.7618, 90.4196), area("Shahbag", 23.7380, 90.3958),
            area("Shyamoli", 23.7740, 90.3650), area("Tejgaon", 23.7640, 90.3920),
            area("Uttara", 23.8728, 90.3984));

    private static Area area(String name, double lat, double lng) {
        String id = "demo-area-" + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", "-").replaceAll("-$", "");
        return new Area(id, name, lat, lng);
    }

    /** Names starting with the input first, then names where any word starts with it. */
    static List<LocationSuggestion> suggest(String input, int limit) {
        String q = input.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return List.of();
        return AREAS.stream()
                .filter(a -> wordStarts(a.name(), q))
                .sorted(Comparator.comparing((Area a) -> !a.name().toLowerCase(Locale.ROOT).startsWith(q))
                        .thenComparing(Area::name))
                .limit(limit)
                .map(a -> new LocationSuggestion(a.id(), a.name(), "Dhaka · demo area"))
                .toList();
    }

    static Optional<ResolvedLocation> resolve(String id) {
        return AREAS.stream().filter(a -> a.id().equals(id)).findFirst()
                .map(a -> new ResolvedLocation(a.id(), a.name(), a.lat(), a.lng()));
    }

    private static boolean wordStarts(String name, String q) {
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.startsWith(q)) return true;
        for (String word : lower.split("[^a-z]+")) {
            if (word.startsWith(q)) return true;
        }
        return false;
    }
}
