import { describe, expect, it } from 'vitest'
import { decodeJt808Hex, sampleJt808Hex } from './jt808'

describe('JT/T 808 browser codec', () => {
  it('round-trips the generated 0x0200 sample frame', () => {
    const fixedNow = new Date('2026-01-02T03:04:05Z')
    const frame = sampleJt808Hex(fixedNow)
    const decoded = decodeJt808Hex(frame)

    expect(decoded.messageId).toBe(0x0200)
    expect(decoded.messageIdHex).toBe('0x0200')
    expect(decoded.terminalId).toBe('013800000001')
    expect(decoded.serialNumber).toBe(42)
    expect(decoded.bodyLength).toBe(28)
    expect(decoded.bodyHex).toHaveLength(56)
    expect(decoded.location).not.toBeNull()
    expect(decoded.location?.latitude).toBeCloseTo(30.9132, 6)
    expect(decoded.location?.longitude).toBeCloseTo(121.8865, 6)
    expect(decoded.location?.altitudeMeters).toBe(12)
    expect(decoded.location?.speedKph).toBe(47.8)
    expect(decoded.location?.directionDegrees).toBe(180)
    expect(decoded.location?.positioned).toBe(true)
    expect(decoded.location?.alarmBits).toContain('超速报警')
    expect(decoded.location?.reportedAt).toBe('2026-01-02T03:04:05.000Z')
  })

  it('tolerates whitespace and lowercase hex input', () => {
    const frame = sampleJt808Hex(new Date())
    const formatted = frame.toLowerCase().replace(/(.{2})/g, '$1 ')
    expect(decodeJt808Hex(formatted).terminalId).toBe('013800000001')
  })

  it('rejects truncated input', () => {
    expect(() => decodeJt808Hex('7E')).toThrow('报文长度不足')
  })

  it('rejects odd-length hex input', () => {
    expect(() => decodeJt808Hex('7E0')).toThrow('偶数')
  })
})
