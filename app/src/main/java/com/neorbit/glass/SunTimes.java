package com.neorbit.glass;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Sunrise and sunset from latitude and longitude, no network and no location permission.
 * The classic "Almanac for Computers" algorithm (the NOAA one), accurate to a couple of minutes.
 */
public final class SunTimes {

    private SunTimes() {}

    /** {sunriseMillis, sunsetMillis} for the local day of dayMs, or -1 for an event that does not happen (polar day or night). */
    public static long[] compute(double lat, double lon, long dayMs, TimeZone tz) {
        Calendar local = Calendar.getInstance(tz);
        local.setTimeInMillis(dayMs);
        int n = local.get(Calendar.DAY_OF_YEAR);
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
        long utcMidnight = utc.getTimeInMillis();
        Calendar noon = (Calendar) local.clone();
        noon.set(Calendar.HOUR_OF_DAY, 12);
        noon.set(Calendar.MINUTE, 0);
        noon.set(Calendar.SECOND, 0);
        return new long[]{event(lat, lon, n, true, utcMidnight, noon.getTimeInMillis()),
                event(lat, lon, n, false, utcMidnight, noon.getTimeInMillis())};
    }

    private static long event(double lat, double lon, int n, boolean rising, long utcMidnight, long localNoon) {
        double lngHour = lon / 15.0;
        double t = n + ((rising ? 6 : 18) - lngHour) / 24.0;
        double m = 0.9856 * t - 3.289;
        double l = mod(m + 1.916 * Math.sin(rad(m)) + 0.020 * Math.sin(rad(2 * m)) + 282.634, 360);
        double ra = mod(deg(Math.atan(0.91764 * Math.tan(rad(l)))), 360);
        ra += Math.floor(l / 90) * 90 - Math.floor(ra / 90) * 90;
        ra /= 15;
        double sinDec = 0.39782 * Math.sin(rad(l));
        double cosDec = Math.cos(Math.asin(sinDec));
        double cosH = (Math.cos(rad(90.833)) - sinDec * Math.sin(rad(lat))) / (cosDec * Math.cos(rad(lat)));
        if (cosH > 1 || cosH < -1) return -1;
        double h = (rising ? 360 - deg(Math.acos(cosH)) : deg(Math.acos(cosH))) / 15;
        double ut = mod(h + ra - 0.06571 * t - 6.622 - lngHour, 24);
        long best = utcMidnight + Math.round(ut * 3600000.0);
        // the UT hour can land on the neighbouring UTC day, keep the candidate closest to local noon
        for (int k = -1; k <= 1; k += 2) {
            long c = utcMidnight + Math.round(ut * 3600000.0) + k * 86400000L;
            if (Math.abs(c - localNoon) < Math.abs(best - localNoon)) best = c;
        }
        return best;
    }

    private static double rad(double d) { return d * Math.PI / 180; }
    private static double deg(double r) { return r * 180 / Math.PI; }
    private static double mod(double a, double b) { double r = a % b; return r < 0 ? r + b : r; }
}
