package com.lgu.attendancesystem;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import androidx.core.app.ActivityCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GpsLocationHelper {

    private static final String TAG = "GpsLocationHelper";

    public interface LocationCallback {
        void onLocationCaptured(String formattedLocation);
    }

    private static final ExecutorService bgExecutor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    private static final long STALE_TIME_MS = 2 * 60 * 1000; // 2 minutes max age
    private static final float POOR_ACCURACY_METERS = 100.0f; // 100 meters max acceptable inaccuracy
    private static final long SINGLE_UPDATE_TIMEOUT_MS = 3500; // 3.5s timeout for fresh fix

    public static String cleanLocationString(String rawLocation) {
        if (rawLocation == null || rawLocation.trim().isEmpty()) {
            return "N/A";
        }
        String clean = rawLocation.replaceAll("\\s*\\([\\d.\\-°\\s]+[NSns],\\s*[\\d.\\-°\\s]+[EWew]\\)", "").trim();
        clean = clean.replaceAll("\\s*\\([\\d.\\-\\s]+,\\s*[\\d.\\-\\s]+\\)", "").trim();
        if (clean.isEmpty()) {
            return "N/A";
        }
        return clean;
    }

    public static boolean isBetterLocation(Location location, Location currentBest) {
        if (location == null) return false;
        if (currentBest == null) return true;

        long timeDelta = location.getTime() - currentBest.getTime();
        boolean isSignificantlyNewer = timeDelta > STALE_TIME_MS;
        boolean isSignificantlyOlder = timeDelta < -STALE_TIME_MS;
        boolean isNewer = timeDelta > 0;

        if (isSignificantlyNewer) {
            return true;
        } else if (isSignificantlyOlder) {
            return false;
        }

        float newAcc = location.hasAccuracy() ? location.getAccuracy() : 500f;
        float oldAcc = currentBest.hasAccuracy() ? currentBest.getAccuracy() : 500f;
        int accuracyDelta = (int) (newAcc - oldAcc);

        boolean isMoreAccurate = accuracyDelta < 0;
        boolean isSameAccuracy = accuracyDelta == 0;

        if (isMoreAccurate) return true;
        if (isNewer && isSameAccuracy) return true;

        return false;
    }

    public static Location getBestLastKnownLocation(Context context) {
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return null;
        }

        LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) return null;

        Location gpsLoc = null;
        Location netLoc = null;
        try { gpsLoc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER); } catch (Exception ignored) {}
        try { netLoc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER); } catch (Exception ignored) {}

        Location best = null;
        if (isBetterLocation(gpsLoc, null)) best = gpsLoc;
        if (isBetterLocation(netLoc, best)) best = netLoc;

        return best;
    }

    public static void captureFormattedLocationAsync(Context context, String assignedBarangay, LocationCallback callback) {
        final String cleanBarangay = (assignedBarangay != null && !assignedBarangay.trim().isEmpty()) ? assignedBarangay.trim() : "Valencia City";

        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            mainHandler.post(() -> callback.onLocationCaptured("📍 " + formatCityBarangay(cleanBarangay) + " (GPS fix unavailable)"));
            return;
        }

        requestFreshLocationFix(context, cleanBarangay, callback);
    }

    @SuppressWarnings("MissingPermission")
    private static void requestFreshLocationFix(Context context, String cleanBarangay, LocationCallback callback) {
        LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            processLocationResult(context, getBestLastKnownLocation(context), cleanBarangay, callback);
            return;
        }

        final Location cachedLocation = getBestLastKnownLocation(context);
        final Location[] bestFresh = new Location[]{cachedLocation};
        final boolean[] hasResponded = new boolean[]{false};

        LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(Location location) {
                if (location != null) {
                    Log.d(TAG, "Fresh fix received: provider=" + location.getProvider() +
                            ", lat=" + location.getLatitude() + ", lon=" + location.getLongitude() +
                            ", accuracy=" + (location.hasAccuracy() ? location.getAccuracy() + "m" : "unknown"));

                    if (isBetterLocation(location, bestFresh[0])) {
                        bestFresh[0] = location;
                    }

                    if (location.hasAccuracy() && location.getAccuracy() <= 50.0f && !hasResponded[0]) {
                        hasResponded[0] = true;
                        try { lm.removeUpdates(this); } catch (Exception ignored) {}
                        processLocationResult(context, bestFresh[0], cleanBarangay, callback);
                    }
                }
            }
            @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
            @Override public void onProviderEnabled(String provider) {}
            @Override public void onProviderDisabled(String provider) {}
        };

        boolean requestedGps = false;
        boolean requestedNet = false;
        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0, listener, Looper.getMainLooper());
                requestedGps = true;
            }
        } catch (Exception ignored) {}

        try {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 0, 0, listener, Looper.getMainLooper());
                requestedNet = true;
            }
        } catch (Exception ignored) {}

        if (!requestedGps && !requestedNet) {
            processLocationResult(context, cachedLocation, cleanBarangay, callback);
            return;
        }

        mainHandler.postDelayed(() -> {
            if (!hasResponded[0]) {
                hasResponded[0] = true;
                try { lm.removeUpdates(listener); } catch (Exception ignored) {}
                processLocationResult(context, bestFresh[0], cleanBarangay, callback);
            }
        }, SINGLE_UPDATE_TIMEOUT_MS);
    }

    private static void processLocationResult(Context context, Location location, String assignedBarangay, LocationCallback callback) {
        bgExecutor.execute(() -> {
            long now = System.currentTimeMillis();
            boolean isNull = (location == null);
            boolean isStale = !isNull && (now - location.getTime() > STALE_TIME_MS);
            boolean isPoorAccuracy = !isNull && location.hasAccuracy() && (location.getAccuracy() > POOR_ACCURACY_METERS);
            boolean isMockLocation = !isNull && isMockOrEmulatorLocation(location);

            Log.d(TAG, "Processing Location Result: isNull=" + isNull + ", isStale=" + isStale +
                    ", isPoorAccuracy=" + isPoorAccuracy + ", isMock=" + isMockLocation +
                    (!isNull ? " (lat=" + location.getLatitude() + ", lon=" + location.getLongitude() + ", acc=" + location.getAccuracy() + "m)" : ""));

            String result;
            if (isNull || isStale || isMockLocation) {
                result = "📍 " + formatCityBarangay(assignedBarangay) + " (GPS fix unavailable)";
            } else if (isPoorAccuracy) {
                result = "📍 " + formatCityBarangay(assignedBarangay) + " (Signal weak)";
            } else {
                String geocodedAddress = null;
                try {
                    Geocoder geocoder = new Geocoder(context, Locale.getDefault());
                    List<Address> addresses = geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1);
                    if (addresses != null && !addresses.isEmpty()) {
                        Address addr = addresses.get(0);
                        geocodedAddress = buildCleanAddress(addr, assignedBarangay);
                    }
                } catch (Exception e) {
                    Log.w(TAG, "Geocoder lookup failed: " + e.getMessage());
                }

                if (geocodedAddress != null && !geocodedAddress.isEmpty()) {
                    result = "📍 " + geocodedAddress;
                } else {
                    result = "📍 Near " + formatCityBarangay(assignedBarangay);
                }
            }

            final String finalResult = result;
            mainHandler.post(() -> callback.onLocationCaptured(finalResult));
        });
    }

    private static boolean isMockOrEmulatorLocation(Location loc) {
        if (loc == null) return false;
        if (loc.isFromMockProvider()) return true;

        double lat = loc.getLatitude();
        double lon = loc.getLongitude();
        return (lat >= 37.38 && lat <= 37.45) && (lon >= -122.15 && lon <= -122.04);
    }

    private static String formatCityBarangay(String barangay) {
        if (barangay == null || barangay.trim().isEmpty()) {
            return "Valencia City";
        }
        String trimmed = barangay.trim();
        if (trimmed.toLowerCase().contains("valencia")) {
            return trimmed;
        }
        return trimmed + ", Valencia City";
    }

    public static String buildCleanAddress(Address addr, String defaultBarangay) {
        if (addr == null) return formatCityBarangay(defaultBarangay);

        String thoroughfare = addr.getThoroughfare();
        String subLocality = addr.getSubLocality();
        String locality = addr.getLocality();
        String subAdminArea = addr.getSubAdminArea();

        if (thoroughfare != null && (thoroughfare.contains("Amphitheatre") || thoroughfare.contains("Google"))) {
            thoroughfare = null;
        }
        if (locality != null && locality.contains("Mountain View")) {
            locality = null;
        }

        List<String> parts = new ArrayList<>();

        if (thoroughfare != null && !thoroughfare.trim().isEmpty() && !thoroughfare.equalsIgnoreCase("null")) {
            parts.add(thoroughfare.trim());
        }

        String barangayPart = null;
        if (subLocality != null && !subLocality.trim().isEmpty() && !subLocality.equalsIgnoreCase("null")) {
            barangayPart = subLocality.trim();
        } else if (defaultBarangay != null && !defaultBarangay.trim().isEmpty()) {
            barangayPart = defaultBarangay.trim();
        }

        if (barangayPart != null && !barangayPart.equalsIgnoreCase("null")) {
            boolean present = false;
            for (String p : parts) {
                if (p.toLowerCase().contains(barangayPart.toLowerCase())) {
                    present = true;
                    break;
                }
            }
            if (!present) parts.add(barangayPart);
        }

        String cityPart;
        if (locality != null && !locality.trim().isEmpty() && !locality.equalsIgnoreCase("null")) {
            cityPart = locality.trim();
            if (!cityPart.toLowerCase().contains("valencia") && (subAdminArea == null || subAdminArea.toLowerCase().contains("bukidnon"))) {
                cityPart = cityPart + ", Valencia City";
            }
        } else {
            cityPart = "Valencia City";
        }

        boolean cityPresent = false;
        for (String p : parts) {
            if (p.toLowerCase().contains(cityPart.toLowerCase())) {
                cityPresent = true;
                break;
            }
        }
        if (!cityPresent) parts.add(cityPart);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(parts.get(i));
        }

        return sb.toString();
    }
}
