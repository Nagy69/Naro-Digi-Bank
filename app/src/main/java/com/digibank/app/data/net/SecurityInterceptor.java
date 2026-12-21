package com.digibank.app.data.net;

import com.digibank.app.security.SecurityGateway;

import java.io.IOException;

import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/** Custom security interceptor: host allow-list + identifying headers. */
public class SecurityInterceptor implements Interceptor {
    private final String allowedHost;
    public SecurityInterceptor(String baseUrl) { HttpUrl u = HttpUrl.parse(baseUrl); allowedHost = u == null ? "" : u.host(); }

    @Override public Response intercept(Chain chain) throws IOException {
        Request req = chain.request();
        if (!req.url().host().equals(allowedHost)) throw new IOException("blocked: host not allow-listed");
        return chain.proceed(req.newBuilder()
                .header("X-Device-Id", SecurityGateway.get().deviceId())
                .header("X-Client", "digibank-android/1.0").build());
    }
}
