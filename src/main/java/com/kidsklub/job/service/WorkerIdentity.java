package com.kidsklub.job.service;

import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.UnknownHostException;
import org.springframework.stereotype.Component;

@Component
public class WorkerIdentity {

    private final String host;

    public WorkerIdentity() {
        String hostname = "unknown";
        try {
            hostname = InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException ignored) {
            // use fallback
        }
        this.host = hostname;
    }

    public String currentOwner() {
        long pid = ManagementFactory.getRuntimeMXBean().getPid();
        return host + ":" + pid + ":" + Thread.currentThread().threadId();
    }
}