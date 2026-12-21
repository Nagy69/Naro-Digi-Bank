package com.digibank.app.data.net;

import com.digibank.app.command.SignedCommand;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.POST;

public interface CityApi {
    @POST("enroll") Call<Models.EnrollResponse> enroll(@Body Models.EnrollRequest body);
    /** X-Priority: HIGH is honoured by the server even when the public API is congested. */
    @POST("command") Call<Models.CommandResponse> send(@Header("X-Priority") String priority, @Body SignedCommand body);
    @GET("telemetry") Call<Models.TelemetryResponse> telemetry(@Header("X-Priority") String priority);
}
