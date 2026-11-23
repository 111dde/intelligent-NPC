package com.example.ollamanpc.ai.model;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.concurrent.CompletionException;

public enum ErrorKind {
    UNREACHABLE,
    AUTH,
    MISSING_KEY,
    CLOUD_DISABLED,
    HTTP,
    BAD_RESPONSE,
    UNKNOWN;

    public static ErrorKind fromStatus(int status) {
        if (status == 401 || status == 403) {
            return AUTH;
        }
        return HTTP;
    }

    public static ErrorKind fromThrowable(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof ConnectException
                    || current instanceof UnknownHostException
                    || current instanceof HttpConnectTimeoutException
                    || current instanceof HttpTimeoutException) {
                return UNREACHABLE;
            }
            if (current instanceof CompletionException && current.getCause() != null) {
                current = current.getCause();
                continue;
            }
            current = current.getCause();
        }
        return UNKNOWN;
    }
}
