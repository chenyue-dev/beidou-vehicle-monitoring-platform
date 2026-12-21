package com.beidoufleet.protocol;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.ByteBuffer;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/protocol")
public class ProtocolController {

    private final Jt808Codec codec;
    private final Jt808LocationDecoder locationDecoder;

    public ProtocolController(Jt808Codec codec, Jt808LocationDecoder locationDecoder) {
        this.codec = codec;
        this.locationDecoder = locationDecoder;
    }

    @GetMapping("/sample")
    public SampleFrame sample() {
        ByteBuffer body = ByteBuffer.allocate(28);
        body.putInt(0x00000002);
        body.putInt(0x00000003);
        body.putInt((int) Math.round(30.9132 * 1_000_000));
        body.putInt((int) Math.round(121.8865 * 1_000_000));
        body.putShort((short) 12);
        body.putShort((short) 478);
        body.putShort((short) 180);
        body.put(bcd(LocalDateTime.now()));
        Jt808Frame frame = new Jt808Frame(0x0200, "013800000001", 42, body.array());
        return new SampleFrame(codec.toHex(codec.encode(frame)));
    }

    @PostMapping("/decode")
    public DecodeResult decode(@Valid @RequestBody DecodeRequest request) {
        byte[] raw = codec.fromHex(request.hex());
        Jt808Frame frame = codec.decode(raw);
        Jt808LocationReport location = frame.messageId() == 0x0200
                ? locationDecoder.decode(frame.body())
                : null;
        return new DecodeResult(
                frame.messageId(),
                String.format("0x%04X", frame.messageId()),
                frame.terminalId(),
                frame.serialNumber(),
                frame.body().length,
                codec.toHex(frame.body()),
                location
        );
    }

    public record DecodeRequest(@NotBlank String hex) {
    }

    public record SampleFrame(String hex) {
    }

    public record DecodeResult(
            int messageId,
            String messageIdHex,
            String terminalId,
            int serialNumber,
            int bodyLength,
            String bodyHex,
            Jt808LocationReport location
    ) {
    }

    private byte[] bcd(LocalDateTime time) {
        String value = time.format(DateTimeFormatter.ofPattern("yyMMddHHmmss"));
        byte[] result = new byte[6];
        for (int index = 0; index < 6; index++) {
            int high = value.charAt(index * 2) - '0';
            int low = value.charAt(index * 2 + 1) - '0';
            result[index] = (byte) ((high << 4) | low);
        }
        return result;
    }
}
