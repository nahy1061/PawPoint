package com.example.pawpoint.data.remote;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Creates the Retrofit client once. Overpass can be slow, so the timeouts are longer. */
public final class OverpassClient {

    private static final String BASE_URL = "https://overpass-api.de/";
    private static OverpassApi api;

    private OverpassClient() {
    }

    public static synchronized OverpassApi api() {
        if (api == null) {
            OkHttpClient client = new OkHttpClient.Builder()
                    .connectTimeout(20, TimeUnit.SECONDS)
                    .readTimeout(45, TimeUnit.SECONDS)
                    .writeTimeout(20, TimeUnit.SECONDS)
                    .build();
            Retrofit retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(client)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build();
            api = retrofit.create(OverpassApi.class);
        }
        return api;
    }
}
