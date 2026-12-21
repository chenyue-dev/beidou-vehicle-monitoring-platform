package com.beidoufleet.protocol;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Jt808CodecTest {

    private final Jt808Codec codec = new Jt808Codec();

    @Test
    void encodesAndDecodesEscapedFrame() {
        byte[] body = {0x01, 0x7e, 0x02, 0x7d, 0x03};
        Jt808Frame source = new Jt808Frame(0x8103, "013800000001", 17, body);

        byte[] encoded = codec.encode(source);
        Jt808Frame decoded = codec.decode(encoded);

        assertThat(encoded[0] & 0xff).isEqualTo(0x7e);
        assertThat(encoded[encoded.length - 1] & 0xff).isEqualTo(0x7e);
        assertThat(decoded.messageId()).isEqualTo(0x8103);
        assertThat(decoded.terminalId()).isEqualTo("013800000001");
        assertThat(decoded.serialNumber()).isEqualTo(17);
        assertThat(decoded.body()).containsExactly(body);
    }

    @Test
    void decodesLocationReportAccordingToJt808Fields() {
        Jt808LocationDecoder decoder = new Jt808LocationDecoder();
        byte[] body = locationBody();
        Jt808Frame source = new Jt808Frame(0x0200, "013800000001", 42, body);

        Jt808Frame frame = codec.decode(codec.encode(source));
        Jt808LocationReport location = decoder.decode(frame.body());

        assertThat(location.latitude()).isEqualTo(30.9132);
        assertThat(location.longitude()).isEqualTo(121.8865);
        assertThat(location.speedKph()).isEqualTo(47.8);
        assertThat(location.directionDegrees()).isEqualTo(180);
        assertThat(location.positioned()).isTrue();
        assertThat(location.alarmBits()).containsExactly("超速报警");
        assertThat(location.reportedAt()).isEqualTo(
                LocalDateTime.of(2026, 11, 1, 12, 34, 56).toInstant(ZoneOffset.ofHours(8))
        );
    }

    @Test
    void rejectsChecksumCorruption() {
        byte[] encoded = codec.encode(new Jt808Frame(0x0002, "013800000002", 1, new byte[0]));
        encoded[encoded.length - 3] ^= 0x01;

        assertThatThrownBy(() -> codec.decode(encoded))
                .isInstanceOf(Jt808ProtocolException.class)
                .hasMessageContaining("校验码错误");
    }

    @Test
    void rejectsInvalidEscapeSequence() {
        byte[] frame = codec.fromHex("7E0002000001380000000100017D03017E");

        assertThatThrownBy(() -> codec.decode(frame))
                .isInstanceOf(Jt808ProtocolException.class)
                .hasMessageContaining("非法转义序列");
    }

    @Test
    void roundTripsTimestampAsInstant() {
        Instant expected = LocalDateTime.of(2026, 11, 1, 12, 34, 56)
                .toInstant(ZoneOffset.ofHours(8));
        assertThat(new Jt808LocationDecoder().decode(locationBody()).reportedAt()).isEqualTo(expected);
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
