package com.beidoufleet.protocol;

import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

@Component
public class Jt808Codec {

    public static final int FLAG = 0x7e;
    private static final int MAX_BODY_LENGTH = 1023;

    public Jt808Frame decode(byte[] frame) {
        if (frame == null) {
            throw new Jt808ProtocolException("报文不能为空");
        }
        if (frame.length < 13) {
            throw new Jt808ProtocolException("报文长度不足");
        }
        byte[] content;
        if ((frame[0] & 0xff) == FLAG) {
            if ((frame[frame.length - 1] & 0xff) != FLAG) {
                throw new Jt808ProtocolException("报文缺少结束标识 0x7E");
            }
            content = unescape(slice(frame, 1, frame.length - 1));
        } else {
            content = frame;
        }
        if (content.length < 13) {
            throw new Jt808ProtocolException("消息头不完整");
        }

        int messageId = unsignedShort(content, 0);
        int attributes = unsignedShort(content, 2);
        int bodyLength = attributes & 0x03ff;
        if (bodyLength > MAX_BODY_LENGTH) {
            throw new Jt808ProtocolException("消息体长度超过协议上限");
        }
        int expectedLength = 12 + bodyLength + 1;
        if (content.length != expectedLength) {
            throw new Jt808ProtocolException(
                    "消息长度不一致，期望 " + expectedLength + "，实际 " + content.length);
        }

        int checksumIndex = expectedLength - 1;
        int actualChecksum = checksum(content, 0, checksumIndex);
        int expectedChecksum = content[checksumIndex] & 0xff;
        if (actualChecksum != expectedChecksum) {
            throw new Jt808ProtocolException(
                    "校验码错误，期望 " + String.format("%02X", expectedChecksum)
                            + "，计算得到 " + String.format("%02X", actualChecksum));
        }

        String terminalId = bytesToHex(content, 4, 6);
        int serial = unsignedShort(content, 10);
        byte[] body = slice(content, 12, checksumIndex);
        return new Jt808Frame(messageId, terminalId, serial, body);
    }

    public byte[] encode(Jt808Frame frame) {
        if (frame.body().length > MAX_BODY_LENGTH) {
            throw new Jt808ProtocolException("消息体超过 1023 字节");
        }
        if (frame.terminalId().length() != 12) {
            throw new Jt808ProtocolException("终端 ID 必须为 12 位十六进制 BCD");
        }
        byte[] headerAndBody = new byte[12 + frame.body().length];
        putUnsignedShort(headerAndBody, 0, frame.messageId());
        putUnsignedShort(headerAndBody, 2, frame.body().length);
        byte[] terminalBytes = hexToBytes(frame.terminalId());
        System.arraycopy(terminalBytes, 0, headerAndBody, 4, 6);
        putUnsignedShort(headerAndBody, 10, frame.serialNumber());
        System.arraycopy(frame.body(), 0, headerAndBody, 12, frame.body().length);

        byte[] content = new byte[headerAndBody.length + 1];
        System.arraycopy(headerAndBody, 0, content, 0, headerAndBody.length);
        content[content.length - 1] = (byte) checksum(headerAndBody, 0, headerAndBody.length);
        byte[] escaped = escape(content);
        byte[] result = new byte[escaped.length + 2];
        result[0] = (byte) FLAG;
        System.arraycopy(escaped, 0, result, 1, escaped.length);
        result[result.length - 1] = (byte) FLAG;
        return result;
    }

    public byte[] generalResponseBody(int responseSerial, int resultCode) {
        return new byte[] {
                (byte) (responseSerial >> 8),
                (byte) responseSerial,
                (byte) resultCode
        };
    }

    public byte[] registrationResponseBody(int responseSerial, int resultCode, String authCode) {
        byte[] authBytes = authCode == null
                ? new byte[0]
                : authCode.getBytes(StandardCharsets.UTF_8);
        byte[] body = new byte[3 + authBytes.length];
        body[0] = (byte) (responseSerial >> 8);
        body[1] = (byte) responseSerial;
        body[2] = (byte) resultCode;
        System.arraycopy(authBytes, 0, body, 3, authBytes.length);
        return body;
    }

    public String toHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            builder.append(String.format("%02X", value));
        }
        return builder.toString();
    }

    public byte[] fromHex(String hex) {
        String normalized = hex.replaceAll("\\s+", "").replace("0x", "").replace("0X", "");
        if (normalized.length() % 2 != 0) {
            throw new Jt808ProtocolException("十六进制字符数量必须为偶数");
        }
        return hexToBytes(normalized);
    }

    private byte[] escape(byte[] input) {
        ByteArrayOutputStream output = new ByteArrayOutputStream(input.length);
        for (byte value : input) {
            if ((value & 0xff) == FLAG) {
                output.write(0x7d);
                output.write(0x02);
            } else if ((value & 0xff) == 0x7d) {
                output.write(0x7d);
                output.write(0x01);
            } else {
                output.write(value);
            }
        }
        return output.toByteArray();
    }

    private byte[] unescape(byte[] input) {
        ByteArrayOutputStream output = new ByteArrayOutputStream(input.length);
        for (int index = 0; index < input.length; index++) {
            int value = input[index] & 0xff;
            if (value != 0x7d) {
                output.write(value);
                continue;
            }
            if (index + 1 >= input.length) {
                throw new Jt808ProtocolException("转义字符不完整");
            }
            int next = input[++index] & 0xff;
            if (next == 0x01) {
                output.write(0x7d);
            } else if (next == 0x02) {
                output.write(0x7e);
            } else {
                throw new Jt808ProtocolException("非法转义序列 7D" + String.format("%02X", next));
            }
        }
        return output.toByteArray();
    }

    private int checksum(byte[] input, int from, int to) {
        int checksum = 0;
        for (int index = from; index < to; index++) {
            checksum ^= input[index] & 0xff;
        }
        return checksum;
    }

    private int unsignedShort(byte[] input, int offset) {
        return ((input[offset] & 0xff) << 8) | (input[offset + 1] & 0xff);
    }

    private void putUnsignedShort(byte[] target, int offset, int value) {
        target[offset] = (byte) (value >> 8);
        target[offset + 1] = (byte) value;
    }

    private byte[] slice(byte[] input, int from, int to) {
        byte[] result = new byte[to - from];
        System.arraycopy(input, from, result, 0, result.length);
        return result;
    }

    private byte[] hexToBytes(String hex) {
        if (hex.length() % 2 != 0) {
            throw new Jt808ProtocolException("十六进制字符数量必须为偶数");
        }
        byte[] result = new byte[hex.length() / 2];
        for (int index = 0; index < result.length; index++) {
            int high = Character.digit(hex.charAt(index * 2), 16);
            int low = Character.digit(hex.charAt(index * 2 + 1), 16);
            if (high < 0 || low < 0) {
                throw new Jt808ProtocolException("包含非法十六进制字符");
            }
            result[index] = (byte) ((high << 4) | low);
        }
        return result;
    }

    private String bytesToHex(byte[] input, int offset, int length) {
        byte[] value = slice(input, offset, offset + length);
        return toHex(value).toUpperCase();
    }
}
