package id.naviband;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Logika murni (tanpa Android): membaca teks navigasi, mengatur frekuensi kirim, mengenali ikon. */
final class NavParser {

    private static final String DIST = "(\\d{1,4}(?:[.,]\\d{1,2})?)\\s*(km|m|mi|ft|yd)(?![\\p{L}\\d])";
    private static final Pattern DISTANCE =
            Pattern.compile("(?<![\\p{L}\\d.,])" + DIST, Pattern.CASE_INSENSITIVE);
    private static final Pattern DISTANCE_WITH_PREFIX = Pattern.compile(
            "(?:\\b(?:dalam|setelah|sejauh|in|after|for)\\s+)?(?<![\\p{L}\\d.,])" + DIST,
            Pattern.CASE_INSENSITIVE);

    // Baris ringkasan (sisa waktu, total jarak, jam tiba) bukan petunjuk belokan.
    private static final Pattern DURATION =
            Pattern.compile("\\d+\\s*(mnt|menit|min|jam|hr|hrs)(?![\\p{L}])", Pattern.CASE_INSENSITIVE);
    private static final Pattern ARRIVAL_TIME = Pattern.compile(
            "\\b(eta|tiba|arriv\\w*)\\b.*\\d{1,2}[.:]\\d{2}|\\d{1,2}[.:]\\d{2}.*\\b(eta|tiba|arriv\\w*)\\b",
            Pattern.CASE_INSENSITIVE);

    // Tombol atau label yang bukan petunjuk.
    private static final Pattern NOISE = Pattern.compile(
            "keluar|exit|exit navigation|keluar dari navigasi|google maps|maps", Pattern.CASE_INSENSITIVE);

    private static final String[] DIRECTIONS = {
            "PUTAR BALIK", "SERONG KIRI", "SERONG KANAN", "KIRI", "KANAN", "BUNDARAN", "LURUS", "TIBA"};
    private static final Pattern[] PHRASES = {
            phrase("putar balik|u-turn|make a u"),
            phrase("serong (ke )?kiri|agak (ke )?kiri|sedikit (ke )?kiri|tetap di (sebelah |lajur |jalur )?kiri|slight left|keep left|bear left"),
            phrase("serong (ke )?kanan|agak (ke )?kanan|sedikit (ke )?kanan|tetap di (sebelah |lajur |jalur )?kanan|slight right|keep right|bear right"),
            phrase("belok (tajam )?(ke )?kiri|turn (sharp )?left|sharp left"),
            phrase("belok (tajam )?(ke )?kanan|turn (sharp )?right|sharp right"),
            phrase("di bundaran|at the roundabout"),
            phrase("lurus|straight"),
            phrase("(telah|sudah) (tiba|sampai)|you have arrived|you've arrived")};

    private static Pattern phrase(String alternatives) {
        return Pattern.compile("\\b(" + alternatives + ")\\b");
    }

    private NavParser() {
    }

    static final class Nav {
        String distance = "";
        int meters = -1;
        String instruction = "";
    }

    /** lines: judul, teks, lalu teks lain, berurutan sesuai prioritas. */
    static Nav parse(List<String> lines) {
        Nav nav = new Nav();
        List<String> parts = new ArrayList<>();
        for (String raw : lines) {
            String line = clean(raw);
            if (line.isEmpty() || isSummary(line)) continue;
            Matcher m = DISTANCE.matcher(line);
            if (m.find()) {
                if (nav.meters < 0) {
                    nav.meters = toMeters(m.group(1), m.group(2));
                    nav.distance = m.group(1) + " " + m.group(2);
                }
                line = DISTANCE_WITH_PREFIX.matcher(line).replaceFirst("");
            }
            line = stripEdges(line);
            if (!line.isEmpty() && !NOISE.matcher(line).matches()) addUnique(parts, line);
        }
        nav.instruction = String.join(" - ", parts);
        return nav;
    }

    private static void addUnique(List<String> parts, String line) {
        String lower = line.toLowerCase(Locale.ROOT);
        for (int i = 0; i < parts.size(); i++) {
            String old = parts.get(i).toLowerCase(Locale.ROOT);
            if (old.contains(lower)) return;
            if (lower.contains(old)) {
                parts.set(i, line);
                return;
            }
        }
        if (parts.size() < 2) parts.add(line);
    }

    static boolean isSummary(String line) {
        return DURATION.matcher(line).find() || ARRIVAL_TIME.matcher(line).find();
    }

    private static String clean(String s) {
        if (s == null) return "";
        return s.replace('\u00A0', ' ').replace('\u202F', ' ').replace('\n', ' ').trim();
    }

