package com.cafematch.places;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.cafematch.common.Geo;
import com.cafematch.common.UpstreamException;
import com.cafematch.places.GooglePlace.LatLng;
import com.cafematch.places.GooglePlace.LocalizedText;
import com.cafematch.places.GooglePlace.Money;
import com.cafematch.places.GooglePlace.OpeningHours;
import com.cafematch.places.GooglePlace.PriceRange;
import com.cafematch.places.GooglePlace.Review;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * FICTIONAL cafés for local development without a billing-enabled Places key.
 * Every name starts with "Demo" and the app shows a demo banner; nothing here
 * describes a real place. Cafés are laid out around whatever location is
 * searched, and their ids encode that centre so details stay consistent.
 */
@Component
@ConditionalOnProperty(name = "cafematch.places.provider", havingValue = "demo")
public class DemoPlacesProvider implements PlacesProvider {

    private static final Pattern ID = Pattern.compile("demo_(\\d{2})_(-?\\d+)_(-?\\d+)");
    private static final List<String> WEEK_HOURS = List.of(
            "Monday: 8:00 AM – 11:00 PM", "Tuesday: 8:00 AM – 11:00 PM", "Wednesday: 8:00 AM – 11:00 PM",
            "Thursday: 8:00 AM – 11:00 PM", "Friday: 3:00 PM – 11:30 PM", "Saturday: 8:00 AM – 11:30 PM",
            "Sunday: 8:00 AM – 11:00 PM");

    /** Bearing (deg) and distance (m) from the search centre, plus the café's data. */
    record Template(String name, int bearing, int distanceM, double rating, int ratings, int priceMin, int priceMax,
            boolean open, Boolean outdoor, Boolean groups, Boolean dessert, Boolean breakfast, String summary,
            List<String> reviews) {}

    static final List<Template> TEMPLATES = List.of(
            new Template("Demo Quiet Pages Café", 30, 450, 4.6, 312, 200, 450, true, false, false, true, true,
                    "A calm reading café with long tables.",
                    List.of("Very quiet and peaceful, perfect to study for hours with my laptop.",
                            "Fast wifi and plenty of sockets. I come here to work from almost every day.",
                            "Calm place, friendly staff, good cappuccino.")),
            new Template("Demo Brew & Books", 140, 900, 4.4, 158, 150, 380, true, null, false, true, false,
                    "Cozy bookshelf corners and filter coffee.",
                    List.of("So cozy with all the books around. Relaxing on a rainy day.",
                            "Quiet in the mornings, a bit crowded after 6pm.",
                            "Wifi works well, good for studying.")),
            new Template("Demo Rooftop Buzz", 250, 1300, 4.7, 890, 400, 900, true, true, true, true, false,
                    "Rooftop café with music nights.",
                    List.of("Lively vibe with live music on weekends, great with friends.",
                            "Very loud and crowded in the evening but super fun.",
                            "Great for a group hangout, desserts are amazing.")),
            new Template("Demo Candlelight Corner", 200, 1700, 4.5, 240, 600, 1400, true, true, false, true, false,
                    "Dim lights, candles and a small garden.",
                    List.of("Romantic setting, perfect for a date night.",
                            "Intimate and cozy, the garden seating is lovely.",
                            "Pricey but the ambience is worth it.")),
            new Template("Demo Tong Cha Stop", 90, 300, 4.1, 76, 30, 150, true, true, true, false, true,
                    "Quick tea, coffee and snacks.",
                    List.of("Cheap and quick coffee, grab and go.",
                            "Always packed and noisy but the tea is great.",
                            "Good for a quick break with friends.")),
            new Template("Demo Focus Lab Coffee", 330, 1100, 4.3, 205, 250, 550, true, false, false, false, true,
                    "Coworking-style café with desks.",
                    List.of("Feels like a workspace. Everyone is on a laptop, very focused and quiet.",
                            "Charging point at every table, stable wifi.",
                            "Not the place for chatting with friends, it is silent.")),
            new Template("Demo Sweet Tooth Patisserie", 60, 1500, 4.6, 520, 300, 700, true, true, true, true, false,
                    "Cakes, pastries and cold brew.",
                    List.of("Best desserts around, cheesecake is a must.",
                            "Busy and lively on weekends, good for groups.",
                            "Comfortable seating and friendly staff.")),
            new Template("Demo Night Owl Café", 170, 600, 4.0, 98, 200, 500, false, false, true, false, false,
                    "Late-night café that opens in the evening.",
                    List.of("Fun late night hangout.", "Music is loud but the vibe is good.")),
            new Template("Demo Lakeview Terrace", 290, 2600, 4.8, 1204, 500, 1200, true, true, true, true, true,
                    "Terrace café by the water.",
                    List.of("Beautiful view, relaxing and calm in the afternoon.",
                            "Great outdoor seating, comfortable chairs.",
                            "A bit far but worth it.")),
            new Template("Demo Budget Beans", 10, 750, 3.9, 64, 80, 250, true, false, false, false, true,
                    "Simple café with affordable coffee.",
                    List.of("Cheap coffee, nothing fancy.", "No wifi, but fine for a quick cup.")),
            new Template("Demo Artisan Roastery", 110, 1900, 4.5, 430, 450, 950, true, false, false, true, false,
                    "Specialty coffee roasted in-house.",
                    List.of("Excellent coffee, calm and minimal interior.",
                            "Quiet enough to read, a few people working on laptops.")),
            new Template("Demo Garden Adda", 220, 1200, 4.2, 187, 180, 480, true, true, true, false, false,
                    "Open-air garden seating.",
                    List.of("Nice garden to hang out with friends.",
                            "Lively in the evening, calm in the morning.",
                            "Comfortable seating outside, gets hot at noon.")));

