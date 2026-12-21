package com.beidoufleet.protocol;

public record Jt808Frame(
        int messageId,
        String terminalId,
        int serialNumber,
        byte[] body
) {
}
