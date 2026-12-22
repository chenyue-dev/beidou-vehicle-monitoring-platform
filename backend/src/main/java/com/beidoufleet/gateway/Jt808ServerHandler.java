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

public class Jt808ServerHandler extends SimpleChannelInboundHandler<Jt808Frame> {

    private static final Logger log = LoggerFactory.getLogger(Jt808ServerHandler.class);
    private static final int GENERAL_RESPONSE = 0x8001;

    private final Jt808Codec codec;
    private final Jt808LocationDecoder locationDecoder;
    private final PositionIngestService ingestService;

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
        int resultCode = 0;
        try {
            if (frame.messageId() == 0x0200) {
                ingestService.ingest(frame, locationDecoder.decode(frame.body()));
            } else if (frame.messageId() == 0x0001) {
                ingestService.heartbeat(frame.terminalId());
            }
        } catch (Jt808ProtocolException exception) {
            resultCode = 1;
            log.warn("Invalid JT/T 808 message from {}: {}", frame.terminalId(), exception.getMessage());
        } catch (RuntimeException exception) {
            resultCode = 2;
            log.error("Failed to process JT/T 808 message from {}", frame.terminalId(), exception);
        }
        Jt808Frame response = new Jt808Frame(
                GENERAL_RESPONSE,
                frame.terminalId(),
                frame.serialNumber(),
                codec.generalResponseBody(frame.serialNumber(), resultCode)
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
