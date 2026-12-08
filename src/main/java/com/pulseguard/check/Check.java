package com.pulseguard.check;

import com.pulseguard.model.CheckResult;

/** One thing worth watching on the server. */
public interface Check {

    /** Stable identifier used in alerts and state tracking, e.g. "disk:/" or "service:nginx". */
    String id();

    CheckResult run() throws Exception;
}
