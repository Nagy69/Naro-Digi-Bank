package com.digibank.app.workflow;

import android.content.Context;
import android.location.Location;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.Tasks;

import java.util.concurrent.TimeUnit;

/** Google Location Services wrapper. Must be called from a background thread (blocks up to ~3 s). */
public class LocationSource {
    private final FusedLocationProviderClient client;
    public LocationSource(Context appCtx) { client = LocationServices.getFusedLocationProviderClient(appCtx); }

    @SuppressWarnings("MissingPermission") // permission requested in MainActivity before any actuation
    public Location current() throws Exception {
        Location l = Tasks.await(client.getLastLocation(), 2, TimeUnit.SECONDS);
        if (l == null) l = Tasks.await(client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null), 3, TimeUnit.SECONDS);
        return l;
    }
}
