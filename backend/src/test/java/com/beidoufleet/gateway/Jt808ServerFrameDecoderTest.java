package com.beidoufleet.gateway;

import com.beidoufleet.protocol.Jt808Codec;
import com.beidoufleet.protocol.Jt808Frame;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class Jt808ServerFrameDecoderTest {

    @Test
    void handlesTcpFragmentation() {
        Jt808Codec codec = new Jt808Codec();
        byte[] encoded = codec.encode(new Jt808Frame(0x0002, "013800000001", 7, new byte[] {1, 2, 3}));
        EmbeddedChannel channel = new EmbeddedChannel(new Jt808ServerFrameDecoder(codec));

        channel.writeInbound(Unpooled.wrappedBuffer(encoded, 0, 5));
        assertThat(channel.<Jt808Frame>readInbound()).isNull();
        channel.writeInbound(Unpooled.wrappedBuffer(encoded, 5, encoded.length - 5));

        Jt808Frame frame = channel.readInbound();
        assertThat(frame).isNotNull();
        assertThat(frame.messageId()).isEqualTo(0x0002);
        assertThat(frame.serialNumber()).isEqualTo(7);
        assertThat(frame.body()).containsExactly(1, 2, 3);
    }

    @Test
    void handlesCoalescedTcpPackets() {
        Jt808Codec codec = new Jt808Codec();
        byte[] first = codec.encode(new Jt808Frame(0x0001, "013800000001", 1, new byte[0]));
        byte[] second = codec.encode(new Jt808Frame(0x0002, "013800000001", 2, new byte[0]));
        byte[] combined = new byte[first.length + second.length];
        System.arraycopy(first, 0, combined, 0, first.length);
        System.arraycopy(second, 0, combined, first.length, second.length);
        EmbeddedChannel channel = new EmbeddedChannel(new Jt808ServerFrameDecoder(codec));

        channel.writeInbound(Unpooled.wrappedBuffer(combined));

        assertThat(channel.<Jt808Frame>readInbound().messageId()).isEqualTo(0x0001);
        assertThat(channel.<Jt808Frame>readInbound().messageId()).isEqualTo(0x0002);
    }
}
