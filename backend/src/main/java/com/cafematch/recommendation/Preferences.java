package com.cafematch.recommendation;

import java.util.EnumSet;
import java.util.Set;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * What the user wants right now. Every field is optional; missing fields simply
 * don't take part in scoring.
 *
 * <p>{@code requirements} are hard: a café known to lack one is excluded.
 * {@code niceToHave} are soft: they only move a café up or down.
 *
 * <p>{@code place} is an area or café the user named ("Gulshan", "Dhanmondi 27", "North End").
 * When set, we search there instead of around the user, and distance stops being a filter.
 *
 * <p>{@code popular} is set when the user asks for the famous / best-known / most popular places:
 * how many people rate a café then counts most.
 */
public record Preferences(
        Mood mood,
        Set<Vibe> vibes,
        Purpose purpose,
        @Min(50) @Max(100_000) Integer budgetMax,
        @DecimalMin("0.2") @DecimalMax("20") Double maxDistanceKm,
        Set<Requirement> requirements,
        Set<Requirement> niceToHave,
        Boolean openNow,
        @Size(max = 120) String place,
        PlaceKind placeKind,
        Boolean popular) {

    public static final double DEFAULT_DISTANCE_KM = 2.0;

    /** Without a named place: search around the user. */
    public Preferences(Mood mood, Set<Vibe> vibes, Purpose purpose, Integer budgetMax, Double maxDistanceKm,
            Set<Requirement> requirements, Set<Requirement> niceToHave, Boolean openNow) {
        this(mood, vibes, purpose, budgetMax, maxDistanceKm, requirements, niceToHave, openNow, null, null, null);
    }

    /** With a named place, but no popularity request. */
    public Preferences(Mood mood, Set<Vibe> vibes, Purpose purpose, Integer budgetMax, Double maxDistanceKm,
            Set<Requirement> requirements, Set<Requirement> niceToHave, Boolean openNow, String place,
            PlaceKind placeKind) {
        this(mood, vibes, purpose, budgetMax, maxDistanceKm, requirements, niceToHave, openNow, place, placeKind, null);
    }

    public boolean wantsPopular() {
        return Boolean.TRUE.equals(popular);
    }

    public Preferences withPopular(boolean wanted) {
        return new Preferences(mood, vibes, purpose, budgetMax, maxDistanceKm, requirements, niceToHave, openNow,
                place, placeKind, wanted ? Boolean.TRUE : null);
    }

    /** A neighbourhood/road/landmark, or one specific café (or chain) the user wants. */
    public enum PlaceKind { AREA, CAFE }

    public boolean hasPlace() {
        return place != null && !place.isBlank();
    }

    public Preferences withPlace(String newPlace, PlaceKind kind) {
        return new Preferences(mood, vibes, purpose, budgetMax, maxDistanceKm, requirements, niceToHave, openNow,
                newPlace, kind, popular);
    }

    /** Whether the user named a café (rather than an area); unknown kinds fall back to a list of Dhaka areas. */
    public boolean namesACafe() {
        if (!hasPlace() || placeKind == PlaceKind.AREA) {
            return false;
        }
        return placeKind == PlaceKind.CAFE || !KnownAreas.isArea(place);
    }

    public enum Mood { TIRED, STRESSED, CALM, FOCUSED, SOCIAL, HAPPY, BORED }

    public enum Vibe { QUIET, COZY, LIVELY, ROMANTIC }

    public enum Purpose { STUDY, WORK, READ, SOCIALIZE, DATE, RELAX, QUICK_COFFEE }

    public enum Requirement { WIFI, POWER_OUTLETS, OUTDOOR_SEATING, GROUP_SEATING, DESSERT, BREAKFAST }

    public double distanceKm() {
        return maxDistanceKm == null ? DEFAULT_DISTANCE_KM : maxDistanceKm;
    }

    public boolean requireOpen() {
        return openNow == null || openNow;
    }

    public Set<Requirement> requirementSet() {
        return requirements == null || requirements.isEmpty() ? EnumSet.noneOf(Requirement.class) : EnumSet.copyOf(requirements);
    }

    /** Soft preferences, minus anything already required. */
    public Set<Requirement> niceToHaveSet() {
        Set<Requirement> soft = niceToHave == null || niceToHave.isEmpty()
                ? EnumSet.noneOf(Requirement.class) : EnumSet.copyOf(niceToHave);
        soft.removeAll(requirementSet());
        return soft;
    }

    /** Explicit vibes plus those implied by the mood (e.g. tired -> quiet, cozy). */
    public Set<Vibe> effectiveVibes() {
        Set<Vibe> result = vibes == null || vibes.isEmpty() ? EnumSet.noneOf(Vibe.class) : EnumSet.copyOf(vibes);
        result.addAll(impliedVibes(mood));
        return result;
    }

    static Set<Vibe> impliedVibes(Mood mood) {
        if (mood == null) {
            return Set.of();
        }
        return switch (mood) {
            case TIRED, STRESSED -> EnumSet.of(Vibe.QUIET, Vibe.COZY);
            case CALM, FOCUSED -> EnumSet.of(Vibe.QUIET);
            case SOCIAL, HAPPY, BORED -> EnumSet.of(Vibe.LIVELY);
        };
    }
}
