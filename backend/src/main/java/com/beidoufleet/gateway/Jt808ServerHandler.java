package com.beidoufleet.gateway;

import com.beidoufleet.protocol.Jt808Codec;
import com.beidoufleet.protocol.Jt808Frame;
import com.beidoufleet.protocol.Jt808LocationDecoder;
import com.beidoufleet.protocol.Jt808ProtocolException;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.timeout.IdleState;
import io.netty.handler.timeout.IdleStateEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public class Jt808ServerHandler extends SimpleChannelInboundHandler<Jt808Frame> {

    private static final Logger log = LoggerFactory.getLogger(Jt808ServerHandler.class);
    private static final int TERMINAL_GENERAL_RESPONSE = 0x0001;
    private static final int TERMINAL_HEARTBEAT = 0x0002;
    private static final int TERMINAL_REGISTRATION = 0x0100;
    private static final int TERMINAL_AUTHENTICATION = 0x0102;
    private static final int LOCATION_REPORT = 0x0200;
    private static final int PLATFORM_GENERAL_RESPONSE = 0x8001;
    private static final int REGISTRATION_RESPONSE = 0x8100;
    private static final int REGISTRATION_BODY_MIN_LENGTH = 37;

    private final Jt808Codec codec;
    private final Jt808LocationDecoder locationDecoder;
    private final PositionIngestService ingestService;
    private String issuedAuthCode;
    private boolean authenticated;

    public Jt808ServerHandler(
            Jt808Codec codec,
            Jt808LocationDecoder locationDecoder,
            PositionIngestService ingestService
    ) {
        this.codec = codec;
        this.locationDecoder = locationDecoder;
        this.ingestService = ingestService;
    }

    @Override
    public void channelActive(ChannelHandlerContext context) {
        log.info("JT/T 808 terminal connected: {}", context.channel().remoteAddress());
    }

    @Override
    protected void channelRead0(ChannelHandlerContext context, Jt808Frame frame) {
        try {
            switch (frame.messageId()) {
                case TERMINAL_GENERAL_RESPONSE, PLATFORM_GENERAL_RESPONSE ->
                        log.debug("JT/T 808 general response from {}", frame.terminalId());
                case TERMINAL_HEARTBEAT -> {
                    ingestService.heartbeat(frame.terminalId());
                    sendGeneralResponse(context, frame, 0);
                }
                case TERMINAL_REGISTRATION -> handleRegistration(context, frame);
                case TERMINAL_AUTHENTICATION -> handleAuthentication(context, frame);
                case LOCATION_REPORT -> handleLocation(context, frame);
                default -> sendGeneralResponse(context, frame, 0);
            }
        } catch (Jt808ProtocolException exception) {
            log.warn("Invalid JT/T 808 message from {}: {}", frame.terminalId(), exception.getMessage());
            sendGeneralResponse(context, frame, 1);
        } catch (RuntimeException exception) {
            log.error("Failed to process JT/T 808 message from {}", frame.terminalId(), exception);
            sendGeneralResponse(context, frame, 2);
        }
    }

    private void handleRegistration(ChannelHandlerContext context, Jt808Frame frame) {
        if (frame.body().length < REGISTRATION_BODY_MIN_LENGTH) {
            log.warn("JT/T 808 registration body too short from {}", frame.terminalId());
            sendRegistrationResponse(context, frame, 2, null);
            return;
        }
        if (!ingestService.isBoundTerminal(frame.terminalId())) {
            log.warn("JT/T 808 terminal is not bound to a vehicle: {}", frame.terminalId());
            sendRegistrationResponse(context, frame, 4, null);
            return;
        }
        issuedAuthCode = UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        authenticated = false;
        sendRegistrationResponse(context, frame, 0, issuedAuthCode);
        log.info("JT/T 808 terminal registered: {}", frame.terminalId());
    }

    private void handleAuthentication(ChannelHandlerContext context, Jt808Frame frame) {
        String presentedCode = new String(frame.body(), StandardCharsets.UTF_8);
        boolean success = issuedAuthCode != null && issuedAuthCode.equals(presentedCode);
        authenticated = success;
        if (success) {
            log.info("JT/T 808 terminal authenticated: {}", frame.terminalId());
        } else {
            log.warn("JT/T 808 authentication failed: {}", frame.terminalId());
        }
        sendGeneralResponse(context, frame, success ? 0 : 1);
    }

    private void handleLocation(ChannelHandlerContext context, Jt808Frame frame) {
        if (!authenticated) {
            log.warn("Rejected unauthenticated JT/T 808 location report from {}", frame.terminalId());
            sendGeneralResponse(context, frame, 1);
            return;
        }
        ingestService.ingest(frame, locationDecoder.decode(frame.body()));
        sendGeneralResponse(context, frame, 0);
    }

    private void sendGeneralResponse(ChannelHandlerContext context, Jt808Frame frame, int resultCode) {
        Jt808Frame response = new Jt808Frame(
                PLATFORM_GENERAL_RESPONSE,
                frame.terminalId(),
                frame.serialNumber(),
                codec.generalResponseBody(frame.serialNumber(), resultCode)
        );
        context.writeAndFlush(Unpooled.wrappedBuffer(codec.encode(response)));
    }

    private void sendRegistrationResponse(
            ChannelHandlerContext context,
            Jt808Frame frame,
            int resultCode,
            String authCode
    ) {
        Jt808Frame response = new Jt808Frame(
                REGISTRATION_RESPONSE,
                frame.terminalId(),
                frame.serialNumber(),
                codec.registrationResponseBody(frame.serialNumber(), resultCode, authCode)
        );
        context.writeAndFlush(Unpooled.wrappedBuffer(codec.encode(response)));
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext context, Object event) throws Exception {
        if (event instanceof IdleStateEvent idleEvent && idleEvent.state() == IdleState.READER_IDLE) {
            log.info("Closing idle JT/T 808 connection: {}", context.channel().remoteAddress());
            context.close();
            return;
        }
        super.userEventTriggered(context, event);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext context, Throwable cause) {
        log.warn("JT/T 808 connection closed after protocol error: {}", cause.getMessage());
        context.close();
    }
}
