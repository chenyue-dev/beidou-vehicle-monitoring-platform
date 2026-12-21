package com.beidoufleet.gateway;

import com.beidoufleet.protocol.Jt808Codec;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.ByteToMessageDecoder;

import java.util.List;

public class Jt808ServerFrameDecoder extends ByteToMessageDecoder {

    private static final int MAX_FRAME_LENGTH = 4096;
    private final Jt808Codec codec;

    public Jt808ServerFrameDecoder(Jt808Codec codec) {
        this.codec = codec;
    }

    @Override
    protected void decode(ChannelHandlerContext context, ByteBuf input, List<Object> output) {
        while (input.isReadable()) {
            int start = input.indexOf(input.readerIndex(), input.writerIndex(), (byte) Jt808Codec.FLAG);
            if (start < 0) {
                input.skipBytes(input.readableBytes());
                return;
            }
            if (start > input.readerIndex()) {
                input.skipBytes(start - input.readerIndex());
            }

            int end = input.indexOf(start + 1, input.writerIndex(), (byte) Jt808Codec.FLAG);
            if (end < 0) {
                if (input.readableBytes() > MAX_FRAME_LENGTH) {
                    throw new IllegalArgumentException("JT/T 808 frame exceeds maximum length");
                }
                return;
            }
            if (end - start - 1 > MAX_FRAME_LENGTH) {
                throw new IllegalArgumentException("JT/T 808 frame exceeds maximum length");
            }

            byte[] payload = new byte[end - start - 1];
            input.getBytes(start + 1, payload);
            input.skipBytes(end - start + 1);
            output.add(codec.decode(payload));
        }
    }
}
