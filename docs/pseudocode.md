# Pseudocode (Task 1.A)

## Template Method - mobile verification workflow
```
FUNCTION run(command):                       // final: subclasses cannot reorder
    start timer
    TRY
        validate(command.target, command.payload)          // allow-list regex
        authenticateUser(command)                          // abstract: RBAC (+ fresh biometric for emergency)
        verifyGeolocation(command)                         // distance(device, target) <= radius, else DENY
        signed = signCommand(command)                      // nonce=UUID, ts=now, sig=HMAC-SHA256(Keystore, canonical)
        result = dispatchAndLog(command, signed)           // send; retry with FRESH nonce; queue offline if resident
    CATCH SecurityException -> result = DENIED_LOCAL
    audit.append(user, type, target, nonce, result.status, elapsed)   // hash-chained row in Room
    telemetry.record(elapsed, result.status)                          // LiveData -> UI
    IF result.status IN {REPLAY, BAD_SIGNATURE, STALE} THEN telemetry.intrusion(result.status)
    RETURN result
```

## CityController (server) verification
```
ON POST /command (cmd, header X-Priority):
    IF priority != HIGH: acquire permit from scarce normal lane, else 503 BUSY
    key = deviceKeys[cmd.deviceId]            ELSE 401 UNKNOWN_DEVICE
    IF NOT constantTimeEquals(HMAC(key, canonical(cmd)), cmd.signature)  -> 401 BAD_SIGNATURE
    IF |now - cmd.timestamp| > 30 s                                       -> 401 STALE
    IF nonceStore.putIfAbsent(cmd.nonce) already present                  -> 409 REPLAY
    IF cmd.type NOT IN RBAC[cmd.role]                                     -> 403 FORBIDDEN
    IF type == UNLOCK_CHARGER AND paid[user] < tariff                     -> 402 UNPAID
    perform actuation; RETURN 200 OK
```

## Adapter (zero-trust payment)
```
FUNCTION charge(currencyCode, amount):
    provider = providers[currencyCode]; IF none OR NOT provider.authorize(amount) -> declined
    RETURN Receipt(amountInTRY = amount * provider.rateToTry, ref)    // data only: no actuator reference
// UNLOCK is a SEPARATE signed command; server checks its own payment ledger.
```

## Offline queue
```
ON dispatch failure (resident): store intent (type,target,payload,user) in Room.queued
ON network available OR sign-in: FOR each queued intent: run(command) again (re-check RBAC + geofence, NEW nonce/timestamp)
```
