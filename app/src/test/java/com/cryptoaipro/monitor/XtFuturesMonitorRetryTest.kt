package com.cryptoaipro.monitor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class XtFuturesMonitorRetryTest {
    @Test fun retriesTransientTransportFailures() {
        assertTrue(XtFuturesMonitor.isRetryableTransportError(ConnectException("refused")))
        assertTrue(XtFuturesMonitor.isRetryableTransportError(SocketTimeoutException("timeout")))
        assertTrue(XtFuturesMonitor.isRetryableTransportError(UnknownHostException("dns")))
        assertTrue(XtFuturesMonitor.isRetryableTransportError(NoRouteToHostException("route")))
    }

    @Test fun doesNotRetryPolicyOrHttpErrors() {
        assertFalse(XtFuturesMonitor.isRetryableTransportError(IllegalStateException("HTTP 403")))
        assertFalse(XtFuturesMonitor.isRetryableTransportError(IllegalArgumentException("bad symbol")))
    }
}
