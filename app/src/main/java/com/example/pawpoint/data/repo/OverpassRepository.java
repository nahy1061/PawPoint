package com.example.pawpoint.data.repo;

import android.content.Context;

import androidx.annotation.NonNull;

import com.example.pawpoint.R;
import com.example.pawpoint.data.DBHelper;
import com.example.pawpoint.data.Place;
import com.example.pawpoint.data.remote.OverpassClient;
import com.example.pawpoint.data.remote.OverpassMapper;
import com.example.pawpoint.data.remote.OverpassResponse;
import com.example.pawpoint.util.LocationHelper;
import com.example.pawpoint.util.OverpassQuery;
import com.example.pawpoint.util.PlaceArea;

import java.util.List;

import retrofit2.Call;
import retrofit2.Response;

/**
 * Stage 3-5: asks Overpass for vets, shelters and pet shops around a search point
 * (the phone location or a city centre) and inside the chosen 5-15 km radius.
 * Results are converted to Place rows and cached in SQLite for offline use.
 */
public final class OverpassRepository {

    public interface Callback {
        void onSuccess(int fetchedCount);

        void onError(String message);
    }

    private OverpassRepository() {
    }

    public static void fetchAndCache(Context context, double lat, double lng, int radiusKm,
                                     String cityLabel, String fallbackAddress, Callback cb) {
        final Context app = context.getApplicationContext();
        final String safeCity = cityLabel == null ? "" : cityLabel.trim();
        if (!LocationHelper.isValidFix(lat, lng)) {
            cb.onError(app.getString(R.string.error_places_location));
            return;
        }
        if (safeCity.isEmpty()) {
            cb.onError(app.getString(R.string.error_places_city));
            return;
        }

        final int safeRadius = PlaceArea.clampRadiusKm(radiusKm);
        String query = OverpassQuery.buildAround(lat, lng, safeRadius);

        OverpassClient.api().search(OverpassQuery.USER_AGENT, query)
                .enqueue(new retrofit2.Callback<OverpassResponse>() {
                    @Override
                    public void onResponse(@NonNull Call<OverpassResponse> call,
                                           @NonNull Response<OverpassResponse> response) {
                        if (!response.isSuccessful()) {
                            int code = response.code();
                            if (code == 429 || code == 502 || code == 503 || code == 504) {
                                cb.onError(app.getString(R.string.error_places_busy));
                            } else {
                                cb.onError(app.getString(R.string.error_places_server));
                            }
                            return;
                        }
                        OverpassResponse body = response.body();
                        if (body == null) {
                            cb.onError(app.getString(R.string.error_places_server));
                            return;
                        }
                        try {
                            List<Place> places = OverpassMapper.map(body, safeCity, fallbackAddress);
                            DBHelper.getInstance(app).cacheOsmPlaces(safeCity, places);
                            cb.onSuccess(places.size());
                        } catch (RuntimeException e) {
                            // Bad JSON shape or a database problem: show an error, keep cached rows.
                            cb.onError(app.getString(R.string.error_places_server));
                        }
                    }

                    @Override
                    public void onFailure(@NonNull Call<OverpassResponse> call,
                                          @NonNull Throwable t) {
                        cb.onError(app.getString(R.string.error_places_network));
                    }
                });
    }
}