    @Override
    public List<GooglePlace> searchNearbyCafes(double lat, double lng, double radiusMeters, int maxResults) {
        return search(lat, lng, radiusMeters, maxResults);
    }

    @Override
    public List<GooglePlace> searchNearbyForRecommendation(double lat, double lng, double radiusMeters) {
        return search(lat, lng, radiusMeters, 20);
    }

    /** Demo cafés are fictional and placed around the user, so a named café only narrows the list if it matches. */
    @Override
    public List<GooglePlace> searchTextForRecommendation(String query, double lat, double lng) {
        List<GooglePlace> all = search(lat, lng, 5_000, 20);
        String q = query.toLowerCase(Locale.ROOT);
        List<GooglePlace> named = all.stream()
                .filter(p -> p.displayName() != null && p.displayName().text().toLowerCase(Locale.ROOT).contains(q))
                .toList();
        return named.isEmpty() ? all : named;
    }

    /** Demo cafés are generated around the user, so every area shows the same fictional set. */
    @Override
    public AreaResult searchAreaForRecommendation(String area, double lat, double lng) {
        return new AreaResult(search(lat, lng, 5_000, 20), null);
    }

    @Override
    public GooglePlace getPlace(String placeId) {
        Matcher m = ID.matcher(placeId);
        int index = m.matches() ? Integer.parseInt(m.group(1)) : -1;
        if (index < 0 || index >= TEMPLATES.size()) {
            throw new PlaceNotFoundException(placeId);
        }
        return build(index, Integer.parseInt(m.group(2)) / 1e5, Integer.parseInt(m.group(3)) / 1e5);
    }

    @Override
    public String resolvePhotoUri(String photoName, int maxWidthPx) {
        throw new UpstreamException("Demo cafés have no photos");
    }

    @Override
    public List<LocationSuggestion> suggestLocations(String input, Double lat, Double lng, String sessionToken) {
        return DemoAreas.suggest(input, 6);
    }

    @Override
    public ResolvedLocation resolveLocation(String id, String sessionToken) {
        return DemoAreas.resolve(id).orElseThrow(() -> new PlaceNotFoundException(id));
    }

    @Override
    public String name() {
        return "demo";
    }

    private List<GooglePlace> search(double lat, double lng, double radiusMeters, int maxResults) {
        // Round the centre so repeated searches from the same spot give identical ids.
        double cLat = Math.round(lat * 1e5) / 1e5;
        double cLng = Math.round(lng * 1e5) / 1e5;
        List<GooglePlace> result = new ArrayList<>();
        for (int i = 0; i < TEMPLATES.size(); i++) {
            GooglePlace p = build(i, cLat, cLng);
            if (Geo.distanceMeters(lat, lng, p.location().latitude(), p.location().longitude()) <= radiusMeters) {
                result.add(p);
            }
        }
        return result.stream()
                .sorted(Comparator.comparingDouble(p -> Geo.distanceMeters(lat, lng, p.location().latitude(), p.location().longitude())))
                .limit(maxResults)
                .toList();
    }

    private static GooglePlace build(int index, double centerLat, double centerLng) {
        Template t = TEMPLATES.get(index);
        double rad = Math.toRadians(t.bearing());
        double lat = centerLat + t.distanceM() * Math.cos(rad) / 111_320.0;
        double lng = centerLng + t.distanceM() * Math.sin(rad) / (111_320.0 * Math.cos(Math.toRadians(centerLat)));
        String id = String.format("demo_%02d_%d_%d", index, Math.round(centerLat * 1e5), Math.round(centerLng * 1e5));
        List<Review> reviews = t.reviews().stream()
                .map(text -> new Review(new LocalizedText(text, "en"), null, t.rating()))
                .toList();
        return new GooglePlace(
                id,
                new LocalizedText(t.name(), "en"),
                "Demo location – not a real place",
                "Demo location – not a real place",
                new LatLng(lat, lng),
                t.rating(),
                t.ratings(),
                null,
                new PriceRange(new Money("BDT", String.valueOf(t.priceMin()), 0), new Money("BDT", String.valueOf(t.priceMax()), 0)),
                new OpeningHours(t.open(), WEEK_HOURS),
                null,
                null,
                null,
                null,
                new LocalizedText(t.summary(), "en"),
                true,
                true,
                t.outdoor(),
                t.groups(),
                true,
                t.dessert(),
                t.breakfast(),
                null,
                null,
                reviews);
    }
}
