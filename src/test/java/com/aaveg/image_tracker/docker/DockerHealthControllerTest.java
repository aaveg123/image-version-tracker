package com.aaveg.image_tracker.docker;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.PingCmd;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DockerHealthControllerTest {
    @Test void connectedReturns200() {
        var client = mock(DockerClient.class);
        when(client.pingCmd()).thenReturn(mock(PingCmd.class));
        var result = new DockerHealthController(client).health();
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertEquals("CONNECTED", result.getBody().get("status"));
    }

    @Test void disconnectedReturns503() {
        var client = mock(DockerClient.class);
        when(client.pingCmd()).thenThrow(new IllegalStateException("socket unavailable"));
        var result = new DockerHealthController(client).health();
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, result.getStatusCode());
        assertEquals("DISCONNECTED", result.getBody().get("status"));
    }
}
