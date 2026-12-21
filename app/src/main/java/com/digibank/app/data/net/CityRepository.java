package com.digibank.app.data.net;

import com.digibank.app.command.SignedCommand;
import com.digibank.app.workflow.DispatchResult;
import com.google.gson.Gson;

import java.io.IOException;

import retrofit2.Response;

/** Data-layer gateway to the CityController REST service. */
public class CityRepository {
    private final RetrofitClient client = RetrofitClient.get();
    private final Gson gson = new Gson();

    public Models.EnrollResponse enroll(String deviceId) throws IOException {
        Response<Models.EnrollResponse> r = client.api().enroll(new Models.EnrollRequest(deviceId)).execute();
        if (!r.isSuccessful() || r.body() == null) throw new IOException("enroll failed: HTTP " + r.code());
        return r.body();
    }

    /** Throws IOException on network failure (caller decides retry / queue). */
    public DispatchResult send(SignedCommand sc, boolean emergency) throws IOException {
        CityApi api = emergency ? client.emergencyApi() : client.api();
        Response<Models.CommandResponse> r = api.send(emergency ? "HIGH" : "NORMAL", sc).execute();
        Models.CommandResponse body = r.body();
        if (body == null && r.errorBody() != null) {
            try { body = gson.fromJson(r.errorBody().string(), Models.CommandResponse.class); } catch (Exception ignored) { }
        }
        String status = body != null && body.status != null ? body.status : "HTTP_" + r.code();
        return new DispatchResult(r.isSuccessful(), r.code(), status);
    }

    public Models.TelemetryResponse telemetry() throws IOException {
        Response<Models.TelemetryResponse> r = client.emergencyApi().telemetry("HIGH").execute();
        if (!r.isSuccessful() || r.body() == null) throw new IOException("telemetry HTTP " + r.code());
        return r.body();
    }
}
