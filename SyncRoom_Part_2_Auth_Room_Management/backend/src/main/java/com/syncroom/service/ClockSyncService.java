package com.syncroom.service;

import com.syncroom.dto.playback.ClockSyncPingRequest;
import com.syncroom.dto.playback.ClockSyncPongResponse;
import org.springframework.stereotype.Service;

@Service
public class ClockSyncService {

    public ClockSyncPongResponse processPing(ClockSyncPingRequest request) {
        long receiveTime = System.currentTimeMillis();
        long sendTime = System.currentTimeMillis();
        return new ClockSyncPongResponse(request.clientSendTimeMs(), receiveTime, sendTime);
    }
}
