package com.beidoufleet.protocol;

import org.springframework.stereotype.Component;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Component
public class Jt808LocationDecoder {

    private static final String[] ALARM_BITS = {
            "紧急报警", "超速报警", "疲劳驾驶", "危险预警",
            "GNSS 模块故障", "GNSS 天线未接或被剪断", "主电源欠压", "终端断电",
            "LCD 或显示器故障", "TTS 模块故障", "摄像头故障", "运输行业规定报警",
            "无卡", "超时停车", "区域越界", "路段偏离",
            "路线偏离", "车辆 VSS 故障", "车辆油量异常", "车辆被盗",
            "非法点火", "非法位移"
    };

    public Jt808LocationReport decode(byte[] body) {
        if (body.length < 28) {
            throw new Jt808ProtocolException("0x0200 位置汇报消息体至少需要 28 字节");
        }
        int alarmFlags = int32(body, 0);
        int statusFlags = int32(body, 4);
        double latitude = int32(body, 8) / 1_000_000.0;
        double longitude = int32(body, 12) / 1_000_000.0;
        int altitude = unsignedShort(body, 16);
        double speed = unsignedShort(body, 18) / 10.0;
        int direction = unsignedShort(body, 20);
        Instant reportedAt = bcdTime(body, 22);
        return new Jt808LocationReport(
                alarmFlags,
                statusFlags,
                latitude,
                longitude,
                altitude,
                speed,
                direction,
                reportedAt,
                (statusFlags & 0x02) != 0,
                decodeAlarmBits(alarmFlags)
        );
    }

    private List<String> decodeAlarmBits(int flags) {
        List<String> active = new ArrayList<>();
        for (int index = 0; index < ALARM_BITS.length; index++) {
            if ((flags & (1 << index)) != 0) {
                active.add(ALARM_BITS[index]);
            }
        }
        return List.copyOf(active);
    }

    private int int32(byte[] input, int offset) {
        return ((input[offset] & 0xff) << 24)
                | ((input[offset + 1] & 0xff) << 16)
                | ((input[offset + 2] & 0xff) << 8)
                | (input[offset + 3] & 0xff);
    }

    private int unsignedShort(byte[] input, int offset) {
        return ((input[offset] & 0xff) << 8) | (input[offset + 1] & 0xff);
    }

    private Instant bcdTime(byte[] input, int offset) {
        try {
            int year = 2000 + bcdByte(input[offset]);
            int month = bcdByte(input[offset + 1]);
            int day = bcdByte(input[offset + 2]);
            int hour = bcdByte(input[offset + 3]);
            int minute = bcdByte(input[offset + 4]);
            int second = bcdByte(input[offset + 5]);
            return LocalDateTime.of(year, month, day, hour, minute, second).toInstant(ZoneOffset.ofHours(8));
        } catch (DateTimeException exception) {
            throw new Jt808ProtocolException("BCD 时间字段非法");
        }
    }

    private int bcdByte(byte value) {
        int high = (value & 0xf0) >> 4;
        int low = value & 0x0f;
        if (high > 9 || low > 9) {
            throw new Jt808ProtocolException("非法 BCD 数字");
        }
        return high * 10 + low;
    }
}
