package com.tuannaziq.quran;

/** Astronomical prayer time calculation, used outside Sri Lanka. No Android code, so it can be tested on its own. */
final class Calc {
    private Calc() {}

    /** One official or common method: angles, or minutes after Maghrib for Isha, plus the authority's adjustments. */
    static final class Method {
        final String name; final double fajr, isha; final int ishaMin; final int[] adj;
        Method(String name, double fajr, double isha, int ishaMin, int... adj) {
            this.name = name; this.fajr = fajr; this.isha = isha; this.ishaMin = ishaMin;
            this.adj = adj.length == 6 ? adj : new int[] {0, 0, 1, 0, 0, 0};
        }
    }

    static Method method(String country, boolean ramadan) {
        switch (country == null ? "" : country) {
            case "SA": return new Method("Umm al-Qura, Makkah", 18.5, 0, ramadan ? 120 : 90, 0, 0, 0, 0, 0, 0);
            case "AE": return new Method("Dubai", 18.2, 18.2, 0, 0, -3, 3, 3, 3, 0);
            case "QA": return new Method("Qatar", 18, 0, 90, 0, 0, 0, 0, 0, 0);
            case "KW": return new Method("Kuwait", 18, 17.5, 0, 0, 0, 0, 0, 0, 0);
            case "EG": case "LY": case "SD": case "SY": case "LB": return new Method("Egyptian General Authority", 19.5, 17.5, 0);
            case "PK": case "IN": case "BD": case "AF": case "NP": return new Method("University of Islamic Sciences, Karachi", 18, 18, 0);
            case "SG": case "MY": case "ID": case "BN": return new Method("Singapore, Malaysia, Indonesia", 20, 18, 0);
            case "US": case "CA": return new Method("ISNA, North America", 15, 15, 0);
            case "TR": return new Method("Diyanet, Turkey", 18, 17, 0, 0, -7, 5, 4, 7, 0);
            default: return new Method("Muslim World League", 18, 17, 0);
        }
    }

    private static double sin(double d) { return Math.sin(Math.toRadians(d)); }
    private static double cos(double d) { return Math.cos(Math.toRadians(d)); }
    private static double fix(double a, double m) { a = a % m; return a < 0 ? a + m : a; }

    private static double[] sun(double jd) {
        double d = jd - 2451545.0;
        double g = fix(357.529 + 0.98560028 * d, 360), q = fix(280.459 + 0.98564736 * d, 360);
        double l = fix(q + 1.915 * sin(g) + 0.020 * sin(2 * g), 360), e = 23.439 - 0.00000036 * d;
        double ra = Math.toDegrees(Math.atan2(cos(e) * sin(l), cos(l))) / 15;
        double eqt = q / 15 - fix(ra, 24);
        if (eqt > 12) eqt -= 24; else if (eqt < -12) eqt += 24;
        return new double[] {Math.toDegrees(Math.asin(sin(e) * sin(l))), eqt};
    }

    static double julian(int y, int m, int d) {
        if (m <= 2) { y--; m += 12; }
        double a = Math.floor(y / 100.0), b = 2 - a + Math.floor(a / 4);
        return Math.floor(365.25 * (y + 4716)) + Math.floor(30.6001 * (m + 1)) + d + b - 1524.5;
    }

    private static double noon(double jd, double t) { return fix(12 - sun(jd + t / 24)[1], 24); }

    /** Local solar time when the sun is `angle` degrees below the horizon. NaN if it never is. */
    private static double at(double jd, double lat, double angle, double t, boolean before) {
        double decl = sun(jd + t / 24)[0];
        double x = (-sin(angle) - sin(decl) * sin(lat)) / (cos(decl) * cos(lat));
        if (x < -1 || x > 1) return Double.NaN;
        double h = Math.toDegrees(Math.acos(x)) / 15;
        return noon(jd, t) + (before ? -h : h);
    }

    /** Minutes after local midnight: Fajr, sunrise, Dhuhr, Asr, Maghrib, Isha. Null where the sun doesn't rise or set. */
    static int[] times(int y, int mo, int d, double lat, double lng, double tzHours, Method m, boolean hanafi) {
        double jd = julian(y, mo, d) - lng / (15 * 24);
        double[] t = {5, 6, 12, 13, 18, 18};
        for (int k = 0; k < 3; k++) {
            double decl = sun(jd + t[3] / 24)[0];
            double asrAlt = Math.toDegrees(Math.atan(1 / ((hanafi ? 2 : 1) + Math.tan(Math.toRadians(Math.abs(lat - decl))))));
            double[] n = {
                at(jd, lat, m.fajr, ok(t[0], 5), true), at(jd, lat, 0.833, t[1], true), noon(jd, t[2]),
                at(jd, lat, -asrAlt, t[3], false), at(jd, lat, 0.833, t[4], false),
                m.ishaMin > 0 ? 0 : at(jd, lat, m.isha, ok(t[5], 18), false)};
            if (Double.isNaN(n[1]) || Double.isNaN(n[4]) || Double.isNaN(n[3])) return null;
            t = n;
        }
        double night = 24 - t[4] + t[1];
        double part = Math.abs(lat) > 48 ? 1 / 7.0 : 0.5;
        if (Double.isNaN(t[0]) || t[1] - t[0] > night * part) t[0] = t[1] - night * part;
        if (m.ishaMin > 0) t[5] = t[4] + m.ishaMin / 60.0;
        else if (Double.isNaN(t[5]) || t[5] - t[4] > night * part) t[5] = t[4] + night * part;
        int[] r = new int[6];
        for (int k = 0; k < 6; k++) r[k] = (int) Math.round((t[k] + tzHours - lng / 15) * 60) + m.adj[k];
        return r;
    }
    private static double ok(double v, double d) { return Double.isNaN(v) ? d : v; }

    /** Direction of the Kaaba in degrees from true north. */
    static double qibla(double lat, double lng) {
        double dl = 39.8261818 - lng, k = 21.4225241;
        return fix(Math.toDegrees(Math.atan2(sin(dl), cos(lat) * Math.tan(Math.toRadians(k)) - sin(lat) * cos(dl))), 360);
    }
    static double kmToMakkah(double lat, double lng) {
        double k = 21.4225241, dLat = k - lat, dLng = 39.8261818 - lng;
        double a = Math.pow(sin(dLat / 2), 2) + cos(lat) * cos(k) * Math.pow(sin(dLng / 2), 2);
        return 2 * 6371 * Math.asin(Math.sqrt(a));
    }
}
