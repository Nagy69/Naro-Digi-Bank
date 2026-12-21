package com.digibank.app.workflow;

/** Outcome of one command run through a verification workflow. */
public class DispatchResult {
    public boolean ok;
    public int httpCode;
    public String status;     // OK, REPLAY, BAD_SIGNATURE, STALE, UNPAID, FORBIDDEN, DENIED_LOCAL..., QUEUED_OFFLINE, OFFLINE
    public String nonce = "-";
    public long totalMs;      // end-to-end: RBAC + signing + network + Room audit write
    public boolean queued;

    public DispatchResult(boolean ok, int httpCode, String status) { this.ok = ok; this.httpCode = httpCode; this.status = status; }
}
