package com.digibank.app.data.net;

import com.digibank.app.Config;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.util.concurrent.TimeUnit;

import okhttp3.CertificatePinner;
import okhttp3.Dispatcher;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * SINGLETON: the only place an HTTP client is built. Two clients share one connection pool:
 *  - api()          : normal resident traffic
 *  - emergencyApi() : shorter timeouts, used with X-Priority: HIGH
 */
public final class RetrofitClient {
    private static volatile RetrofitClient I;
    public static RetrofitClient get() {
        if (I == null) { synchronized (RetrofitClient.class) { if (I == null) I = new RetrofitClient(); } }
        return I;
    }

    private final CityApi api, emergencyApi;

    private RetrofitClient() {
        Dispatcher d = new Dispatcher();
        d.setMaxRequests(128); d.setMaxRequestsPerHost(64);
        OkHttpClient.Builder b = new OkHttpClient.Builder()
                .dispatcher(d)
                .connectTimeout(2000, TimeUnit.MILLISECONDS)
                .readTimeout(3000, TimeUnit.MILLISECONDS)
                .writeTimeout(3000, TimeUnit.MILLISECONDS)
                .addInterceptor(new SecurityInterceptor(Config.BASE_URL))
                .addInterceptor(new NetworkSimulator());
        if (Config.BASE_URL.startsWith("https://")) {
            b.certificatePinner(new CertificatePinner.Builder().add(Config.PIN_HOST, Config.PIN_SHA256).build());
        }
        OkHttpClient normal = b.build();
        OkHttpClient emergency = normal.newBuilder()
                .connectTimeout(1000, TimeUnit.MILLISECONDS).readTimeout(1500, TimeUnit.MILLISECONDS).build();
        Gson gson = new GsonBuilder().disableHtmlEscaping().create();
        api = build(normal, gson);
        emergencyApi = build(emergency, gson);
    }

    private static CityApi build(OkHttpClient c, Gson g) {
        return new Retrofit.Builder().baseUrl(Config.BASE_URL).client(c)
                .addConverterFactory(GsonConverterFactory.create(g)).build().create(CityApi.class);
    }

    public CityApi api() { return api; }
    public CityApi emergencyApi() { return emergencyApi; }
}
