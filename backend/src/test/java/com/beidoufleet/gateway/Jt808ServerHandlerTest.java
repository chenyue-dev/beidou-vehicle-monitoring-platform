package com.beidoufleet.gateway;

import com.beidoufleet.protocol.Jt808Codec;
import com.beidoufleet.protocol.Jt808Frame;
import com.beidoufleet.protocol.Jt808LocationDecoder;
import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Jt808ServerHandlerTest {

    private static final String TERMINAL_ID = "013800000001";

    private final Jt808Codec codec = new Jt808Codec();
    private final Jt808LocationDecoder locationDecoder = new Jt808LocationDecoder();
    private PositionIngestService ingestService;
    private EmbeddedChannel channel;

    @BeforeEach
    void setUp() {
        ingestService = mock(PositionIngestService.class);
        channel = new EmbeddedChannel(new Jt808ServerHandler(codec, locationDecoder, ingestService));
    }

    @AfterEach
    void tearDown() {
        channel.finishAndReleaseAll();
    }

    @Test
    void registrationOfBoundTerminalReturnsAuthCode() {
        when(ingestService.isBoundTerminal(TERMINAL_ID)).thenReturn(true);

        channel.writeInbound(new Jt808Frame(0x0100, TERMINAL_ID, 11, new byte[37]));

        Jt808Frame response = readResponse();
        assertThat(response.messageId()).isEqualTo(0x8100);
        assertThat(response.terminalId()).isEqualTo(TERMINAL_ID);
        assertThat(response.serialNumber()).isEqualTo(11);
        assertThat(response.body()[2]).isZero();
        assertThat(authCode(response)).hasSize(16);
        verify(ingestService).isBoundTerminal(TERMINAL_ID);
    }

    @Test
    void registrationOfUnboundTerminalIsRejected() {
        when(ingestService.isBoundTerminal(TERMINAL_ID)).thenReturn(false);

        channel.writeInbound(new Jt808Frame(0x0100, TERMINAL_ID, 12, new byte[37]));

        Jt808Frame response = readResponse();
        assertThat(response.messageId()).isEqualTo(0x8100);
        assertThat(response.body()[2]).isEqualTo((byte) 4);
        assertThat(response.body()).hasSize(3);
    }

    @Test
    void authenticationIsRequiredBeforeLocationIngest() {
        when(ingestService.isBoundTerminal(TERMINAL_ID)).thenReturn(true);

        channel.writeInbound(new Jt808Frame(0x0200, TERMINAL_ID, 13, locationBody()));

        Jt808Frame response = readResponse();
        assertThat(response.messageId()).isEqualTo(0x8001);
        assertThat(response.body()[2]).isEqualTo((byte) 1);
        verify(ingestService, never()).ingest(any(), any());
    }

    @Test
    void authenticatedTerminalCanIngestLocations() {
        when(ingestService.isBoundTerminal(TERMINAL_ID)).thenReturn(true);
        String code = authenticate();
        assertThat(code).hasSize(16);

        channel.writeInbound(new Jt808Frame(0x0200, TERMINAL_ID, 21, locationBody()));

        Jt808Frame response = readResponse();
        assertThat(response.messageId()).isEqualTo(0x8001);
        assertThat(response.body()[2]).isZero();
        verify(ingestService).ingest(any(Jt808Frame.class), any());
    }

    @Test
    void wrongAuthenticationCodeIsRejected() {
        when(ingestService.isBoundTerminal(TERMINAL_ID)).thenReturn(true);
        channel.writeInbound(new Jt808Frame(0x0100, TERMINAL_ID, 30, new byte[37]));
        readResponse();

        channel.writeInbound(new Jt808Frame(
                0x0102,
                TERMINAL_ID,
                31,
                "WRONG-CODE".getBytes(StandardCharsets.UTF_8)
        ));

        Jt808Frame response = readResponse();
        assertThat(response.body()[2]).isEqualTo((byte) 1);
    }

    @Test
    void heartbeatRefreshesTerminalWithoutRequiringAuthentication() {
        channel.writeInbound(new Jt808Frame(0x0002, TERMINAL_ID, 40, new byte[0]));

        Jt808Frame response = readResponse();
        assertThat(response.messageId()).isEqualTo(0x8001);
        assertThat(response.body()[2]).isZero();
        verify(ingestService).heartbeat(TERMINAL_ID);
    }

    @Test
    void terminalGeneralResponseDoesNotTriggerAnotherResponse() {
        channel.writeInbound(new Jt808Frame(0x0001, TERMINAL_ID, 41, new byte[0]));

        ByteBuf response = channel.readOutbound();
        assertThat(response).isNull();
    }

    private String authenticate() {
        channel.writeInbound(new Jt808Frame(0x0100, TERMINAL_ID, 20, new byte[37]));
        Jt808Frame registration = readResponse();
        String code = authCode(registration);
        channel.writeInbound(new Jt808Frame(0x0102, TERMINAL_ID, 21, code.getBytes(StandardCharsets.UTF_8)));
        Jt808Frame auth = readResponse();
        assertThat(auth.body()[2]).isZero();
        return code;
    }

    private String authCode(Jt808Frame response) {
        return new String(response.body(), 3, response.body().length - 3, StandardCharsets.UTF_8);
    }

    private Jt808Frame readResponse() {
        ByteBuf buffer = channel.readOutbound();
        assertThat(buffer).isNotNull();
        byte[] bytes = new byte[buffer.readableBytes()];
        buffer.readBytes(bytes);
        buffer.release();
        return codec.decode(bytes);
    }

    private byte[] locationBody() {
        ByteBuffer buffer = ByteBuffer.allocate(28);
        buffer.putInt(0x00000002);
        buffer.putInt(0x00000003);
        buffer.putInt((int) Math.round(30.9132 * 1_000_000));
        buffer.putInt((int) Math.round(121.8865 * 1_000_000));
        buffer.putShort((short) 12);
        buffer.putShort((short) 478);
        buffer.putShort((short) 180);
        buffer.put(new byte[] {0x26, 0x11, 0x01, 0x12, 0x34, 0x56});
        return buffer.array();
    }
}
