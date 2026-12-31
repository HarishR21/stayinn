package com.stayinn.jobs;

/** Per-run counters. The worker counts records handled, not financial effects. */
public final class Work {
    int processed, skipped, failed;
    public void processed() { processed++; }
    public void skipped() { skipped++; }
    public void failed() { failed++; }
    public void processed(int count) { processed+=count; }
}