    private static String stripEdges(String s) {
        return s.replaceAll("^[\\s\\-\\u2013\\u2014\\u00B7\\u2022,:|]+|[\\s\\-\\u2013\\u2014\\u00B7\\u2022,:|]+$", "");
    }

    static int toMeters(String number, String unit) {
        double v = Double.parseDouble(number.replace(',', '.'));
        switch (unit.toLowerCase(Locale.ROOT)) {
            case "km":
                v *= 1000;
                break;
            case "mi":
                v *= 1609.34;
                break;
            case "ft":
                v *= 0.3048;
                break;
            case "yd":
                v *= 0.9144;
                break;
            default:
                break;
        }
        return (int) Math.round(v);
    }

    /** Arah dari teks; kalau ada beberapa, ambil yang disebut paling awal. */
    static String directionFromText(String text) {
        String t = text.toLowerCase(Locale.ROOT).replace('\u2019', '\'');
        String best = "";
        int at = Integer.MAX_VALUE;
        for (int i = 0; i < PHRASES.length; i++) {
            Matcher m = PHRASES[i].matcher(t);
            if (m.find() && m.start() < at) {
                at = m.start();
                best = DIRECTIONS[i];
            }
        }
        return best;
    }

    /** Arah diberi simbol panah; katanya tetap ada kalau gelang tidak bisa menampilkan simbol. */
    static String withArrow(String direction) {
        switch (direction) {
            case "KIRI": return "\u2190 KIRI";
            case "KANAN": return "\u2192 KANAN";
            case "LURUS": return "\u2191 LURUS";
            case "SERONG KIRI": return "\u2196 SERONG KIRI";
            case "SERONG KANAN": return "\u2197 SERONG KANAN";
            case "PUTAR BALIK": return "\u2193 PUTAR BALIK";
            default: return direction;
        }
    }

    // ---------- Pengenalan ikon panah ----------

    /** Tanda 16x16 (256 bit) dari gambar 64x64 ARGB, ditulis sebagai 64 karakter hex. */
    static String signature(int[] px) {
        boolean transparent = false;
        for (int p : px) {
            if ((p >>> 24) < 128) {
                transparent = true;
                break;
            }
        }
        int background = luma(px[0]);
        StringBuilder out = new StringBuilder(64);
        int nibble = 0;
        for (int cell = 0; cell < 256; cell++) {
            int cx = (cell % 16) * 4;
            int cy = (cell / 16) * 4;
            int count = 0;
            for (int y = cy; y < cy + 4; y++) {
                for (int x = cx; x < cx + 4; x++) {
                    int p = px[y * 64 + x];
                    boolean foreground = transparent
                            ? (p >>> 24) >= 128
                            : Math.abs(luma(p) - background) > 60;
                    if (foreground) count++;
                }
            }
            nibble = (nibble << 1) | (count >= 6 ? 1 : 0);
            if (cell % 4 == 3) {
                out.append(Character.forDigit(nibble, 16));
                nibble = 0;
            }
        }
        return out.toString();
    }

    private static int luma(int p) {
        return (((p >> 16) & 255) * 3 + ((p >> 8) & 255) * 6 + (p & 255)) / 10;
    }

    static boolean isBlank(String signature) {
        for (int i = 0; i < signature.length(); i++) {
            if (signature.charAt(i) != '0') return false;
        }
        return true;
    }

    /** Jumlah bit yang berbeda antara dua tanda. */
    static int difference(String a, String b) {
        if (a.length() != b.length()) return Integer.MAX_VALUE;
        int d = 0;
        for (int i = 0; i < a.length(); i++) {
            d += Integer.bitCount(Character.digit(a.charAt(i), 16) ^ Character.digit(b.charAt(i), 16));
        }
        return d;
    }

    // ---------- Pengatur frekuensi kirim ----------

    /** Kirim hanya saat petunjuk berganti atau jarak masuk tahap yang lebih dekat. */
    static final class Throttle {
        private String key;
        private int stage;
        private int meters = -1;

        // Ubah angka di sini kalau ingin gelang bergetar lebih awal atau lebih jarang.
        static int stageOf(int m) {
            if (m < 0) return 0;
            if (m > 400) return 1;
            if (m > 150) return 2;
            if (m > 40) return 3;
            return 4;
        }

        boolean shouldSend(String newKey, int newMeters) {
            int s = stageOf(newMeters);
            boolean jumped = meters >= 0 && newMeters > meters + 200;
            boolean send = !newKey.equals(key) || jumped || s > stage;
            if (send) {
                key = newKey;
                stage = s;
            }
            meters = newMeters;
            return send;
        }

        void reset() {
            key = null;
            stage = 0;
            meters = -1;
        }
    }
}
