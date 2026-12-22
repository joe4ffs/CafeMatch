package com.cafematch.recommendation;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dhaka areas and landmarks we recognise without the AI. Two jobs:
 * <ul>
 *   <li>tell an area from a café when the AI didn't say ("Gulshan 2" is an area, so "Biancaffé Gulshan"
 *       is not "the café you named");</li>
 *   <li>pull the area out of free text when the AI is slow or down, so "mirpur 10 e adda" still searches
 *       Mirpur 10 instead of falling back to the user's own neighbourhood.</li>
 * </ul>
 * Google resolves the exact spelling later, so this only has to recognise the name, not geocode it.
 */
public final class KnownAreas {

    private KnownAreas() {}

    /** Normalized spelling -> display name. Several spellings can share a display name. */
    private static final Map<String, String> AREAS = Map.ofEntries(
            Map.entry("gulshan", "Gulshan"), Map.entry("banani", "Banani"), Map.entry("baridhara", "Baridhara"),
            Map.entry("niketan", "Niketan"), Map.entry("niketon", "Niketan"), Map.entry("dhanmondi", "Dhanmondi"),
            Map.entry("lalmatia", "Lalmatia"), Map.entry("mohammadpur", "Mohammadpur"), Map.entry("shyamoli", "Shyamoli"),
            Map.entry("mirpur", "Mirpur"), Map.entry("pallabi", "Pallabi"), Map.entry("kafrul", "Kafrul"),
            Map.entry("kazipara", "Kazipara"), Map.entry("shewrapara", "Shewrapara"), Map.entry("agargaon", "Agargaon"),
            Map.entry("uttara", "Uttara"), Map.entry("bashundhara", "Bashundhara"), Map.entry("basundhara", "Bashundhara"),
            Map.entry("badda", "Badda"), Map.entry("rampura", "Rampura"), Map.entry("banasree", "Banasree"),
            Map.entry("banashree", "Banasree"), Map.entry("aftabnagar", "Aftabnagar"), Map.entry("khilgaon", "Khilgaon"),
            Map.entry("malibagh", "Malibagh"), Map.entry("mogbazar", "Moghbazar"), Map.entry("moghbazar", "Moghbazar"),
            Map.entry("maghbazar", "Moghbazar"), Map.entry("eskaton", "Eskaton"), Map.entry("shantinagar", "Shantinagar"),
            Map.entry("motijheel", "Motijheel"), Map.entry("paltan", "Paltan"), Map.entry("wari", "Wari"),
            Map.entry("old dhaka", "Old Dhaka"), Map.entry("puran dhaka", "Old Dhaka"), Map.entry("tejgaon", "Tejgaon"),
            Map.entry("farmgate", "Farmgate"), Map.entry("karwan bazar", "Karwan Bazar"),
            Map.entry("kawran bazar", "Karwan Bazar"), Map.entry("panthapath", "Panthapath"),
            Map.entry("mohakhali", "Mohakhali"), Map.entry("cantonment", "Cantonment"), Map.entry("kalabagan", "Kalabagan"),
            Map.entry("green road", "Green Road"), Map.entry("new market", "New Market"),
            Map.entry("elephant road", "Elephant Road"), Map.entry("azimpur", "Azimpur"), Map.entry("jigatola", "Jigatola"),
            Map.entry("zigatola", "Jigatola"), Map.entry("shahbag", "Shahbag"), Map.entry("shahbagh", "Shahbag"),
            Map.entry("nilkhet", "Nilkhet"), Map.entry("segunbagicha", "Segunbagicha"), Map.entry("purbachal", "Purbachal"),
            Map.entry("nikunja", "Nikunja"), Map.entry("khilkhet", "Khilkhet"), Map.entry("jatrabari", "Jatrabari"),
            Map.entry("lalbagh", "Lalbagh"), Map.entry("chawkbazar", "Chawkbazar"), Map.entry("sadarghat", "Sadarghat"),
            Map.entry("hazaribagh", "Hazaribagh"), Map.entry("rayer bazar", "Rayer Bazar"),
            Map.entry("baily road", "Bailey Road"), Map.entry("bailey road", "Bailey Road"),
            Map.entry("hatirjheel", "Hatirjheel"), Map.entry("jamuna future park", "Jamuna Future Park"),
            Map.entry("bashundhara city", "Bashundhara City"), Map.entry("science lab", "Science Lab"),
            Map.entry("dhaka university", "Dhaka University"), Map.entry("savar", "Savar"), Map.entry("tongi", "Tongi"),
            Map.entry("keraniganj", "Keraniganj"), Map.entry("narayanganj", "Narayanganj"),
            Map.entry("chittagong", "Chittagong"), Map.entry("chattogram", "Chattogram"), Map.entry("sylhet", "Sylhet"),
            Map.entry("khulna", "Khulna"), Map.entry("rajshahi", "Rajshahi"), Map.entry("dhaka", "Dhaka"));

