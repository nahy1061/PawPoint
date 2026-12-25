package com.example.pawpoint.data.remote;

import retrofit2.Call;
import retrofit2.http.Field;
import retrofit2.http.FormUrlEncoded;
import retrofit2.http.Header;
import retrofit2.http.POST;

/**
 * Retrofit turns this Java interface into HTTP calls to the Overpass API.
 * The query is sent as a form field named "data", just like in the Postman collection.
 */
public interface OverpassApi {

    @FormUrlEncoded
    @POST("api/interpreter")
    Call<OverpassResponse> search(
            @Header("User-Agent") String userAgent,
            @Field("data") String query
    );
}