    /** Bangla names as people type them. */
    private static final Map<String, String> BANGLA = Map.ofEntries(
            Map.entry("গুলশান", "gulshan"), Map.entry("বনানী", "banani"), Map.entry("বারিধারা", "baridhara"),
            Map.entry("ধানমন্ডি", "dhanmondi"), Map.entry("ধানমণ্ডি", "dhanmondi"), Map.entry("লালমাটিয়া", "lalmatia"),
            Map.entry("মোহাম্মদপুর", "mohammadpur"), Map.entry("শ্যামলী", "shyamoli"), Map.entry("মিরপুর", "mirpur"),
            Map.entry("উত্তরা", "uttara"), Map.entry("বসুন্ধরা", "bashundhara"), Map.entry("বাড্ডা", "badda"),
            Map.entry("রামপুরা", "rampura"), Map.entry("বনশ্রী", "banasree"), Map.entry("খিলগাঁও", "khilgaon"),
            Map.entry("মালিবাগ", "malibagh"), Map.entry("মগবাজার", "moghbazar"), Map.entry("মতিঝিল", "motijheel"),
            Map.entry("পল্টন", "paltan"), Map.entry("ওয়ারী", "wari"), Map.entry("পুরান ঢাকা", "old dhaka"),
            Map.entry("তেজগাঁও", "tejgaon"), Map.entry("ফার্মগেট", "farmgate"), Map.entry("কারওয়ান বাজার", "karwan bazar"),
            Map.entry("মহাখালী", "mohakhali"), Map.entry("শাহবাগ", "shahbag"), Map.entry("নীলক্ষেত", "nilkhet"),
            Map.entry("আজিমপুর", "azimpur"), Map.entry("বেইলি রোড", "bailey road"), Map.entry("হাতিরঝিল", "hatirjheel"),
            Map.entry("পূর্বাচল", "purbachal"), Map.entry("নিকুঞ্জ", "nikunja"), Map.entry("খিলক্ষেত", "khilkhet"),
            Map.entry("লালবাগ", "lalbagh"), Map.entry("ঢাকা", "dhaka"));

    /** Longest first, so "পুরান ঢাকা" is replaced before "ঢাকা". */
    private static final List<Map.Entry<String, String>> BANGLA_BY_LENGTH = BANGLA.entrySet().stream()
            .sorted(Comparator.comparingInt((Map.Entry<String, String> e) -> e.getKey().length()).reversed())
            .toList();

    /** Longest first, so "old dhaka" wins over "dhaka" and "bashundhara city" over "bashundhara". */
    private static final List<String> BY_LENGTH = AREAS.keySet().stream()
            .sorted(Comparator.comparingInt(String::length).reversed())
            .toList();

    /** What can follow an area name and still be part of it: "10", "sector 7", "road 27", "block c", "r a". */
    private static final Pattern SUFFIX =
            Pattern.compile("^ ((?:sector|road|block|section|avenue|dohs) \\w{1,3}|\\d{1,3}(?: no)?|r a|dohs|avenue|circle \\d)\\b");

    /** "Gulshan 2", "dhanmondi 27", "Banani road 11" -> true. "North End" -> false. */
    static boolean isArea(String place) {
        String q = " " + prepare(place) + " ";
        return BY_LENGTH.stream().anyMatch(a -> q.startsWith(" " + a + " "));
    }

    /**
     * The first area named in free text, with any sector/road/number that follows it:
     * "mirpur 10 e adda dibo" -> "Mirpur 10"; "ধানমন্ডি ২৭ এ ক্যাফে" -> "Dhanmondi 27".
     * "Dhaka" alone doesn't count; it says nothing about where in the city.
     */
    public static Optional<String> find(String text) {
        String t = " " + prepare(text) + " ";
        int bestAt = Integer.MAX_VALUE;
        String best = null;
        for (String area : BY_LENGTH) {
            int at = t.indexOf(" " + area + " ");
            if (at >= 0 && at < bestAt && !area.equals("dhaka")) {
                bestAt = at;
                best = area;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        String display = AREAS.get(best);
        Matcher m = SUFFIX.matcher(t.substring(bestAt + best.length() + 1));
        if (m.find()) {
            String suffix = m.group(1).replace(" no", "");
            display += " " + (suffix.equals("r a") ? "R/A" : titleCase(suffix));
        }
        return Optional.of(display);
    }

    private static String prepare(String text) {
        String s = text == null ? "" : text;
        for (Map.Entry<String, String> e : BANGLA_BY_LENGTH) {
            s = s.replace(e.getKey(), " " + e.getValue() + " ");
        }
        StringBuilder digits = new StringBuilder(s.length());
        s.codePoints().forEach(c -> digits.appendCodePoint(c >= '০' && c <= '৯' ? '0' + (c - '০') : c));
        return RecommendationEngine.normalize(digits.toString());
    }

    private static String titleCase(String s) {
        StringBuilder out = new StringBuilder();
        for (String w : s.split(" ")) {
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(w.length() <= 1 ? w.toUpperCase(Locale.ROOT) : Character.toUpperCase(w.charAt(0)) + w.substring(1));
        }
        return out.toString();
    }
}
